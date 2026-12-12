using System.Text.Json;
using Microsoft.EntityFrameworkCore;
using Npgsql;
using ParcelDeliveryTracking.DataServer.Data;
using ParcelDeliveryTracking.DataServer.Models;
using RabbitMQ.Client;
using RabbitMQ.Client.Events;

namespace ParcelDeliveryTracking.DataServer.Messaging;

// BackgroundService = runs for as long as the data server runs, next to the gRPC services.
// It empties the notifications.shipment queue and turns each event into an inbox row.
public class NotificationConsumer(
    IServiceScopeFactory scopeFactory,          // to get a fresh AppDbContext per message
    IConfiguration configuration,               // reads the "RabbitMq" section of appsettings.json
    ILogger<NotificationConsumer> logger) : BackgroundService
{
    private enum SaveResult { Saved, Duplicate, Invalid }

    private readonly string queueName = configuration["RabbitMq:Queue"] ?? "notifications.shipment";

    protected override async Task ExecuteAsync(CancellationToken stoppingToken)
    {
        var factory = new ConnectionFactory
        {
            HostName = configuration["RabbitMq:Host"] ?? "localhost",
            Port = int.Parse(configuration["RabbitMq:Port"] ?? "5673"),
            UserName = configuration["RabbitMq:UserName"] ?? "parcel_dev",
            Password = configuration["RabbitMq:Password"] ?? "parcel_dev_local",
            VirtualHost = configuration["RabbitMq:VirtualHost"] ?? "/",
            AutomaticRecoveryEnabled = true     // reconnects by itself if RabbitMQ restarts
        };

        // If RabbitMQ isn't running when the data server starts, don't crash:
        // the gRPC services keep working, and we try again every 5 seconds.
        while (!stoppingToken.IsCancellationRequested)
        {
            try
            {
                await using IConnection connection = await factory.CreateConnectionAsync(stoppingToken);
                await using IChannel channel = await connection.CreateChannelAsync(cancellationToken: stoppingToken);

                // Take at most 10 unacknowledged messages at a time
                await channel.BasicQosAsync(0, 10, false, stoppingToken);

                var consumer = new AsyncEventingBasicConsumer(channel);
                consumer.ReceivedAsync += (_, delivery) => HandleAsync(channel, delivery, stoppingToken);

                // autoAck: false = WE decide when a message counts as handled (after saving)
                await channel.BasicConsumeAsync(queueName, autoAck: false, consumer: consumer,
                    cancellationToken: stoppingToken);

                logger.LogInformation("Listening for shipment events on {Queue}", queueName);
                await Task.Delay(Timeout.Infinite, stoppingToken);   // keep running until shutdown
            }
            catch (OperationCanceledException) when (stoppingToken.IsCancellationRequested)
            {
                break;   // normal shutdown
            }
            catch (Exception exception)
            {
                logger.LogWarning(exception, "RabbitMQ not reachable, retrying in 5 seconds");
                try { await Task.Delay(TimeSpan.FromSeconds(5), stoppingToken); }
                catch (OperationCanceledException) { break; }
            }
        }
    }

    // Runs once per delivered message
    private async Task HandleAsync(IChannel channel, BasicDeliverEventArgs delivery, CancellationToken token)
    {
        ShipmentEventEnvelope? envelope;
        try
        {
            envelope = JsonSerializer.Deserialize<ShipmentEventEnvelope>(delivery.Body.Span, JsonSerializerOptions.Web);
        }
        catch (JsonException exception)
        {
            // Not valid JSON: retrying won't fix it, so reject without requeue (it's dropped)
            logger.LogWarning(exception, "Rejected unreadable message {Tag}", delivery.DeliveryTag);
            await channel.BasicRejectAsync(delivery.DeliveryTag, requeue: false, token);
            return;
        }

        if (envelope is null || envelope.EventId == Guid.Empty)
        {
            logger.LogWarning("Rejected message without eventId");
            await channel.BasicRejectAsync(delivery.DeliveryTag, requeue: false, token);
            return;
        }

        // The queue also gets shipment.movement.* events (bound in definitions.json).
        // Nothing publishes them yet, and the inbox only shows status changes: acknowledge and skip.
        if (envelope.EventType != "ShipmentStatusChanged")
        {
            logger.LogInformation("Skipped event {EventId} of type {Type}", envelope.EventId, envelope.EventType);
            await channel.BasicAckAsync(delivery.DeliveryTag, multiple: false, token);
            return;
        }

        Notification? notification = CreateNotification(envelope);
        if (notification is null)
        {
            logger.LogWarning("Rejected event {EventId}: missing or invalid fields", envelope.EventId);
            await channel.BasicRejectAsync(delivery.DeliveryTag, requeue: false, token);
            return;
        }

        try
        {
            SaveResult result = await SaveAsync(notification, token);

            if (result == SaveResult.Invalid)
            {
                logger.LogWarning("Rejected event {EventId}: does not match saved shipment data", envelope.EventId);
                await channel.BasicRejectAsync(delivery.DeliveryTag, requeue: false, token);
                return;
            }

            if (result == SaveResult.Duplicate)
            {
                // Same eventId already saved (publisher retry or redelivery): nothing new to store
                logger.LogInformation("Duplicate event {EventId} ignored", envelope.EventId);
            }

            // ACK AFTER SAVE: only now does RabbitMQ delete the message.
            // If we crash before this line, RabbitMQ delivers it again and the unique SourceEventId turns that redelivery into a Duplicate.
            await channel.BasicAckAsync(delivery.DeliveryTag, multiple: false, token);
        }
        catch (Exception exception) when (!token.IsCancellationRequested)
        {
            // Probably the database is down: wait, then put the message back in the queue
            logger.LogError(exception, "Could not save event {EventId}, requeueing in 5 seconds", envelope.EventId);
            await Task.Delay(TimeSpan.FromSeconds(5), token);
            await channel.BasicNackAsync(delivery.DeliveryTag, multiple: false, requeue: true, token);
        }
    }

    private async Task<SaveResult> SaveAsync(Notification notification, CancellationToken token)
    {
        // DbContext is "scoped" (one per request), but this service lives forever,
        // so we create a short-lived scope for each message
        using IServiceScope scope = scopeFactory.CreateScope();
        var database = scope.ServiceProvider.GetRequiredService<AppDbContext>();

        // "Correct customer" check: the event must match what's really in the database.
        // The history entry must belong to the shipment, and the shipment to this customer.
        bool matchesSavedData =
            await database.StatusHistories.AnyAsync(h =>
                h.Id == notification.TrackingEventId && h.ShipmentId == notification.ShipmentId, token)
            && await database.Shipments.AnyAsync(s =>
                s.Id == notification.ShipmentId &&
                s.CustomerId == notification.CustomerId &&
                s.TrackingNumber == notification.TrackingNumber, token);

        if (!matchesSavedData)
        {
            return SaveResult.Invalid;
        }

        database.Notifications.Add(notification);
        try
        {
            await database.SaveChangesAsync(token);
            return SaveResult.Saved;
        }
        catch (DbUpdateException exception) when (exception.InnerException is PostgresException
        {
            SqlState: PostgresErrorCodes.UniqueViolation,
            ConstraintName: "IX_Notifications_SourceEventId"
        })
        {
            return SaveResult.Duplicate;   // the unique index did its job
        }
    }

    private static Notification? CreateNotification(ShipmentEventEnvelope envelope)
    {
        ShipmentStatusChangedPayload? payload = envelope.Payload;
        string? oldStatus = NormalizeStatus(payload?.OldStatus);
        string? newStatus = NormalizeStatus(payload?.NewStatus);

        if (payload is null || payload.TrackingEventId <= 0 || payload.ShipmentId <= 0 ||
            payload.CustomerId <= 0 || string.IsNullOrWhiteSpace(payload.TrackingNumber) ||
            oldStatus is null || newStatus is null || envelope.OccurredAt == default)
        {
            return null;
        }

        return new Notification
        {
            SourceEventId = envelope.EventId,
            CustomerId = payload.CustomerId,
            ShipmentId = payload.ShipmentId,
            TrackingEventId = payload.TrackingEventId,
            TrackingNumber = payload.TrackingNumber.Trim(),
            OldStatus = oldStatus,
            NewStatus = newStatus,
            OccurredAt = envelope.OccurredAt.UtcDateTime,   // PostgreSQL needs UTC
            ReceivedAt = DateTime.UtcNow
        };
    }

    // Accepts both "Out for Delivery" (our system) and "OUT_FOR_DELIVERY" (T04's tests)
    // and always stores the system's format, so the inbox matches tracking
    private static string? NormalizeStatus(string? value) =>
        value?.Trim().ToUpperInvariant().Replace(' ', '_') switch
        {
            "REGISTERED" => "Registered",
            "IN_TRANSIT" => "In Transit",
            "OUT_FOR_DELIVERY" => "Out for Delivery",
            "DELIVERED" => "Delivered",
            _ => null
        };
}