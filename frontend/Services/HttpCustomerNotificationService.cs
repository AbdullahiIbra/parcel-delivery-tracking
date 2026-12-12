using System.Net;
using System.Text.Json;
using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public class HttpCustomerNotificationService (ApiClient apiClient) : ICustomerNotificationService
{
    public async Task<ApiResult<List<NotificationDto>>> GetMyNotificationsAsync()
    {
        try
        {
            //sends the session token, java takes the customer ID from it, we never send one
            using HttpResponseMessage response = await apiClient.SendAsync(
                HttpMethod.Get,
                "api/notifications",
                requiresAuthentication: true);

            if (response.StatusCode != HttpStatusCode.OK)
            {
                //the page turns 401/403/502 into a readable message
                return ApiResult<List<NotificationDto>>.Failure((int)response.StatusCode);
            }

            List<NotificationDto>? notifications =
                await response.Content.ReadFromJsonAsync<List<NotificationDto>>();
            return ApiResult<List<NotificationDto>>.Success(notifications ?? new List<NotificationDto>(), 200);
        }
        catch (HttpRequestException)
        {
            return ApiResult<List<NotificationDto>>.Failure(0); //java not reachable
        }
        catch (OperationCanceledException)
        {
            return ApiResult<List<NotificationDto>>.Failure(0);   // timed out
        }
        catch (JsonException)
        {
            return ApiResult<List<NotificationDto>>.Failure(502); // unexpected response format
        }
    }
}