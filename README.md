<<<<<<< HEAD
# Parcel Delivery Tracking

SEP3 project in Software Technology Engineering at VIA University College.

A parcel delivery tracking system for registering shipments, tracking parcels and updating delivery statuses.

**Developed by Group 6**

- Abdullahi Ahmed Hussain Ibrahim
- Dominika Potroková
- Mateo Peche Garcia
- Vladyslav Averin
- Yousuf Hassan Babiker

## Requirements

- .NET 10 SDK
- JDK 25
- PostgreSQL installed and running

## Run

1. In `data-server/appsettings.json`, set `ConnectionStrings:DefaultConnection` to your local PostgreSQL connection details: host, database, username and password. The current database name is `parcel_delivery_tracking`.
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

For IDE instructions and component details, see the [frontend](frontend/README.md), [application server](application-server/README.md) and [data server](data-server/README.md) READMEs.
=======
# parcel-delivery-tracking
3rd semester Software Technology Engineering group project
>>>>>>> 4450525e55f936bf21a28aa35d1b48beebb43512
