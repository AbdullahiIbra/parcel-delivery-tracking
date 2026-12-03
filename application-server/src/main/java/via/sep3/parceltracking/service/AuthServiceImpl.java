package via.sep3.parceltracking.service;

import org.springframework.stereotype.Service;
import via.sep3.parceltracking.client.GrpcSessionDataClient;
import via.sep3.parceltracking.client.GrpcUserDataClient;
import via.sep3.parceltracking.dto.AccountResponse;
import via.sep3.parceltracking.dto.LoginRequest;
import via.sep3.parceltracking.dto.LoginResponse;
import via.sep3.parceltracking.dto.NewUser;
import via.sep3.parceltracking.dto.RegisterCustomerRequest;
import via.sep3.parceltracking.dto.SessionRecord;
import via.sep3.parceltracking.dto.UserRecord;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.Role;

@Service
public class AuthServiceImpl implements AuthService {

    private final GrpcUserDataClient userClient;
    private final GrpcSessionDataClient sessionClient;

    public AuthServiceImpl(GrpcUserDataClient userClient, GrpcSessionDataClient sessionClient) {
        this.userClient = userClient;
        this.sessionClient = sessionClient;
    }

    @Override
    public AccountResponse register(RegisterCustomerRequest request) {
        NewUser newUser = new NewUser(
            request.fullName(),
            request.email(),
            request.password()
        );

        UserRecord user = userClient.create(newUser);
        return toAccountResponse(user);
    }

    @Override
    public LoginResponse login(LoginRequest request) {
        UserRecord verifiedUser = userClient.verifyCredentials(request.email(), request.password());
        SessionRecord session = sessionClient.createSession(verifiedUser.id());
        return new LoginResponse(
            session.token(),
            session.expiresAt(),
            toAccountResponse(session.user())
        );
    }

    @Override
    public void logout(String token) {
        sessionClient.revokeSession(token);
    }

    @Override
    public CurrentUser validateSession(String token) {
        SessionRecord session = sessionClient.validateSession(token);
        UserRecord user = session.user();
        return new CurrentUser(
            user.id(),
            user.fullName(),
            user.email(),
            Role.fromValue(user.role())
        );
    }

    @Override
    public void revokeUserSessions(int userId) {
        sessionClient.revokeUserSessions(userId);
    }

    private static AccountResponse toAccountResponse(UserRecord user) {
        return new AccountResponse(
            user.id(),
            user.fullName(),
            user.email(),
            user.role()
        );
    }
}