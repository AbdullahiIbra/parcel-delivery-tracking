using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public class HttpAuthService : IAuthService
{
    private readonly ApiClient apiClient;

    public HttpAuthService(ApiClient apiClient)
    {
        this.apiClient = apiClient;
    }

    public async Task<ApiResult<AccountDto>> RegisterAsync(RegisterCustomerDto request)
    {
        HttpResponseMessage response;
        try
        {
            response = await apiClient.SendAsync(HttpMethod.Post, "api/accounts", request);
        }
        catch (HttpRequestException)
        {
            //Java is not running or not reachable: the request never arrived
            return ApiResult<AccountDto>.Failure(0);
        }

        using (response) //frees the connection when we are done with the response
        {
            if (response.IsSuccessStatusCode) //201 Created
            {
                //reading is case-insensitive, so fullName fills FullName
                AccountDto? account = await response.Content.ReadFromJsonAsync<AccountDto>();
                return ApiResult<AccountDto>.Success(account!, (int)response.StatusCode);
            }
            //400, 409, 502.. the page turns the status code into a message
            return ApiResult<AccountDto>.Failure((int)response.StatusCode);
        }
    }
}