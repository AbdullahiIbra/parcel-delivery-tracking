# Database Setup

This is how I tested the PostgreSQL database and EF Core migrations for Sprint 2.

## 1. Create the database

I used DataGrip to connect to my local PostgreSQL server.

I created a separate database for testing:

```sql
CREATE DATABASE parcel_delivery_tracking_test;
```

If the database already exists, you can skip this step.

## 2. Set up the connection

Open PowerShell in the project folder.

Run these commands to use your local PostgreSQL password:

```powershell
$securePassword = Read-Host "PostgreSQL password" -AsSecureString
$password = [System.Net.NetworkCredential]::new('', $securePassword).Password
$env:ConnectionStrings__DefaultConnection = "Host=localhost;Port=5432;Database=parcel_delivery_tracking_test;Username=postgres;Password=$password"
Remove-Variable password, securePassword
```

This only changes the connection for the current terminal. The password is not saved in the project files.

## 3. Run the migrations

First, check that EF Core is using the test database:

```powershell
dotnet ef dbcontext info --project .\data-server\ParcelDeliveryTracking.DataServer.csproj
```

Then run:

```powershell
dotnet ef database update --project .\data-server\ParcelDeliveryTracking.DataServer.csproj
```

This creates the tables using the existing migrations.

## 4. Check that everything works

I checked the migrations with:

```powershell
dotnet ef migrations list --project .\data-server\ParcelDeliveryTracking.DataServer.csproj
```

Both migrations were applied:

- `InitialCreate` — creates the shipment tables.
- `AddUserAccounts` — creates the `Users` table with a unique email.

I also ran `database update` again to check that it was safe to repeat.

EF Core showed:

```text
No migrations were applied. The database is already up to date.
```

## Notes

I used a separate test database so I did not change any existing project data.

I kept the original migration and added a new one for users.

I added two demo users using HasData: one Administrator and one Employee.

Both users are deactivated and have no valid passwords. They can be used to check roles in the database, but login cannot be tested until authentication is implemented.