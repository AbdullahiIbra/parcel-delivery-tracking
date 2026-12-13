using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public interface IShipmentService
{
    Task<ShipmentDto> CreateShipmentAsync(CreateShipmentDto request);

    Task<ShipmentDto> GetShipmentAsync(string trackingNumber);

    // shipments owned by the logged-in customer, newest first
    Task<List<ShipmentDto>> GetMyShipmentsAsync();

    Task UpdateShipmentStatusAsync(
        string trackingNumber,
        UpdateShipmentStatusDto request);

    Task<ApiResult<CustomerLookupDto>> FindCustomerByEmailAsync(string email);

    Task<List<DistributionCenterDto>> ListActiveCentersAsync();
    
    //only admin
    Task<List<DistributionCenterDto>> ListAllCentersAsync(); 
    
    //admin only, activate = true, deactivate = false, one center
    Task<DistributionCenterDto> SetCenterActiveAsync(int centerId, bool active);

    Task<ShipmentDto> RecordMovementAsync(
        string trackingNumber,
        RecordMovementRequest request);
}