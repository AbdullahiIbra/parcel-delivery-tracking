using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public interface IAuthService
{
    Task<ApiResult<AccountDto>> RegisterAsync(RegisterCustomerDto request);
}