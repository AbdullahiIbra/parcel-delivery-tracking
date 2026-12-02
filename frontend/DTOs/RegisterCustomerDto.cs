namespace ParcelDeliveryTracking.Frontend.DTOs;

//body of POST/api/accounts (account-contracts.yaml)
public class RegisterCustomerDto
{
    public string FullName { get; set; } = "";
    public string Email { get; set; } = "";
    public string Password { get; set; } = "";
}