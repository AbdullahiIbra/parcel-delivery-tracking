package via.sep3.parceltracking.client;

import account.AccountServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import via.sep3.parceltracking.dto.NewUser;
import via.sep3.parceltracking.dto.UserRecord;

import java.util.concurrent.TimeUnit;

@Component
public class GrpcUserDataClient {

    private final ManagedChannel channel;
    private final AccountServiceGrpc.AccountServiceBlockingStub stub;

    public GrpcUserDataClient(
            @Value("${grpc.server.host:localhost}") String host,
            @Value("${grpc.server.port:5187}") int port) {

        channel = ManagedChannelBuilder.forAddress(host, port)
            .usePlaintext()
            .build();

        stub = AccountServiceGrpc.newBlockingStub(channel);
    }

    public UserRecord create(NewUser user) {
        account.RegisterCustomerRequest request =
            account.RegisterCustomerRequest.newBuilder()
                .setFullName(user.fullName())
                .setEmail(user.email())
                .setPassword(user.password())
                .build();

        account.AccountResponse response = stub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .registerCustomer(request);

        return toUserRecord(response);
    }

    public UserRecord verifyCredentials(String email, String password) {
        account.LoginRequest request =
            account.LoginRequest.newBuilder()
                .setEmail(email)
                .setPassword(password)
                .build();

        account.AccountResponse response = stub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .login(request);

        return toUserRecord(response);
    }
    public UserRecord findActiveCustomerByEmail(String email) {
        account.CustomerLookupRequest request =
            account.CustomerLookupRequest.newBuilder()
                .setEmail(email)
                .build();

        account.AccountResponse response = stub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .findActiveCustomerByEmail(request);

        return toUserRecord(response);
    }

    private static UserRecord toUserRecord(account.AccountResponse response) {
        return new UserRecord(
            response.getId(),
            response.getFullName(),
            response.getEmail(),
            response.getRole());
    }

    @PreDestroy
    public void shutdown() {
        channel.shutdown();
    }
}