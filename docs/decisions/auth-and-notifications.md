# Authentication and notification decisions

**Sprint:** 2
**Status:** Proposed (to be reviewed by the team in the PR)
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
| Password hashing | Sends password over HTTPS | Forwards via `UserDataClient.verifyCredentials` | Built-in `PasswordHasher<string>` (PBKDF2) in `AccountGrpcService`, stores hash only | – |
| Sessions | `SessionAuthStateProvider` stores token and account details, `ApiClient` attaches token | `SessionAuthFilter` + `AuthService.validateSession` on protected endpoints | `SessionGrpcService` stores `UserSession`, extends expiry on activity | – |
| Role checks | Hides pages/buttons (UX only) | `SessionAuthFilter.requireRole`, ownership checks in services | Trusts Java, no role checks | – |
| Revocation | Clears token on logout | `AuthService.logout`, `UserService` on deactivate | Deletes `UserSession` rows | – |
| Publishing events | – | `ShipmentService` → `IMessagePublisher` / `RabbitMqPublisher`, one event per saved tracking event | Saves the tracking event, returns the IDs Java needs | Exchange `shipment.events` |
| Consuming events | Shows notifications on `NotificationsPage` | `NotificationService` reads/marks as read | `NotificationEventListener` saves `Notification` | Queue `notifications.shipment` |

---

## Part A – Authentication

### D1. Password hashing

**Context.** Passwords must never be stored or logged in plain text. The team's
`account.proto` places credential checking in the data server.

**Alternatives.**
- Plain SHA-256: rejected, too fast and easy to brute-force.
- bcrypt in Java (Spring `BCryptPasswordEncoder`): rejected, conflicts with `account.proto`.
- Argon2id in C# with an extra library: stronger against GPU attacks, but adds a dependency and would replace code that already works.
- ASP.NET's built-in `PasswordHasher<string>` (PBKDF2 with a random salt per password).

