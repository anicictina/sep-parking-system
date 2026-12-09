package rs.sep.psp.identity;

public enum PortalRole {
    SUPER_ADMIN,
    MERCHANT_USER;

    public String apiName() {
        return this == MERCHANT_USER ? "MERCHANT" : name();
    }
}
