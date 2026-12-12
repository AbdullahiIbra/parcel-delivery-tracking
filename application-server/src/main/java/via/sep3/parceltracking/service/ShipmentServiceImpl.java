package via.sep3.parceltracking.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import via.sep3.parceltracking.client.GrpcShipmentDataClient;
import via.sep3.parceltracking.dto.CreateShipmentRequest;
import via.sep3.parceltracking.dto.DistributionCenterDto;
import via.sep3.parceltracking.dto.RecordMovementRequest;
import via.sep3.parceltracking.dto.ShipmentResponse;
import via.sep3.parceltracking.dto.StatusHistoryEntryDto;
import via.sep3.parceltracking.exception.ForbiddenException;
import via.sep3.parceltracking.exception.InvalidTransitionException;
import via.sep3.parceltracking.exception.ShipmentNotFoundException;
import via.sep3.parceltracking.exception.UnauthorizedException;
import via.sep3.parceltracking.messaging.IMessagePublisher;
import via.sep3.parceltracking.messaging.ShipmentStatusChangedEvent;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.Role;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@Service
public class ShipmentServiceImpl implements ShipmentService
{

    private static final Map<String, Set<String>> NEXT = Map.of(
        "Registered", Set.of("In Transit"),
        "In Transit", Set.of("Out for Delivery"),
        "Out for Delivery", Set.of("Delivered"),
        "Delivered", Set.of()
    );

    private static final Logger log =
        LoggerFactory.getLogger(ShipmentServiceImpl.class);

    private final GrpcShipmentDataClient client;
    private final IMessagePublisher publisher;

    public ShipmentServiceImpl(
        GrpcShipmentDataClient client,
        IMessagePublisher publisher) {
        this.client = client;
        this.publisher = publisher;
    }

    @Override public ShipmentResponse create(CreateShipmentRequest request)
    {
        return client.createShipment(request);
    }

    @Override public ShipmentResponse findById(String trackingNumber,
        CurrentUser currentUser)
    {
        if (currentUser == null)
        {
            throw new UnauthorizedException("Authentication required");
        }

        ShipmentResponse shipment = client.getShipment(trackingNumber);
        enforceReadAccess(shipment, currentUser);
        return shipment;
    }

    @Override
    public List<StatusHistoryEntryDto> findHistoryById(
        String trackingNumber, CurrentUser currentUser) {
        return findById(trackingNumber, currentUser).history();
    }

    @Override public List<ShipmentResponse> findMyShipments(
        CurrentUser currentUser)
    {
        if (currentUser == null)
        {
            throw new UnauthorizedException("Authentication required");
        }

        if (currentUser.role() != Role.CUSTOMER) {
            throw new ForbiddenException("Only customers can access their own shipment list");
        }

        return client.listCustomerShipments(currentUser.id()).stream()
            .filter(shipment -> Objects.equals(shipment.customerId(), currentUser.id()))
            .toList();
    }

    @Override public List<ShipmentResponse> search(String query, String status)
    {
        return client.searchShipments(query, status);
    }

    @Override public List<DistributionCenterDto> listActiveCenters()
    {
        return client.listActiveCenters();
    }

    @Override public List<DistributionCenterDto> listAllCenters()
    {
        return client.listAllCenters();
    }

    @Override
    public ShipmentResponse recordMovement(
        String trackingNumber, RecordMovementRequest request) {
        return client.recordMovement(trackingNumber, request);
    }

    @Override
    public ShipmentResponse updateStatus(String trackingNumber, String status) {
        ShipmentResponse existing = client.getShipment(trackingNumber);

        if (!NEXT.getOrDefault(existing.status(), Set.of()).contains(status)) {
            throw new InvalidTransitionException(existing.status(), status);
        }

        var result = client.updateShipmentStatus(trackingNumber, status);
        var updated = result.shipment();
        var saved = result.savedStatusChange();

        if (updated.customerId() != null) {
            try {
                publisher.publishStatusChanged(ShipmentStatusChangedEvent.create(
                    Instant.parse(saved.getOccurredAt()),
                    saved.getTrackingEventId(),
                    saved.getShipmentId(),
                    updated.trackingNumber(),
                    updated.customerId(),
                    saved.getOldStatus().toUpperCase(Locale.ROOT).replace(' ', '_'),
                    updated.status().toUpperCase(Locale.ROOT).replace(' ', '_')
                ));
            } catch (RuntimeException exception) {
                log.error("Status saved but publication failed", exception);
            }
        }

        return updated;
    }

    private static void enforceReadAccess(
        ShipmentResponse shipment, CurrentUser currentUser) {
        if (currentUser.role() == Role.CUSTOMER &&
            !Objects.equals(shipment.customerId(), currentUser.id())) {
            //404 instead of 403: a customer can't tell "not yours" form "doesn't exist"
            throw new ShipmentNotFoundException(shipment.trackingNumber());
        }
    }

    @Override
    public DistributionCenterDto setCenterActive(int centerId, boolean active)
    {
        //rules live in C#, the controller checks the role is admin
        return client.setCenterActive(centerId, active);
    }
}