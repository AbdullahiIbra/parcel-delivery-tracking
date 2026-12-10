package via.sep3.parceltracking.client;

import account.AccountServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import via.sep3.parceltracking.dto.NewUser;
import via.sep3.parceltracking.dto.UserRecord;
import via.sep3.parceltracking.dto.CustomerProfileResponse;
import via.sep3.parceltracking.dto.UpdateCustomerProfileRequest;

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

    public CustomerProfileResponse getCustomerProfile(int userId) {
        account.GetCustomerProfileRequest request =
            account.GetCustomerProfileRequest.newBuilder()
                .setUserId(userId)
                .build();

        account.CustomerProfileResponse response = stub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .getCustomerProfile(request);

        return toProfileResponse(response);
    }

    public CustomerProfileResponse updateCustomerProfile(
        int userId,
        UpdateCustomerProfileRequest input) {

        account.UpdateCustomerProfileRequest request =
            account.UpdateCustomerProfileRequest.newBuilder()
                .setUserId(userId)
                .setFullName(input.fullName())
                .setEmail(input.email())
                .setPhoneNumber(emptyIfNull(input.phoneNumber()))
                .setContactStreet(emptyIfNull(input.contactStreet()))
                .setContactPostalCode(emptyIfNull(input.contactPostalCode()))
                .setContactCity(emptyIfNull(input.contactCity()))
                .setContactCountry(emptyIfNull(input.contactCountry()))
                .build();

        account.CustomerProfileResponse response = stub
            .withDeadlineAfter(5, TimeUnit.SECONDS)
            .updateCustomerProfile(request);

        return toProfileResponse(response);
    }

    private static CustomerProfileResponse toProfileResponse(
        account.CustomerProfileResponse response) {

        return new CustomerProfileResponse(
            response.getId(),
            response.getFullName(),
            response.getEmail(),
            response.getPhoneNumber(),
            response.getContactStreet(),
            response.getContactPostalCode(),
            response.getContactCity(),
            response.getContactCountry()
        );
    }

    private static String emptyIfNull(String value) {
        return value == null ? "" : value;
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