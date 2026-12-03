namespace ParcelDeliveryTracking.Frontend.DTOs;

public class SessionDto
{
    public string Token { get; set; } = "";
    public DateTimeOffset ExpiresAt { get; set; }
    public AccountDto Account { get; set; } = new();
}