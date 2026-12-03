package via.sep3.parceltracking.client;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import session.CreateSessionRequest;
import session.RevokeUserSessionsRequest;
import session.SessionResponse;
import session.SessionServiceGrpc;
import session.SessionTokenRequest;
import via.sep3.parceltracking.dto.SessionRecord;
import via.sep3.parceltracking.dto.UserRecord;

import java.util.concurrent.TimeUnit;

@Component
public class GrpcSessionDataClient {

    private final ManagedChannel channel;
    private final SessionServiceGrpc.SessionServiceBlockingStub stub;

    public GrpcSessionDataClient(
            @Value("${grpc.server.host:localhost}") String host,
            @Value("${grpc.server.port:5187}") int port) {

        channel = ManagedChannelBuilder.forAddress(host, port)
            .usePlaintext()
            .build();

        stub = SessionServiceGrpc.newBlockingStub(channel);
    }

    public SessionRecord createSession(int userId) {
        CreateSessionRequest request = CreateSessionRequest.newBuilder()
            .setUserId(userId)
            .build();

        SessionResponse response = stub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .createSession(request);

        return toSessionRecord(response);
    }

    public SessionRecord validateSession(String token) {
        SessionTokenRequest request = SessionTokenRequest.newBuilder()
            .setToken(token)
            .build();

        SessionResponse response = stub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .validateSession(request);

        return toSessionRecord(response);
    }

    public void revokeSession(String token) {
        SessionTokenRequest request = SessionTokenRequest.newBuilder()
            .setToken(token)
            .build();

        stub.withDeadlineAfter(5, TimeUnit.SECONDS)
            .revokeSession(request);
    }

    public void revokeUserSessions(int userId) {
        RevokeUserSessionsRequest request = RevokeUserSessionsRequest.newBuilder()
            .setUserId(userId)
            .build();

        stub.withDeadlineAfter(5, TimeUnit.SECONDS)
            .revokeUserSessions(request);
    }

    private static SessionRecord toSessionRecord(SessionResponse response) {
        account.AccountResponse account = response.getAccount();
        UserRecord user = new UserRecord(
            account.getId(),
            account.getFullName(),
            account.getEmail(),
            account.getRole());

        return new SessionRecord(
            response.getToken(),
            response.getExpiresAt(),
            user);
    }

    @PreDestroy
    public void shutdown() {
        channel.shutdown();
    }
}