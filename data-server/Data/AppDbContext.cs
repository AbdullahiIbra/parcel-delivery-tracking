using Microsoft.EntityFrameworkCore;
using ParcelDeliveryTracking.DataServer.Models;

namespace ParcelDeliveryTracking.DataServer.Data;

public class AppDbContext : DbContext
{
    public AppDbContext(DbContextOptions<AppDbContext> options) : base(options)
    {
    }

    public DbSet<Shipment> Shipments { get; set; }
    public DbSet<StatusHistory> StatusHistories { get; set; }
}
