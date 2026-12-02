package via.sep3.parceltracking.service;

import via.sep3.parceltracking.dto.AccountResponse;
import via.sep3.parceltracking.dto.RegisterCustomerRequest;

public interface AccountService {

  AccountResponse register(RegisterCustomerRequest request);}