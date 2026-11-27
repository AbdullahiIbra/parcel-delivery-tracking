package via.sep3.parceltracking;

import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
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
    void returns502WhenGrpcTimesOutAndWhenServerStops() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpRequest request = HttpRequest.newBuilder()
                    .uri(URI.create("http://127.0.0.1:" + port + "/api/shipments/s02-timeout"))
                    .timeout(Duration.ofSeconds(15))
                    .GET().build();

            long start = System.nanoTime();
            HttpResponse<String> timeout = client.send(request, HttpResponse.BodyHandlers.ofString());
            long elapsedMs = TimeUnit.NANOSECONDS.toMillis(System.nanoTime() - start);

            assertTrue(requestReceived.get(), "The test gRPC server must receive the request");
            assertProblem(timeout, "DEADLINE_EXCEEDED");
            assertTrue(elapsedMs >= 4000 && elapsedMs < 12000, "Elapsed time: " + elapsedMs + " ms");

            server.shutdownNow();
            assertTrue(server.awaitTermination(5, TimeUnit.SECONDS));
            HttpResponse<String> unavailable = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertProblem(unavailable, "UNAVAILABLE");
        }
    }

    private void assertProblem(HttpResponse<String> response, String code) {
        assertEquals(502, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("")
                .startsWith("application/problem+json"));
        JsonNode problem = new JsonMapper().readTree(response.body());
        assertEquals(502, problem.get("status").asInt());
        assertEquals("Data server unavailable: " + code, problem.get("detail").asString());
    }
}
