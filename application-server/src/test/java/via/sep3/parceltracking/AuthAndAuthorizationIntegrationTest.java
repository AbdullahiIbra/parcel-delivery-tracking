package via.sep3.parceltracking;

import account.AccountResponse;
import account.AccountServiceGrpc;
import account.LoginRequest;
import account.RegisterCustomerRequest;
import io.grpc.Server;
import io.grpc.ServerBuilder;
import io.grpc.Status;
import io.grpc.stub.StreamObserver;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import session.CreateSessionRequest;
import session.RevokeSessionResponse;
import session.RevokeUserSessionsRequest;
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
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class AuthAndAuthorizationIntegrationTest {

    private record FakeUser(int id, String name, String email, String password, String role, boolean active) {}

    private static Server server;
    private static final Map<String, FakeUser> USERS_BY_EMAIL = new ConcurrentHashMap<>();
    private static final Map<Integer, FakeUser> USERS_BY_ID = new ConcurrentHashMap<>();
    private static final Map<String, Integer> SESSIONS = new ConcurrentHashMap<>();

    @LocalServerPort
    private int port;

    private final JsonMapper mapper = new JsonMapper();

    @DynamicPropertySource
    static void startInProcessGrpcServer(DynamicPropertyRegistry properties) throws IOException {
        seedUsers();
        server = ServerBuilder.forPort(0)
                .addService(new AccountServiceGrpc.AccountServiceImplBase() {
                    @Override
                    public void registerCustomer(RegisterCustomerRequest request,
                                                 StreamObserver<AccountResponse> response) {
                        String email = request.getEmail().trim().toLowerCase();
                        if (USERS_BY_EMAIL.containsKey(email)) {
                            response.onError(Status.ALREADY_EXISTS
                                    .withDescription("Email is already registered").asRuntimeException());
                            return;
                        }
                        int id = USERS_BY_ID.size() + 10;
                        FakeUser user = new FakeUser(id, request.getFullName().trim(), email,
                                request.getPassword(), "Customer", true);
                        USERS_BY_EMAIL.put(email, user);
                        USERS_BY_ID.put(id, user);
                        response.onNext(toProto(user));
                        response.onCompleted();
                    }

                    @Override
                    public void login(LoginRequest request, StreamObserver<AccountResponse> response) {
                        String email = request.getEmail().trim().toLowerCase();
                        FakeUser user = USERS_BY_EMAIL.get(email);
                        if (user == null || !user.active() || !user.password().equals(request.getPassword())) {
                            response.onError(Status.UNAUTHENTICATED
                                    .withDescription("Invalid email or password").asRuntimeException());
                            return;
                        }
                        response.onNext(toProto(user));
                        response.onCompleted();
                    }

                    @Override
                    public void findActiveCustomerByEmail(
                        account.CustomerLookupRequest request,
                        StreamObserver<AccountResponse> response) {

                        String email = request.getEmail().trim().toLowerCase();

                        if (!email.matches("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")) {
                            response.onError(Status.INVALID_ARGUMENT.asRuntimeException());
                            return;}

                        FakeUser user = USERS_BY_EMAIL.get(email);

                        if (user == null || !user.active() || !user.role().equals("Customer")) {
                            response.onError(Status.NOT_FOUND.asRuntimeException());
                            return;}

                        response.onNext(toProto(user));
                        response.onCompleted();
                    }
                })
                .addService(new SessionServiceGrpc.SessionServiceImplBase() {
                    @Override
                    public void createSession(CreateSessionRequest request,
                                              StreamObserver<SessionResponse> response) {
                        FakeUser user = USERS_BY_ID.get(request.getUserId());
                        if (user == null || !user.active()) {
                            response.onError(Status.UNAUTHENTICATED.asRuntimeException());
                            return;
                        }
                        String token = "tok-" + UUID.randomUUID();
                        SESSIONS.put(token, user.id());
                        response.onNext(SessionResponse.newBuilder()
                                .setToken(token)
                                .setExpiresAt("2099-01-01T00:00:00Z")
                                .setAccount(toProto(user))
                                .build());
                        response.onCompleted();
                    }

                    @Override
                    public void validateSession(SessionTokenRequest request,
                                                StreamObserver<SessionResponse> response) {
                        Integer userId = SESSIONS.get(request.getToken());
                        FakeUser user = userId == null ? null : USERS_BY_ID.get(userId);
                        if (user == null || !user.active()) {
                            response.onError(Status.UNAUTHENTICATED
                                    .withDescription("Invalid or expired session").asRuntimeException());
                            return;
                        }
                        response.onNext(SessionResponse.newBuilder()
                                .setExpiresAt("2099-01-01T00:00:00Z")
                                .setAccount(toProto(user))
                                .build());
                        response.onCompleted();
                    }

                    @Override
                    public void revokeSession(SessionTokenRequest request,
                                              StreamObserver<RevokeSessionResponse> response) {
                        int count = SESSIONS.remove(request.getToken()) != null ? 1 : 0;
                        response.onNext(RevokeSessionResponse.newBuilder().setRevokedCount(count).build());
                        response.onCompleted();
                    }

                    @Override
                    public void revokeUserSessions(RevokeUserSessionsRequest request,
                                                   StreamObserver<RevokeSessionResponse> response) {
                        int before = SESSIONS.size();
                        SESSIONS.entrySet().removeIf(e -> e.getValue().equals(request.getUserId()));
                        int count = before - SESSIONS.size();
                        response.onNext(RevokeSessionResponse.newBuilder().setRevokedCount(count).build());
                        response.onCompleted();
                    }
                })
                .addService(new ShipmentServiceGrpc.ShipmentServiceImplBase() {
                    @Override
                    public void getShipment(GetShipmentRequest request,
                                            StreamObserver<ShipmentResponse> response) {
                        response.onError(Status.NOT_FOUND
                                .withDescription("Shipment not found").asRuntimeException());
                    }
                })
                .build()
                .start();

        properties.add("grpc.server.host", () -> "127.0.0.1");
        properties.add("grpc.server.port", server::getPort);
    }

    private static void seedUsers() {
        USERS_BY_EMAIL.clear();
        USERS_BY_ID.clear();
        SESSIONS.clear();
        addSeed(new FakeUser(1, "Demo Customer", "customer@example.com", "cust-pass", "Customer", true));
        addSeed(new FakeUser(2, "Demo Employee", "employee@example.com", "emp-pass", "Employee", true));
        addSeed(new FakeUser(3, "Demo Admin", "admin@example.com", "admin-pass", "Administrator", true));
        addSeed(new FakeUser(4, "Disabled User", "disabled@example.com", "disabled-pass", "Customer", false));
    }

    private static void addSeed(FakeUser user) {
        USERS_BY_EMAIL.put(user.email(), user);
        USERS_BY_ID.put(user.id(), user);
    }

    private static AccountResponse toProto(FakeUser user) {
        return AccountResponse.newBuilder()
                .setId(user.id())
                .setFullName(user.name())
                .setEmail(user.email())
                .setRole(user.role())
                .build();
    }

    @BeforeEach
    void resetState() {
        seedUsers();
    }

    @AfterAll
    static void tearDown() throws InterruptedException {
        if (server != null) {
            server.shutdownNow().awaitTermination(5, TimeUnit.SECONDS);
        }
    }

    @Test
    void invalidCredentialsUnknownEmailAndDeactivatedAccountsReturn401() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            assertProblem(postJson(client, "/api/auth/login", null,
                    "{\"email\":\"customer@example.com\",\"password\":\"wrong\"}"), 401);
            assertProblem(postJson(client, "/api/auth/login", null,
                    "{\"email\":\"nobody@example.com\",\"password\":\"cust-pass\"}"), 401);
            assertProblem(postJson(client, "/api/auth/login", null,
                    "{\"email\":\"disabled@example.com\",\"password\":\"disabled-pass\"}"), 401);
            assertProblem(postJson(client, "/api/auth/login", null,
                    "{\"email\":\" \",\"password\":\"cust-pass\"}"), 400);
        }
    }

    @Test
    void protectedEndpointsRejectMissingMalformedAndForgedTokens() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            assertProblem(send(client, "GET", "/api/auth/me", null, null), 401);
            assertProblem(send(client, "POST", "/api/auth/logout", null, ""), 401);
            assertProblem(send(client, "POST", "/api/shipments", null, "{\"sender\":\"A\",\"recipient\":\"B\"}"), 401);
            assertProblem(send(client, "GET", "/api/shipments/abc123", null, null), 401);
            assertProblem(send(client, "PATCH", "/api/shipments/abc123/status", null, "{\"status\":\"In Transit\"}"), 401);
            assertProblem(send(client, "DELETE", "/api/admin/users/1/sessions", null, null), 401);

            // Forged random bearer token is rejected
            assertProblem(send(client, "GET", "/api/auth/me", "Bearer forged-random-token", null), 401);
            assertProblem(send(client, "POST", "/api/shipments", "Basic ZmFrZTpmYWtl", "{}"), 401);
        }
    }

    @Test
    void loginLogoutRevokesAccessImmediatelyAndNeverLeaksPassword() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> login = postJson(client, "/api/auth/login", null,
                    "{\"email\":\"employee@example.com\",\"password\":\"emp-pass\"}");
            assertEquals(200, login.statusCode(), login.body());
            assertFalse(login.body().contains("emp-pass"), "Response must never include password");

            JsonNode body = mapper.readTree(login.body());
            String token = body.get("token").asString();
            assertFalse(token.isBlank());
            assertEquals("Employee", body.get("account").get("role").asString());

            // Valid session accesses /api/auth/me
            HttpResponse<String> me = send(client, "GET", "/api/auth/me", "Bearer " + token, null);
            assertEquals(200, me.statusCode(), me.body());
            assertEquals("employee@example.com", mapper.readTree(me.body()).get("email").asString());

            // Logout revokes session
            HttpResponse<String> logout = send(client, "POST", "/api/auth/logout", "Bearer " + token, "");
            assertEquals(204, logout.statusCode(), logout.body());

            // Immediate reuse of revoked token fails with 401
            assertProblem(send(client, "GET", "/api/auth/me", "Bearer " + token, null), 401);
            assertProblem(send(client, "POST", "/api/shipments", "Bearer " + token, "{}"), 401);
        }
    }

    @Test
    void roleGuardsEnforcePermissionsAndBlockPrivilegeForgery() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            String customerToken = loginAndGetToken(client, "customer@example.com", "cust-pass");
            String employeeToken = loginAndGetToken(client, "employee@example.com", "emp-pass");
            String adminToken = loginAndGetToken(client, "admin@example.com", "admin-pass");

            // Customer cannot escalate privileges even with forged role/user headers
            HttpRequest forgedShipmentCreate = HttpRequest.newBuilder()
                    .uri(URI.create("http://127.0.0.1:" + port + "/api/shipments"))
                    .timeout(Duration.ofSeconds(10))
                    .header("Authorization", "Bearer " + customerToken)
                    .header("Content-Type", "application/json")
                    .header("X-User-Role", "Employee")
                    .header("X-Role", "Administrator")
                    .header("X-User-Id", "2")
                    .POST(HttpRequest.BodyPublishers.ofString("{\"sender\":\"A\",\"recipient\":\"B\"}"))
                    .build();
            assertProblem(client.send(forgedShipmentCreate, HttpResponse.BodyHandlers.ofString()), 403);

            // Role mismatch matrix
            assertProblem(send(client, "GET", "/api/customers/lookup?email=customer@example.com",
                "Bearer " + customerToken, null), 403);
            assertProblem(send(client, "PATCH", "/api/shipments/abc/status", "Bearer " + customerToken,
                    "{\"status\":\"In Transit\"}"), 403);
            assertProblem(send(client, "DELETE", "/api/admin/users/1/sessions", "Bearer " + customerToken, null), 403);
            assertProblem(send(client, "DELETE", "/api/admin/users/1/sessions", "Bearer " + employeeToken, null), 403);
            assertProblem(send(client, "POST", "/api/shipments", "Bearer " + adminToken,
                    "{\"sender\":\"A\",\"recipient\":\"B\"}"), 403);
            assertProblem(send(client, "PATCH", "/api/shipments/abc/status", "Bearer " + adminToken,
                    "{\"status\":\"In Transit\"}"), 403);

            // Allowed roles pass auth + role guards and reach controllers
            assertEquals(400, send(client, "POST", "/api/shipments", "Bearer " + employeeToken, "{}").statusCode());
            assertEquals(400, send(client, "PATCH", "/api/shipments/abc/status", "Bearer " + employeeToken, "{}").statusCode());
            assertEquals(404, send(client, "GET", "/api/shipments/missing", "Bearer " + customerToken, null).statusCode());
            assertEquals(404, send(client, "GET", "/api/shipments/missing", "Bearer " + employeeToken, null).statusCode());
            assertEquals(404, send(client, "GET", "/api/shipments/missing", "Bearer " + adminToken, null).statusCode());

            // Admin revokes customer's sessions -> customer token immediately returns 401
            HttpResponse<String> revoke = send(client, "DELETE", "/api/admin/users/1/sessions",
                    "Bearer " + adminToken, null);
            assertEquals(204, revoke.statusCode(), revoke.body());
            assertProblem(send(client, "GET", "/api/auth/me", "Bearer " + customerToken, null), 401);
        }
    }

    @Test
    void customerLookupReturns200404And400() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            String token = loginAndGetToken(client, "employee@example.com", "emp-pass");
            String auth = "Bearer " + token;

            // 200 - Active customer found
            HttpResponse<String> found = send(client, "GET",
                "/api/customers/lookup?email=customer@example.com", auth, null);

            assertEquals(200, found.statusCode(), found.body());
            JsonNode customer = mapper.readTree(found.body());
            assertEquals(1, customer.get("id").asInt());
            assertEquals("Demo Customer", customer.get("fullName").asString());
            assertEquals("customer@example.com", customer.get("email").asString());

            // 404 - Customer not found
            assertProblem(send(client, "GET",
                "/api/customers/lookup?email=unknown@example.com", auth, null), 404);

            // 400 - Invalid email
            assertProblem(send(client, "GET",
                "/api/customers/lookup?email=invalid-email", auth, null), 400);}
    }

    @Test
    void registrationRemainsPublicWithoutToken() throws Exception {
        try (HttpClient client = HttpClient.newHttpClient()) {
            HttpResponse<String> response = postJson(client, "/api/accounts", null,
                    "{\"fullName\":\"New Customer\",\"email\":\"new@example.com\",\"password\":\"Pass123\"}");
            assertEquals(201, response.statusCode(), response.body());
            assertEquals("Customer", mapper.readTree(response.body()).get("role").asString());
        }
    }

    private String loginAndGetToken(HttpClient client, String email, String password) throws Exception {
        HttpResponse<String> response = postJson(client, "/api/auth/login", null,
                "{\"email\":\"" + email + "\",\"password\":\"" + password + "\"}");
        assertEquals(200, response.statusCode(), response.body());
        return mapper.readTree(response.body()).get("token").asString();
    }

    private HttpResponse<String> postJson(HttpClient client, String path, String authHeader, String json) throws Exception {
        return send(client, "POST", path, authHeader, json);
    }

    private HttpResponse<String> send(HttpClient client, String method, String path,
                                      String authHeader, String body) throws Exception {
        HttpRequest.Builder builder = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:" + port + path))
                .timeout(Duration.ofSeconds(10));
        if (authHeader != null) {
            builder.header("Authorization", authHeader);
        }
        if (body != null) {
            builder.header("Content-Type", "application/json");
            builder.method(method, HttpRequest.BodyPublishers.ofString(body));
        } else {
            builder.method(method, HttpRequest.BodyPublishers.noBody());
        }
        return client.send(builder.build(), HttpResponse.BodyHandlers.ofString());
    }

    private void assertProblem(HttpResponse<String> response, int expectedStatus) {
        assertEquals(expectedStatus, response.statusCode(), response.body());
        assertTrue(response.headers().firstValue("Content-Type").orElse("")
                .startsWith("application/problem+json"), response.body());
        assertEquals(expectedStatus, mapper.readTree(response.body()).get("status").asInt());
    }
}