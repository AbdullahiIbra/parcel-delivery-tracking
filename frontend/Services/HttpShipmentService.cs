using ParcelDeliveryTracking.Frontend.DTOs;
using System.Net.Http.Json;
using System.Text.Json;

namespace ParcelDeliveryTracking.Frontend.Services;

public class HttpShipmentService : IShipmentService
{
    private readonly HttpClient client;

    public HttpShipmentService(HttpClient client)
    {
        this.client = client;
    }

    public async Task<ShipmentDto> CreateShipmentAsync(
        CreateShipmentDto request)
    {
        HttpResponseMessage httpResponse =
            await client.PostAsJsonAsync("api/shipments", request);

        string response =
            await httpResponse.Content.ReadAsStringAsync();

        if (!httpResponse.IsSuccessStatusCode)
        {
            throw new Exception(response);
        }

        return JsonSerializer.Deserialize<ShipmentDto>(
            response,
            new JsonSerializerOptions
            {
                PropertyNameCaseInsensitive = true
            })!;
    }

    public async Task<ShipmentDto> GetShipmentAsync(
        string trackingNumber)
    {
        HttpResponseMessage httpResponse =
            await client.GetAsync($"api/shipments/{trackingNumber}");

        string response =
            await httpResponse.Content.ReadAsStringAsync();

        if (!httpResponse.IsSuccessStatusCode)
        {
            throw new Exception(response);
        }

        return JsonSerializer.Deserialize<ShipmentDto>(
            response,
            new JsonSerializerOptions
            {
                PropertyNameCaseInsensitive = true
            })!;
    }

    public async Task UpdateShipmentStatusAsync(
        string trackingNumber,
        UpdateShipmentStatusDto request)
    {
        HttpResponseMessage httpResponse =
            await client.PatchAsJsonAsync(
                $"api/shipments/{trackingNumber}/status",
                request);

        string response =
            await httpResponse.Content.ReadAsStringAsync();

        if (!httpResponse.IsSuccessStatusCode)
        {
            throw new Exception(response);
        }
    }
}
