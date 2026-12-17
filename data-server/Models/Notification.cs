namespace ParcelDeliveryTracking.DataServer.Models;

//one row in a customers inbox, created from the RabbitMQ event
public class Notification
{
  public int Id { get; set; }
  
  //events eventId (UUID) is unique in db, if RabbitMq delivers the same event twice, the second 
  //save fails and no duplicate inbox row is created
  public Guid SourceEventId { get; set; }
  
  //who may see it = links to users, so it must be a real account
  public int CustomerId { get; set; }
  
  //the notification must point to the history entry = StatusHistory row caused it
  public int ShipmentId { get; set; }
  public int TrackingEventId { get; set; }
  
  //copied from the event, so the inbox can show them without extra lookups
  public string TrackingNumber { get; set; } = "";
  public string OldStatus { get; set; } = "";
  public string NewStatus { get; set; } = "";
  
  //when the status changed from the event, and when we save it 
  public DateTime OccurredAt { get; set; }
  public DateTime ReceivedAt { get; set; } = DateTime.UtcNow;
}