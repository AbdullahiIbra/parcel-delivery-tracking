using System.Net;
using System.Net.Http.Headers;
using System.Net.Http.Json;
using System.Text.Json;
using Microsoft.EntityFrameworkCore;
using ParcelDeliveryTracking.DataServer.Data;
using ParcelDeliveryTracking.DataServer.Models;

using static System.Net.HttpStatusCode;

var options = new DbContextOptionsBuilder<AppDbContext>()
    .UseNpgsql(RequiredSetting("ConnectionStrings__DefaultConnection")).Options;
await using var database = new AppDbContext(options);
using var http = new HttpClient
{
    BaseAddress = new Uri(Environment.GetEnvironmentVariable("MOVEMENT_API_URL") ?? "http://localhost:8080")
};
string employee = await Login("employee.demo@example.invalid", RequiredSetting("DemoAccounts__EmployeePassword"));
string admin = await Login("admin.demo@example.invalid", RequiredSetting("DemoAccounts__AdministratorPassword"));
string email = $"{Guid.NewGuid():N}@example.invalid";
string password = Guid.NewGuid().ToString("N");
var account = await Send(HttpMethod.Post, "/api/accounts", null, new { fullName = "Movement test", email, password }, Created);
string customer = await Login(email, password);

var centers = (await Send(HttpMethod.Get, "/api/distribution-centers", employee)).Deserialize<Center[]>(JsonSerializerOptions.Web)!;
string[] names = ["Horsens Hub", "Aarhus", "Copenhagen", "Odense"];
foreach (string name in names)
    Check(centers.Count(c => c.Name == name) == 1, $"Expected one active {name} center");
int horsens = centers.Single(c => c.Name == "Horsens Hub").Id;
int aarhus = centers.Single(c => c.Name == "Aarhus").Id;
string path = await CreateShipment();
string movementPath = path + "/movements";
var arrival = new { movementType = "Arrival", centerId = horsens };

foreach (var (token, expected) in new[] { ((string?)null, Unauthorized), (customer, Forbidden), (admin, Forbidden) })
{
    await Send(HttpMethod.Post, movementPath, token, arrival, expected);
    await Send(HttpMethod.Get, "/api/distribution-centers", token, expected: expected);
}
await Send(HttpMethod.Post, "/api/shipments/missing/movements", employee, arrival, NotFound);
await Move("Arrival", 0, BadRequest);
await Move("Arrival", int.MaxValue, BadRequest);
await Move("Unknown", horsens, BadRequest);
await Move("Departure", horsens, Conflict);
await Send(HttpMethod.Patch, path + "/status", employee, new { status = "In Transit" }, Conflict);
await VerifyState("Registered", null, 1);

var testCenter = new DistributionCenter { Name = $"Movement test {Guid.NewGuid():N}", IsActive = true };
database.DistributionCenters.Add(testCenter);
await database.SaveChangesAsync();
await Move("Arrival", testCenter.Id);
await VerifyState("Registered", testCenter.Id, 2, "Arrival");
await Move("Arrival", aarhus, Conflict);
await Move("Departure", testCenter.Id, Conflict);
await VerifyState("Registered", testCenter.Id, 2, "Arrival");

await CheckArrivalAndStatusUpdate(testCenter.Id);
await SetStatus("In Transit");
await Send(HttpMethod.Patch, path + "/status", employee, new { status = "Out for Delivery" }, Conflict);
await VerifyState("In Transit", testCenter.Id, 3);
testCenter.IsActive = false;
await database.SaveChangesAsync();
var active = await Send(HttpMethod.Get, "/api/distribution-centers", employee);
Check(active.EnumerateArray().All(c => c.GetProperty("id").GetInt32() != testCenter.Id), "Inactive center listed");
await Move("Departure", testCenter.Id, BadRequest);
await Move("Departure", horsens, Conflict);
await VerifyState("In Transit", testCenter.Id, 3);

testCenter.IsActive = true;
await database.SaveChangesAsync();
await Race("Departure", testCenter.Id, testCenter.Id);
await VerifyState("In Transit", null, 4, "Departure", testCenter.Id);
testCenter.IsActive = false;
await database.SaveChangesAsync();
await Move("Arrival", testCenter.Id, BadRequest);
var priorHistory = await History();
await Race("Arrival", horsens, aarhus);
var afterRace = await History();
Check(afterRace.Take(priorHistory.Length).SequenceEqual(priorHistory), "Earlier history changed");
int winner = afterRace.Last().CenterId!.Value;
Check(winner == horsens || winner == aarhus, "Unexpected arrival center");
await Send(HttpMethod.Patch, path + "/status", employee, new { status = "Out for Delivery" }, Conflict);
await VerifyState("In Transit", winner, 5, "Arrival");
await Move("Departure", winner);
await VerifyState("In Transit", null, 6, "Departure", winner);

foreach (var (status, count) in new[] { ("Out for Delivery", 7), ("Delivered", 8) })
{
    await SetStatus(status);
    await Move("Arrival", horsens, Conflict);
    await Move("Departure", horsens, Conflict);
    await VerifyState(status, null, count);
}
Console.WriteLine("Passed employee access, movement rules, ordered history and concurrent movement and status updates");

async Task<string> CreateShipment()
{
    var shipment = await Send(HttpMethod.Post, "/api/shipments", employee, new
    {
        sender = "Sender",
        recipient = "Recipient",
        customerId = account.GetProperty("id").GetInt32(),
        senderContact = new { streetAddress = "12 Example Street", postalCode = "8700", city = "Horsens", country = "Denmark" },
        recipientContact = new { streetAddress = "34 Example Road", postalCode = "8000", city = "Aarhus", country = "Denmark" },
        parcelDescription = "Two books",
        weight = 1.25
    }, Created);
    return "/api/shipments/" + shipment.GetProperty("trackingNumber").GetString();
}

