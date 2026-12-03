using System.Net;
using System.Net.Http.Headers;

namespace ParcelDeliveryTracking.Frontend.Services;

// Shared client for sending requests to the Java REST API.
public class ApiClient
{
    private readonly HttpClient client;
    private readonly SessionAuthStateProvider authState;

    public ApiClient(
        HttpClient client,
        SessionAuthStateProvider authState)
    {
        this.client = client;
        this.authState = authState;
    }

    // Sends a request with a JSON body, such as registration or login.
    // Public requests do not need a session token.
    // Protected requests must pass requiresAuthentication: true.
    public Task<HttpResponseMessage> SendAsync<TRequest>(
        HttpMethod method,
        string path,
        TRequest body,
        bool requiresAuthentication = false)
    {
        return SendCoreAsync(
            method,
            path,
            JsonContent.Create(body),
            requiresAuthentication);
    }

    // Sends a request without a body, such as GET or logout.
    public Task<HttpResponseMessage> SendAsync(
        HttpMethod method,
        string path,
        bool requiresAuthentication = false)
    {
        return SendCoreAsync(
            method,
            path,
            null,
            requiresAuthentication);
    }

    // Both public methods use this shared request-handling logic.
    private async Task<HttpResponseMessage> SendCoreAsync(
        HttpMethod method,
        string path,
        HttpContent? content,
        bool requiresAuthentication)
    {
        // Dispose the request and its body after sending.
        // The calling service must dispose the returned response.
        using var request = new HttpRequestMessage(method, path)
        {
            Content = content
        };

        if (requiresAuthentication)
        {
            string? token = authState.SessionToken;

            // Without a token, stop here instead of calling the backend.
            if (string.IsNullOrWhiteSpace(token))
            {
                authState.SignOut();

                return new HttpResponseMessage(
                    HttpStatusCode.Unauthorized);
            }

            // Attach the token to this request only.
            // Java still validates the session and checks permissions.
            request.Headers.Authorization =
                new AuthenticationHeaderValue("Bearer", token);
        }

        // Send the request and wait for the response.
        // Connection errors are handled by the calling service.
        HttpResponseMessage response =
            await client.SendAsync(request);

        // A 401 on a protected request means authentication is no
        // longer accepted. Clear the local token and user identity.
        if (requiresAuthentication &&
            response.StatusCode == HttpStatusCode.Unauthorized)
        {
            authState.SignOut();
        }

        // A 403 means permission was denied, so keep the user logged in.
        // Return the response so the calling service can handle it.
        return response;
    }
}