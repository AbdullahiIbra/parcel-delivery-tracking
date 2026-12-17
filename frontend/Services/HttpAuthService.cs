using ParcelDeliveryTracking.Frontend.DTOs;
using System.Net;
using System.Text.Json;

namespace ParcelDeliveryTracking.Frontend.Services;

public class HttpAuthService : IAuthService
{
    private readonly ApiClient apiClient;
    private readonly SessionAuthStateProvider authState;

    // Both services are supplied through dependency injection.
    public HttpAuthService(ApiClient apiClient, SessionAuthStateProvider authState)
    {
        this.apiClient = apiClient;
        this.authState = authState;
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

    public async Task<ApiResult<SessionDto>> LoginAsync(LoginDto request)
    {
        try
        {
            // Login is public: it does not require an existing session.
            using HttpResponseMessage response = await apiClient.SendAsync(
                HttpMethod.Post,
                "api/auth/login",
                request);

            // Only a confirmed 200 response counts as successful login.
            if (response.StatusCode != HttpStatusCode.OK)
            {
                return ApiResult<SessionDto>.Failure(
                    (int)response.StatusCode);
            }

            // Read the token, expiry and account details returned by Java.
            SessionDto? session =
                await response.Content.ReadFromJsonAsync<SessionDto>();

            // Reject incomplete responses before creating local login state.
            if (session is null ||
                string.IsNullOrWhiteSpace(session.Token) ||
                session.Account is null ||
                session.Account.Id <= 0 ||
                session.ExpiresAt <= DateTimeOffset.UtcNow ||
                session.Account.Role is not
                    ("Customer" or "Employee" or "Administrator"))
            {
                return ApiResult<SessionDto>.Failure(502);
            }

            // Tell Blazor that the user is now authenticated.
            // Backend permissions are still checked separately by Java.
            authState.SignIn(session);

            return ApiResult<SessionDto>.Success(
                session,
                (int)response.StatusCode);
        }
        catch (HttpRequestException)
        {
            // The API could not be reached or its response could not be read.
            return ApiResult<SessionDto>.Failure(0);
        }
        catch (OperationCanceledException)
        {
            // The request timed out; do not establish local login state.
            return ApiResult<SessionDto>.Failure(0);
        }
        catch (JsonException)
        {
            // The API returned an unreadable or unexpected response.
            return ApiResult<SessionDto>.Failure(502);
        }
    }

    public async Task<ApiResult<bool>> LogoutAsync()
    {
        try
        {
            // Ask Java to revoke the current session.
            // This overload sends no JSON body and attaches the token.
            using HttpResponseMessage response = await apiClient.SendAsync(
                HttpMethod.Post,
                "api/auth/logout",
                requiresAuthentication: true);

            if (response.StatusCode == HttpStatusCode.NoContent)
            {
                // The backend confirmed logout.
                return ApiResult<bool>.Success(true, 204);
            }

            if (response.StatusCode == HttpStatusCode.Unauthorized)
            {
                // The session is no longer accepted by the backend,
                // or there was no local token to send.
                return ApiResult<bool>.Success(true, 401);
            }

            // Other responses do not confirm server-side logout.
            return ApiResult<bool>.Failure((int)response.StatusCode);
        }
        catch (HttpRequestException)
        {
            // The API could not be reached.
            return ApiResult<bool>.Failure(0);
        }
        catch (OperationCanceledException)
        {
            // A timeout leaves the server logout result uncertain.
            return ApiResult<bool>.Failure(0);
        }
        finally
        {
            // Always clear local authentication, even if server logout fails.
            authState.SignOut();
        }
    }
}