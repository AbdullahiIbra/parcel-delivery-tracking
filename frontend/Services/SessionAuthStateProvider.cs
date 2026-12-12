using System.Security.Claims;
using Microsoft.AspNetCore.Components.Authorization;
using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public class SessionAuthStateProvider : AuthenticationStateProvider
{
    private ClaimsPrincipal currentUser =
        new(new ClaimsIdentity());

    public string? SessionToken { get; private set; }

    public override Task<AuthenticationState> GetAuthenticationStateAsync()
    {
        return Task.FromResult(new AuthenticationState(currentUser));
    }

    public void SignIn(SessionDto session)
    {
        if (string.IsNullOrWhiteSpace(session.Token) ||
            session.Account.Id <= 0)
        {
            throw new ArgumentException("Invalid login response.");
        }

        SessionToken = session.Token;

        var claims = new[]
        {
            new Claim(
                ClaimTypes.NameIdentifier,
                session.Account.Id.ToString()),

            new Claim(
                ClaimTypes.Name,
                session.Account.FullName),

            new Claim(
                ClaimTypes.Email,
                session.Account.Email),

            new Claim(
                ClaimTypes.Role,
                session.Account.Role)
        };

        var identity = new ClaimsIdentity(claims, "ServerSession");
        currentUser = new ClaimsPrincipal(identity);

        NotifyAuthenticationStateChanged(
            GetAuthenticationStateAsync());
    }
    
    public void RefreshCustomerProfile(CustomerProfileDto profile)
    {
        // Refresh display claims only for the currently signed-in customer.
        if (currentUser.Identity is not ClaimsIdentity identity ||
            !identity.IsAuthenticated ||
            !currentUser.IsInRole("Customer") ||
            currentUser.FindFirst(ClaimTypes.NameIdentifier)?.Value
            != profile.Id.ToString())
        {
            return;
        }

        // Copy the identity so existing authentication state is not mutated.
        var updatedIdentity = new ClaimsIdentity(identity);

        foreach (var claim in updatedIdentity.FindAll(ClaimTypes.Name).ToList())
        {
            updatedIdentity.RemoveClaim(claim);
        }

        foreach (var claim in updatedIdentity.FindAll(ClaimTypes.Email).ToList())
        {
            updatedIdentity.RemoveClaim(claim);
        }

        updatedIdentity.AddClaim(
            new Claim(ClaimTypes.Name, profile.FullName));

        updatedIdentity.AddClaim(
            new Claim(ClaimTypes.Email, profile.Email));

        currentUser = new ClaimsPrincipal(updatedIdentity);

        NotifyAuthenticationStateChanged(
            GetAuthenticationStateAsync());
    }

    public void SignOut()
    {
        SessionToken = null;
        currentUser = new ClaimsPrincipal(new ClaimsIdentity());

        NotifyAuthenticationStateChanged(
            GetAuthenticationStateAsync());
    }
}