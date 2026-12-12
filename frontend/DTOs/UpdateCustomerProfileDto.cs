using System.ComponentModel.DataAnnotations;

namespace ParcelDeliveryTracking.Frontend.DTOs;

// Editable fields only. The backend gets the account ID from the session.
public class UpdateCustomerProfileDto
{
    [Required(ErrorMessage = "Please enter your full name.")]
    [StringLength(100, ErrorMessage = "Use at most 100 characters.")]
    public string FullName { get; set; } = "";

    [Required(ErrorMessage = "Please enter your email.")]
    [EmailAddress(ErrorMessage = "Please enter a valid email address.")]
    [StringLength(255, ErrorMessage = "Use at most 255 characters.")]
    public string Email { get; set; } = "";

    // Match the Java and C# limits; these fields remain optional.
    [StringLength(30, ErrorMessage = "Phone number: use at most 30 characters.")]
    public string? PhoneNumber { get; set; }

    [StringLength(200, ErrorMessage = "Street address: use at most 200 characters.")]
    public string? ContactStreet { get; set; }

    [StringLength(20, ErrorMessage = "Postal code: use at most 20 characters.")]
    public string? ContactPostalCode { get; set; }

    [StringLength(100, ErrorMessage = "City: use at most 100 characters.")]
    public string? ContactCity { get; set; }

    [StringLength(100, ErrorMessage = "Country: use at most 100 characters.")]
    public string? ContactCountry { get; set; }
}