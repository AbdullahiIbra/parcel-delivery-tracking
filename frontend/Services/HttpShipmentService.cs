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
        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Get,
            "api/shipments/my",
            requiresAuthentication: true);

        await CheckResponseAsync(response);

        List<ShipmentDto>? shipments =
            await response.Content.ReadFromJsonAsync<List<ShipmentDto>>();

        return shipments ?? new List<ShipmentDto>();
    }

    public async Task<List<ShipmentDto>> SearchShipmentsAsync(
        string? query = null,
        string? status = null)
    {
        List<string> queryParts = new();
        if (!string.IsNullOrWhiteSpace(query))
        {
            queryParts.Add($"query={Uri.EscapeDataString(query.Trim())}");
        }
        if (!string.IsNullOrWhiteSpace(status))
        {
            queryParts.Add($"status={Uri.EscapeDataString(status.Trim())}");
        }

        string path = queryParts.Count == 0
            ? "api/shipments"
            : $"api/shipments?{string.Join("&", queryParts)}";

        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Get,
            path,
            requiresAuthentication: true);

        await CheckResponseAsync(response);

        List<ShipmentDto>? shipments =
            await response.Content.ReadFromJsonAsync<List<ShipmentDto>>();

        return shipments ?? new List<ShipmentDto>();
    }

    public async Task<List<StatusHistoryEntryDto>> GetShipmentHistoryAsync(
        string trackingNumber)
    {
        string number = Uri.EscapeDataString(trackingNumber.Trim());

        using HttpResponseMessage response = await apiClient.SendAsync(
            HttpMethod.Get,
            $"api/shipments/{number}/history",
            requiresAuthentication: true);

        await CheckResponseAsync(response);

        List<StatusHistoryEntryDto>? history =
            await response.Content.ReadFromJsonAsync<List<StatusHistoryEntryDto>>();

        return history ?? new List<StatusHistoryEntryDto>();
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