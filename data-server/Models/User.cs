namespace ParcelDeliveryTracking.DataServer.Models;

public class User {
    public int Id { get; set; }

    public string Email { get; set; } = "";
    public string Name { get; set; } = "";
    public string PasswordHash { get; set; } = "";

    public string? PhoneNumber { get; set; }
    public string? ContactStreet { get; set; }
    public string? ContactPostalCode { get; set; }
    public string? ContactCity { get; set; }
    public string? ContactCountry { get; set; }

    public string Role { get; set; } = "";
    public string AccountStatus { get; set; } = "";

    public int Version { get; set; } = 1;
}