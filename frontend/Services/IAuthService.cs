using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public interface IAuthService
{
    Task<ApiResult<AccountDto>> RegisterAsync(RegisterCustomerDto request);
    Task<ApiResult<SessionDto>> LoginAsync(LoginDto request);
    Task<ApiResult<bool>> LogoutAsync();
}