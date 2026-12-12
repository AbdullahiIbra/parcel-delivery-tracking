using Grpc.Core;
using Microsoft.EntityFrameworkCore;
using ParcelDeliveryTracking.DataServer.Data;
using ParcelDeliveryTracking.DataServer.Protos;

namespace ParcelDeliveryTracking.DataServer.Services;

//gRPC side of the inbox:java asks, C# reads the notification table
public class NotificationGrpcService : NotificationService.NotificationServiceBase
{
    private readonly AppDbContext database;

    public NotificationGrpcService(AppDbContext database)
    {
        this.database = database;
    }

    public override async Task<NotificationListResponse> ListCustomerNotifications(
        ListCustomerNotificationsRequest request,
        ServerCallContext context)
    {
        if (request.CustomerId <= 0)
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument,
                "Customer ID must be positive"));
        }

        var items = await database.Notifications
            .AsNoTracking()
            //only this customer's rows: the other customers cant read them 
            .Where(n => n.CustomerId == request.CustomerId)
            .OrderByDescending(n => n.OccurredAt) //newest first
            .ThenByDescending(n => n.Id) //stable order if two have the same time
            .Select(n => new NotificationItem
            {
                Id = n.Id,
                TrackingNumber = n.TrackingNumber,
                OldStatus = n.OldStatus,
                NewStatus = n.NewStatus,
                //"O" ISO-8601 round-trip format, the same as shipment history time
                OccurredAt = n.OccurredAt.ToUniversalTime().ToString("O")
            })
            .ToListAsync(context.CancellationToken);

        var response = new NotificationListResponse();
        response.Notifications.AddRange(items);
        return response;
    }
}