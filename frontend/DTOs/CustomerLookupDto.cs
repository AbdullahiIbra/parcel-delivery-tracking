namespace ParcelDeliveryTracking.Frontend.DTOs;

// Proposed response from the Employee-only customer lookup endpoint.
// Contains only the information needed to confirm the recipient account.
public class CustomerLookupDto
{
    public int Id { get; set; }
    public string FullName { get; set; } = "";
    public string Email { get; set; } = "";
}