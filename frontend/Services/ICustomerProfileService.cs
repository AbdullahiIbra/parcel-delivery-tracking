using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public interface ICustomerProfileService
{
    Task<ApiResult<CustomerProfileDto>> GetAsync();

    Task<ApiResult<CustomerProfileDto>> UpdateAsync(
        UpdateCustomerProfileDto request);
}
