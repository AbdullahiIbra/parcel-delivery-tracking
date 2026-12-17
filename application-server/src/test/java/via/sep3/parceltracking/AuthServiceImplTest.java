package via.sep3.parceltracking;

import org.junit.jupiter.api.Test;
import via.sep3.parceltracking.client.GrpcSessionDataClient;
import via.sep3.parceltracking.client.GrpcUserDataClient;
import via.sep3.parceltracking.dto.*;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.service.AuthServiceImpl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.*;

class AuthServiceImplTest {

    @Test
    void registerCustomer() {
        GrpcUserDataClient userClient = mock(GrpcUserDataClient.class);
        GrpcSessionDataClient sessionClient = mock(GrpcSessionDataClient.class);

        NewUser newUser = new NewUser("Alex Jensen", "alex@example.com", "Password123");
        UserRecord user = new UserRecord(1, "Alex Jensen", "alex@example.com", "Customer");
        when(userClient.create(newUser)).thenReturn(user);

        AuthServiceImpl service = new AuthServiceImpl(userClient, sessionClient);
        AccountResponse result = service.register(
            new RegisterCustomerRequest("Alex Jensen", "alex@example.com", "Password123"));

        assertEquals(1, result.id());
        assertEquals("Customer", result.role());
        verify(userClient).create(newUser);
        verifyNoInteractions(sessionClient);
    }

    @Test
    void loginVerifiesCredentialsAndCreatesSession() {
        GrpcUserDataClient userClient = mock(GrpcUserDataClient.class);
        GrpcSessionDataClient sessionClient = mock(GrpcSessionDataClient.class);

        UserRecord user = new UserRecord(7, "Demo Employee", "employee.demo@example.invalid", "Employee");
        SessionRecord session = new SessionRecord("opaque-token-123", "2026-12-03T14:00:00Z", user);

        when(userClient.verifyCredentials("employee.demo@example.invalid", "secret")).thenReturn(user);
        when(sessionClient.createSession(7)).thenReturn(session);

        AuthServiceImpl service = new AuthServiceImpl(userClient, sessionClient);
        LoginResponse response = service.login(new LoginRequest("employee.demo@example.invalid", "secret"));

        assertEquals("opaque-token-123", response.token());
        assertEquals("2026-12-03T14:00:00Z", response.expiresAt());
        assertEquals(7, response.account().id());
        assertEquals("Employee", response.account().role());
        verify(userClient).verifyCredentials("employee.demo@example.invalid", "secret");
        verify(sessionClient).createSession(7);
    }

    @Test
    void validateSessionMapsCurrentUserRole() {
        GrpcUserDataClient userClient = mock(GrpcUserDataClient.class);
        GrpcSessionDataClient sessionClient = mock(GrpcSessionDataClient.class);

        UserRecord user = new UserRecord(2, "Admin", "admin@example.com", "Administrator");
        when(sessionClient.validateSession("tok-1"))
            .thenReturn(new SessionRecord("", "2026-12-03T14:00:00Z", user));

        AuthServiceImpl service = new AuthServiceImpl(userClient, sessionClient);
        CurrentUser current = service.validateSession("tok-1");

        assertEquals(2, current.id());
        assertEquals(Role.ADMINISTRATOR, current.role());
    }

    @Test
    void logoutAndRevokeUserSessionsDelegateToSessionClient() {
        GrpcUserDataClient userClient = mock(GrpcUserDataClient.class);
        GrpcSessionDataClient sessionClient = mock(GrpcSessionDataClient.class);

        AuthServiceImpl service = new AuthServiceImpl(userClient, sessionClient);
        service.logout("tok-1");
        service.revokeUserSessions(42);

        verify(sessionClient).revokeSession("tok-1");
        verify(sessionClient).revokeUserSessions(42);
    }
}