async Task<string> Login(string address, string secret)
{
    var login = await Send(HttpMethod.Post, "/api/auth/login", null, new { email = address, password = secret });
    return login.GetProperty("token").GetString()!;
}

Task<JsonElement> SetStatus(string status) =>
    Send(HttpMethod.Patch, path + "/status", employee, new { status });

Task<JsonElement> Move(string type, int center, HttpStatusCode expected = OK) =>
    Send(HttpMethod.Post, movementPath, employee, new { movementType = type, centerId = center }, expected);

async Task Race(string movementType, int firstCenter, int secondCenter)
{
    async Task<HttpStatusCode> Attempt(int centerId)
    {
        using var request = new HttpRequestMessage(HttpMethod.Post, movementPath);
        request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", employee);
        request.Content = JsonContent.Create(new { movementType, centerId });
        using var response = await http.SendAsync(request);
        return response.StatusCode;
    }

    var results = await Task.WhenAll(Attempt(firstCenter), Attempt(secondCenter));
    Check(results.Contains(OK) && results.Contains(Conflict), $"Concurrent {movementType}: {string.Join(", ", results)}");
}

async Task CheckArrivalAndStatusUpdate(int centerId)
{
    string shipmentPath = await CreateShipment();
    await using var transaction = await database.Database.BeginTransactionAsync();
    await database.Database.ExecuteSqlInterpolatedAsync(
        $"""SELECT 1 FROM "DistributionCenters" WHERE "Id" = {centerId} FOR UPDATE""");
    int testPid = await database.Database.SqlQuery<int>($"SELECT pg_backend_pid() AS \"Value\"").SingleAsync();

    // Pause arrival at the center after it has locked the shipment
    var arriving = Send(HttpMethod.Post, shipmentPath + "/movements", employee, new { movementType = "Arrival", centerId });
    int arrivalPid = await WaitForBlockedRequest(testPid);
    var updating = Send(HttpMethod.Patch, shipmentPath + "/status", employee, new { status = "In Transit" });
    await WaitForBlockedRequest(arrivalPid);
    await transaction.CommitAsync();

    var arrived = await arriving;
    Check(arrived.GetProperty("status").GetString() == "Registered" &&
          arrived.GetProperty("history").GetArrayLength() == 2, "Arrival saw the wrong shipment state");
    var updated = await updating;
    var saved = await Send(HttpMethod.Get, shipmentPath, employee);
    foreach (var shipment in new[] { updated, saved })
    {
        Check(shipment.GetProperty("currentCenterId").Deserialize<int?>() == centerId, "Status update lost the arrival center");
        var history = shipment.GetProperty("history").Deserialize<Entry[]>(JsonSerializerOptions.Web)!;
        Check(history is [{ EventType: "Status Update", Status: "Registered" },
                          { EventType: "Arrival", Status: "Registered" },
                          { EventType: "Status Update", Status: "In Transit" }], "Arrival must precede the status update");
    }
}

async Task<int> WaitForBlockedRequest(int blocker)
{
    await using var observer = new AppDbContext(options);
    using var timeout = new CancellationTokenSource(TimeSpan.FromSeconds(4));
    while (true)
    {
        int pid = await observer.Database.SqlQuery<int>($"""
            SELECT pid AS "Value" FROM pg_stat_activity WHERE {blocker} = ANY(pg_blocking_pids(pid))
            """).FirstOrDefaultAsync(timeout.Token);
        if (pid != 0) return pid;
        await Task.Delay(20, timeout.Token);
    }
}

async Task<Entry[]> History() =>
    (await Send(HttpMethod.Get, path + "/history", employee)).Deserialize<Entry[]>(JsonSerializerOptions.Web)!;

async Task VerifyState(string status, int? currentCenter, int count, string? movement = null, int? eventCenter = null)
{
    var shipment = await Send(HttpMethod.Get, path, employee);
    Check(shipment.GetProperty("status").GetString() == status, "Unexpected shipment status");
    Check(shipment.GetProperty("currentCenterId").Deserialize<int?>() == currentCenter, "Unexpected current center");
    var history = await History();
    Check(history.Length == count && history[0].EventType == "Status Update", "Unexpected history");
    Check(history.All(e => e.Timestamp.Kind == DateTimeKind.Utc), "Expected UTC timestamps");
    Check(history.SequenceEqual(history.OrderBy(e => e.Timestamp)), "History is out of order");
    if (movement != null)
        Check(history[^1].EventType == movement && history[^1].CenterId == (eventCenter ?? currentCenter) &&
            history[^1].Status == status, "Unexpected movement entry");
}

async Task<JsonElement> Send(HttpMethod method, string uri, string? token, object? body = null, HttpStatusCode expected = OK)
{
    using var request = new HttpRequestMessage(method, uri);
    if (token != null)
        request.Headers.Authorization = new AuthenticationHeaderValue("Bearer", token);
    if (body != null)
        request.Content = JsonContent.Create(body);
    using var response = await http.SendAsync(request);
    Check(response.StatusCode == expected, $"{method} {uri}: expected {expected}, got {response.StatusCode}");
    return await response.Content.ReadFromJsonAsync<JsonElement>();
}

static void Check(bool success, string message)
{
    if (!success) throw new Exception(message);
}

static string RequiredSetting(string key) =>
    Environment.GetEnvironmentVariable(key) ?? throw new Exception($"Set {key} for the test database and servers");

record Center(int Id, string Name);
record Entry(string Status, DateTime Timestamp, string EventType, int? CenterId);