**Decision.** Use the built-in `PasswordHasher<string>` in the C# data server, as
implemented in S03-T04 (PR #29). It hashes passwords with PBKDF2 at registration
and verifies them at login.

**Responsibility.**
- `AccountGrpcService` hashes on register and verifies on login.
- `User` stores only the hash.
- Java calls `UserDataClient.verifyCredentials(email, password)`, which returns the account or a failure. The hash never leaves C#.

**Failure guarantees.**
- A database leak exposes no plain-text passwords, and the per-password salt prevents attackers from cracking many passwords at once.
- Unknown email and wrong password return the same generic error, so attackers cannot discover which emails exist.
- Deactivated accounts (`AccountStatus`) cannot log in.
- Accepted risk: the plain password travels from Java to C# over gRPC without TLS. The data server is only reachable by the Java server and is not exposed publicly, and gRPC request bodies are never logged. In a production deployment where the servers run on separate machines, TLS would be enabled on the gRPC channel.

### D2. Session strategy

**Context.** Every protected REST request must be linked to a logged-in user.
Registration and login work without a session.

**Alternatives.**
- Stateless JWT: no database lookup, but hard to revoke.
- JWT access token + refresh token: revocable, but more moving parts.
- Opaque server-side session token stored in the database.

**Decision.** Opaque server-side sessions.
- On login, `AuthService` asks `SessionGrpcService` to create a `UserSession` with a random token. The database stores a SHA-256 hash of the token, not the token itself.
- The login response returns both the account details (the existing `AccountResponse`, which Blazor uses to build claims) and the session token.

**Expiry.** A session expires after 30 minutes of inactivity, as defined in the
S02-T02 schema.
- Each successful `validateSession` moves the session's expiry to 30 minutes from now.
- To avoid a database write on every request, the expiry is extended at most once per minute.
- Alternative considered: an absolute timeout (e.g. 8 hours after login). It is simpler, but an unattended browser would stay signed in for hours.
- Accepted risk: a user who stays active keeps the same session indefinitely.

**Responsibility.**
- Blazor: `SessionAuthStateProvider` keeps the token and account details, and `ApiClient` sends the token in the `Authorization` header.
- Java: `SessionAuthFilter` calls `AuthService.validateSession` on protected endpoints and builds `CurrentUser`. Registration and login are excluded from the filter.
- C#: `SessionGrpcService` / `ISessionRepository` store, look up and extend sessions.

**Failure guarantees.**
- A protected request with a missing, unknown or expired token gets `401 Unauthorized`.
- If the data server is unavailable, validation fails and `GlobalExceptionHandler` returns `503`. Access is denied, never granted by accident (fail closed).
- Trade-off: one gRPC lookup per protected request, accepted at this project's scale.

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
- A signed-in customer who calls an admin endpoint directly gets `403 Forbidden`.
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
- Sessions also expire after 30 minutes of inactivity (D2).

**Failure guarantees.**
- Revocation is immediate: the next request with a revoked token gets `401`.
- If deleting the session fails during logout, Blazor still clears the token locally, and the session expires after 30 minutes of inactivity.

---

## Part B – Notifications (RabbitMQ)

### D5. Event schema

**Context.** Customers get an in-app notification for every update to their
shipment (FR-33): status changes, and arrivals at and departures from
distribution centers. An arrival or departure can happen while the status stays
`In Transit`, so status changes alone are not enough.

**Decision.** Each saved tracking event for a linked customer represents one notification. (history
entry), so one update never produces two notifications. There are three event
types, sharing the same envelope:

| Event type | Published when | Routing key |
|---|---|---|
| `ShipmentStatusChanged` | A status change is saved | `shipment.status.changed` |
| `ShipmentArrived` | An arrival at a center is saved | `shipment.movement.arrived` |
| `ShipmentDeparted` | A departure from a center is saved | `shipment.movement.departed` |

Example of a status change:

```json
{
  "eventId": "3f1c9a2e-7b4d-4e8a-9c1f-2a6b8d0e5f71",
  "eventType": "ShipmentStatusChanged",
  "eventVersion": 1,
  "occurredAt": "2026-11-29T20:00:00Z",
  "payload": {
    "trackingEventId": 123,
    "shipmentId": 42,
    "trackingNumber": "7f3a2c9b4e1d48f6a0b35c72d914e806",
    "customerId": 7,
    "oldStatus": "OUT_FOR_DELIVERY",
    "newStatus": "DELIVERED"
  }
}
```

`ShipmentArrived` and `ShipmentDeparted` use the same envelope and common payload
fields, with `centerId` instead of `oldStatus` / `newStatus`.

- `eventId` (UUID) is used for duplicate detection (D7).
- `trackingEventId` links the notification to the history entry (`Notification.event_id` in the S02-T02 schema). `shipmentId` alone is not enough, because a shipment has several history entries.
- `eventVersion` allows the schema to change later without breaking consumers.
- No names, addresses or other personal data are included. The consumer looks up details such as the center name in the database.

**Where the IDs come from.** After saving, the data server returns
`trackingEventId`, `shipmentId` and `customerId` in the `AppendTrackingEvent`
reply (`shipment.proto`), so Java can build the event without an extra gRPC call.

**Failure guarantees.**
- If a shipment is not linked to a customer account (`customerId` is empty), no event is published, because there is nobody to notify.

### D6. Routing

**Alternatives.**
- Direct exchange: each queue binds to the exact routing keys it needs.
- Fanout exchange: every queue gets every event, with no filtering.
- Topic exchange: like direct, but queues can also bind with patterns.

**Decision.**
- A durable topic exchange `shipment.events`, using the routing keys from D5.
- `NotificationEventListener` consumes from its own durable queue `notifications.shipment`, bound with `shipment.status.*` and `shipment.movement.*`.
- Topic is chosen because these patterns cover all current and future status and movement events without adding a binding per event type.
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
- Duplicates: `Notification` has a unique `sourceEventId` column holding the event's `eventId`. A duplicate event causes a unique-constraint violation, which the listener treats as "already processed" and acknowledges.

**Failure guarantees.**
- No delivered event is lost silently.
- A customer never receives the same notification twice.
- A message that keeps failing ends up in the DLQ for manual inspection.

### D8. Publication consistency

**Context.** `ShipmentService` first saves the tracking event (gRPC → C# commits
to the database) and then publishes the event. If something fails between these
steps, the change is saved but no event is sent.

**Alternatives.**
- **A. Publish after gRPC success**, with publisher confirms and retries. Simple, but an event can be lost if publishing never starts.
- **B. Outbox relayed by C#** (`OutboxPublisher` in the data server): rejected, the C2 diagram places publishing in the Java server.
- **C. Outbox relayed by Java.**
  - The data server writes an `OutboxEvent` row in the same database transaction as the tracking event.
  - A scheduled job in Java fetches pending rows over gRPC, publishes them, and marks them as published.
  - Guarantees every saved change is published, but adds about six classes (job, data client, gRPC service, repository).

**Decision.** Option A. `ShipmentService` publishes the event through
`RabbitMqPublisher` after the gRPC call succeeds, using publisher confirms and up
to 3 retries. Option C was rejected for this project because it adds significant
complexity for a small risk; it remains a possible future improvement.

**Responsibility.**
- Java: `ShipmentService` decides when to publish, and `RabbitMqPublisher` sends the event and waits for the broker's confirm.
- C#: only saves the tracking event and returns the IDs; it does not publish.

**Failure guarantees.**
- An event is never published for a change that was not saved.
- If publishing still fails after retries, the error is logged and the change stays saved. The customer misses that notification but sees the correct information on the tracking page.
- If C# saves the change but Java times out waiting for the gRPC reply, the change stays saved and no notification is sent. RabbitMQ retries do not help here, because Java never starts publishing.
- Accepted risk: if the Java server crashes between saving and publishing, the event is lost.

---

## Changes needed in other documents and contracts

These are done in the tasks that implement the features, not in this one.

- **S02-T02 schema:** remove the planned `OutboxEvent` table (not needed with D8 option A).
- **`account-contracts.yaml`:** the login response returns the account details together with the session token (D2).
- **`shipment.proto`:** the `AppendTrackingEvent` reply includes `trackingEventId`, `shipmentId` and `customerId` (D5).