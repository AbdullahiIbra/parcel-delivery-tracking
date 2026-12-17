using Microsoft.AspNetCore.Identity;
using Microsoft.EntityFrameworkCore;
using ParcelDeliveryTracking.DataServer.Data;
using ParcelDeliveryTracking.DataServer.Messaging;
using ParcelDeliveryTracking.DataServer.Services;

var builder = WebApplication.CreateBuilder(args);

var connectionString = builder.Configuration.GetConnectionString("DefaultConnection")
    ?? throw new InvalidOperationException("The DefaultConnection connection string is missing");

builder.Services.AddDbContext<AppDbContext>(options =>
    options.UseNpgsql(connectionString));

builder.Services.AddSingleton<PasswordHasher<string>>();
builder.Services.AddGrpc();
//starts the RabbitMq consumer together with the data server
builder.Services.AddHostedService<NotificationConsumer>();

var app = builder.Build();

if (app.Environment.IsDevelopment())
{
    await using var scope = app.Services.CreateAsyncScope();
    var database = scope.ServiceProvider.GetRequiredService<AppDbContext>();
    await database.Database.MigrateAsync();
    var hasher = scope.ServiceProvider.GetRequiredService<PasswordHasher<string>>();
    await DemoAccounts.ConfigureAsync(database, app.Configuration, hasher);
}

app.MapGrpcService<ShipmentGrpcService>();
app.MapGrpcService<AccountGrpcService>();
app.MapGrpcService<SessionGrpcService>();
app.MapGrpcService<NotificationGrpcService>();

await app.RunAsync();