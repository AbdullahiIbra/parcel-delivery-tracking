package via.sep3.parceltracking.service;

import via.sep3.parceltracking.dto.AccountResponse;
import via.sep3.parceltracking.dto.LoginRequest;
import via.sep3.parceltracking.dto.LoginResponse;
import via.sep3.parceltracking.dto.RegisterCustomerRequest;
import via.sep3.parceltracking.security.CurrentUser;

public interface AuthService {
    AccountResponse register(RegisterCustomerRequest request);

    LoginResponse login(LoginRequest request);

    void logout(String token);

    CurrentUser validateSession(String token);

    void revokeUserSessions(int userId);
}