# Authentication and notification decisions

**Sprint:** 2

**Related diagrams:**
[C2 Container](../architecture/C2_Container_Diagram.svg),
[C3 Application Server](../architecture/C3_Application_Server_Component_Diagram.svg),
[Shipment State Machine](../architecture/Shipment_State_Machine_Diagram.svg)

This document records how the system handles authentication (passwords, sessions,
roles, revocation) and notifications (RabbitMQ events). Each decision lists the
alternatives considered, the chosen option, which component is responsible, and
what the system guarantees when something fails.

## Responsibility overview

| Concern | Blazor frontend | Java application server | C# data server | RabbitMQ |
|---|---|---|---|---|
| Password hashing | Sends password over HTTPS | Forwards via `UserDataClient.verifyCredentials` | `PasswordHasher` in `UserGrpcService`, stores hash only | – |
| Sessions | `SessionAuthStateProvider` stores token, `ApiClient` attaches it | `SessionAuthFilter` + `AuthService.validateSession` | `SessionGrpcService` stores `UserSession` | – |
| Role checks | Hides pages/buttons (UX only) | `SessionAuthFilter.requireRole`, ownership checks in services | Trusts Java, no role checks | – |
| Revocation | Clears token on logout | `AuthService.logout`, `UserService` on deactivate | Deletes `UserSession` rows | – |
| Publishing events | – | `ShipmentService` → `IMessagePublisher` / `RabbitMqPublisher` after a successful save | Saves the status change | Exchange `shipment.events` |
| Consuming events | Shows notifications on `NotificationsPage` | `NotificationService` reads/marks as read | `NotificationEventListener` saves `Notification` | Queue `notifications.shipment-status` |

---

## Part A – Authentication

### D1. Password hashing

**Context.** Passwords must never be stored or logged in plain text. The team's
`account.proto` places credential checking in the data server.

**Alternatives.**
- Plain SHA-256: rejected, too fast and easy to brute-force.
- bcrypt in Java (Spring `BCryptPasswordEncoder`): rejected, conflicts with `account.proto`.
- bcrypt / PBKDF2 / Argon2id in C#.

**Decision.** Hash passwords in the C# data server with Argon2id, behind the
`PasswordHasher` interface (`Argon2PasswordHasher`), using the same approach as in DNP1.

**Responsibility.**
- `UserGrpcService` hashes on register and verifies on login.
- `AppUser` stores only the hash.
- Java calls `UserDataClient.verifyCredentials(email, password)`, which returns the user id and role or a failure. The hash never leaves C#.

**Failure guarantees.**
- A database leak exposes no plain-text passwords.
- Unknown email and wrong password return the same generic error, so attackers cannot discover which emails exist.
- Deactivated accounts (`AccountStatus`) cannot log in.
- Accepted risk: the plain password travels from Java to C# over gRPC without TLS (HTTP/2 over `http://`). The data server is only reachable by the Java server and is not exposed publicly, and gRPC request bodies are never logged. In a production deployment where the servers run on separate machines, TLS would be enabled on the gRPC channel.

### D2. Session strategy

**Context.** Every REST request must be linked to a logged-in user.

**Alternatives.**
- Stateless JWT: no database lookup, but hard to revoke.
- JWT access token + refresh token: revocable, but more moving parts.
- Opaque server-side session token stored in the database.

**Decision.** Opaque server-side sessions. On login, `AuthService` asks
`SessionGrpcService` to create a `UserSession` with a random token. The token is
returned in a `SessionDto`. The database stores a SHA-256 hash of the token, not
the token itself.

`expiresAt` is set to 8 hours after login (absolute timeout, roughly one work
shift). An idle timeout (e.g. 30 minutes of inactivity) was considered but
rejected, because it requires a database write on every request.

**Responsibility.**
- Blazor: `SessionAuthStateProvider` keeps the token, and `ApiClient` sends it in the `Authorization` header.
- Java: `SessionAuthFilter` calls `AuthService.validateSession`, which builds `CurrentUser`.
- C#: `SessionGrpcService` / `ISessionRepository` store and look up sessions.

**Failure guarantees.**
- A missing, unknown or expired token gets `401 Unauthorized`.
- If the data server is unavailable, validation fails and `GlobalExceptionHandler` returns `503`. Access is denied, never granted by accident (fail closed).
- Trade-off: one gRPC lookup per request, accepted at this project's scale.

### D3. Role checks

**Context.** Roles are Customer, Employee and Administrator. Customers may only
see their own shipments.

**Alternatives.**
- Checks only in the Blazor UI: rejected, the API can be called directly.
- Checks in every tier: duplicated logic.
- Checks only in the Java application server.

**Decision.** Java is the single place that enforces authorization.
- `SessionAuthFilter.requireRole` enforces role rules per endpoint, e.g. only Administrator can use `UserAdminController`.
- Services check ownership, e.g. `ShipmentService.getMyShipments` returns only the current customer's shipments.

**Responsibility.**
- Blazor hides pages and buttons by role, for usability only.
- The C# data server trusts the Java server and performs no role checks.

