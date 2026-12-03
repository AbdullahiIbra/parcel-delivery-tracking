package via.sep3.parceltracking.security;

import via.sep3.parceltracking.exception.UnauthorizedException;

public enum Role {
    CUSTOMER("Customer"),
    EMPLOYEE("Employee"),
    ADMINISTRATOR("Administrator");

    private final String value;

    Role(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public static Role fromValue(String rawRole) {
        if (rawRole != null) {
            for (Role role : values()) {
                if (role.value.equals(rawRole)) {
                    return role;
                }
            }
        }
        throw new UnauthorizedException("Invalid account role");
    }
}