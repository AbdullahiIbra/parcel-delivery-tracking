namespace ParcelDeliveryTracking.Frontend.DTOs;

//sender/recepient contact snapshot saved at registration
//every field can be null bc contact details are optional
public class ContactDetailsDto
{
    public string? StreetAddress { get; set; }
    public string? PostalCode { get; set; }
    public string? City { get; set; }
    public string? Country { get; set; }
    public string? Email { get; set; }
    public string? PhoneNumber { get; set; }
}