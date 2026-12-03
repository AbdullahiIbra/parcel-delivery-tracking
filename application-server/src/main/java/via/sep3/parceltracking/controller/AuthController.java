package via.sep3.parceltracking.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import via.sep3.parceltracking.dto.AccountResponse;
import via.sep3.parceltracking.dto.LoginRequest;
import via.sep3.parceltracking.dto.LoginResponse;
import via.sep3.parceltracking.exception.UnauthorizedException;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.RequireRoles;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.security.SessionAuthFilter;
import via.sep3.parceltracking.service.AuthService;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(authService.login(request));
    }

    @PostMapping("/logout")
    @RequireRoles({Role.CUSTOMER, Role.EMPLOYEE, Role.ADMINISTRATOR})
    public ResponseEntity<Void> logout(HttpServletRequest request) {
        String token = (String) request.getAttribute(SessionAuthFilter.SESSION_TOKEN_ATTR);
        if (token == null || token.isBlank()) {
            throw new UnauthorizedException("Authentication required");
        }
        authService.logout(token);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/me")
    @RequireRoles({Role.CUSTOMER, Role.EMPLOYEE, Role.ADMINISTRATOR})
    public ResponseEntity<AccountResponse> me(HttpServletRequest request) {
        CurrentUser currentUser = (CurrentUser) request.getAttribute(SessionAuthFilter.CURRENT_USER_ATTR);
        if (currentUser == null) {
            throw new UnauthorizedException("Authentication required");
        }
        return ResponseEntity.ok(new AccountResponse(
            currentUser.id(),
            currentUser.fullName(),
            currentUser.email(),
            currentUser.role().value()
        ));
    }
}