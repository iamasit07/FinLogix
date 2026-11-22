package com.northstarcoders.finlogix.model.enums;

public enum Role {
    SHOP_OWNER(3),
    ACCOUNTANT(2),
    STOREKEEPER(2),
    PROCUREMENT_CLERK(1),
    SALES_OFFICER(1);

    private final int authorityLevel;

    Role(int authorityLevel) {
        this.authorityLevel = authorityLevel;
    }

    public int getAuthorityLevel() {
        return authorityLevel;
    }
}
