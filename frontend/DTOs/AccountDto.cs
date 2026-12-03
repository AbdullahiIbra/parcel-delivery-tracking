namespace ParcelDeliveryTracking.Frontend.DTOs;

//response of successful registration (201)
//contains no password or hash
public class AccountDto
{
    public int Id { get; set; }
    public string FullName { get; set; } = "";
    public string Email { get; set; } = "";
    public string Role { get; set; } = ""; //always role of customer after registration

}