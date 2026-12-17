package via.sep3.parceltracking.client;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import jakarta.annotation.PreDestroy;
import notification.ListCustomerNotificationsRequest;
import notification.NotificationServiceGrpc;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import via.sep3.parceltracking.dto.NotificationResponse;

import java.util.List;
import java.util.concurrent.TimeUnit;

//same setup as GrpcShipmentDataClient and GrpcUserDataClient: own channel to the data server
@Component
public class GrpcNotificationDataClient
{
  private final ManagedChannel channel;
  private final NotificationServiceGrpc.NotificationServiceBlockingStub stub;

  public GrpcNotificationDataClient(
      @Value ("${grpc.server.host:localhost}") String host,
      @Value("${grpc.server.port:5187}") int port)
  {
    channel = ManagedChannelBuilder.forAddress(host, port)
        .usePlaintext() //no TLS on the internal channel
        .build();
    stub = NotificationServiceGrpc.newBlockingStub(channel);
  }

  public List<NotificationResponse> listCustomerNotifications(int customerId) {
    // gRPC errors are not caught here: GlobalExceptionHandler maps
    // INVALID_ARGUMENT → 400 and everything else → 502
    return stub.withDeadlineAfter(5, TimeUnit.SECONDS)
        .listCustomerNotifications(ListCustomerNotificationsRequest.newBuilder()
            .setCustomerId(customerId)
            .build())
        .getNotificationsList().stream()
        .map(item -> new NotificationResponse(
            item.getId(),
            item.getTrackingNumber(),
            item.getOldStatus(),
            item.getNewStatus(),
            item.getOccurredAt()))
        .toList();
  }

  @PreDestroy
  public void shutdown() {
    channel.shutdown();
  }
}
