package via.sep3.parceltracking.service;

import org.springframework.stereotype.Service;
import via.sep3.parceltracking.client.GrpcNotificationDataClient;
import via.sep3.parceltracking.dto.NotificationResponse;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.security.SessionAuthFilter;

import java.util.List;

@Service
public class CustomerNotificationService
{
  private final GrpcNotificationDataClient client;

  public CustomerNotificationService(GrpcNotificationDataClient client)
  {
    this.client = client;
  }

  public List<NotificationResponse> findMyNotifications(CurrentUser currentUser)
  {
    //same check as CustomerProfileService: null -> 401, not a customer -> 403
    SessionAuthFilter.requireRole(currentUser, Role.CUSTOMER);

    //the customer Id only comes from the session, so nobody can ask for someone elses inbox
    return client.listCustomerNotifications(currentUser.id());
  }
}
