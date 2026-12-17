package via.sep3.parceltracking.service;

import via.sep3.parceltracking.dto.AdminAccountRecord;
import via.sep3.parceltracking.dto.CreateEmployeeRequest;
import via.sep3.parceltracking.dto.UpdateAccountRequest;

import java.util.List;

public interface AdminAccountService {
    List<AdminAccountRecord> listAccounts(String roleFilter, String search);

    AdminAccountRecord getAccount(int userId);

    AdminAccountRecord createEmployee(CreateEmployeeRequest request);

    AdminAccountRecord updateAccount(int userId, UpdateAccountRequest request);

    AdminAccountRecord deactivateAccount(int userId, int actorUserId);
}