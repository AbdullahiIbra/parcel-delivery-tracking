using System.Net;
using System.Net.Http.Json;
using System.Text.Json;
using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public class HttpCustomerProfileService(ApiClient apiClient)
    : ICustomerProfileService
{
    public Task<ApiResult<CustomerProfileDto>> GetAsync()
    {
        return SendAsync(() => apiClient.SendAsync(
            HttpMethod.Get,
            "api/profile",
            requiresAuthentication: true));
    }

    public Task<ApiResult<CustomerProfileDto>> UpdateAsync(
        UpdateCustomerProfileDto request)
    {
        return SendAsync(() => apiClient.SendAsync(
            HttpMethod.Put,
            "api/profile",
            request,
            requiresAuthentication: true));
    }

    private static async Task<ApiResult<CustomerProfileDto>> SendAsync(
        Func<Task<HttpResponseMessage>> send)
    {
        try
        {
            using HttpResponseMessage response = await send();

            if (response.StatusCode != HttpStatusCode.OK)
            {
                return ApiResult<CustomerProfileDto>.Failure(
                    (int)response.StatusCode);
            }

            CustomerProfileDto? profile =
                await response.Content.ReadFromJsonAsync<CustomerProfileDto>();

            if (profile is null ||
                profile.Id <= 0 ||
                string.IsNullOrWhiteSpace(profile.FullName) ||
                string.IsNullOrWhiteSpace(profile.Email))
            {
                return ApiResult<CustomerProfileDto>.Failure(502);
            }

            return ApiResult<CustomerProfileDto>.Success(profile, 200);
        }
        catch (HttpRequestException)
        {
            return ApiResult<CustomerProfileDto>.Failure(0);
        }
        catch (OperationCanceledException)
        {
            return ApiResult<CustomerProfileDto>.Failure(0);
        }
        catch (JsonException)
        {
            return ApiResult<CustomerProfileDto>.Failure(502);
        }
    }
}