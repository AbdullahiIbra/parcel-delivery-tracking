using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public interface IShipmentService
{
    Task<ShipmentDto> CreateShipmentAsync(CreateShipmentDto request);

    Task<ShipmentDto> GetShipmentAsync(string trackingNumber);

    Task<List<ShipmentDto>> GetMyShipmentsAsync();

    Task<List<ShipmentDto>> SearchShipmentsAsync(string? query = null, string? status = null);

    Task<List<StatusHistoryEntryDto>> GetShipmentHistoryAsync(string trackingNumber);

    Task UpdateShipmentStatusAsync(
        string trackingNumber,
        UpdateShipmentStatusDto request);

    Task<List<DistributionCenterDto>> ListActiveCentersAsync();

    Task<ShipmentDto> RecordMovementAsync(
        string trackingNumber,
        RecordMovementRequest request);
}