package via.sep3.parceltracking.client;

import io.grpc.ManagedChannel;
import io.grpc.ManagedChannelBuilder;
import io.grpc.Status;
import io.grpc.StatusRuntimeException;
import jakarta.annotation.PreDestroy;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import shipment.ContactDetails;
import shipment.ListCustomerShipmentsRequest;
import shipment.SearchShipmentsRequest;
import shipment.ShipmentListResponse;
import shipment.ShipmentServiceGrpc;
import via.sep3.parceltracking.dto.ContactDetailsDto;
import via.sep3.parceltracking.dto.CreateShipmentRequest;
import via.sep3.parceltracking.dto.DistributionCenterDto;
import via.sep3.parceltracking.dto.RecordMovementRequest;
import via.sep3.parceltracking.dto.ShipmentResponse;
import via.sep3.parceltracking.dto.StatusHistoryEntryDto;
import via.sep3.parceltracking.exception.CenterNotFoundException;
import via.sep3.parceltracking.exception.ShipmentNotFoundException;

import java.util.List;
import java.util.concurrent.TimeUnit;
import shipment.SavedStatusChange;

@Component
public class GrpcShipmentDataClient {

    private final ManagedChannel channel;
    private final ShipmentServiceGrpc.ShipmentServiceBlockingStub stub;

    public GrpcShipmentDataClient(
            @Value("${grpc.server.host:localhost}") String host,
            @Value("${grpc.server.port:5187}") int port) {
        channel = ManagedChannelBuilder.forAddress(host, port)
                .usePlaintext()
                .build();
        stub = ShipmentServiceGrpc.newBlockingStub(channel);
    }

    public ShipmentResponse createShipment(CreateShipmentRequest request) {

        shipment.CreateShipmentRequest.Builder builder =
            shipment.CreateShipmentRequest.newBuilder()
                .setSender(request.sender().trim())
                .setRecipient(request.recipient().trim())
                .setCustomerId(request.customerId())
                .setSenderContact(toGrpcContact(request.senderContact()))
                .setRecipientContact(toGrpcContact(request.recipientContact()))
                .setParcelDescription(request.parcelDescription().trim())
                .setWeight(request.weight());

        // Optional parcel dimensions
        if (request.lengthCm() != null) {
            builder.setLengthCm(request.lengthCm());
        }

        if (request.widthCm() != null) {
            builder.setWidthCm(request.widthCm());
        }

        if (request.heightCm() != null) {
            builder.setHeightCm(request.heightCm());
        }

        try {
            return convert(stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .createShipment(builder.build()));
        } catch (StatusRuntimeException exception) {
            throw translateError(exception, "");
        }
    }

    // S04-T02: Convert Java contact details to gRPC format
    private static ContactDetails toGrpcContact(ContactDetailsDto contact) {
        return ContactDetails.newBuilder()
            .setStreetAddress(contact.streetAddress().trim())
            .setPostalCode(contact.postalCode().trim())
            .setCity(contact.city().trim())
            .setCountry(contact.country().trim())
            .setEmail(contact.email() == null ? "" : contact.email().trim())
            .setPhoneNumber(contact.phoneNumber() == null ? "" : contact.phoneNumber().trim())
            .build();
    }

    public ShipmentResponse getShipment(String trackingNumber) {
        try {
            return convert(stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                    .getShipment(shipment.GetShipmentRequest.newBuilder()
                            .setTrackingNumber(trackingNumber)
                            .build()));
        } catch (StatusRuntimeException exception) {
            throw translateError(exception, trackingNumber);
        }
    }

    public List<ShipmentResponse> listCustomerShipments(int customerId) {
        try {
            ShipmentListResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                    .listCustomerShipments(ListCustomerShipmentsRequest.newBuilder()
                            .setCustomerId(customerId)
                            .build());
            return response.getShipmentsList().stream()
                    .map(this::convert)
                    .toList();
        } catch (StatusRuntimeException exception) {
            throw translateError(exception, "");
        }
    }

    public List<ShipmentResponse> searchShipments(String query, String status) {
        try {
            ShipmentListResponse response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                    .searchShipments(SearchShipmentsRequest.newBuilder()
                            .setQuery(query == null ? "" : query)
                            .setStatus(status == null ? "" : status)
                            .build());
            return response.getShipmentsList().stream()
                    .map(this::convert)
                    .toList();
        } catch (StatusRuntimeException exception) {
            throw translateError(exception, "");
        }
    }

    public List<DistributionCenterDto> listActiveCenters() {
        return stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .listActiveCenters(shipment.ListActiveCentersRequest.getDefaultInstance())
                .getCentersList().stream()
                .map(GrpcShipmentDataClient::convertCenter)
                .toList();
    }

    //Admin list: all centers, active and inactive
    //gRPC errors are not caught here & GlobalExceptionHandler turns them into 502 response
    public List<DistributionCenterDto> listAllCenters()
    {
        return stub.withDeadlineAfter(5, TimeUnit.SECONDS)
            .listAllCenters(shipment.ListAllCentersRequest.getDefaultInstance())
            .getCentersList().stream()
            .map(GrpcShipmentDataClient::convertCenter)
            .toList();
    }

