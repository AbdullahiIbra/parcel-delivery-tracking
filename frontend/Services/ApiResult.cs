namespace ParcelDeliveryTracking.Frontend.Services;
 
//result of REST call (either the value or the status code that explains failure)
//lets pages choose messages by status code instead of catching exceptions
public class ApiResult<T>
{
    //get + set can be read and changed anytime, but get + init can be read anytime and only set once (at creation)
    public bool IsSuccess { get; private init; }
    public T? Value { get; private init; }
    
    //HTTP status code or 0, when Java server couldn't be reached at all
    public int StatusCode { get; private init; }

    public static ApiResult<T> Success(T value, int statusCode) =>
        new() { IsSuccess = true, Value = value, StatusCode = statusCode };

    public static ApiResult<T> Failure(int statusCode) =>
        new() { IsSuccess = false, StatusCode = statusCode };
}