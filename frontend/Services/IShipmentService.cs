using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public interface IShipmentService
{
    Task<ShipmentDto> CreateShipmentAsync(CreateShipmentDto request);

    Task<ShipmentDto> GetShipmentAsync(string trackingNumber);

    Task UpdateShipmentStatusAsync(
        string trackingNumber,
        UpdateShipmentStatusDto request);

    Task<List<DistributionCenterDto>> ListActiveCentersAsync();

    Task<ShipmentDto> RecordMovementAsync(
        string trackingNumber,
        RecordMovementRequest request);
}