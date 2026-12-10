package via.sep3.parceltracking.exception;

//thrown when C# answers NOT_FOUND for a center
//the existing translateError would turn NOT_FOUND into "shipment not found", which would be wrong here
public class CenterNotFoundException extends RuntimeException
{
  public CenterNotFoundException(int centerId)
  {
    super("Distribution center not found: " + centerId);
  }
}
