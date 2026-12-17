package via.sep3.parceltracking.service;

import org.springframework.stereotype.Service;
import via.sep3.parceltracking.client.GrpcSessionDataClient;
import via.sep3.parceltracking.client.GrpcUserDataClient;
import via.sep3.parceltracking.dto.AdminAccountRecord;
import via.sep3.parceltracking.dto.CreateEmployeeRequest;
import via.sep3.parceltracking.dto.UpdateAccountRequest;

import java.util.List;

@Service
public class AdminAccountServiceImpl implements AdminAccountService {

    private final GrpcUserDataClient userClient;
    private final GrpcSessionDataClient sessionClient;

    public AdminAccountServiceImpl(
            GrpcUserDataClient userClient,
            GrpcSessionDataClient sessionClient) {
        this.userClient = userClient;
        this.sessionClient = sessionClient;
    }

    @Override
    public List<AdminAccountRecord> listAccounts(String roleFilter, String search) {
        return userClient.listAccounts(roleFilter, search);
    }

    @Override
    public AdminAccountRecord getAccount(int userId) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive");
        }
        return userClient.getAccountById(userId);
    }

    @Override
    public AdminAccountRecord createEmployee(CreateEmployeeRequest request) {
        return userClient.createEmployeeAccount(request);
    }

    @Override
    public AdminAccountRecord updateAccount(int userId, UpdateAccountRequest request) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive");
        }
        return userClient.updateAccount(userId, request);
    }

    @Override
    public AdminAccountRecord deactivateAccount(int userId, int actorUserId) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive");
        }
        if (userId == actorUserId) {
            throw new IllegalArgumentException("Administrators cannot deactivate their own account");
        }
        AdminAccountRecord deactivated = userClient.deactivateAccount(userId);
        sessionClient.revokeUserSessions(userId);
        return deactivated;
    }
}