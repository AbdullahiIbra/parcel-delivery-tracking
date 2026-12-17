package via.sep3.parceltracking.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import via.sep3.parceltracking.security.RequireRoles;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.service.AuthService;

@RestController
@RequestMapping("/api/admin/users")
@RequireRoles(Role.ADMINISTRATOR)
public class AdminSessionController {

    private final AuthService authService;

    public AdminSessionController(AuthService authService) {
        this.authService = authService;
    }

    @DeleteMapping("/{userId}/sessions")
    public ResponseEntity<Void> revokeUserSessions(@PathVariable int userId) {
        if (userId <= 0) {
            throw new IllegalArgumentException("User ID must be positive");
        }
        authService.revokeUserSessions(userId);
        return ResponseEntity.noContent().build();
    }
}