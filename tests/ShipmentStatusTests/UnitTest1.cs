using Grpc.Core;
using ParcelDeliveryTracking.DataServer.Models;
using ParcelDeliveryTracking.DataServer.Services;
using Xunit;

namespace ShipmentStatusTests;

public class ShipmentStatusTests
{
    [Theory]
    [InlineData("Registered", "In Transit", 1, false)]
    [InlineData("In Transit", "Out for Delivery", null, true)]
    [InlineData("Out for Delivery", "Delivered", null, true)]
    public void AllowsValidTransitions(
        string currentStatus, string newStatus,
        int? centerId, bool hasDeparture)
    {
        var shipment = CreateShipment(currentStatus, centerId, hasDeparture);

        ShipmentGrpcService.ValidateStatusTransition(shipment, newStatus);
    }

    [Theory]
    [InlineData("Registered", "In Transit", null, false)]
    [InlineData("In Transit", "Out for Delivery", 1, false)]
    [InlineData("In Transit", "Out for Delivery", null, false)]
    [InlineData("In Transit", "Out for Delivery", 1, true)]
    [InlineData("Registered", "Delivered", null, false)]
    [InlineData("In Transit", "Registered", 1, false)]
    [InlineData("In Transit", "In Transit", 1, false)]
    [InlineData("Delivered", "Out for Delivery", null, true)]
    public void RejectsInvalidTransitions(
        string currentStatus, string newStatus,
        int? centerId, bool hasDeparture)
    {
        var shipment = CreateShipment(currentStatus, centerId, hasDeparture);
        int historyCount = shipment.History.Count;

        var exception = Assert.Throws<RpcException>(() =>
            ShipmentGrpcService.ValidateStatusTransition(shipment, newStatus));

        Assert.Equal(StatusCode.FailedPrecondition, exception.StatusCode);
        Assert.Equal(currentStatus, shipment.Status);
        Assert.Equal(centerId, shipment.CurrentCenterId);
        Assert.Equal(historyCount, shipment.History.Count);
    }

    private static Shipment CreateShipment(
        string status, int? centerId, bool hasDeparture)
    {
        var shipment = new Shipment
        {
            TrackingNumber = "test",
            Sender = "Sender",
            Recipient = "Recipient",
            Status = status,
            CurrentCenterId = centerId,
            CreatedAt = DateTime.UtcNow
        };

        if (hasDeparture)
        {
            shipment.History.Add(new StatusHistory
            {
                Status = "In Transit",
                EventType = "Departure",
                CenterId = 1,
                Timestamp = DateTime.UtcNow
            });
        }

        return shipment;
    }
}