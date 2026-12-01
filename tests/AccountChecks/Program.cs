using Grpc.Core;
using Grpc.Net.Client;
using Microsoft.EntityFrameworkCore;
using ParcelDeliveryTracking.DataServer.Data;
using ParcelDeliveryTracking.DataServer.Protos;

using var channel = GrpcChannel.ForAddress("http://localhost:5187");
var client = new AccountService.AccountServiceClient(channel);
string connectionString = Environment.GetEnvironmentVariable("ConnectionStrings__DefaultConnection")
    ?? throw new Exception("Set ConnectionStrings__DefaultConnection to the server's test database");
string email = $"{Guid.NewGuid():N}@example.invalid";
string password = $" {Guid.NewGuid():N} ";

Task<AccountResponse> Register(string name, string address, string secret) =>
    client.RegisterCustomerAsync(new RegisterCustomerRequest
    {
        FullName = name, Email = address, Password = secret
    }, deadline: DateTime.UtcNow.AddSeconds(5)).ResponseAsync;

Task<AccountResponse> Login(string address, string secret) =>
    client.LoginAsync(new LoginRequest { Email = address, Password = secret },
        deadline: DateTime.UtcNow.AddSeconds(5)).ResponseAsync;

await ExpectError(Register(" ", email, password), StatusCode.InvalidArgument);
await ExpectError(Register(new string('x', 101), email, password), StatusCode.InvalidArgument);
await ExpectError(Register("Test", "invalid", password), StatusCode.InvalidArgument);
await ExpectError(Register("Test", new string('x', 250) + "@test.org", password), StatusCode.InvalidArgument);
await ExpectError(Register("Test", email, " "), StatusCode.InvalidArgument);
await ExpectError(Login("invalid", password), StatusCode.InvalidArgument);
await ExpectError(Login(email, password), StatusCode.Unauthenticated, "Invalid email or password");
Console.WriteLine("Passed: invalid input and unknown account");

// Send both requests before waiting for either result.
string paddedEmail = $" {email.ToUpperInvariant()} ";
var first = Register(" Test Customer ", email, password);
var second = Register(" Test Customer ", paddedEmail, password);
int saved = 0;
foreach (var call in new[] { first, second })
{
    AccountResponse user;
    try
    {
        user = await call;
    }
    catch (RpcException ex) when (ex.StatusCode == StatusCode.AlreadyExists &&
                                  ex.Status.Detail == "Email is already registered")
    {
        continue;
    }

    saved++;
    if (user.Id <= 0 || user.Role != "Customer" || user.Email != email || user.FullName != "Test Customer")
        throw new Exception("Unexpected registration response");
    if (!user.Equals(await Login(paddedEmail, password)))
        throw new Exception("Login returned a different account");
}
if (saved != 1)
    throw new Exception("Expected one successful registration for the same email");

await ExpectError(Login(email, password.Trim()), StatusCode.Unauthenticated, "Invalid email or password");
Console.WriteLine("Passed: customer registration, duplicate email and login");

var options = new DbContextOptionsBuilder<AppDbContext>().UseNpgsql(connectionString).Options;
await using (var database = new AppDbContext(options))
{
    var customer = await database.Users.SingleAsync(user => user.Email == email);
    customer.AccountStatus = "Deactivated";
    await database.SaveChangesAsync();
}
await ExpectError(Login(email, password), StatusCode.Unauthenticated, "Invalid email or password");
Console.WriteLine("Passed: deactivated customer cannot log in");

foreach (var (role, address) in new[] { ("Employee", "employee.demo@example.invalid"),
                                       ("Administrator", "admin.demo@example.invalid") })
{
    string key = $"DemoAccounts__{role}Password";
    string secret = Environment.GetEnvironmentVariable(key) ?? throw new Exception($"Set {key}");
    var user = await Login(address, secret);
    if (user.Id <= 0 || user.Email != address || user.Role != role)
        throw new Exception($"Unexpected {role} login response");
}
Console.WriteLine("Passed: both demo logins");

static async Task ExpectError(Task<AccountResponse> call, StatusCode code, string? detail = null)
{
    try
    {
        await call;
    }
    catch (RpcException ex) when (ex.StatusCode == code && (detail == null || ex.Status.Detail == detail))
    {
        return;
    }
    throw new Exception($"Expected {code}");
}
