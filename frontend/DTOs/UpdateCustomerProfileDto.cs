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

    public string? PhoneNumber { get; set; }
    public string? ContactStreet { get; set; }
    public string? ContactPostalCode { get; set; }
    public string? ContactCity { get; set; }
    public string? ContactCountry { get; set; }
}