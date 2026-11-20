# Parcel Delivery Tracking

SEP3 project in Software Technology Engineering at VIA University College.

A parcel delivery tracking system for registering shipments, tracking parcels, and updating delivery statuses.

**Developed by Group 6**

- Abdullahi Ahmed Hussain Ibrahim
- Dominika Potroková
- Mateo Peche Garcia
- Vladyslav Averin
- Yousuf Hassan Babiker

## Compatible SDKs & Environment

| Tool | Required Version | Verified On | Notes |
| --- | --- | --- | --- |
| .NET SDK | 10.0.x | `10.0.400` | Builds `data-server` and `frontend` (`net10.0`) |
| Java JDK | 25 LTS (Temurin) | `25.0.4.1` | Builds `application-server` (Spring Boot 4.1.2) |
| Maven | Included via wrapper | `mvnw` / `mvnw.cmd` | No global Maven installation required |
| PostgreSQL | Local instance | Port `5432` | Required when running `data-server` or EF migrations |

Verify your local versions before building:

```sh
dotnet --version
java -version
```

## Local Configuration & Secrets

No real credentials or database passwords are committed to tracked configuration files. Local override files are excluded via `.gitignore`.

### Data server (`data-server`)

Configure `ConnectionStrings:DefaultConnection` using **either** option below:

1. **Local config file (gitignored):** Copy `data-server/appsettings.Development.json.example` to `data-server/appsettings.Development.json` and replace `CHANGE_ME` with your local PostgreSQL password.
2. **Environment variable:** Set `ConnectionStrings__DefaultConnection` in your terminal before running the server or EF Core migrations. See [data-server/DATABASE_SETUP.md](data-server/DATABASE_SETUP.md) for the exact PowerShell snippet.

### Application server (`application-server`)

Default settings in `application-server/src/main/resources/application.properties` work for local development (`localhost:8080` and gRPC `localhost:5187`). To override locally without editing tracked files:

- Set `GRPC_HOST` and `GRPC_PORT` environment variables, **or**
- Copy `application-server/src/main/resources/application-local.properties.example` to `application-server/src/main/resources/application-local.properties` (gitignored) and run with `--spring.profiles.active=local`.

## Repeatable Build & Test Commands

Run these commands from the repository root to verify a clean checkout:

### .NET (`data-server` and `frontend`)

```sh
dotnet restore ParcelDeliveryTracking.sln
dotnet build ParcelDeliveryTracking.sln --no-restore
dotnet test ParcelDeliveryTracking.sln --no-build
```

### Java (`application-server`)

**Windows (PowerShell):**

```powershell
.\application-server\mvnw.cmd -f .\application-server\pom.xml --batch-mode clean test
```

**macOS / Linux:**

```sh
./application-server/mvnw -f ./application-server/pom.xml --batch-mode clean test
```

## Continuous Integration (CI)

GitHub Actions is configured in `.github/workflows/ci.yml` and runs automatically on pushes and pull requests targeting `dev` and `main`:

- **`.NET Build & Test`**: Restores, builds, and tests `ParcelDeliveryTracking.sln` on .NET 10.
- **`Java Build & Test`**: Compiles protobuf/gRPC contracts, builds, and runs Maven tests for `application-server` on Temurin JDK 25.

## Run Locally

1. Ensure PostgreSQL is running and `ConnectionStrings:DefaultConnection` is configured using one of the safe methods above.
2. Open three terminals in the repository root. Start the applications in the order below and wait for each one to finish starting before launching the next. Keep all three running.

**Terminal 1 - Data server**

```sh
dotnet run --project data-server/ParcelDeliveryTracking.DataServer.csproj --launch-profile http
```

The `http` profile uses the Development environment. The server creates the database if missing and applies migrations automatically. The PostgreSQL user must have permission to create the database, or the database must already exist.

**Terminal 2 - Application server**

```sh
cd application-server
./mvnw spring-boot:run
```

On Windows, use `.\mvnw.cmd spring-boot:run` instead of `./mvnw spring-boot:run`.

**Terminal 3 - Frontend**

```sh
dotnet run --project frontend/ParcelDeliveryTracking.Frontend.csproj --launch-profile http
```

| Component | Address |
| --- | --- |
| Frontend | http://localhost:5254 |
| REST API | http://localhost:8080/api/shipments |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| gRPC data server | `localhost:5187` |
| PostgreSQL | `localhost:5432` by default |

For IDE instructions and component details, see the [frontend](frontend/README.md), [application server](application-server/README.md), [data server](data-server/README.md), and [database setup](data-server/DATABASE_SETUP.md) docs.