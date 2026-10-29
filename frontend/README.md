# Frontend for Parcel Delivery Tracking

Blazor Interactive Server frontend for registering shipments, tracking parcels and updating delivery statuses.

API address: `http://localhost:8080/` - set in `Program.cs`.

API details: [application server README](../application-server/README.md) and Swagger UI at `http://localhost:8080/swagger-ui/index.html`.

## Run

Start PostgreSQL, the data server and the application server first.

Open `ParcelDeliveryTracking.sln` in Rider and run the frontend with the `http` profile, or run this command from the project root:

```sh
dotnet run --project frontend/ParcelDeliveryTracking.Frontend.csproj --launch-profile http
```

Open `http://localhost:5254` in your browser.