    public DistributionCenterDto setCenterActive(int centerId, boolean active) {
        try {
            shipment.CenterSummary center = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .setCenterActive(shipment.SetCenterActiveRequest.newBuilder()
                    .setCenterId(centerId)
                    .setIsActive(active)
                    .build());
            return convertCenter(center);   // same conversion as the lists
        } catch (StatusRuntimeException exception) {
            Status.Code code = exception.getStatus().getCode();
            if (code == Status.Code.NOT_FOUND) {
                throw new CenterNotFoundException(centerId);   // -> 404 "Distribution center not found"
            }
            if (code == Status.Code.INVALID_ARGUMENT) {
                String description = exception.getStatus().getDescription();
                throw new IllegalArgumentException(   // -> 400 with C#'s message
                    description == null || description.isBlank() ? "Invalid request data" : description);
            }
            // FAILED_PRECONDITION (parcels still at the centre) and everything else go to
            // GlobalExceptionHandler: 409 with C#'s message, or 502 for timeouts/unavailable
            throw exception;
        }
    }

    //Turns one gRPC message (CreateSummary) into DTO the REST API returns
    //proto field is_active becomes getIsActive()
    private static DistributionCenterDto convertCenter(shipment.CenterSummary center)
    {
        return new DistributionCenterDto(center.getId(), center.getName(), center.getIsActive());
    }


    public ShipmentResponse recordMovement(String trackingNumber, RecordMovementRequest request) {
        try {
            return convert(stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                    .recordMovement(shipment.RecordMovementRequest.newBuilder()
                            .setTrackingNumber(trackingNumber)
                            .setMovementType(request.movementType())
                            .setCenterId(request.centerId())
                            .build()));
        } catch (StatusRuntimeException exception) {
            throw translateError(exception, trackingNumber);
        }
    }

    public record StatusUpdateResult(
        ShipmentResponse shipment,
        SavedStatusChange savedStatusChange
    ) {}

    public StatusUpdateResult updateShipmentStatus(String trackingNumber, String status) {
        try {
            var response = stub.withDeadlineAfter(5, TimeUnit.SECONDS)
                .updateShipmentStatus(shipment.UpdateShipmentStatusRequest.newBuilder()
                    .setTrackingNumber(trackingNumber)
                    .setStatus(status)
                    .build());

            return new StatusUpdateResult(
                convert(response),
                response.hasSavedStatusChange()
                    ? response.getSavedStatusChange()
                    : null);
        } catch (StatusRuntimeException exception) {
            throw translateError(exception, trackingNumber);
        }
    }

    private ShipmentResponse convert(shipment.ShipmentResponse response) {
        List<StatusHistoryEntryDto> history = response.getHistoryList().stream()
                .map(entry -> new StatusHistoryEntryDto(entry.getStatus(), entry.getTimestamp(),
                        entry.getEventType().isEmpty() ? "Status Update" : entry.getEventType(),
                        entry.hasCenterId() ? entry.getCenterId() : null))
                .toList();

        return new ShipmentResponse(
                response.getTrackingNumber(),
                response.getSender(),
                response.getRecipient(),
                response.getStatus(),
                response.getCreatedAt(),
                response.hasCustomerId() ? response.getCustomerId() : null,
                response.hasSenderContact() ? convertContact(response.getSenderContact()) : null,
                response.hasRecipientContact() ? convertContact(response.getRecipientContact()) : null,
                emptyToNull(response.getParcelDescription()),
                response.hasWeight() ? response.getWeight() : null,
                response.hasLengthCm() ? response.getLengthCm() : null,
                response.hasWidthCm() ? response.getWidthCm() : null,
                response.hasHeightCm() ? response.getHeightCm() : null,
                response.hasCurrentCenterId() ? response.getCurrentCenterId() : null,
                history
        );
    }

    private static ContactDetailsDto convertContact(ContactDetails contact) {
        return new ContactDetailsDto(
                emptyToNull(contact.getStreetAddress()),
                emptyToNull(contact.getPostalCode()),
                emptyToNull(contact.getCity()),
                emptyToNull(contact.getCountry()),
                emptyToNull(contact.getEmail()),
                emptyToNull(contact.getPhoneNumber())
        );
    }

    private static String emptyToNull(String value) {
        return (value == null || value.isBlank()) ? null : value;
    }

    private static RuntimeException translateError(StatusRuntimeException exception, String trackingNumber) {
        if (exception.getStatus().getCode() == Status.Code.NOT_FOUND) {
            return new ShipmentNotFoundException(trackingNumber);
        }
        if (exception.getStatus().getCode() == Status.Code.INVALID_ARGUMENT) {
            String description = exception.getStatus().getDescription();
            return new IllegalArgumentException(
                    description == null || description.isBlank() ? "Invalid request data" : description);
        }
        return exception;
    }

    @PreDestroy
    public void shutdown() {
        channel.shutdown();
    }
}
