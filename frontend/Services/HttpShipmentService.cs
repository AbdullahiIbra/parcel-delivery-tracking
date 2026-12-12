using System.Net;
using System.Net.Http.Json;
using System.Text.Json;
using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public class HttpShipmentService : IShipmentService
{
    private readonly ApiClient apiClient;

    public HttpShipmentService(ApiClient apiClient)
    {
        this.apiClient = apiClient;
    }

    public async Task<ShipmentDto> CreateShipmentAsync(
        CreateShipmentDto request)
    {
        // Only the backend decides whether this user may register parcels.
        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Post,
            "api/shipments",
            request,
            requiresAuthentication: true);

        await CheckResponseAsync(response);

        return await ReadShipmentAsync(response);
    }

    public async Task<ShipmentDto> GetShipmentAsync(
        string trackingNumber)
    {
        // Encode the number so it stays within one URL path segment.
        string number = Uri.EscapeDataString(trackingNumber.Trim());

        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Get,
            $"api/shipments/{number}",
            requiresAuthentication: true);

        await CheckResponseAsync(response);

        return await ReadShipmentAsync(response);
    }

    public async Task<List<ShipmentDto>> GetMyShipmentsAsync()
    {
        // Java reads the customer from the session token, so we never send customerId ourselves.
        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Get,
            "api/shipments/my",
            requiresAuthentication: true);

        await CheckResponseAsync(response);

        // An empty JSON array [] becomes an empty list, not null.
        return await response.Content.ReadFromJsonAsync<List<ShipmentDto>>()
               ?? new List<ShipmentDto>();
    }

    public async Task UpdateShipmentStatusAsync(
        string trackingNumber,
        UpdateShipmentStatusDto request)
    {
        string number = Uri.EscapeDataString(trackingNumber.Trim());

        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Patch,
            $"api/shipments/{number}/status",
            request,
            requiresAuthentication: true);

        await CheckResponseAsync(response);
    }

    public async Task<ApiResult<CustomerLookupDto>> FindCustomerByEmailAsync(
        string email)
    {
        if (string.IsNullOrWhiteSpace(email))
        {
            return ApiResult<CustomerLookupDto>.Failure(400);
        }

        // Encode the email safely as a query-string value.
        string encodedEmail = Uri.EscapeDataString(email.Trim());

        try
        {
            // Attach the employee's session token.
            // Java must independently check the Employee role.
            using HttpResponseMessage response = await apiClient.SendAsync(
                HttpMethod.Get,
                $"api/customers/lookup?email={encodedEmail}",
                requiresAuthentication: true);

            if (response.StatusCode != HttpStatusCode.OK)
            {
                // The page will display the appropriate error message.
                return ApiResult<CustomerLookupDto>.Failure(
                    (int)response.StatusCode);
            }

            CustomerLookupDto? customer =
                await response.Content.ReadFromJsonAsync<CustomerLookupDto>();

            // Reject incomplete responses before allowing customer selection.
            if (customer is null ||
                customer.Id <= 0 ||
                string.IsNullOrWhiteSpace(customer.FullName) ||
                string.IsNullOrWhiteSpace(customer.Email))
            {
                return ApiResult<CustomerLookupDto>.Failure(502);
            }

            return ApiResult<CustomerLookupDto>.Success(customer, 200);
        }
        catch (HttpRequestException)
        {
            // Java could not be reached or its response could not be read.
            return ApiResult<CustomerLookupDto>.Failure(0);
        }
        catch (OperationCanceledException)
        {
            // The lookup timed out.
            return ApiResult<CustomerLookupDto>.Failure(0);
        }
        catch (System.Text.Json.JsonException)
        {
            // The response did not match the agreed JSON format.
            return ApiResult<CustomerLookupDto>.Failure(502);
        }
    }

    public async Task<List<DistributionCenterDto>> ListActiveCentersAsync()
    {
        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Get,
            "api/distribution-centers",
            requiresAuthentication: true);

        await CheckResponseAsync(response);

        List<DistributionCenterDto>? centers =
            await response.Content.ReadFromJsonAsync<List<DistributionCenterDto>>();

        return centers ?? new List<DistributionCenterDto>();
    }

    public async Task<List<DistributionCenterDto>> ListAllCentersAsync()
    {
        //javas @RequiredRole (admin) decides access, not the frontend
        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Get,
            "api/admin/distribution-centers",
            requiresAuthentication: true);
        
        //401, 403, 502
        await CheckResponseAsync(response);

        List<DistributionCenterDto>? centers =
            await response.Content.ReadFromJsonAsync<List<DistributionCenterDto>>();
        
        //empty or null  body becomes an empty list, so the page never gets null
        return centers ?? new List<DistributionCenterDto>();
    }

    public async Task<DistributionCenterDto> SetCenterActiveAsync(int centerId, bool active)
    {
        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Patch,
            $"api/admin/distribution-centers/{centerId}",
            new { active }, //becomes the JSON body
            requiresAuthentication: true);
        
        //409 parcels still at the center, and 404 show javas detail message
        await CheckResponseAsync(response);

        return await response.Content.ReadFromJsonAsync<DistributionCenterDto>()
               ?? throw new InvalidOperationException("The server returned an empty center response");
    }

    public async Task<ShipmentDto> RecordMovementAsync(
        string trackingNumber,
        RecordMovementRequest request)
    {
        string number = Uri.EscapeDataString(trackingNumber.Trim());

        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Post,
            $"api/shipments/{number}/movements",
            request,
            requiresAuthentication: true);

        await CheckResponseAsync(response);

        return await ReadShipmentAsync(response);
    }

    private static async Task<ShipmentDto> ReadShipmentAsync(
        HttpResponseMessage response)
    {
        // Web JSON defaults match Java's camelCase response fields.
        ShipmentDto? shipment =
            await response.Content.ReadFromJsonAsync<ShipmentDto>();

        return shipment
            ?? throw new InvalidOperationException(
                "The server returned an empty shipment response.");
    }

    private static async Task CheckResponseAsync(HttpResponseMessage response)
    {
        if (response.IsSuccessStatusCode)
        {
            return;
        }

        string? detail = await TryReadProblemDetailAsync(response);

        // Show understandable messages instead of raw backend errors.
        string message = response.StatusCode switch
        {
            HttpStatusCode.Unauthorized =>
                "Your session is no longer valid. Please log in again.",

            HttpStatusCode.Forbidden =>
                "You do not have permission to perform this action.",

            HttpStatusCode.NotFound =>
                detail ?? "Shipment not found or unavailable.",

            HttpStatusCode.BadRequest =>
                detail ?? "Please check the information you entered.",

            HttpStatusCode.Conflict =>
                detail ?? "The action conflicts with the current saved data.",

            HttpStatusCode.BadGateway
                or HttpStatusCode.ServiceUnavailable
                or HttpStatusCode.GatewayTimeout =>
                "The service is temporarily unavailable. Please try again later.",

            _ => detail ?? "The request could not be completed."
        };

        throw new HttpRequestException(
            message,
            null,
            response.StatusCode);
    }

    private static async Task<string?> TryReadProblemDetailAsync(HttpResponseMessage response)
    {
        try
        {
            using JsonDocument doc = await JsonDocument.ParseAsync(
                await response.Content.ReadAsStreamAsync());

            if (doc.RootElement.TryGetProperty("detail", out JsonElement detailElement) &&
                detailElement.ValueKind == JsonValueKind.String)
            {
                string? detail = detailElement.GetString();
                if (!string.IsNullOrWhiteSpace(detail))
                {
                    return detail;
                }
            }
        }
        catch (JsonException)
        {
            // Fall back to standard status message when body is not ProblemDetail JSON.
        }

        return null;
    }
}