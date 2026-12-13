namespace ParcelDeliveryTracking.Frontend.DTOs;

// Data returned by the profile endpoint.
public class CustomerProfileDto
{
    public int Id { get; set; }
    public string FullName { get; set; } = "";
    public string Email { get; set; } = "";
    public string PhoneNumber { get; set; } = "";
    public string ContactStreet { get; set; } = "";
    public string ContactPostalCode { get; set; } = "";
    public string ContactCity { get; set; } = "";
    public string ContactCountry { get; set; } = "";
}