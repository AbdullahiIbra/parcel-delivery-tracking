# Data Server for Parcel Delivery Tracking

.NET server using EF Core and PostgreSQL.

gRPC address: `http://localhost:5187`. The Spring Boot application server calls this address.

Shared contract: [`contracts/shipment.proto`](../contracts/shipment.proto). Rider shows the same file under `Protos`.

| Method | Action |
| --- | --- |
| `CreateShipment` | Create a shipment with a tracking number and status `Registered` |
| `GetShipment` | Find a shipment by tracking number |
| `UpdateShipmentStatus` | Save the new status and add a history entry |

The data server checks status values. Spring Boot checks allowed status transitions.

## Run

Start PostgreSQL and configure `ConnectionStrings:DefaultConnection` using a local gitignored `appsettings.Development.json` (copied from `appsettings.Development.json.example`) or the `ConnectionStrings__DefaultConnection` environment variable (see `DATABASE_SETUP.md`). Do not commit credentials to `appsettings.json`.

Open `ParcelDeliveryTracking.sln` in Rider and run the data server with the `http` profile, or run this command from the project root:

```sh
dotnet run --project data-server/ParcelDeliveryTracking.DataServer.csproj --launch-profile http
```

The server creates the database if missing and applies migrations on startup.