using System.ComponentModel.DataAnnotations;

namespace ParcelDeliveryTracking.Frontend.DTOs;

// Proposed REST contact structure for S04-T01 / S04-T02.
// Used separately for the sender and recipient.
public class ContactDetailsDto
{
    [Required(ErrorMessage = "Please enter the street address.")]
    public string StreetAddress { get; set; } = "";

    // Postal codes are text because they may contain letters or leading zeros.
    [Required(ErrorMessage = "Please enter the postal code.")]
    public string PostalCode { get; set; } = "";

    [Required(ErrorMessage = "Please enter the city.")]
    public string City { get; set; } = "";

    [Required(ErrorMessage = "Please enter the country.")]
    public string Country { get; set; } = "";

    // Contact email and phone are optional.
    [EmailAddress(ErrorMessage = "Please enter a valid email address.")]
    public string? Email { get; set; }

    public string? PhoneNumber { get; set; }
}