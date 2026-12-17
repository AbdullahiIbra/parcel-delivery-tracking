# Parcel Delivery Tracking

SEP3 project in Software Technology Engineering at VIA University College.

A parcel delivery tracking system for registering shipments, tracking parcels, recording parcel movements, updating delivery statuses and viewing customer notifications.

Developed by Group 6

- Abdullahi Ahmed Hussain Ibrahim
- Dominika Potroková
- Mateo Peche Garcia
- Vladyslav Averin
- Yousuf Hassan Babiker

## System Architecture

The system separates presentation, business logic and data access:

- Frontend: C# Blazor Interactive Server.
- Application server: Java Spring Boot REST API.
- Data server: C# ASP.NET Core gRPC services with Entity Framework Core.
- Database: PostgreSQL.
- Messaging: RabbitMQ for shipment events and customer notifications.

The frontend communicates with the Java application server through REST. The Java server communicates with the C# data server through gRPC. Shipment events are published through RabbitMQ and consumed by the data server.

## Repository Structure

| Folder | Contents |
|---|---|
| frontend | Blazor pages, components and HTTP services |
| application-server | Java REST controllers, business services and messaging |
| data-server | C# gRPC services, database models, migrations and notification consumer |
| contracts | Shared Protocol Buffers contracts |
| rabbitmq | RabbitMQ exchange, queue and binding definitions |
| tests | Additional C# tests and integration-check programs |
| docs | Architecture diagrams and design decisions |

## Compatible SDKs and Environment

| Tool | Required Version | Notes |
|---|---|---|
| .NET SDK | 10.0.x | Builds the net10.0 data server and frontend |
| Java JDK | 25 | Builds the Spring Boot application server |
| Maven | Included through the wrapper | No global Maven installation required |
| PostgreSQL | Local installation | Default connection port: 5432 |
| Docker Desktop with Docker Compose | Running with Linux containers | Runs RabbitMQ |

Check your installed tools:

dotnet --version
java -version
docker compose version

An internet connection is required when restoring dependencies and downloading the RabbitMQ image for the first time.

## Local Configuration

Local configuration files are excluded through .gitignore. Do not commit database passwords or personal credentials.

RabbitMQ includes shared local development credentials in the supplied configuration. These are intended for local use only.

### Data Server

Copy:

data-server/appsettings.Development.json.example

to:

data-server/appsettings.Development.json

Update ConnectionStrings:DefaultConnection to match your PostgreSQL installation.

Example:

{
  "ConnectionStrings": {
    "DefaultConnection": "Host=localhost;Port=5432;Database=parcel_delivery_tracking;Username=postgres;Password=YOUR_LOCAL_PASSWORD"
  },
  "DemoAccounts": {
    "EmployeePassword": "",
    "AdministratorPassword": ""
  }
}

Alternatively, set the environment variable ConnectionStrings__DefaultConnection in the terminal used to start the data server. See Database Setup (data-server/DATABASE_SETUP.md).

### Demo Accounts

To enable the demo accounts on a fresh database, choose local passwords for EmployeePassword and AdministratorPassword in the configuration above.

| Role | Email |
|---|---|
| Employee | employee.demo@example.invalid |
| Administrator | admin.demo@example.invalid |

Blank demo passwords skip activation. Existing accounts retain their passwords, roles and status on subsequent starts.

Customers can register through the frontend.

### Application Server

The default configuration uses:

- REST: localhost:8080
- gRPC data server: localhost:5187
- RabbitMQ: localhost:5673

To override the gRPC address, set GRPC_HOST and GRPC_PORT.

For a local properties file, copy:

application-server/src/main/resources/application-local.properties.example

to:

application-server/src/main/resources/application-local.properties

Then activate the local Spring profile when starting the application server.

## Build and Test

Run these commands from the repository root.

### .NET Build

dotnet restore ParcelDeliveryTracking.sln
dotnet build ParcelDeliveryTracking.sln --no-restore

### C# Shipment Status Tests

This test project is not included in the solution and must be run separately:

dotnet test tests/ShipmentStatusTests/ShipmentStatusTests.csproj

### Java Tests

Windows PowerShell:

.\application-server\mvnw.cmd -f .\application-server\pom.xml --batch-mode clean test

macOS / Linux:

./application-server/mvnw -f ./application-server/pom.xml --batch-mode clean test

On macOS / Linux, if the wrapper is not executable, run:

chmod +x application-server/mvnw

Some integration tests require external services and explicit environment configuration. A successful default test run may therefore include skipped tests.

Additional C# integration-check programs are available under tests/AccountChecks and tests/MovementChecks. These require running services and suitable test data; see their source and the component documentation before running them.

