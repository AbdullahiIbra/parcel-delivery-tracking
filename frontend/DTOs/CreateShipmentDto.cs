using System.ComponentModel.DataAnnotations;

namespace ParcelDeliveryTracking.Frontend.DTOs;

// Proposed shipment-registration REST request.
// Mateo's S04-T02 API must accept the same JSON structure.
public class CreateShipmentDto : IValidatableObject
{
    [Required(ErrorMessage = "Please enter the sender's name.")]
    public string Sender { get; set; } = "";

    [Required(ErrorMessage = "Please enter the recipient's name.")]
    public string Recipient { get; set; } = "";

    // Set only after the employee finds and confirms an active Customer.
    [Required(ErrorMessage = "Please select a customer.")]
    [Range(1, int.MaxValue, ErrorMessage = "Please select a valid customer.")]
    public int? CustomerId { get; set; }

    // Keep separate address snapshots for sender and recipient.
    public ContactDetailsDto SenderContact { get; set; } = new();

    public ContactDetailsDto RecipientContact { get; set; } = new();

    [Required(ErrorMessage = "Please enter a parcel description.")]
    public string ParcelDescription { get; set; } = "";

    // Nullable distinguishes an empty field from an entered zero.
    [Required(ErrorMessage = "Please enter the weight in kilograms.")]
    public decimal? Weight { get; set; }

    // Dimensions are optional, but must be supplied together.
    public decimal? LengthCm { get; set; }
    public decimal? WidthCm { get; set; }
    public decimal? HeightCm { get; set; }

    public IEnumerable<ValidationResult> Validate(
        ValidationContext validationContext)
    {
        if (Weight.HasValue && Weight.Value <= 0)
        {
            yield return new ValidationResult(
                "Weight must be greater than zero.",
                new[] { nameof(Weight) });
        }

        bool anyDimension =
            LengthCm.HasValue || WidthCm.HasValue || HeightCm.HasValue;

        bool allDimensions =
            LengthCm.HasValue && WidthCm.HasValue && HeightCm.HasValue;

        if (anyDimension && !allDimensions)
        {
            yield return new ValidationResult(
                "Enter all three dimensions, or leave all three empty.",
                new[] { nameof(LengthCm), nameof(WidthCm), nameof(HeightCm) });
        }

        // Measurements match the existing schema's two-decimal precision.
        var measurements = new (string Name, decimal? Value)[]
        {
            (nameof(Weight), Weight),
            (nameof(LengthCm), LengthCm),
            (nameof(WidthCm), WidthCm),
            (nameof(HeightCm), HeightCm)
        };

        foreach (var measurement in measurements)
        {
            if (!measurement.Value.HasValue)
            {
                continue;
            }

            decimal value = measurement.Value.Value;

            if (measurement.Name != nameof(Weight) && value <= 0)
            {
                yield return new ValidationResult(
                    "Dimensions must be greater than zero.",
                    new[] { measurement.Name });
            }

            if (decimal.Round(value, 2) != value)
            {
                yield return new ValidationResult(
                    "Use at most two decimal places.",
                    new[] { measurement.Name });
            }
        }
    }
}
