using Grpc.Core;
using Microsoft.EntityFrameworkCore;
using ParcelDeliveryTracking.DataServer.Data;
using ParcelDeliveryTracking.DataServer.Models;
using ParcelDeliveryTracking.DataServer.Protos;

namespace ParcelDeliveryTracking.DataServer.Services;

public class ShipmentGrpcService : ShipmentService.ShipmentServiceBase
{
    private readonly AppDbContext database;

    public ShipmentGrpcService(AppDbContext database)
    {
        this.database = database;
    }

    public override async Task<ShipmentResponse> CreateShipment(
        CreateShipmentRequest request,
        ServerCallContext context)
    {
        if (string.IsNullOrWhiteSpace(request.Sender) ||
            string.IsNullOrWhiteSpace(request.Recipient))
        {
            throw new RpcException(new Status(
                StatusCode.InvalidArgument,
                "Sender and recipient are required"));
        }

        if (request.HasCustomerId && !await database.Users.AnyAsync(
            u => u.Id == request.CustomerId && u.Role == "Customer" && u.AccountStatus == "Active",
            context.CancellationToken))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Customer must be an active customer"));
        }

        DateTime createdAt = DateTime.UtcNow;
        createdAt = createdAt.AddTicks(-(createdAt.Ticks % TimeSpan.TicksPerMicrosecond));

        var shipment = new Shipment
        {
            TrackingNumber = Guid.NewGuid().ToString("N"),
            Sender = request.Sender.Trim(),
            Recipient = request.Recipient.Trim(),
            SenderStreetAddress = OptionalText(request.SenderContact?.StreetAddress),
            SenderPostalCode = OptionalText(request.SenderContact?.PostalCode),
            SenderCity = OptionalText(request.SenderContact?.City),
            SenderCountry = OptionalText(request.SenderContact?.Country),
            SenderEmail = OptionalText(request.SenderContact?.Email),
            SenderPhoneNumber = OptionalText(request.SenderContact?.PhoneNumber),
            RecipientStreetAddress = OptionalText(request.RecipientContact?.StreetAddress),
            RecipientPostalCode = OptionalText(request.RecipientContact?.PostalCode),
            RecipientCity = OptionalText(request.RecipientContact?.City),
            RecipientCountry = OptionalText(request.RecipientContact?.Country),
            RecipientEmail = OptionalText(request.RecipientContact?.Email),
            RecipientPhoneNumber = OptionalText(request.RecipientContact?.PhoneNumber),
            CustomerId = request.HasCustomerId ? request.CustomerId : null,
            ParcelDescription = OptionalText(request.ParcelDescription),
            Weight = request.HasWeight ? Measurement(request.Weight) : null,
            LengthCm = request.HasLengthCm ? Measurement(request.LengthCm) : null,
            WidthCm = request.HasWidthCm ? Measurement(request.WidthCm) : null,
            HeightCm = request.HasHeightCm ? Measurement(request.HeightCm) : null,
            Status = "Registered",
            CreatedAt = createdAt
        };

        shipment.History.Add(new StatusHistory
        {
            Status = shipment.Status,
            Timestamp = createdAt
        });

        database.Shipments.Add(shipment);
        await database.SaveChangesAsync(context.CancellationToken);

