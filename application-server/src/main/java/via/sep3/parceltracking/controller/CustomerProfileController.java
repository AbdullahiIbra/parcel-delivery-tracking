package via.sep3.parceltracking.controller;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import via.sep3.parceltracking.dto.CustomerProfileResponse;
import via.sep3.parceltracking.dto.UpdateCustomerProfileRequest;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.RequireRoles;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.security.SessionAuthFilter;
import via.sep3.parceltracking.service.CustomerProfileService;

@RestController
@RequestMapping("/api/profile")
public class CustomerProfileController {

  private final CustomerProfileService service;

  public CustomerProfileController(CustomerProfileService service) {
    this.service = service;
  }

  @GetMapping
  @RequireRoles(Role.CUSTOMER)
  public CustomerProfileResponse get(HttpServletRequest request) {
    return service.get(currentUser(request));
  }

  @PutMapping
  @RequireRoles(Role.CUSTOMER)
  public CustomerProfileResponse update(
      @Valid @RequestBody UpdateCustomerProfileRequest input,
      HttpServletRequest request) {

    return service.update(currentUser(request), input);
  }

  private static CurrentUser currentUser(HttpServletRequest request) {
    return (CurrentUser) request.getAttribute(
        SessionAuthFilter.CURRENT_USER_ATTR
    );
  }
}