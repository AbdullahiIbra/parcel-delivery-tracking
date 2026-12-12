using Microsoft.EntityFrameworkCore;
using ParcelDeliveryTracking.DataServer.Models;

namespace ParcelDeliveryTracking.DataServer.Data;

public class AppDbContext : DbContext {
    public AppDbContext(DbContextOptions<AppDbContext> options) : base(options) { }

    public DbSet<DistributionCenter> DistributionCenters { get; set; }
    public DbSet<Shipment> Shipments { get; set; }
    public DbSet<StatusHistory> StatusHistories { get; set; }
    public DbSet<User> Users { get; set; }
    public DbSet<UserSession> UserSessions { get; set; }
    public DbSet<Notification> Notifications { get; set; }

    protected override void OnModelCreating(ModelBuilder modelBuilder) {
        base.OnModelCreating(modelBuilder);

        modelBuilder.Entity<Shipment>()
            .HasOne<User>()
            .WithMany()
            .HasForeignKey(s => s.CustomerId)
            .OnDelete(DeleteBehavior.Restrict);

        modelBuilder.Entity<Shipment>()
            .HasIndex(s => s.TrackingNumber)
            .IsUnique();

        modelBuilder.Entity<Shipment>()
            .HasMany(s => s.History)
            .WithOne()
            .HasForeignKey(h => h.ShipmentId)
            .OnDelete(DeleteBehavior.Restrict);

        var centers = modelBuilder.Entity<DistributionCenter>();
        centers.HasIndex(c => c.Name).IsUnique();
        //startValue = next allowed id is 11, so that no two cities have the same id
        centers.Property(c => c.Id).HasIdentityOptions(startValue: 11);
        //HasData = rows inserted through migration, so every db gets the same centres
        centers.HasData(
            new DistributionCenter { Id = 1, Name = "Horsens Hub", IsActive = true },
            new DistributionCenter { Id = 2, Name = "Aarhus", IsActive = true },
            new DistributionCenter { Id = 3, Name = "Copenhagen", IsActive = true },
            new DistributionCenter { Id = 4, Name = "Odense", IsActive = true },
            new DistributionCenter { Id = 5, Name = "Aalborg", IsActive = true},
            new DistributionCenter { Id = 6, Name = "Viborg", IsActive = true},
            new DistributionCenter { Id = 7, Name = "Esbjerg", IsActive = true},
            new DistributionCenter { Id = 8, Name = "Skagen", IsActive = true},
            new DistributionCenter { Id = 9, Name = "Vejle", IsActive = true},
            new DistributionCenter { Id = 10, Name = "Kolding", IsActive = true}
        );

        modelBuilder.Entity<Shipment>()
            .HasOne<DistributionCenter>().WithMany()
            .HasForeignKey(s => s.CurrentCenterId).OnDelete(DeleteBehavior.Restrict);

        modelBuilder.Entity<StatusHistory>()
            .HasOne<DistributionCenter>().WithMany()
            .HasForeignKey(h => h.CenterId).OnDelete(DeleteBehavior.Restrict);

        modelBuilder.Entity<StatusHistory>()
            .Property(h => h.EventType).HasDefaultValue("Status Update");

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
        
        var notifications = modelBuilder.Entity<Notification>();

        // The deduplication rule: one row per RabbitMQ event
        notifications.HasIndex(n => n.SourceEventId).IsUnique();

        // Makes "this customer's notifications, newest first" fast
        notifications.HasIndex(n => new { n.CustomerId, n.OccurredAt });

        // Foreign keys: a notification can only point to things that exist.
        // Restrict = deleting a user/shipment/history row with notifications is refused,
        // so the inbox never points to something that's gone.
        notifications.HasOne<User>().WithMany()
            .HasForeignKey(n => n.CustomerId).OnDelete(DeleteBehavior.Restrict);
        notifications.HasOne<Shipment>().WithMany()
            .HasForeignKey(n => n.ShipmentId).OnDelete(DeleteBehavior.Restrict);
        notifications.HasOne<StatusHistory>().WithMany()
            .HasForeignKey(n => n.TrackingEventId).OnDelete(DeleteBehavior.Restrict);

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