        return ToResponse(shipment);
    }

    public override async Task<ShipmentResponse> GetShipment(
        GetShipmentRequest request,
        ServerCallContext context)
    {
        Shipment? shipment = await database.Shipments
            .AsNoTracking()
            .Include(item => item.History)
            .FirstOrDefaultAsync(
                item => item.TrackingNumber == request.TrackingNumber,
                context.CancellationToken);

        if (shipment is null)
        {
            throw new RpcException(new Status(
                StatusCode.NotFound,
                "Shipment not found"));
        }

        return ToResponse(shipment);
    }

    public override async Task<ShipmentListResponse> ListCustomerShipments(
        ListCustomerShipmentsRequest request,
        ServerCallContext context)
    {
        if (request.CustomerId <= 0)
        {
            throw new RpcException(new Status(
                StatusCode.InvalidArgument,
                "Customer ID must be positive"));
        }

        List<Shipment> shipments = await database.Shipments
            .AsNoTracking()
            .Include(item => item.History)
            .Where(item => item.CustomerId == request.CustomerId)
            .OrderByDescending(item => item.CreatedAt)
            .ThenByDescending(item => item.Id)
            .ToListAsync(context.CancellationToken);

        var response = new ShipmentListResponse();
        response.Shipments.AddRange(shipments.Select(ToResponse));
        return response;
    }

    public override async Task<ShipmentListResponse> SearchShipments(
        SearchShipmentsRequest request,
        ServerCallContext context)
    {
        IQueryable<Shipment> query = database.Shipments
            .AsNoTracking()
            .Include(item => item.History);

        if (!string.IsNullOrWhiteSpace(request.Status))
        {
            string statusFilter = request.Status.Trim();
            if (!IsValidStatus(statusFilter))
            {
                throw new RpcException(new Status(
                    StatusCode.InvalidArgument,
                    "Unknown shipment status"));
            }

            query = query.Where(item => item.Status == statusFilter);
        }

        if (!string.IsNullOrWhiteSpace(request.Query))
        {
            string term = request.Query.Trim().ToLowerInvariant();
            query = query.Where(item =>
                item.TrackingNumber.ToLower().Contains(term) ||
                item.Sender.ToLower().Contains(term) ||
                item.Recipient.ToLower().Contains(term) ||
                (item.ParcelDescription != null && item.ParcelDescription.ToLower().Contains(term)));
        }

        List<Shipment> shipments = await query
            .OrderByDescending(item => item.CreatedAt)
            .ThenByDescending(item => item.Id)
            .ToListAsync(context.CancellationToken);

        var response = new ShipmentListResponse();
        response.Shipments.AddRange(shipments.Select(ToResponse));
        return response;
    }

    public override async Task<CenterListResponse> ListActiveCenters(
        ListActiveCentersRequest request,
        ServerCallContext context)
    {
        var centers = await database.DistributionCenters
            .Where(c => c.IsActive)
            .OrderBy(c => c.Id)
            .Select(c => new CenterSummary { Id = c.Id, Name = c.Name, IsActive = c.IsActive})

            .ToListAsync(context.CancellationToken);

        var response = new CenterListResponse();
        response.Centers.AddRange(centers);
        return response;
    }
    
    //Admin list = every center, active + inactive
    public override async Task<CenterListResponse> ListAllCenters(
        ListAllCentersRequest request,
        ServerCallContext context)
    {
        var centers = await database.DistributionCenters
            .AsNoTracking() //read-only query, so EF doesnt need to track changes
            .OrderBy(c => c.Id) //same order as the proto comment promises
            //turn each db row (DistributionCenter) in to gRPC message (CenterSummary)
            .Select(c => new CenterSummary { Id = c.Id, Name = c.Name, IsActive = c.IsActive })
            .ToListAsync(context.CancellationToken);

        var response = new CenterListResponse();
        response.Centers.AddRange(centers);
        return response;
    }
    
    //Activate or deactivate one center = only admin can call this
    public override async Task<CenterSummary> SetCenterActive(
        SetCenterActiveRequest request,
        ServerCallContext context)
    {
        if (request.CenterId <= 0)
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument,
                "Center ID must be positive"));
        }

        var token = context.CancellationToken;
        
        //Transaction: the parcel chack and the change happen as one unit, so nothing can arrive "in between"
        await using var transaction = await database.Database.BeginTransactionAsync(token);
        
        //FOR UPDATE locks this center's row:
        // - waits until movements in progress are finished
        // - new movements at this center wait until we commit, then see the new state
        var center = await database.DistributionCenters
            .FromSql($"""SELECT * FROM "DistributionCenters" WHERE "Id" = {request.CenterId} FOR UPDATE""")
            .SingleOrDefaultAsync(token);

        if (center is null)
        {
            throw new RpcException(new Status(StatusCode.NotFound,
                "Distribution center not found"));
        }
        
        //only do smth if the state really changes
        //clicking "Activate" on an active center just returns it unchanged
        if (center.IsActive != request.IsActive)
        {
            if (!request.IsActive)
            {
                //a center with parcels still at it cant be deactivated, bc inactive centers allow no departure = parcels would get stuck
                int shipmentsHere = await database.Shipments
                    .CountAsync(s => s.CurrentCenterId == center.Id, token);

                if (shipmentsHere > 0)
                {
                    //failed_precondition = 409 with message
                    throw new RpcException(new Status(StatusCode.FailedPrecondition,
                        $"{center.Name} still has {shipmentsHere} shipment(s). " + 
                        "Record their departure before deactivating it."));
                }
            }

            center.IsActive = request.IsActive; //EF tracks change
            await database.SaveChangesAsync(token); //and sends update here
        }

        //handling a race condition:
        //if arrival is first: deactivation waits for it to finish, than it counts the parcel that just arrived and refuses with 409
        //if deactivation first: the arrival waits for it to finish, than sees that Aalborg is inactive and is rejected with 400
        //either ways no parcel ends up stuck
        await transaction.CommitAsync(token); //releases the lock
        return new CenterSummary
        {
            Id = center.Id,
            Name = center.Name,
            IsActive = center.IsActive
        };
    }

    public override async Task<ShipmentResponse> RecordMovement(
        RecordMovementRequest request,
        ServerCallContext context)
    {
        if (string.IsNullOrWhiteSpace(request.TrackingNumber) || request.CenterId <= 0 ||
            request.MovementType is not ("Arrival" or "Departure"))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument,
                "A tracking number, positive center ID and movement type (Arrival or Departure) are required"));
        }

        var token = context.CancellationToken;
        await using var transaction = await database.Database.BeginTransactionAsync(token);

        var shipment = await LoadShipmentForUpdate(request.TrackingNumber, token);

        // Keep the selected center active until the movement is saved
        var center = await database.DistributionCenters
            .FromSql($"""SELECT * FROM "DistributionCenters" WHERE "Id" = {request.CenterId} FOR SHARE""")
            .AsNoTracking()
            .SingleOrDefaultAsync(token);
        if (center is null || !center.IsActive)
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument, "Select an active distribution center"));
        }

        if (request.MovementType == "Arrival")
        {
            if (shipment.Status is not ("Registered" or "In Transit") || shipment.CurrentCenterId.HasValue)
            {
                throw new RpcException(new Status(StatusCode.FailedPrecondition,
                    "Arrival requires a Registered or In Transit shipment with no current center"));
            }
            shipment.CurrentCenterId = center.Id;
        }
        else
        {
            if (shipment.Status != "In Transit" || shipment.CurrentCenterId != center.Id)
            {
                throw new RpcException(new Status(StatusCode.FailedPrecondition,
                    "Departure requires an In Transit shipment at the selected center"));
            }
            shipment.CurrentCenterId = null;
        }

        shipment.History.Add(new StatusHistory
        {
            Status = shipment.Status,
            EventType = request.MovementType,
            CenterId = center.Id,
            Timestamp = DateTime.UtcNow
        });

        await database.SaveChangesAsync(token);
        await transaction.CommitAsync(token);
        return ToResponse(shipment);
    }

    public override async Task<ShipmentResponse> UpdateShipmentStatus(
        UpdateShipmentStatusRequest request,
        ServerCallContext context){
        var token = context.CancellationToken;
        await using var transaction = await database.Database.BeginTransactionAsync(token);
        var shipment = await LoadShipmentForUpdate(request.TrackingNumber, token);

        ValidateStatusTransition(shipment, request.Status);

        string oldStatus = shipment.Status;
        shipment.Status = request.Status;

        DateTime timestamp = DateTime.UtcNow;
        timestamp = timestamp.AddTicks(-(timestamp.Ticks % TimeSpan.TicksPerMicrosecond));

        var savedEvent = new StatusHistory{
            Status = shipment.Status,
            Timestamp = timestamp
        };

        shipment.History.Add(savedEvent);

        await database.SaveChangesAsync(token);
        await transaction.CommitAsync(token);

        var response = ToResponse(shipment);
        response.SavedStatusChange = new SavedStatusChange{
            ShipmentId = shipment.Id,
            TrackingEventId = savedEvent.Id,
            OldStatus = oldStatus,
            OccurredAt = savedEvent.Timestamp.ToString("O")
        };

        return response;
    }

    public static void ValidateStatusTransition(Shipment shipment, string status)
    {
        if (!IsValidStatus(status))
        {
            throw new RpcException(new Status(
                StatusCode.InvalidArgument,
                "Unknown shipment status"));
        }

        bool validTransition = (shipment.Status, status) switch
        {
            ("Registered", "In Transit") => true,
            ("In Transit", "Out for Delivery") => true,
            ("Out for Delivery", "Delivered") => true,
            _ => false
        };

        if (!validTransition)
        {
            throw new RpcException(new Status(
                StatusCode.FailedPrecondition,
                "Invalid shipment status transition"));
        }

        if (shipment.Status == "Registered" &&
            status == "In Transit" &&
            shipment.CurrentCenterId is null)
        {
            throw new RpcException(new Status(
                StatusCode.FailedPrecondition,
                "First arrival at a distribution center is required"));
        }

        if (shipment.Status == "In Transit" &&
            status == "Out for Delivery" &&
            (shipment.CurrentCenterId.HasValue ||
             !shipment.History.Any(entry => entry.EventType == "Departure")))
        {
            throw new RpcException(new Status(
                StatusCode.FailedPrecondition,
                "Departure from a distribution center is required"));
        }
    }

    private async Task<Shipment> LoadShipmentForUpdate(string trackingNumber, CancellationToken token)
    {
        var shipment = await database.Shipments
            .FromSql($"""SELECT * FROM "Shipments" WHERE "TrackingNumber" = {trackingNumber} FOR UPDATE""")
            .SingleOrDefaultAsync(token);
        if (shipment is null)
        {
            throw new RpcException(new Status(StatusCode.NotFound, "Shipment not found"));
        }

        // Read history after taking the lock so it includes the previous writer's entry
        await database.Entry(shipment).Collection(s => s.History).LoadAsync(token);
        return shipment;
    }

    private static bool IsValidStatus(string status) =>
        status is "Registered" or "In Transit" or "Out for Delivery" or "Delivered";

    private static string? OptionalText(string? value) =>
        string.IsNullOrWhiteSpace(value) ? null : value.Trim();

    private static decimal Measurement(double value)
    {
        if (!double.IsFinite(value) || value <= 0 || value > 99999999.99 || value != Math.Round(value, 2))
        {
            throw new RpcException(new Status(StatusCode.InvalidArgument,
                "Measurements must be positive, at most 99999999.99 and have at most two decimal places"));
        }

        return (decimal)value;
    }

    private static ContactDetails? ToContactDetails(
        string? streetAddress,
        string? postalCode,
        string? city,
        string? country,
        string? email,
        string? phoneNumber)
    {
        if (streetAddress is null && postalCode is null && city is null &&
            country is null && email is null && phoneNumber is null)
        {
            return null;
        }

        return new ContactDetails
        {
            StreetAddress = streetAddress ?? "",
            PostalCode = postalCode ?? "",
            City = city ?? "",
            Country = country ?? "",
            Email = email ?? "",
            PhoneNumber = phoneNumber ?? ""
        };
    }

    private static ShipmentResponse ToResponse(Shipment shipment)
    {
        var response = new ShipmentResponse
        {
            TrackingNumber = shipment.TrackingNumber,
            Sender = shipment.Sender,
            Recipient = shipment.Recipient,
            Status = shipment.Status,
            CreatedAt = shipment.CreatedAt.ToUniversalTime().ToString("O"),
            ParcelDescription = shipment.ParcelDescription ?? ""
        };

        if (shipment.CurrentCenterId.HasValue)
        {
            response.CurrentCenterId = shipment.CurrentCenterId.Value;
        }

        if (shipment.CustomerId.HasValue)
        {
            response.CustomerId = shipment.CustomerId.Value;
        }

        ContactDetails? senderContact = ToContactDetails(
            shipment.SenderStreetAddress,
            shipment.SenderPostalCode,
            shipment.SenderCity,
            shipment.SenderCountry,
            shipment.SenderEmail,
            shipment.SenderPhoneNumber);
        if (senderContact is not null)
        {
            response.SenderContact = senderContact;
        }

        ContactDetails? recipientContact = ToContactDetails(
            shipment.RecipientStreetAddress,
            shipment.RecipientPostalCode,
            shipment.RecipientCity,
            shipment.RecipientCountry,
            shipment.RecipientEmail,
            shipment.RecipientPhoneNumber);
        if (recipientContact is not null)
        {
            response.RecipientContact = recipientContact;
        }

        if (shipment.Weight.HasValue)
        {
            response.Weight = (double)shipment.Weight.Value;
        }

        if (shipment.LengthCm.HasValue)
        {
            response.LengthCm = (double)shipment.LengthCm.Value;
        }

        if (shipment.WidthCm.HasValue)
        {
            response.WidthCm = (double)shipment.WidthCm.Value;
        }

        if (shipment.HeightCm.HasValue)
        {
            response.HeightCm = (double)shipment.HeightCm.Value;
        }

        foreach (StatusHistory entry in shipment.History
            .OrderBy(h => h.Timestamp)
            .ThenBy(h => h.Id))
        {
            var historyEntry = new StatusHistoryEntry
            {
                Status = entry.Status,
                EventType = entry.EventType,
                Timestamp = entry.Timestamp.ToUniversalTime().ToString("O")
            };
            if (entry.CenterId.HasValue)
            {
                historyEntry.CenterId = entry.CenterId.Value;
            }
            response.History.Add(historyEntry);
        }

        return response;
    }
}