using ParcelDeliveryTracking.Frontend.DTOs;

namespace ParcelDeliveryTracking.Frontend.Services;

public interface ICustomerNotificationService
{
    //the signed-in customer's notifications, newest first
    Task<ApiResult<List<NotificationDto>>> GetMyNotificationsAsync();
}