package via.sep3.parceltracking;

import account.AccountResponse;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import session.SessionResponse;
import session.SessionServiceGrpc;
import session.SessionTokenRequest;
import shipment.ContactDetails;
import shipment.GetShipmentRequest;
import shipment.ListCustomerShipmentsRequest;
import shipment.SearchShipmentsRequest;
import shipment.ShipmentListResponse;
import shipment.ShipmentResponse;
import shipment.ShipmentServiceGrpc;
import shipment.StatusHistoryEntry;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ShipmentTrackingIntegrationTest {

    private static Server server;

    private static final ShipmentResponse CUST1_SHIPMENT_NEW = ShipmentResponse.newBuilder()
            .setTrackingNumber("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa")
            .setSender("Nordic Warehouse")
            .setRecipient("Alice Customer")
            .setStatus("In Transit")
            .setCreatedAt("2026-12-04T11:00:00Z")
            .setCustomerId(101)
            .setSenderContact(ContactDetails.newBuilder()
                    .setStreetAddress("Havnegade 10")
                    .setPostalCode("7100")
                    .setCity("Vejle")
                    .setCountry("Denmark")
                    .setEmail("warehouse@example.com")
                    .setPhoneNumber("+4511223344")
                    .build())
            .setRecipientContact(ContactDetails.newBuilder()
                    .setStreetAddress("Banegårdspladsen 4")
                    .setPostalCode("8700")
                    .setCity("Horsens")
                    .setCountry("Denmark")
                    .build())
            .setParcelDescription("Books")
            .setWeight(1.75)
            .setLengthCm(30.0)
            .setWidthCm(20.0)
            .setHeightCm(10.0)
            .addHistory(StatusHistoryEntry.newBuilder()
                    .setStatus("Registered")
                    .setTimestamp("2026-12-04T11:00:00Z"))
            .addHistory(StatusHistoryEntry.newBuilder()
                    .setStatus("In Transit")
                    .setTimestamp("2026-12-04T13:30:00Z"))
            .build();

    private static final ShipmentResponse CUST1_SHIPMENT_OLD = ShipmentResponse.newBuilder()
            .setTrackingNumber("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb")
            .setSender("Vejle Coffee")
            .setRecipient("Alice Customer")
            .setStatus("Registered")
            .setCreatedAt("2026-12-04T09:00:00Z")
            .setCustomerId(101)
            .setParcelDescription("Coffee beans")
            .addHistory(StatusHistoryEntry.newBuilder()
                    .setStatus("Registered")
                    .setTimestamp("2026-12-04T09:00:00Z"))
            .build();

    private static final ShipmentResponse CUST2_SHIPMENT = ShipmentResponse.newBuilder()
            .setTrackingNumber("cccccccccccccccccccccccccccccccc")
            .setSender("Aarhus Electronics")
            .setRecipient("Bob Customer")
            .setStatus("Delivered")
            .setCreatedAt("2026-12-04T10:00:00Z")
            .setCustomerId(102)
            .setParcelDescription("Headphones")
            .addHistory(StatusHistoryEntry.newBuilder()
                    .setStatus("Registered")
                    .setTimestamp("2026-12-04T10:00:00Z"))
            .addHistory(StatusHistoryEntry.newBuilder()
                    .setStatus("Delivered")
                    .setTimestamp("2026-12-04T15:00:00Z"))
            .build();

    private static final ShipmentResponse UNLINKED_SHIPMENT = ShipmentResponse.newBuilder()
            .setTrackingNumber("dddddddddddddddddddddddddddddddd")
            .setSender("Walk-in Sender")
            .setRecipient("Guest Recipient")
            .setStatus("Registered")
            .setCreatedAt("2026-12-04T08:00:00Z")
            .addHistory(StatusHistoryEntry.newBuilder()
                    .setStatus("Registered")
                    .setTimestamp("2026-12-04T08:00:00Z"))
            .build();

    private static final List<ShipmentResponse> ALL_SHIPMENTS = List.of(
            CUST1_SHIPMENT_NEW, CUST2_SHIPMENT, CUST1_SHIPMENT_OLD, UNLINKED_SHIPMENT);

    private static final Map<String, AccountResponse> TOKENS = Map.of(
            "cust-101", AccountResponse.newBuilder().setId(101).setFullName("Alice Customer").setEmail("alice@example.com").setRole("Customer").build(),
            "cust-102", AccountResponse.newBuilder().setId(102).setFullName("Bob Customer").setEmail("bob@example.com").setRole("Customer").build(),
            "cust-103", AccountResponse.newBuilder().setId(103).setFullName("Empty Customer").setEmail("empty@example.com").setRole("Customer").build(),
            "emp-1", AccountResponse.newBuilder().setId(2).setFullName("Demo Employee").setEmail("emp@example.com").setRole("Employee").build(),
            "admin-1", AccountResponse.newBuilder().setId(1).setFullName("Demo Admin").setEmail("admin@example.com").setRole("Administrator").build()
    );

    @LocalServerPort
    private int port;

    private final JsonMapper mapper = new JsonMapper();

    @DynamicPropertySource
    static void startGrpcServer(DynamicPropertyRegistry properties) throws IOException {
        server = ServerBuilder.forPort(0)
                .addService(new SessionServiceGrpc.SessionServiceImplBase() {
                    @Override
                    public void validateSession(SessionTokenRequest request, StreamObserver<SessionResponse> response) {
                        AccountResponse account = TOKENS.get(request.getToken());
                        if (account == null) {
                            response.onError(Status.UNAUTHENTICATED.asRuntimeException());
                            return;
                        }
                        response.onNext(SessionResponse.newBuilder()
                                .setExpiresAt("2099-01-01T00:00:00Z")
                                .setAccount(account)
                                .build());
                        response.onCompleted();
                    }
                })
                .addService(new ShipmentServiceGrpc.ShipmentServiceImplBase() {
                    @Override
                    public void getShipment(GetShipmentRequest request, StreamObserver<ShipmentResponse> response) {
                        if ("trigger-unavailable".equals(request.getTrackingNumber())) {
                            response.onError(Status.UNAVAILABLE.withDescription("DB down").asRuntimeException());
                            return;
                        }
                        ALL_SHIPMENTS.stream()
                                .filter(s -> s.getTrackingNumber().equals(request.getTrackingNumber()))
                                .findFirst()
                                .ifPresentOrElse(s -> {
                                    response.onNext(s);
                                    response.onCompleted();
                                }, () -> response.onError(Status.NOT_FOUND
                                        .withDescription("Shipment not found").asRuntimeException()));
                    }

                    @Override
                    public void listCustomerShipments(ListCustomerShipmentsRequest request,
                                                      StreamObserver<ShipmentListResponse> response) {
                        ShipmentListResponse.Builder builder = ShipmentListResponse.newBuilder();
                        ALL_SHIPMENTS.stream()
                                .filter(s -> s.hasCustomerId() && s.getCustomerId() == request.getCustomerId())
                                .forEach(builder::addShipments);
                        response.onNext(builder.build());
                        response.onCompleted();
                    }

                    @Override
                    public void searchShipments(SearchShipmentsRequest request,
                                                StreamObserver<ShipmentListResponse> response) {
                        String statusFilter = request.getStatus().trim();
                        if (!statusFilter.isEmpty() &&
                                !List.of("Registered", "In Transit", "Out for Delivery", "Delivered").contains(statusFilter)) {
                            response.onError(Status.INVALID_ARGUMENT
                                    .withDescription("Unknown shipment status").asRuntimeException());
                            return;
                        }
                        String term = request.getQuery().trim().toLowerCase();
                        ShipmentListResponse.Builder builder = ShipmentListResponse.newBuilder();
                        ALL_SHIPMENTS.stream()
                                .filter(s -> statusFilter.isEmpty() || s.getStatus().equals(statusFilter))
                                .filter(s -> term.isEmpty()
                                        || s.getTrackingNumber().toLowerCase().contains(term)
                                        || s.getSender().toLowerCase().contains(term)
                                        || s.getRecipient().toLowerCase().contains(term)
                                        || s.getParcelDescription().toLowerCase().contains(term))
                                .forEach(builder::addShipments);
                        response.onNext(builder.build());
                        response.onCompleted();
                    }
                })
                .build()
                .start();

        properties.add("grpc.server.host", () -> "127.0.0.1");
        properties.add("grpc.server.port", server::getPort);
    }

    @AfterAll
    static void stopGrpcServer() throws InterruptedException {
        if (server != null) {
            server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    @Test
    void customerMyShipmentsReturnsOnlyOwnedShipmentsAndEmptyListWhenNone() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> aliceResp = get(client, "/api/shipments/my", "cust-101");
            assertEquals(200, aliceResp.statusCode(), aliceResp.body());
            JsonNode aliceList = mapper.readTree(aliceResp.body());
            assertEquals(2, aliceList.size());
            assertEquals("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", aliceList.get(0).get("trackingNumber").asString());
            assertEquals("bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb", aliceList.get(1).get("trackingNumber").asString());
            assertEquals(2, aliceList.get(0).get("history").size());
            assertEquals("Registered", aliceList.get(0).get("history").get(0).get("status").asString());
            assertEquals("In Transit", aliceList.get(0).get("history").get(1).get("status").asString());

            // Customer with no shipments gets empty JSON array
            HttpResponse<String> emptyResp = get(client, "/api/shipments/my", "cust-103");
            assertEquals(200, emptyResp.statusCode(), emptyResp.body());
            assertEquals(0, mapper.readTree(emptyResp.body()).size());

            // Employee & Admin are rejected on customer-only /my endpoint
            assertEquals(403, get(client, "/api/shipments/my", "emp-1").statusCode());
            assertEquals(403, get(client, "/api/shipments/my", "admin-1").statusCode());
            assertEquals(401, get(client, "/api/shipments/my", null).statusCode());
        }
    }

    @Test
    void customerTrackingAndHistoryEnforceOwnershipChecks() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            // Owned shipment succeeds with full parcel details and ordered history
            HttpResponse<String> own = get(client, "/api/shipments/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", "cust-101");
            assertEquals(200, own.statusCode(), own.body());
            JsonNode body = mapper.readTree(own.body());
            assertEquals("Books", body.get("parcelDescription").asString());
            assertEquals(1.75, body.get("weight").asDouble(), 0.001);
            assertEquals("Vejle", body.get("senderContact").get("city").asString());
            assertEquals("Horsens", body.get("recipientContact").get("city").asString());
            assertEquals("Registered", body.get("history").get(0).get("status").asString());
            assertEquals("In Transit", body.get("history").get(1).get("status").asString());

            // Owned history endpoint succeeds
            HttpResponse<String> ownHistory = get(client, "/api/shipments/aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa/history", "cust-101");
            assertEquals(200, ownHistory.statusCode(), ownHistory.body());
            assertEquals(2, mapper.readTree(ownHistory.body()).size());

            // Another customer's shipment and unlinked shipment now look like "not found"
            assertEquals(404, get(client, "/api/shipments/cccccccccccccccccccccccccccccccc", "cust-101").statusCode());
            assertEquals(404, get(client, "/api/shipments/cccccccccccccccccccccccccccccccc/history", "cust-101").statusCode());
            assertEquals(404, get(client, "/api/shipments/dddddddddddddddddddddddddddddddd", "cust-101").statusCode());

            // Unknown tracking number returns 404
            assertEquals(404, get(client, "/api/shipments/does-not-exist", "cust-101").statusCode());
            assertEquals(404, get(client, "/api/shipments/does-not-exist/history", "cust-101").statusCode());
        }
    }

    @Test
    void employeeAndAdminCanLookupFilterAndReadAnyShipmentDetails() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            // Employee gets all shipments
            HttpResponse<String> all = get(client, "/api/shipments", "emp-1");
            assertEquals(200, all.statusCode(), all.body());
            assertEquals(4, mapper.readTree(all.body()).size());

            // Employee filters by query + status
            HttpResponse<String> filtered = get(client, "/api/shipments?query=Books&status=In%20Transit", "emp-1");
            assertEquals(200, filtered.statusCode(), filtered.body());
            JsonNode matches = mapper.readTree(filtered.body());
            assertEquals(1, matches.size());
            assertEquals("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", matches.get(0).get("trackingNumber").asString());

            // Invalid status filter maps gRPC INVALID_ARGUMENT -> 400
            assertEquals(400, get(client, "/api/shipments?status=Bogus", "emp-1").statusCode());

            // Employee & Admin can inspect unlinked or any customer's shipment
            assertEquals(200, get(client, "/api/shipments/dddddddddddddddddddddddddddddddd", "emp-1").statusCode());
            assertEquals(200, get(client, "/api/shipments/cccccccccccccccccccccccccccccccc", "admin-1").statusCode());
            assertEquals(200, get(client, "/api/shipments", "admin-1").statusCode());

            // Customer cannot call employee lookup endpoint
            assertEquals(403, get(client, "/api/shipments", "cust-101").statusCode());

            // Downstream gRPC UNAVAILABLE maps to 502
            assertEquals(502, get(client, "/api/shipments/trigger-unavailable", "emp-1").statusCode());
        }
    }

    private HttpResponse<String> get(HttpClient client, String path, String token) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10))
                .GET();
        if (token != null) {
            builder.header("Authorization", "Bearer " + token);
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }
}