package via.sep3.parceltracking.service;

import account.AccountServiceGrpc;
import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import via.sep3.parceltracking.dto.AccountResponse;
import via.sep3.parceltracking.dto.RegisterCustomerRequest;

import java.util.concurrent.TimeUnit;

@Service
public class AccountServiceImpl implements AccountService {

  private final ManagedChannel channel;
  private final AccountServiceGrpc.AccountServiceBlockingStub stub;

  public AccountServiceImpl(
      @Value("${grpc.server.host:localhost}") String host,
      @Value("${grpc.server.port:5187}") int port) {

    channel = ManagedChannelBuilder.forAddress(host, port)
        .usePlaintext()
        .build();

    stub = AccountServiceGrpc.newBlockingStub(channel);
  }

  @Override
  public AccountResponse register(RegisterCustomerRequest request) {

    account.RegisterCustomerRequest grpcRequest =
        account.RegisterCustomerRequest.newBuilder()
            .setFullName(request.fullName())
            .setEmail(request.email())
            .setPassword(request.password())
            .build();

    account.AccountResponse result = stub
        .withDeadlineAfter(5, TimeUnit.SECONDS)
        .registerCustomer(grpcRequest);

    return new AccountResponse(
        result.getId(),
        result.getFullName(),
        result.getEmail(),
        result.getRole());
  }

  @PreDestroy
  public void shutdown() {
    channel.shutdown();
  }
}