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

        DateTime createdAt = DateTime.UtcNow;

        var shipment = new Shipment
        {
            TrackingNumber = Guid.NewGuid().ToString("N"),
            Sender = request.Sender.Trim(),
            Recipient = request.Recipient.Trim(),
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
