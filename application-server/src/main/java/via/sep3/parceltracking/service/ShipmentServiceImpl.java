package via.sep3.parceltracking.service;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.StatusRuntimeException;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import shipment.ShipmentServiceGrpc;
import via.sep3.parceltracking.dto.CreateShipmentRequest;
import via.sep3.parceltracking.dto.ShipmentResponse;
import via.sep3.parceltracking.exception.InvalidTransitionException;
import via.sep3.parceltracking.exception.ShipmentNotFoundException;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

@Service
public class ShipmentServiceImpl implements ShipmentService {

    private static final Map<String, Set<String>> NEXT = Map.of(
            "Registered", Set.of("In Transit"),
            "In Transit", Set.of("Out for Delivery"),
            "Out for Delivery", Set.of("Delivered"),
            "Delivered", Set.of()
    );

    private final ManagedChannel channel;
    private final ShipmentServiceGrpc.ShipmentServiceBlockingStub stub;

    public ShipmentServiceImpl(
            @Value("${grpc.server.host:localhost}") String host,
            @Value("${grpc.server.port:5187}") int port) {
        channel = ManagedChannelBuilder.forAddress(host, port)
                .usePlaintext()
                .build();

        stub = ShipmentServiceGrpc.newBlockingStub(channel);
    }

    @PreDestroy
    public void shutdown() {
        channel.shutdown();
    }

    @Override
    public ShipmentResponse create(CreateShipmentRequest request) {
        try {
            return convert(stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                    .createShipment(shipment.CreateShipmentRequest.newBuilder()
                            .setSender(request.sender())
                            .setRecipient(request.recipient())
                            .build()));
        } catch (StatusRuntimeException exception) {
            throw error(exception, "");
        }
    }

    @Override
    public ShipmentResponse findById(String trackingNumber) {
        try {
            return convert(stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                    .getShipment(shipment.GetShipmentRequest.newBuilder()
                            .setTrackingNumber(trackingNumber)
                            .build()));
        } catch (StatusRuntimeException exception) {
            throw error(exception, trackingNumber);
        }
    }

    @Override
    public ShipmentResponse updateStatus(String trackingNumber, String status) {
        ShipmentResponse existing = findById(trackingNumber);

        if (!NEXT.getOrDefault(existing.status(), Set.of()).contains(status)) {
            throw new InvalidTransitionException(existing.status(), status);
        }

        try {
            return convert(stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                    .updateShipmentStatus(shipment.UpdateShipmentStatusRequest.newBuilder()
                            .setTrackingNumber(trackingNumber)
                            .setStatus(status)
                            .build()));
        } catch (StatusRuntimeException exception) {
            throw error(exception, trackingNumber);
        }
    }

    private ShipmentResponse convert(shipment.ShipmentResponse response) {
        return new ShipmentResponse(
                response.getTrackingNumber(),
                response.getSender(),
                response.getRecipient(),
                response.getStatus(),
                response.getCreatedAt()
        );
    }

    private RuntimeException error(StatusRuntimeException exception, String trackingNumber) {
        if (exception.getStatus().getCode() == io.grpc.Status.Code.NOT_FOUND) {
            return new ShipmentNotFoundException(trackingNumber);
        }

        if (exception.getStatus().getCode() == io.grpc.Status.Code.INVALID_ARGUMENT) {
            return new IllegalArgumentException(exception.getStatus().getDescription());
        }

        return exception;
    }
}
