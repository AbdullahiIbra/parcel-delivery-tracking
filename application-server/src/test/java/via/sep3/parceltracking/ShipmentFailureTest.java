package via.sep3.parceltracking;

import account.AccountResponse;
import io.grpc.Server;
import io.grpc.ServerBuilder;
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
import shipment.GetShipmentRequest;
import shipment.ShipmentResponse;
import shipment.ShipmentServiceGrpc;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ShipmentFailureTest {

    private static Server server;
    private static final AtomicBoolean requestReceived = new AtomicBoolean();

    @LocalServerPort
    private int port;

    @DynamicPropertySource
    static void grpcProperties(DynamicPropertyRegistry properties) throws IOException {
        server = ServerBuilder.forPort(0)
                .addService(new SessionServiceGrpc.SessionServiceImplBase() {
                    @Override
                    public void validateSession(SessionTokenRequest request,
                                                StreamObserver<SessionResponse> response) {
                        response.onNext(SessionResponse.newBuilder()
                                .setExpiresAt("2099-01-01T00:00:00Z")
                                .setAccount(AccountResponse.newBuilder()
                                        .setId(1)
                                        .setFullName("Test Employee")
                                        .setEmail("employee@example.com")
                                        .setRole("Employee")
                                        .build())
                                .build());
                        response.onCompleted();
                    }
                })
                .addService(new ShipmentServiceGrpc.ShipmentServiceImplBase() {
                    @Override
                    public void getShipment(GetShipmentRequest request,
                                            StreamObserver<ShipmentResponse> response) {
                        // Leave the call open so the real client deadline expires
                        requestReceived.set(true);
                    }
                }).build().start();
        properties.add("grpc.server.host", () -> "127.0.0.1");
        properties.add("grpc.server.port", server::getPort);
    }

    @AfterAll
    static void stopServer() throws InterruptedException {
        if (server != null) {
            server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    @Test
    void returns502OnTimeoutAndFailsClosedWhenServerStops() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest shipmentRequest = HttpRequest.newBuilder()
                    .uri(URI.create("http://127.0.0.1:" + port + "/api/shipments/s02-timeout"))
                    .header("Authorization", "Bearer valid-test-token")
                    .timeout(Duration.ofSeconds(15))
                    .GET().build();

            long start = System.nanoTime();
            HttpResponse<String> timeout = client.send(shipmentRequest, HttpResponse.BodyHandlers.ofString());
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

            assertTrue(requestReceived.get(), "The test gRPC server must receive the request");
            assertProblem(timeout, 502, "Data server unavailable: DEADLINE_EXCEEDED");
            assertTrue(elapsedMs >= 4000 && elapsedMs < 12000, "Elapsed time: " + elapsedMs + " ms");

            server.shutdownNow();
            assertTrue(server.awaitTermination(5, TimeUnit.SECONDS));

            // Protected endpoint must fail closed with 503 when auth data server is unavailable (D2)
            HttpResponse<String> failClosed = client.send(shipmentRequest, HttpResponse.BodyHandlers.ofString());
            assertProblem(failClosed, 503, "Authentication service unavailable");

            // Public endpoint still maps downstream gRPC UNAVAILABLE to 502
            HttpRequest loginRequest = HttpRequest.newBuilder()
                    .uri(URI.create("http://127.0.0.1:" + port + "/api/auth/login"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofSeconds(15))
                    .POST(HttpRequest.BodyPublishers.ofString("{\"email\":\"a@b.com\",\"password\":\"pw\"}"))
                    .build();
            HttpResponse<String> unavailable = client.send(loginRequest, HttpResponse.BodyHandlers.ofString());
            assertProblem(unavailable, 502, "Data server unavailable: UNAVAILABLE");
        }
    }

    private void assertProblem(HttpResponse<String> response, int expectedStatus, String expectedDetail) {
        assertEquals(expectedStatus, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("")
                .startsWith("application/problem+json"));
        JsonNode problem = new JsonMapper().readTree(response.body());
        assertEquals(expectedStatus, problem.get("status").asInt());
        assertEquals(expectedDetail, problem.get("detail").asString());
    }
}