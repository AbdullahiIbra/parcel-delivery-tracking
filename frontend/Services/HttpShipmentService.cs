using System.Net;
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

        CheckResponse(response);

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

        CheckResponse(response);

        return await ReadShipmentAsync(response);
    }

    public async Task<List<ShipmentDto>> GetMyShipmentsAsync()
    {
        //Java reads the customer from the session token, so we never send customerId ourselves
        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Get,
            "api/shipments/my",
            requiresAuthentication: true);
        
        //same error handling as the other calls (401, 403, 502)
        CheckResponse(response); //already maps to 404 (from yousufs review = "Shipment not found or unavailable")
        
        //an empty JSON array [] becomes empty list, not null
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

        CheckResponse(response);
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

    private static void CheckResponse(HttpResponseMessage response)
    {
        if (response.IsSuccessStatusCode)
        {
            return;
        }

        // Show understandable messages instead of raw backend errors.
        string message = response.StatusCode switch
        {
            HttpStatusCode.Unauthorized =>
                "Your session is no longer valid. Please log in again.",

            HttpStatusCode.Forbidden =>
                "You do not have permission to perform this action.",

            HttpStatusCode.NotFound =>
                "Shipment not found or unavailable.",

            HttpStatusCode.BadRequest =>
                "Please check the information you entered.",

            HttpStatusCode.Conflict =>
                "The action conflicts with the current saved data.",

            HttpStatusCode.BadGateway
                or HttpStatusCode.ServiceUnavailable
                or HttpStatusCode.GatewayTimeout =>
                "The service is temporarily unavailable. Please try again later.",

            _ => "The request could not be completed."
        };

        throw new HttpRequestException(
            message,
            null,
            response.StatusCode);
    }
    
    // Proposed endpoint: requires S04-T02 backend implementation.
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
    
}