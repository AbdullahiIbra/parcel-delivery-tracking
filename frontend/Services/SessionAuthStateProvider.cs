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

    public void SignOut()
    {
        SessionToken = null;
        currentUser = new ClaimsPrincipal(new ClaimsIdentity());

        NotifyAuthenticationStateChanged(
            GetAuthenticationStateAsync());
    }
}