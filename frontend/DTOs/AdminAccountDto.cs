namespace ParcelDeliveryTracking.Frontend.DTOs;

public class AdminAccountDto
{
    public int Id { get; set; }
    public string FullName { get; set; } = "";
    public string Email { get; set; } = "";
    public string Role { get; set; } = "";
    public string AccountStatus { get; set; } = "Active";
    public string PhoneNumber { get; set; } = "";
    public string ContactStreet { get; set; } = "";
    public string ContactPostalCode { get; set; } = "";
    public string ContactCity { get; set; } = "";
    public string ContactCountry { get; set; } = "";
}

public class CreateEmployeeDto
{
    public string FullName { get; set; } = "";
    public string Email { get; set; } = "";
    public string Password { get; set; } = "";
    public string PhoneNumber { get; set; } = "";
    public string ContactStreet { get; set; } = "";
    public string ContactPostalCode { get; set; } = "";
    public string ContactCity { get; set; } = "";
    public string ContactCountry { get; set; } = "";
}

public class UpdateAdminAccountDto
{
    public string FullName { get; set; } = "";
    public string PhoneNumber { get; set; } = "";
    public string ContactStreet { get; set; } = "";
    public string ContactPostalCode { get; set; } = "";
    public string ContactCity { get; set; } = "";
    public string ContactCountry { get; set; } = "";
    public string Role { get; set; } = "Customer";
}