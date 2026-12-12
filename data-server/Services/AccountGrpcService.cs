using System.Text.RegularExpressions;
using Grpc.Core;
using Microsoft.AspNetCore.Identity;
using Microsoft.EntityFrameworkCore;
using Npgsql;
using ParcelDeliveryTracking.DataServer.Data;
using ParcelDeliveryTracking.DataServer.Models;
using ParcelDeliveryTracking.DataServer.Protos;

namespace ParcelDeliveryTracking.DataServer.Services;

public class AccountGrpcService(AppDbContext database, PasswordHasher<string> hasher)
    : AccountService.AccountServiceBase
{
    public override async Task<AccountResponse> RegisterCustomer(
        RegisterCustomerRequest request, ServerCallContext context)
    {
        string name = request.FullName.Trim();
        if (name.Length is 0 or > 100 || name.Contains('\0'))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Invalid full_name"));
        }

        string email = ValidateCredentials(request.Email, request.Password);
        var user = new User
        {
            Name = name,
            Email = email,
            Role = "Customer",
            PasswordHash = hasher.HashPassword(email, request.Password)
        };

        database.Users.Add(user);
        try
        {
            await database.SaveChangesAsync(context.CancellationToken);
        }
        catch (DbUpdateException ex) when (ex.InnerException is PostgresException
               { SqlState: PostgresErrorCodes.UniqueViolation, ConstraintName: "IX_Users_Email" })
        {
            throw new RpcException(new Status(StatusCode.AlreadyExists, "Email is already registered"));
        }

        return ToResponse(user);
    }

    public override async Task<AccountResponse> Login(LoginRequest request, ServerCallContext context)
    {
        string email = ValidateCredentials(request.Email, request.Password);
        User? user = await database.Users.AsNoTracking()
            .SingleOrDefaultAsync(u => u.Email == email, context.CancellationToken);

        if (user is null || user.AccountStatus != "Active" ||
            hasher.VerifyHashedPassword(email, user.PasswordHash, request.Password) == PasswordVerificationResult.Failed)
        {
            throw new RpcException(new Status(StatusCode.Unauthenticated, "Invalid email or password"));
        }

        return ToResponse(user);
    }

    // S04-T02: Find an active customer by email
    public override async Task<AccountResponse> FindActiveCustomerByEmail(
        CustomerLookupRequest request, ServerCallContext context) {
        string email = request.Email.Trim().ToLowerInvariant();

        if (email.Length > 255 || email.Contains('\0') ||
            !Regex.IsMatch(email, @"^[^\s@]+@[^\s@]+\.[^\s@]+$")) {
            throw new RpcException(new Status(
                StatusCode.InvalidArgument, "Invalid email"));
        }

        User? customer = await database.Users.AsNoTracking()
            .SingleOrDefaultAsync(
                u => u.Email == email &&
                     u.Role == "Customer" &&
                     u.AccountStatus == "Active",
                context.CancellationToken);

        if (customer is null) {
            throw new RpcException(new Status(
                StatusCode.NotFound, "Customer not found"));
        }

        return ToResponse(customer);
    }

     public override async Task<CustomerProfileResponse> GetCustomerProfile(
        GetCustomerProfileRequest request,
        ServerCallContext context)
    {
        User customer = await FindProfileCustomerAsync(
            request.UserId, context.CancellationToken);

        return ToProfileResponse(customer);
    }

    public override async Task<CustomerProfileResponse> UpdateCustomerProfile(
        UpdateCustomerProfileRequest request,
        ServerCallContext context)
    {
        User customer = await FindProfileCustomerAsync(
            request.UserId, context.CancellationToken);

        // Keep the existing registration rules for name and email.
        string name = request.FullName.Trim();
        if (name.Length is 0 or > 100 || name.Contains('\0'))
        {
            throw new RpcException(new Status(
                StatusCode.InvalidArgument, "Invalid full_name"));
        }

        string email = request.Email.Trim().ToLowerInvariant();
        if (email.Length > 255 || email.Contains('\0') ||
            !Regex.IsMatch(email, @"^[^\s@]+@[^\s@]+\.[^\s@]+$"))
        {
            throw new RpcException(new Status(
                StatusCode.InvalidArgument, "Invalid email"));
        }

        // Enforce limits here too, including calls made directly over gRPC.
        string? phone = NormalizeProfileContact(request.PhoneNumber, 30);
        string? street = NormalizeProfileContact(request.ContactStreet, 200);
        string? postalCode = NormalizeProfileContact(request.ContactPostalCode, 20);
        string? city = NormalizeProfileContact(request.ContactCity, 100);
        string? country = NormalizeProfileContact(request.ContactCountry, 100);

        // Change only the permitted profile fields.
        // Password, role and account status remain outside this operation.
        customer.Name = name;
        customer.Email = email;
        customer.PhoneNumber = phone;
        customer.ContactStreet = street;
        customer.ContactPostalCode = postalCode;
        customer.ContactCity = city;
        customer.ContactCountry = country;

        try
        {
            await database.SaveChangesAsync(context.CancellationToken);
        }
        catch (DbUpdateException ex) when (
            ex.InnerException is PostgresException
            {
                SqlState: PostgresErrorCodes.UniqueViolation,
                ConstraintName: "IX_Users_Email"
            })
        {
            throw new RpcException(new Status(
                StatusCode.AlreadyExists, "Email is already registered"));
        }

        return ToProfileResponse(customer);
    }

    private async Task<User> FindProfileCustomerAsync(
        int userId,
        CancellationToken cancellationToken)
    {
        if (userId <= 0)
        {
            throw new RpcException(new Status(
                StatusCode.InvalidArgument, "Invalid user_id"));
        }

        User? customer = await database.Users.SingleOrDefaultAsync(
            u => u.Id == userId &&
                 u.Role == "Customer" &&
                 u.AccountStatus == "Active",
            cancellationToken);

        if (customer is null)
        {
            throw new RpcException(new Status(
                StatusCode.NotFound, "Active customer not found"));
        }

        return customer;
    }

    private static string? NormalizeProfileContact(string value, int maxLength)
    {
        // Check raw length to match Java and frontend validation.
        if (value.Length > maxLength || value.Contains('\0'))
        {
            throw new RpcException(new Status(
                StatusCode.InvalidArgument,
                $"Contact field must contain at most {maxLength} characters " +
                "and no null characters"));
        }

        // Empty optional values clear the stored field.
        string trimmed = value.Trim();
        return trimmed.Length == 0 ? null : trimmed;
    }

    private static CustomerProfileResponse ToProfileResponse(User customer)
    {
        return new CustomerProfileResponse
        {
            Id = customer.Id,
            FullName = customer.Name,
            Email = customer.Email,
            PhoneNumber = customer.PhoneNumber ?? "",
            ContactStreet = customer.ContactStreet ?? "",
            ContactPostalCode = customer.ContactPostalCode ?? "",
            ContactCity = customer.ContactCity ?? "",
            ContactCountry = customer.ContactCountry ?? ""
        };
    }
    
    private static string ValidateCredentials(string email, string password)
    {
        email = email.Trim().ToLowerInvariant();
        if (email.Length > 255 || email.Contains('\0') || !Regex.IsMatch(email, @"^[^\s@]+@[^\s@]+\.[^\s@]+$"))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Invalid email"));
        }

        if (string.IsNullOrWhiteSpace(password))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Password is required"));
        }

        return email;
    }

    private static AccountResponse ToResponse(User user)
    {
        return new AccountResponse { Id = user.Id, FullName = user.Name, Email = user.Email, Role = user.Role };
    }
}
