using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public interface IAdminAccountService
{
    Task<List<AdminAccountDto>> ListAccountsAsync(string? roleFilter = null, string? search = null);

    Task<AdminAccountDto> GetAccountAsync(int userId);

    Task<AdminAccountDto> CreateEmployeeAsync(CreateEmployeeDto request);

    Task<AdminAccountDto> UpdateAccountAsync(int userId, UpdateAdminAccountDto request);

    Task<AdminAccountDto> DeactivateAccountAsync(int userId);
}