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
    private static readonly Regex EmailRegex = new(@"^[^\s@]+@[^\s@]+\.[^\s@]+$", RegexOptions.Compiled);

    public override async Task<AccountResponse> RegisterCustomer(
        RegisterCustomerRequest request, ServerCallContext context)
    {
        string name = ValidateFullName(request.FullName);
        string email = ValidateEmail(request.Email);
        ValidatePassword(request.Password);

        var user = new User
        {
            Name = name,
            Email = email,
            Role = "Customer",
            AccountStatus = "Active",
            PasswordHash = hasher.HashPassword(email, request.Password)
        };

        database.Users.Add(user);
        try
        {
            await database.SaveChangesAsync(context.CancellationToken);
        }
        catch (DbUpdateException ex) when (IsUniqueEmailViolation(ex))
        {
            throw new RpcException(new Status(StatusCode.AlreadyExists, "Email is already registered"));
        }

        return ToResponse(user);
    }

    public override async Task<AccountResponse> Login(LoginRequest request, ServerCallContext context)
    {
        string email = ValidateEmail(request.Email);
        ValidatePassword(request.Password);

        User? user = await database.Users.AsNoTracking()
            .SingleOrDefaultAsync(u => u.Email == email, context.CancellationToken);

        if (user is null || user.AccountStatus != "Active" ||
            hasher.VerifyHashedPassword(email, user.PasswordHash, request.Password) == PasswordVerificationResult.Failed)
        {
            throw new RpcException(new Status(StatusCode.Unauthenticated, "Invalid email or password"));
        }

        return ToResponse(user);
    }

    public override async Task<AccountResponse> FindActiveCustomerByEmail(
        CustomerLookupRequest request, ServerCallContext context)
    {
        string email = ValidateEmail(request.Email);

        User? customer = await database.Users.AsNoTracking()
            .SingleOrDefaultAsync(
                u => u.Email == email &&
                     u.Role == "Customer" &&
                     u.AccountStatus == "Active",
                context.CancellationToken);

        if (customer is null)
        {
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

    public override async Task<AccountListResponse> ListAccounts(
        ListAccountsRequest request, ServerCallContext context)
    {
        IQueryable<User> query = database.Users.AsNoTracking();

        string roleFilter = request.RoleFilter?.Trim() ?? "";
        if (!string.IsNullOrEmpty(roleFilter) &&
            !string.Equals(roleFilter, "All", StringComparison.OrdinalIgnoreCase))
        {
            string normalizedRole = NormalizeRole(roleFilter);
            query = query.Where(u => u.Role == normalizedRole);
        }

        string search = request.Search?.Trim().ToLowerInvariant() ?? "";
        if (!string.IsNullOrEmpty(search))
        {
            query = query.Where(u =>
                u.Email.ToLower().Contains(search) ||
                u.Name.ToLower().Contains(search) ||
                u.Role.ToLower().Contains(search) ||
                u.AccountStatus.ToLower().Contains(search));
        }

        List<User> users = await query
            .OrderBy(u => u.Id)
            .ToListAsync(context.CancellationToken);

        var response = new AccountListResponse();
        response.Accounts.AddRange(users.Select(ToDetailResponse));
        return response;
    }

    public override async Task<AccountDetailResponse> GetAccountById(
        GetAccountByIdRequest request, ServerCallContext context)
    {
        if (request.UserId <= 0)
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Invalid user ID"));
        }

        User? user = await database.Users.AsNoTracking()
            .SingleOrDefaultAsync(u => u.Id == request.UserId, context.CancellationToken);

        if (user is null)
        {
            throw new RpcException(new Status(StatusCode.NotFound, "Account not found"));
        }

        return ToDetailResponse(user);
    }

    public override async Task<AccountDetailResponse> CreateEmployeeAccount(
        CreateEmployeeAccountRequest request, ServerCallContext context)
    {
        string name = ValidateFullName(request.FullName);
        string email = ValidateEmail(request.Email);
        ValidatePassword(request.Password);

        var user = new User
        {
            Name = name,
            Email = email,
            Role = "Employee",
            AccountStatus = "Active",
            PasswordHash = hasher.HashPassword(email, request.Password),
            PhoneNumber = OptionalField(request.PhoneNumber, 40, "phone number"),
            ContactStreet = OptionalField(request.ContactStreet, 150, "street"),
            ContactPostalCode = OptionalField(request.ContactPostalCode, 20, "postal code"),
            ContactCity = OptionalField(request.ContactCity, 80, "city"),
            ContactCountry = OptionalField(request.ContactCountry, 80, "country")
        };

        database.Users.Add(user);
        try
        {
            await database.SaveChangesAsync(context.CancellationToken);
        }
        catch (DbUpdateException ex) when (IsUniqueEmailViolation(ex))
        {
            throw new RpcException(new Status(StatusCode.AlreadyExists, "Email is already registered"));
        }

        return ToDetailResponse(user);
    }

    public override async Task<AccountDetailResponse> UpdateAccount(
        UpdateAccountRequest request, ServerCallContext context)
    {
        if (request.UserId <= 0)
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Invalid user ID"));
        }

        string name = ValidateFullName(request.FullName);
        string role = NormalizeRole(request.Role);

        User? user = await database.Users
            .SingleOrDefaultAsync(u => u.Id == request.UserId, context.CancellationToken);

        if (user is null)
        {
            throw new RpcException(new Status(StatusCode.NotFound, "Account not found"));
        }

        user.Name = name;
        user.Role = role;
        user.PhoneNumber = OptionalField(request.PhoneNumber, 40, "phone number");
        user.ContactStreet = OptionalField(request.ContactStreet, 150, "street");
        user.ContactPostalCode = OptionalField(request.ContactPostalCode, 20, "postal code");
        user.ContactCity = OptionalField(request.ContactCity, 80, "city");
        user.ContactCountry = OptionalField(request.ContactCountry, 80, "country");
        user.Version += 1;

        await database.SaveChangesAsync(context.CancellationToken);
        return ToDetailResponse(user);
    }

    public override async Task<AccountDetailResponse> DeactivateAccount(
        DeactivateAccountRequest request, ServerCallContext context)
    {
        if (request.UserId <= 0)
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Invalid user ID"));
        }

        User? user = await database.Users
            .SingleOrDefaultAsync(u => u.Id == request.UserId, context.CancellationToken);

        if (user is null)
        {
            throw new RpcException(new Status(StatusCode.NotFound, "Account not found"));
        }

        user.AccountStatus = "Deactivated";
        user.Version += 1;

        List<UserSession> sessions = await database.UserSessions
            .Where(s => s.UserId == user.Id)
            .ToListAsync(context.CancellationToken);
        if (sessions.Count > 0)
        {
            database.UserSessions.RemoveRange(sessions);
        }

        await database.SaveChangesAsync(context.CancellationToken);
        return ToDetailResponse(user);
    }

    private static string ValidateFullName(string? rawName)
    {
        string name = (rawName ?? "").Trim();
        if (name.Length is 0 or > 100 || name.Contains('\0'))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Full name must be 1 to 100 characters"));
        }
        return name;
    }

    private static string ValidateEmail(string? rawEmail)
    {
        string email = (rawEmail ?? "").Trim().ToLowerInvariant();
        if (email.Length is 0 or > 255 || email.Contains('\0') || !EmailRegex.IsMatch(email))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Invalid email address"));
        }
        return email;
    }

    private static void ValidatePassword(string? password)
    {
        if (string.IsNullOrWhiteSpace(password))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Password is required"));
        }
    }

    private static string NormalizeRole(string? rawRole)
    {
        return (rawRole ?? "").Trim() switch
        {
            "Customer" => "Customer",
            "Employee" => "Employee",
            "Administrator" => "Administrator",
            _ => throw new RpcException(new Status(StatusCode.InvalidArgument, "Role must be Customer, Employee, or Administrator"))
        };
    }

    private static string? OptionalField(string? raw, int maxLength, string fieldLabel)
    {
        string trimmed = (raw ?? "").Trim();
        if (trimmed.Length == 0)
        {
            return null;
        }
        if (trimmed.Length > maxLength || trimmed.Contains('\0'))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, $"Invalid {fieldLabel} length"));
        }
        return trimmed;
    }

    private static bool IsUniqueEmailViolation(DbUpdateException ex)
    {
        return ex.InnerException is PostgresException
        {
            SqlState: PostgresErrorCodes.UniqueViolation,
            ConstraintName: "IX_Users_Email"
        };
    }

    private static AccountResponse ToResponse(User user)
    {
        return new AccountResponse
        {
            Id = user.Id,
            FullName = user.Name,
            Email = user.Email,
            Role = user.Role
        };
    }

    private static AccountDetailResponse ToDetailResponse(User user)
    {
        return new AccountDetailResponse
        {
            Id = user.Id,
            FullName = user.Name,
            Email = user.Email,
            Role = user.Role,
            AccountStatus = user.AccountStatus,
            PhoneNumber = user.PhoneNumber ?? "",
            ContactStreet = user.ContactStreet ?? "",
            ContactPostalCode = user.ContactPostalCode ?? "",
            ContactCity = user.ContactCity ?? "",
            ContactCountry = user.ContactCountry ?? ""
        };
    }
}