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

Start PostgreSQL and set your connection details in `appsettings.json` under `ConnectionStrings:DefaultConnection`.

Open `ParcelDeliveryTracking.sln` in Rider and run the data server with the `http` profile, or run this command from the project root:

```sh
dotnet run --project data-server/ParcelDeliveryTracking.DataServer.csproj --launch-profile http
```

The server creates the database if missing and applies migrations on startup.