**Failure guarantees.**
- Calling the REST API directly while skipping the UI still returns `403 Forbidden`.
- The role is read from the database on every `validateSession`, so a role change applies from the user's next request.

### D4. Revocation

**Context.** Users must be able to log out, and administrators must be able to
deactivate accounts.

**Alternatives.**
- Rely on expiry only.
- Token denylist (needed with JWT).
- Delete the server-side session.

**Decision.**
- Logout deletes the user's `UserSession`.
- Deactivating a user deletes all their sessions (`UserService` → `SessionDataClient`).
- Sessions also expire at `expiresAt` (8 hours after login).

**Failure guarantees.**
- Revocation is immediate: the next request with a revoked token gets `401`.
- If deleting the session fails during logout, Blazor still clears the token locally, and the session expires at `expiresAt`.

---

## Part B – Notifications (RabbitMQ)

### D5. Event schema

**Context.** Customers get an in-app notification when their shipment's status
changes.

**Decision.** One event type, `ShipmentStatusChangedEvent`, in JSON:

```json
{
  "eventId": "3f1c9a2e-7b4d-4e8a-9c1f-2a6b8d0e5f71",
  "eventType": "ShipmentStatusChanged",
  "eventVersion": 1,
  "occurredAt": "2026-11-29T20:00:00Z",
  "payload": {
    "shipmentId": 42,
    "trackingNumber": "PKG-0042",
    "oldStatus": "IN_TRANSIT",
    "newStatus": "DELIVERED",
    "customerId": 7
  }
}
```

- `eventId` (UUID) is used for duplicate detection (D7).
- `eventVersion` allows the schema to change later without breaking consumers.
- No names, addresses or other personal data are included. The consumer looks them up if needed.

### D6. Routing

**Alternatives.**
- Direct exchange: simple, but every new consumer needs publisher changes.
- Fanout exchange: every queue gets every event, with no filtering.
- Topic exchange: filtering by routing-key pattern.

**Decision.**
- A durable topic exchange `shipment.events`, routing key `shipment.status.changed`.
- `NotificationEventListener` consumes from its own durable queue `notifications.shipment-status`, bound with `shipment.status.*`.
- Messages are published as persistent.

**Failure guarantees.** Exchange, queue and messages survive a RabbitMQ restart.
New consumers can be added by binding a new queue, without changing the publisher.

### D7. Retries and duplicates

**Alternatives.**
- At-most-once (auto-ack): simple, but messages can be lost.
- Exactly-once: not realistically achievable with RabbitMQ.
- At-least-once (manual ack) with an idempotent consumer.

**Decision.** At-least-once delivery.
- `NotificationEventListener` acknowledges a message only after the notification is saved.
- On failure, the message is retried after a delay, up to 3 attempts, then moved to the dead-letter queue `shipment.events.dlq`.
- Duplicates: `Notification` has a unique `sourceEventId` column. A duplicate event causes a unique-constraint violation, which the listener treats as "already processed" and acknowledges.

**Failure guarantees.**
- No delivered event is lost silently.
- A customer never receives the same notification twice.
- A message that keeps failing ends up in the DLQ for manual inspection.

### D8. Publication consistency

**Context.** `ShipmentService` first updates the status (gRPC → C# commits to
the database) and then publishes the event. If Java crashes or RabbitMQ is down
between these steps, the status changes but no event is sent.

**Alternatives.**
- **A. Publish after gRPC success**, with publisher confirms and retries. Simple, but an event can be lost if Java crashes between the two steps.
- **B. Outbox relayed by C#** (`OutboxPublisher` in the data server): rejected, the C2 diagram places publishing in the Java server.
- **C. Outbox relayed by Java.**
  - The data server writes an `OutboxEvent` row in the same database transaction as the tracking event.
  - A scheduled job in Java fetches pending rows over gRPC, publishes them, and marks them as published.
  - Guarantees every committed change is published, but adds about six classes (job, data client, gRPC service, repository).

**Decision.** Option A. `ShipmentService` publishes the event through
`RabbitMqPublisher` after the gRPC status update succeeds, using publisher
confirms and up to 3 retries. Option C was rejected for this project because it
adds significant complexity for a small risk; it remains a possible future
improvement.

**Responsibility.**
- Java: `ShipmentService` decides when to publish, and `RabbitMqPublisher` sends the event and waits for the broker's confirm.
- C#: only saves the status change; it does not publish.

**Failure guarantees.**
- An event is never published for a status change that was not saved.
- If publishing still fails after retries, the error is logged and the status change stays saved. The customer misses that notification but sees the correct status on the tracking page.
- Accepted risk: if the Java server crashes between saving and publishing, the event is lost.

---

## Consequences for the class diagram

- `Notification`: add `sourceEventId` (unique).
- `UserSession`: add `expiresAt` and store a token hash.
- Java messaging: add `ShipmentStatusChangedEvent`.
- C#: remove the `OutboxEvent` entity (not needed with option A), if it is still in the diagram.