### Submission Verification

The following results were observed on 18 December 2026:

| Check | Result |
|---|---|
| .NET solution build | Passed |
| C# shipment status tests | 11 passed, 0 failed |
| Java tests | 47 total: 36 passed, 11 skipped, 0 failures or errors |

The C# test build reported an MSB3277 warning about differing versions of Microsoft.EntityFrameworkCore.Relational. The tests completed successfully, but the dependency-version warning remains.

These results describe the commands above, not a complete verification of every integration scenario.

## Continuous Integration

GitHub Actions is configured in .github/workflows/ci.yml for pushes and pull requests targeting dev and main.

- .NET Build & Test: Restores and builds the solution, then invokes testing at solution level.
- Java Build & Test: Generates protobuf/gRPC classes and runs the application-server Maven tests.

The separate C# shipment status test project must also be run using the explicit command above.

## Run Locally

Run commands from the repository root unless stated otherwise.

### 1. Start PostgreSQL

Ensure PostgreSQL is running and configure the data server connection as described above.

The configured PostgreSQL user must have permission to create the database, or the database must already exist.

### 2. Start RabbitMQ

Start Docker Desktop and wait for its engine to finish starting.

From the repository root:

docker compose up -d
docker compose ps

Wait until RabbitMQ reports healthy. You can repeat docker compose ps to check its status.

Import the supplied exchange, queue and bindings:

docker compose exec rabbitmq rabbitmqctl import_definitions /etc/rabbitmq/definitions.json

The import starts asynchronously. Check the broker logs for completion or errors:

docker compose logs --tail 50 rabbitmq

RabbitMQ uses these local development credentials:

| Setting | Value |
|---|---|
| Username | parcel_dev |
| Password | parcel_dev_local |
| Virtual host | / |
| Messaging port | 5673 |
| Dashboard port | 18080 |

### 3. Start the C# Data Server

Open the first terminal in the repository root:

dotnet run --project data-server/ParcelDeliveryTracking.DataServer.csproj --launch-profile http

The http launch profile uses the Development environment. In this environment, the server applies database migrations and configures the demo accounts during startup.

Wait until the server is listening on http://localhost:5187.

### 4. Start the Java Application Server

Open a second terminal in the repository root.

Windows PowerShell:

.\application-server\mvnw.cmd -f .\application-server\pom.xml spring-boot:run

macOS / Linux:

./application-server/mvnw -f ./application-server/pom.xml spring-boot:run

Wait until the application server has started on port 8080.

### 5. Start the Blazor Frontend

Open a third terminal in the repository root:

dotnet run --project frontend/ParcelDeliveryTracking.Frontend.csproj --launch-profile http

Open:

http://localhost:5254

Keep all three application terminals running.

## Local Addresses

| Component | Address |
|---|---|
| Frontend | http://localhost:5254 |
| REST API | http://localhost:8080/api/shipments |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| gRPC data server | localhost:5187 |
| PostgreSQL | localhost:5432 by default |
| RabbitMQ messaging | localhost:5673 |
| RabbitMQ dashboard | http://localhost:18080 |

REST endpoints require authentication according to the user's role.

## Basic Manual Check

1. Register a customer through the frontend.
2. Log in using the configured employee demo account.
3. Register a shipment associated with that customer.
4. Log in as the customer and check My shipments and shipment tracking.
5. Use the employee functions to record valid parcel movements and status changes.
6. Check the customer's tracking history and shipment notifications.
7. Use the administrator demo account to check the available administration pages.

Use fictional customer and contact information for demonstration.

## Stop the System

Press Ctrl+C in each application terminal.

Stop RabbitMQ from the repository root:

docker compose stop

The RabbitMQ Docker volume is retained for subsequent starts.

## Troubleshooting

| Problem | Check |
|---|---|
| Docker reports “no configuration file provided” | Run Docker Compose commands from the repository root, where compose.yaml is located |
| Docker cannot connect to its engine | Start Docker Desktop and wait for it to finish starting |
| The data server cannot connect to PostgreSQL | Check that PostgreSQL is running and verify the connection string, username, password and database permissions |
| Employee or administrator login fails | Configure demo passwords before first activation; existing accounts retain their original passwords |
| Java cannot connect to the data server | Start the C# data server first and check port 5187 |
| Notifications do not appear | Check RabbitMQ health, imported definitions, application logs and that the C# consumer is running |
| PowerShell cannot find mvnw.cmd | Use the supplied command with the .\ prefix from the repository root |

## Further Documentation

- Frontend (frontend/README.md)
- Application Server (application-server/README.md)
- Data Server (data-server/README.md)
- Database Setup (data-server/DATABASE_SETUP.md)
