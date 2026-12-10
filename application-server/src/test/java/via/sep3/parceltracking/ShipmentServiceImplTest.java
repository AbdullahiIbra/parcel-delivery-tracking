package via.sep3.parceltracking;

import org.junit.jupiter.api.Test;
import via.sep3.parceltracking.client.GrpcShipmentDataClient;
import via.sep3.parceltracking.dto.ShipmentResponse;
import via.sep3.parceltracking.dto.StatusHistoryEntryDto;
import via.sep3.parceltracking.exception.ForbiddenException;
import via.sep3.parceltracking.exception.ShipmentNotFoundException;
import via.sep3.parceltracking.exception.UnauthorizedException;
import via.sep3.parceltracking.security.CurrentUser;
import via.sep3.parceltracking.security.Role;
import via.sep3.parceltracking.service.ShipmentServiceImpl;
import via.sep3.parceltracking.exception.InvalidTransitionException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ShipmentServiceImplTest {

    private static final CurrentUser CUSTOMER_10 = new CurrentUser(10, "Alice", "alice@example.com", Role.CUSTOMER);
    private static final CurrentUser CUSTOMER_20 = new CurrentUser(20, "Bob", "bob@example.com", Role.CUSTOMER);
    private static final CurrentUser EMPLOYEE = new CurrentUser(2, "Emp", "emp@example.com", Role.EMPLOYEE);
    private static final CurrentUser ADMIN = new CurrentUser(3, "Admin", "admin@example.com", Role.ADMINISTRATOR);

    private static ShipmentResponse sampleShipment(String trackingNumber, Integer customerId) {
        return new ShipmentResponse(
                trackingNumber,
                "Nordic Store",
                "Alice Jensen",
                "In Transit",
                "2026-12-04T10:00:00Z",
                customerId,
                null,
                null,
                "Electronics",
                2.5,
                30.0,
                20.0,
                15.0,
                null,
                List.of(
                        new StatusHistoryEntryDto("Registered", "2026-12-04T10:00:00Z", "Status Update", null),
                        new StatusHistoryEntryDto("In Transit", "2026-12-04T12:00:00Z", "Status Update", null)
                )
        );
    }

    @Test
    void customerCanReadOwnShipmentAndHistory() {
        GrpcShipmentDataClient client = mock(GrpcShipmentDataClient.class);
        ShipmentResponse owned = sampleShipment("tn-owned", 10);
        when(client.getShipment("tn-owned")).thenReturn(owned);

        ShipmentServiceImpl service = new ShipmentServiceImpl(client);

        assertEquals(owned, service.findById("tn-owned", CUSTOMER_10));
        assertEquals(2, service.findHistoryById("tn-owned", CUSTOMER_10).size());
    }

    @Test
    void customerCannotReadAnotherCustomersOrUnlinkedShipment() {
        GrpcShipmentDataClient client = mock(GrpcShipmentDataClient.class);
        when(client.getShipment("tn-other")).thenReturn(sampleShipment("tn-other", 20));
        when(client.getShipment("tn-unlinked")).thenReturn(sampleShipment("tn-unlinked", null));

        ShipmentServiceImpl service = new ShipmentServiceImpl(client);

        assertThrows(ShipmentNotFoundException.class, () -> service.findById("tn-other", CUSTOMER_10));
        assertThrows(ShipmentNotFoundException.class, () -> service.findHistoryById("tn-other", CUSTOMER_10));
        assertThrows(ShipmentNotFoundException.class, () -> service.findById("tn-unlinked", CUSTOMER_10));
        assertThrows(UnauthorizedException.class, () -> service.findById("tn-other", null));
    }

    @Test
    void employeeAndAdminCanReadAnyShipmentIncludingUnlinked() {
        GrpcShipmentDataClient client = mock(GrpcShipmentDataClient.class);
        ShipmentResponse unlinked = sampleShipment("tn-unlinked", null);
        when(client.getShipment("tn-unlinked")).thenReturn(unlinked);

        ShipmentServiceImpl service = new ShipmentServiceImpl(client);

        assertEquals(unlinked, service.findById("tn-unlinked", EMPLOYEE));
        assertEquals(unlinked, service.findById("tn-unlinked", ADMIN));
    }

    @Test
    void findMyShipmentsQueriesOnlyAuthenticatedCustomerAndFiltersDefenseInDepth() {
        GrpcShipmentDataClient client = mock(GrpcShipmentDataClient.class);
        ShipmentResponse owned = sampleShipment("tn-1", 10);
        ShipmentResponse leaked = sampleShipment("tn-2", 20);
        when(client.listCustomerShipments(10)).thenReturn(List.of(owned, leaked));

        ShipmentServiceImpl service = new ShipmentServiceImpl(client);
        List<ShipmentResponse> result = service.findMyShipments(CUSTOMER_10);

        assertEquals(List.of(owned), result);
        verify(client).listCustomerShipments(10);
        assertThrows(ForbiddenException.class, () -> service.findMyShipments(EMPLOYEE));
        assertThrows(UnauthorizedException.class, () -> service.findMyShipments(null));
    }

    @Test
    void searchForwardsQueryAndStatusToDataClient() {
        GrpcShipmentDataClient client = mock(GrpcShipmentDataClient.class);
        ShipmentResponse match = sampleShipment("tn-1", 10);
        when(client.searchShipments("Nordic", "In Transit")).thenReturn(List.of(match));

        ShipmentServiceImpl service = new ShipmentServiceImpl(client);

        assertEquals(List.of(match), service.search("Nordic", "In Transit"));
        verify(client).searchShipments("Nordic", "In Transit");
    }

    @Test
    void rejectsInvalidStatusTransition() {
        GrpcShipmentDataClient client = mock(GrpcShipmentDataClient.class);

        when(client.getShipment("tn-1"))
            .thenReturn(sampleShipment("tn-1", 10));

        ShipmentServiceImpl service = new ShipmentServiceImpl(client);

        assertThrows(InvalidTransitionException.class,
            () -> service.updateStatus("tn-1", "Delivered"));
        verify(client, never()).updateShipmentStatus(anyString(), anyString());
    }
}