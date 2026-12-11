using System.Net;
using System.Net.Http.Json;
using System.Text.Json;
using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public class HttpAdminAccountService(ApiClient apiClient) : IAdminAccountService
{
    public async Task<List<AdminAccountDto>> ListAccountsAsync(string? roleFilter = null, string? search = null)
    {
        List<string> parts = new();
        if (!string.IsNullOrWhiteSpace(roleFilter) &&
            !string.Equals(roleFilter.Trim(), "All", StringComparison.OrdinalIgnoreCase))
        {
            parts.Add($"role={Uri.EscapeDataString(roleFilter.Trim())}");
        }
        if (!string.IsNullOrWhiteSpace(search))
        {
            parts.Add($"search={Uri.EscapeDataString(search.Trim())}");
        }

        string path = parts.Count == 0
            ? "api/admin/users"
            : $"api/admin/users?{string.Join("&", parts)}";

        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Get, path, requiresAuthentication: true);
        await EnsureSuccessAsync(response);

        List<AdminAccountDto>? items = await response.Content.ReadFromJsonAsync<List<AdminAccountDto>>();
        return items ?? new List<AdminAccountDto>();
    }

    public async Task<AdminAccountDto> GetAccountAsync(int userId)
    {
        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Get, $"api/admin/users/{userId}", requiresAuthentication: true);
        await EnsureSuccessAsync(response);

        return await response.Content.ReadFromJsonAsync<AdminAccountDto>()
            ?? throw new InvalidOperationException("Empty account response.");
    }

    public async Task<AdminAccountDto> CreateEmployeeAsync(CreateEmployeeDto request)
    {
        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Post, "api/admin/users/employees", request, requiresAuthentication: true);
        await EnsureSuccessAsync(response);

        return await response.Content.ReadFromJsonAsync<AdminAccountDto>()
            ?? throw new InvalidOperationException("Empty created account response.");
    }

    public async Task<AdminAccountDto> UpdateAccountAsync(int userId, UpdateAdminAccountDto request)
    {
        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Put, $"api/admin/users/{userId}", request, requiresAuthentication: true);
        await EnsureSuccessAsync(response);

        return await response.Content.ReadFromJsonAsync<AdminAccountDto>()
            ?? throw new InvalidOperationException("Empty updated account response.");
    }

    public async Task<AdminAccountDto> DeactivateAccountAsync(int userId)
    {
        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Post, $"api/admin/users/{userId}/deactivate", requiresAuthentication: true);
        await EnsureSuccessAsync(response);

        return await response.Content.ReadFromJsonAsync<AdminAccountDto>()
            ?? throw new InvalidOperationException("Empty deactivated account response.");
    }

    private static async Task EnsureSuccessAsync(HttpResponseMessage response)
    {
        if (response.IsSuccessStatusCode)
        {
            return;
        }

        string? detail = await TryReadProblemDetailAsync(response);
        string message = response.StatusCode switch
        {
            HttpStatusCode.Unauthorized => "Your session is no longer valid. Please log in again.",
            HttpStatusCode.Forbidden => "Administrator access is required.",
            HttpStatusCode.NotFound => detail ?? "Account not found.",
            HttpStatusCode.BadRequest => detail ?? "Please check the account details.",
            HttpStatusCode.Conflict => detail ?? "An account with this email already exists.",
            _ => detail ?? "Could not complete the account operation."
        };

        throw new HttpRequestException(message, null, response.StatusCode);
    }

    private static async Task<string?> TryReadProblemDetailAsync(HttpResponseMessage response)
    {
        try
        {
            using JsonDocument doc = await JsonDocument.ParseAsync(
                await response.Content.ReadAsStreamAsync());
            if (doc.RootElement.TryGetProperty("detail", out JsonElement detailEl) &&
                detailEl.ValueKind == JsonValueKind.String)
            {
                string? detail = detailEl.GetString();
                if (!string.IsNullOrWhiteSpace(detail))
                {
                    return detail;
                }
            }
        }
        catch (JsonException)
        {
            // Ignore non-JSON body.
        }
        return null;
    }
}