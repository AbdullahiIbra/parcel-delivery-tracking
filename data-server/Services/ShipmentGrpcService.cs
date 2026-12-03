using Grpc.Core;
using Microsoft.EntityFrameworkCore;
using ParcelDeliveryTracking.DataServer.Data;
using ParcelDeliveryTracking.DataServer.Models;
using ParcelDeliveryTracking.DataServer.Protos;

namespace ParcelDeliveryTracking.DataServer.Services;

public class ShipmentGrpcService : ShipmentService.ShipmentServiceBase
{
    private readonly AppDbContext database;

    public ShipmentGrpcService(AppDbContext database)
    {
        this.database = database;
    }

    public override async Task<ShipmentResponse> CreateShipment(
        CreateShipmentRequest request,
        ServerCallContext context)
    {
        if (string.IsNullOrWhiteSpace(request.Sender) ||
            string.IsNullOrWhiteSpace(request.Recipient))
        {
            throw new RpcException(new Status(
                StatusCode.InvalidArgument,
                "Sender and recipient are required"));
        }

        if (request.HasCustomerId && !await database.Users.AnyAsync(
            u => u.Id == request.CustomerId && u.Role == "Customer" && u.AccountStatus == "Active",
            context.CancellationToken))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Customer must be an active customer"));
        }

        DateTime createdAt = DateTime.UtcNow;

        var shipment = new Shipment
        {
            TrackingNumber = Guid.NewGuid().ToString("N"),
            Sender = request.Sender.Trim(),
            Recipient = request.Recipient.Trim(),
            SenderStreetAddress = OptionalText(request.SenderContact?.StreetAddress),
            SenderPostalCode = OptionalText(request.SenderContact?.PostalCode),
            SenderCity = OptionalText(request.SenderContact?.City),
            SenderCountry = OptionalText(request.SenderContact?.Country),
            SenderEmail = OptionalText(request.SenderContact?.Email),
            SenderPhoneNumber = OptionalText(request.SenderContact?.PhoneNumber),
            RecipientStreetAddress = OptionalText(request.RecipientContact?.StreetAddress),
            RecipientPostalCode = OptionalText(request.RecipientContact?.PostalCode),
            RecipientCity = OptionalText(request.RecipientContact?.City),
            RecipientCountry = OptionalText(request.RecipientContact?.Country),
            RecipientEmail = OptionalText(request.RecipientContact?.Email),
            RecipientPhoneNumber = OptionalText(request.RecipientContact?.PhoneNumber),
            CustomerId = request.HasCustomerId ? request.CustomerId : null,
            ParcelDescription = OptionalText(request.ParcelDescription),
            Weight = request.HasWeight ? Measurement(request.Weight) : null,
            LengthCm = request.HasLengthCm ? Measurement(request.LengthCm) : null,
            WidthCm = request.HasWidthCm ? Measurement(request.WidthCm) : null,
            HeightCm = request.HasHeightCm ? Measurement(request.HeightCm) : null,
            Status = "Registered",
            CreatedAt = createdAt
        };

        shipment.History.Add(new StatusHistory
        {
            Status = shipment.Status,
            Timestamp = createdAt
        });

        database.Shipments.Add(shipment);
        await database.SaveChangesAsync(context.CancellationToken);

        return ToResponse(shipment);
    }

    public override async Task<ShipmentResponse> GetShipment(
        GetShipmentRequest request,
        ServerCallContext context)
    {
        Shipment? shipment = await database.Shipments
            .AsNoTracking()
            .FirstOrDefaultAsync(
                item => item.TrackingNumber == request.TrackingNumber,
                context.CancellationToken);

        if (shipment is null)
        {
            throw new RpcException(new Status(
                StatusCode.NotFound,
                "Shipment not found"));
        }

        return ToResponse(shipment);
    }

    public override async Task<ShipmentResponse> UpdateShipmentStatus(
        UpdateShipmentStatusRequest request,
        ServerCallContext context)
    {
        Shipment? shipment = await database.Shipments
            .FirstOrDefaultAsync(
                item => item.TrackingNumber == request.TrackingNumber,
                context.CancellationToken);

        if (shipment is null)
        {
            throw new RpcException(new Status(
                StatusCode.NotFound,
                "Shipment not found"));
        }

        if (request.Status is not ("Registered" or "In Transit" or "Out for Delivery" or "Delivered"))
        {
            throw new RpcException(new Status(
                StatusCode.InvalidArgument,
                "Unknown shipment status"));
        }

        shipment.Status = request.Status;

        database.StatusHistories.Add(new StatusHistory
        {
            ShipmentId = shipment.Id,
            Status = shipment.Status,
            Timestamp = DateTime.UtcNow
        });

        // Save the status and its history entry together
        await database.SaveChangesAsync(context.CancellationToken);

        return ToResponse(shipment);
    }

    private static string? OptionalText(string? value) =>
        string.IsNullOrWhiteSpace(value) ? null : value.Trim();

    private static decimal Measurement(double value)
    {
        if (!double.IsFinite(value) || value <= 0 || value > 99999999.99 || value != Math.Round(value, 2))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument,
                "Measurements must be positive, at most 99999999.99 and have at most two decimal places"));
        }

        return (decimal)value;
    }

    private static ShipmentResponse ToResponse(Shipment shipment)
    {
        return new ShipmentResponse
        {
            TrackingNumber = shipment.TrackingNumber,
            Sender = shipment.Sender,
            Recipient = shipment.Recipient,
            Status = shipment.Status,
            CreatedAt = shipment.CreatedAt.ToUniversalTime().ToString("O")
        };
    }
}
