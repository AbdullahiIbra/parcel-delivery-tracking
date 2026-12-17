using ParcelDeliveryTracking.Frontend.Components;
using ParcelDeliveryTracking.Frontend.Services;
using Microsoft.AspNetCore.Components.Authorization;

var builder = WebApplication.CreateBuilder(args);

builder.Services.AddRazorComponents()
    .AddInteractiveServerComponents();

builder.Services.AddScoped(sp => new HttpClient
{
    BaseAddress = new Uri("http://localhost:8080/")
});

builder.Services.AddAuthorizationCore();
builder.Services.AddCascadingAuthenticationState();

builder.Services.AddScoped<SessionAuthStateProvider>();

builder.Services.AddScoped<AuthenticationStateProvider>(provider =>
    provider.GetRequiredService<SessionAuthStateProvider>());

builder.Services.AddScoped<IShipmentService, HttpShipmentService>();
builder.Services.AddScoped<IAdminAccountService, HttpAdminAccountService>();
builder.Services.AddScoped<ApiClient>(); //shared REST sender
builder.Services.AddScoped<IAuthService, HttpAuthService>(); //registration (later login/logout)
builder.Services.AddScoped<ICustomerNotificationService, HttpCustomerNotificationService>(); //customer inbox
builder.Services.AddScoped<ICustomerProfileService, HttpCustomerProfileService>(); // Provide the profile API service when a page requests ICustomerProfileService

var app = builder.Build();

if (!app.Environment.IsDevelopment())
{
    app.UseExceptionHandler("/Error", createScopeForErrors: true);
    app.UseHsts();
}

app.UseStatusCodePagesWithReExecute(
    "/not-found",
    createScopeForStatusCodePages: true);

app.UseHttpsRedirection();

app.UseAntiforgery();

app.MapStaticAssets();

app.MapRazorComponents<App>()
    .AddInteractiveServerRenderMode();

app.Run();