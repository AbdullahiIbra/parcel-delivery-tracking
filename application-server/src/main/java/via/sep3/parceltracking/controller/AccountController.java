package via.sep3.parceltracking.controller;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import via.sep3.parceltracking.dto.AccountResponse;
import via.sep3.parceltracking.dto.RegisterCustomerRequest;
import via.sep3.parceltracking.service.AccountService;

@RestController
@RequestMapping("/api/accounts")
public class AccountController {

  private final AccountService service;

  public AccountController(AccountService service) {
    this.service = service;}

  @PostMapping
  public ResponseEntity<AccountResponse> register(
      @Valid @RequestBody RegisterCustomerRequest request) {

    AccountResponse response = service.register(request);

    return ResponseEntity.status(HttpStatus.CREATED).body(response);
  }
}