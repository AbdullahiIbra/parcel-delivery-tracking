using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public interface IShipmentService
{
    Task<ShipmentDto> CreateShipmentAsync(CreateShipmentDto request);

    Task<ShipmentDto> GetShipmentAsync(string trackingNumber);
    
    //shipments owned by the logged-in customer, newest frist
    Task<List<ShipmentDto>> GetMyShipmentsAsync();

    Task UpdateShipmentStatusAsync(
        string trackingNumber,
        UpdateShipmentStatusDto request);
    
    Task<ApiResult<CustomerLookupDto>> FindCustomerByEmailAsync(string email);
}