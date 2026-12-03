package via.sep3.parceltracking;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_SHIPMENT_TESTS", matches = "true")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "grpc.server.host=${TEST_GRPC_HOST:127.0.0.1}",
        "grpc.server.port=${TEST_GRPC_PORT:5188}"
})
class ShipmentIntegrationTest {

    @LocalServerPort
    private int port;

    private final HttpClient client = HttpClient.newHttpClient();
    private final JsonMapper mapper = new JsonMapper();
    private String employeeToken;

    @BeforeEach
    void authenticateEmployee() throws Exception {
        String password = System.getenv("DemoAccounts__EmployeePassword");
        assertNotNull(password, "Set DemoAccounts__EmployeePassword to run ShipmentIntegrationTest");
        HttpRequest login = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + "/api/auth/login"))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(
                        "{\"email\":\"employee.demo@example.invalid\",\"password\":\"" + password + "\"}"))
                .build();
        HttpResponse<String> response = client.send(login, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), response.body());
        employeeToken = mapper.readTree(response.body()).get("token").asString();
    }

    @AfterEach
    void closeClient() {
        client.close();
    }

    @Test
    void createsAndFindsShipment() throws Exception {
        HttpResponse<String> response = request("POST", "", """
                {"sender":"  S02 test sender  ","recipient":"  S02 test recipient  "}
                """);

        assertEquals(201, response.statusCode(), response.body());
        JsonNode shipment = mapper.readTree(response.body());
        String number = shipment.get("trackingNumber").asString();
        assertTrue(number.matches("[a-f0-9]{32}"));
        assertEquals("S02 test sender", shipment.get("sender").asString());
        assertEquals("S02 test recipient", shipment.get("recipient").asString());
        assertEquals("Registered", shipment.get("status").asString());
        assertDoesNotThrow(() -> OffsetDateTime.parse(shipment.get("createdAt").asString()));
        assertEquals("/api/shipments/" + number, response.headers().firstValue("Location").orElseThrow());

        HttpResponse<String> found = request("GET", "/" + number, "");
        assertEquals(200, found.statusCode(), found.body());
        assertEquals(shipment, mapper.readTree(found.body()));
    }

    @Test
    void createsDifferentTrackingNumbers() throws Exception {
        assertNotEquals(createShipment(), createShipment());
    }

    @Test
    void updatesThroughAllStatuses() throws Exception {
        String number = createShipment();

        for (String status : new String[]{"In Transit", "Out for Delivery", "Delivered"}) {
            HttpResponse<String> response = update(number, status);
            assertEquals(200, response.statusCode(), response.body());
            assertEquals(number, mapper.readTree(response.body()).get("trackingNumber").asString());
            assertEquals(status, mapper.readTree(response.body()).get("status").asString());
            assertSavedStatus(number, status);
        }

        assertProblem(update(number, "In Transit"), 409);
        assertSavedStatus(number, "Delivered");
    }

    @Test
    void rejectsInvalidShipmentData() throws Exception {
        for (String body : new String[]{
                "{\"sender\":\" \",\"recipient\":\"S02 test recipient\"}",
                "{\"sender\":\"S02 test sender\",\"recipient\":\"\"}",
                "{}", "{", ""
        }) {
            assertProblem(request("POST", "", body), 400);
        }
    }

    @Test
    void returnsNotFoundForUnknownShipment() throws Exception {
        String number = UUID.randomUUID().toString().replace("-", "");
        assertProblem(request("GET", "/" + number, ""), 404);
        assertProblem(update(number, "In Transit"), 404);
    }

    @Test
    void rejectsInvalidTransitionsWithoutChangingShipment() throws Exception {
        String number = createShipment();

        for (String status : new String[]{"Registered", "Delivered", "Unknown"}) {
            assertProblem(update(number, status), 409);
            assertSavedStatus(number, "Registered");
        }
    }

    @Test
    void rejectsBlankStatusWithoutChangingShipment() throws Exception {
        String number = createShipment();
        assertProblem(update(number, " "), 400);
        assertSavedStatus(number, "Registered");
    }

    private String createShipment() throws Exception {
        HttpResponse<String> response = request("POST", "", """
                {"sender":"S02 test sender","recipient":"S02 test recipient"}
                """);
        assertEquals(201, response.statusCode(), response.body());
        return mapper.readTree(response.body()).get("trackingNumber").asString();
    }

    private HttpResponse<String> update(String number, String status) throws Exception {
        return request("PATCH", "/" + number + "/status", "{\"status\":\"" + status + "\"}");
    }

    private void assertSavedStatus(String number, String status) throws Exception {
        HttpResponse<String> response = request("GET", "/" + number, "");
        assertEquals(200, response.statusCode(), response.body());
        assertEquals(status, mapper.readTree(response.body()).get("status").asString());
    }

    private void assertProblem(HttpResponse<String> response, int status) {
        assertEquals(status, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("")
                .startsWith("application/problem+json"));
        assertEquals(status, mapper.readTree(response.body()).get("status").asInt());
    }

    private HttpResponse<String> request(String method, String path, String body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + "/api/shipments" + path))
                .timeout(Duration.ofSeconds(15))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + employeeToken)
                .method(method, HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(request, HttpResponse.BodyHandlers.ofString());
    }
}