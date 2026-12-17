using Microsoft.AspNetCore.Identity;
using Microsoft.EntityFrameworkCore;

namespace ParcelDeliveryTracking.DataServer.Data;

public static class DemoAccounts
{
    public static async Task ConfigureAsync(AppDbContext database, IConfiguration config, PasswordHasher<string> hasher)
    {
        await ActivateAsync(-2, "employee.demo@example.invalid", "Employee", config["DemoAccounts:EmployeePassword"]);
        await ActivateAsync(-1, "admin.demo@example.invalid", "Administrator", config["DemoAccounts:AdministratorPassword"]);

        async Task ActivateAsync(int seedId, string email, string role, string? password)
        {
            if (string.IsNullOrWhiteSpace(password))
            {
                return;
            }

            string hash = hasher.HashPassword(email, password);
            // Claim only the original disabled seed. DEFAULT uses the same ID sequence as registration.
            await database.Database.ExecuteSqlInterpolatedAsync($"""
                UPDATE "Users"
                SET "Id" = DEFAULT, "PasswordHash" = {hash}, "AccountStatus" = 'Active'
                WHERE "Id" = {seedId} AND "Email" = {email} AND "Role" = {role}
                  AND "AccountStatus" = 'Deactivated' AND "PasswordHash" = 'LOGIN_NOT_CONFIGURED'
                """);
        }
    }
}
