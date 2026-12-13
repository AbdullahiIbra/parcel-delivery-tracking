package via.sep3.parceltracking.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import via.sep3.parceltracking.dto.AdminAccountRecord;
import via.sep3.parceltracking.dto.CreateEmployeeRequest;
import via.sep3.parceltracking.dto.UpdateAccountRequest;
import via.sep3.parceltracking.exception.UnauthorizedException;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.RequireRoles;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.security.SessionAuthFilter;
import via.sep3.parceltracking.service.AdminAccountService;

import java.util.List;

@RestController
@RequestMapping("/api/admin/users")
@RequireRoles(Role.ADMINISTRATOR)
public class AdminAccountController {

    private final AdminAccountService adminAccountService;

    public AdminAccountController(AdminAccountService adminAccountService) {
        this.adminAccountService = adminAccountService;
    }

    @GetMapping
    public ResponseEntity<List<AdminAccountRecord>> listAccounts(
            @RequestParam(required = false) String role,
            @RequestParam(required = false) String search) {
        return ResponseEntity.ok(adminAccountService.listAccounts(role, search));
    }

    @GetMapping("/{userId}")
    public ResponseEntity<AdminAccountRecord> getAccount(@PathVariable int userId) {
        return ResponseEntity.ok(adminAccountService.getAccount(userId));
    }

    @PostMapping("/employees")
    public ResponseEntity<AdminAccountRecord> createEmployee(
            @Valid @RequestBody CreateEmployeeRequest request) {
        AdminAccountRecord created = adminAccountService.createEmployee(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @PutMapping("/{userId}")
    public ResponseEntity<AdminAccountRecord> updateAccount(
            @PathVariable int userId,
            @Valid @RequestBody UpdateAccountRequest request) {
        return ResponseEntity.ok(adminAccountService.updateAccount(userId, request));
    }

    @PostMapping("/{userId}/deactivate")
    public ResponseEntity<AdminAccountRecord> deactivateAccount(
            @PathVariable int userId,
            HttpServletRequest request) {
        CurrentUser currentUser = (CurrentUser) request.getAttribute(SessionAuthFilter.CURRENT_USER_ATTR);
        if (currentUser == null) {
            throw new UnauthorizedException("Authentication required");
        }
        return ResponseEntity.ok(adminAccountService.deactivateAccount(userId, currentUser.id()));
    }
}