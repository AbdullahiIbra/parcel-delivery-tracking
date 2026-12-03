using Microsoft.EntityFrameworkCore;
using ParcelDeliveryTracking.DataServer.Models;

namespace ParcelDeliveryTracking.DataServer.Data;

public class AppDbContext : DbContext {
    public AppDbContext(DbContextOptions<AppDbContext> options) : base(options) { }

    public DbSet<Shipment> Shipments { get; set; }
    public DbSet<StatusHistory> StatusHistories { get; set; }
    public DbSet<User> Users { get; set; }
    public DbSet<UserSession> UserSessions { get; set; }

    protected override void OnModelCreating(ModelBuilder modelBuilder) {
        base.OnModelCreating(modelBuilder);

        modelBuilder.Entity<User>()
            .HasIndex(u => u.Email)
            .IsUnique();

        modelBuilder.Entity<UserSession>()
            .HasIndex(s => s.TokenHash)
            .IsUnique();

        modelBuilder.Entity<UserSession>()
            .HasOne(s => s.User)
            .WithMany()
            .HasForeignKey(s => s.UserId)
            .OnDelete(DeleteBehavior.Cascade);

        modelBuilder.Entity<User>().HasData(
            new User {
                Id = -1,
                Email = "admin.demo@example.invalid",
                Name = "Demo Administrator",
                PasswordHash = "LOGIN_NOT_CONFIGURED",
                Role = "Administrator",
                AccountStatus = "Deactivated",
                Version = 1
            },
            new User {
                Id = -2,
                Email = "employee.demo@example.invalid",
                Name = "Demo Employee",
                PasswordHash = "LOGIN_NOT_CONFIGURED",
                Role = "Employee",
                AccountStatus = "Deactivated",
                Version = 1
            }
        );
    }
}