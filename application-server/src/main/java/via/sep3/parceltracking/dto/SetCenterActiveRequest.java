package via.sep3.parceltracking.dto;

import jakarta.validation.constraints.NotNull;

//Boolean (capital B) instead of boolean: a missing "active" becomes null and @NotNull
// rejects it with 400. A plain boolean would silently become false and deactivate the centre.
public record SetCenterActiveRequest(@NotNull Boolean active)
{
}
