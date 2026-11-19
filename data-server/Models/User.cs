using System.ComponentModel.DataAnnotations;

namespace ParcelDeliveryTracking.DataServer.Models;

public class User
{
    public int Id { get; set; }

    [MaxLength(255)]
    public string Email { get; set; } = "";

    [MaxLength(100)]
    public string Name { get; set; } = "";

    public string PasswordHash { get; set; } = "";

    public string? PhoneNumber { get; set; }
    public string? ContactStreet { get; set; }
    public string? ContactPostalCode { get; set; }
    public string? ContactCity { get; set; }
    public string? ContactCountry { get; set; }

    public string Role { get; set; } = "Customer";
    public string AccountStatus { get; set; } = "Active";

    public int Version { get; set; } = 1;
}