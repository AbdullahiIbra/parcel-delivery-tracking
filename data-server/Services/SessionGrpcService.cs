using System.Security.Cryptography;
using System.Text;
using Grpc.Core;
using Microsoft.EntityFrameworkCore;
using ParcelDeliveryTracking.DataServer.Data;
using ParcelDeliveryTracking.DataServer.Models;
using ParcelDeliveryTracking.DataServer.Protos;

namespace ParcelDeliveryTracking.DataServer.Services;

public class SessionGrpcService(AppDbContext database)
    : SessionService.SessionServiceBase
{
    private static readonly TimeSpan SessionLifetime = TimeSpan.FromMinutes(30);
    private static readonly TimeSpan MinExtensionInterval = TimeSpan.FromMinutes(1);

    public override async Task<SessionResponse> CreateSession(
        CreateSessionRequest request, ServerCallContext context)
    {
        if (request.UserId <= 0)
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Invalid user_id"));
        }

        User? user = await database.Users.AsNoTracking()
            .SingleOrDefaultAsync(u => u.Id == request.UserId, context.CancellationToken);

        if (user is null || user.AccountStatus != "Active")
        {
            throw new RpcException(new Status(StatusCode.Unauthenticated, "Account is not active"));
        }

        DateTime now = DateTime.UtcNow;
        string rawToken = GenerateOpaqueToken();
        string tokenHash = HashToken(rawToken);

        var session = new UserSession
        {
            UserId = user.Id,
            TokenHash = tokenHash,
            CreatedAt = now,
            ExpiresAt = now.Add(SessionLifetime)
        };

        database.UserSessions.Add(session);
        await database.SaveChangesAsync(context.CancellationToken);

        return new SessionResponse
        {
            Token = rawToken,
            ExpiresAt = session.ExpiresAt.ToString("O"),
            Account = ToAccountResponse(user)
        };
    }

    public override async Task<SessionResponse> ValidateSession(
        SessionTokenRequest request, ServerCallContext context)
    {
        if (string.IsNullOrWhiteSpace(request.Token))
        {
            throw new RpcException(new Status(StatusCode.Unauthenticated, "Missing session token"));
        }

        string tokenHash = HashToken(request.Token.Trim());
        UserSession? session = await database.UserSessions
            .Include(s => s.User)
            .SingleOrDefaultAsync(s => s.TokenHash == tokenHash, context.CancellationToken);

        DateTime now = DateTime.UtcNow;
        if (session is null)
        {
            throw new RpcException(new Status(StatusCode.Unauthenticated, "Invalid or expired session"));
        }

        if (session.ExpiresAt <= now || session.User.AccountStatus != "Active")
        {
            database.UserSessions.Remove(session);
            await database.SaveChangesAsync(context.CancellationToken);
            throw new RpcException(new Status(StatusCode.Unauthenticated, "Invalid or expired session"));
        }

        // Extend sliding 30-minute expiry at most once per minute (D2).
        DateTime targetExpiry = now.Add(SessionLifetime);
        if (targetExpiry - session.ExpiresAt >= MinExtensionInterval)
        {
            session.ExpiresAt = targetExpiry;
            await database.SaveChangesAsync(context.CancellationToken);
        }

        return new SessionResponse
        {
            ExpiresAt = session.ExpiresAt.ToString("O"),
            Account = ToAccountResponse(session.User)
        };
    }

    public override async Task<RevokeSessionResponse> RevokeSession(
        SessionTokenRequest request, ServerCallContext context)
    {
        if (string.IsNullOrWhiteSpace(request.Token))
        {
            return new RevokeSessionResponse { RevokedCount = 0 };
        }

        string tokenHash = HashToken(request.Token.Trim());
        List<UserSession> sessions = await database.UserSessions
            .Where(s => s.TokenHash == tokenHash)
            .ToListAsync(context.CancellationToken);

        if (sessions.Count > 0)
        {
            database.UserSessions.RemoveRange(sessions);
            await database.SaveChangesAsync(context.CancellationToken);
        }

        return new RevokeSessionResponse { RevokedCount = sessions.Count };
    }

    public override async Task<RevokeSessionResponse> RevokeUserSessions(
        RevokeUserSessionsRequest request, ServerCallContext context)
    {
        if (request.UserId <= 0)
        {
            return new RevokeSessionResponse { RevokedCount = 0 };
        }

        List<UserSession> sessions = await database.UserSessions
            .Where(s => s.UserId == request.UserId)
            .ToListAsync(context.CancellationToken);

        if (sessions.Count > 0)
        {
            database.UserSessions.RemoveRange(sessions);
            await database.SaveChangesAsync(context.CancellationToken);
        }

        return new RevokeSessionResponse { RevokedCount = sessions.Count };
    }

    private static string GenerateOpaqueToken()
    {
        byte[] bytes = RandomNumberGenerator.GetBytes(32);
        return Convert.ToBase64String(bytes)
            .Replace('+', '-')
            .Replace('/', '_')
            .TrimEnd('=');
    }

    private static string HashToken(string rawToken)
    {
        byte[] hashBytes = SHA256.HashData(Encoding.UTF8.GetBytes(rawToken));
        return Convert.ToHexString(hashBytes);
    }

    private static AccountResponse ToAccountResponse(User user)
    {
        return new AccountResponse
        {
            Id = user.Id,
            FullName = user.Name,
            Email = user.Email,
            Role = user.Role
        };
    }
}