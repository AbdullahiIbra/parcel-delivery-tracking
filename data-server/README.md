# Data Server for Parcel Delivery Tracking

.NET server using EF Core and PostgreSQL.

gRPC address: `http://localhost:5187`. The Spring Boot application server calls this address.

Shared contracts: [`contracts/shipment.proto`](../contracts/shipment.proto) and [`contracts/account.proto`](../contracts/account.proto). Rider shows both files under `Protos`.

| Method | Action |
| --- | --- |
| `CreateShipment` | Create a shipment with a tracking number and status `Registered` |
| `GetShipment` | Find a shipment by tracking number |
| `UpdateShipmentStatus` | Save the new status and add a history entry |
| `RegisterCustomer` | Create a customer account |
| `Login` | Check the email and password and return public account details |

The data server checks status values. Spring Boot checks allowed status transitions.

## Run locally

1. Start PostgreSQL.
2. Open `data-server/appsettings.Development.json`. If the file is missing, copy [appsettings.Development.json.example](appsettings.Development.json.example) to that name.
3. In `DefaultConnection`, set your PostgreSQL username, password and database name. For tests, use a separate database such as `parcel_delivery_tracking_test`.
4. To use the demo accounts, fill in `EmployeePassword` and `AdministratorPassword` under `DemoAccounts`. Leave a password blank to skip that account. Git ignores this local file.
5. Run this command from the repository root.

```sh
dotnet run --project data-server --launch-profile http
```

The server applies migrations and listens on `http://localhost:5187`. In Rider, use the data server’s `http` profile.

## Demo shipment

With the data server running against a test database, run this from the repository root.
The sample uses fictional contacts. To link it to an existing active customer, add their numeric `customerId` to the request.

```sh
grpcurl -plaintext -import-path contracts -proto shipment.proto -d @ localhost:5187 shipment.ShipmentService/CreateShipment < data-server/examples/create-shipment.json
```

## Demo accounts

| Role | Login email | Password environment variable |
| --- | --- | --- |
| Employee | `employee.demo@example.invalid` | `DemoAccounts__EmployeePassword` |
| Administrator | `admin.demo@example.invalid` | `DemoAccounts__AdministratorPassword` |

You can also use the variables above to set demo passwords. On first activation, each account gets a positive ID and a password hash. Restarts keep its password, role and status. For database setup with environment variables, see [Database setup](DATABASE_SETUP.md).

## Test registration and login

Start the server with a test database and both demo accounts enabled. In a second terminal, set the two password variables from the table to the original demo passwords. Set `ConnectionStrings__DefaultConnection` to the same test database so the checks can deactivate the customer they create. Run this command from the repository root.

```sh
dotnet run --project tests/AccountChecks
```

To test a restart, change the two demo passwords in the server settings only. Restart with the same database and run the tests again. Both demo accounts should accept their original passwords.

To repeat the seed migration, use a fresh test database. A rollback to `AddUserAccounts` keeps activated demo rows. Applying the migration again fails because their emails already exist.
