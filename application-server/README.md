# Application Server for Parcel Delivery Tracking

Spring Boot REST API with shipment validation and a gRPC client for the data server. Requires JDK 25.

API address: `http://localhost:8080`.

Swagger UI: `http://localhost:8080/swagger-ui/index.html`.

Data server address: `localhost:5187` - set in `src/main/resources/application.properties`.

Shared contract: [`contracts/shipment.proto`](../contracts/shipment.proto).

Allowed status transitions:

```text
Registered → In Transit → Out for Delivery → Delivered
```

## Run

Start PostgreSQL and the data server first.

Open `application-server/pom.xml` in IntelliJ IDEA. Enable **Maven → Runner → Delegate IDE build/run actions to Maven** in Settings, then run `ApplicationServerApplication`.

Or run this command from the `application-server` directory:

```sh
./mvnw spring-boot:run
```

On Windows, use `.\mvnw.cmd spring-boot:run`.
