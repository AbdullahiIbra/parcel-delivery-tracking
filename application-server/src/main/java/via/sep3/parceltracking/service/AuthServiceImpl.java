package via.sep3.parceltracking.service;

import org.springframework.stereotype.Service;
import via.sep3.parceltracking.client.GrpcUserDataClient;
import via.sep3.parceltracking.dto.AccountResponse;
import via.sep3.parceltracking.dto.NewUser;
import via.sep3.parceltracking.dto.RegisterCustomerRequest;
import via.sep3.parceltracking.dto.UserRecord;

@Service
public class AuthServiceImpl implements AuthService {

  private final GrpcUserDataClient client;

  public AuthServiceImpl(GrpcUserDataClient client) {
    this.client = client;
  }

  @Override
  public AccountResponse register(RegisterCustomerRequest request) {

    NewUser newUser = new NewUser(
        request.fullName(),
        request.email(),
        request.password()
    );

    UserRecord user = client.create(newUser);

    return new AccountResponse(
        user.id(),
        user.fullName(),
        user.email(),
        user.role()
    );
  }
}