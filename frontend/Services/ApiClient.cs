using System.Net;

namespace ParcelDeliveryTracking.Frontend.Services;

//shared sender for REST calls (ApiClient in S03-T01)
public class ApiClient
{
    private readonly HttpClient client;

    public ApiClient(HttpClient client)
    {
        this.client = client;
    }
    
    //sends a JSON body and returns the raw response = callers decide what each status means
    public Task<HttpResponseMessage> SendAsync<TRequest>
        (HttpMethod method, string path, TRequest body)
    {
        var message = new HttpRequestMessage(method, path)
        {
            //serialize with web defaults, so FullName becomes fullName as Java expects
            Content = JsonContent.Create(body)
        };
        return client.SendAsync(message);
    }
}