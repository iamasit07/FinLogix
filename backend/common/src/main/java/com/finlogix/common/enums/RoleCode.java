package com.finlogix.common.enums;

/**
 * Single-shop staff roles matching {@code roles.role_code} and authority levels
 * 1..3.
 */
public enum RoleCode {
    ROLE_SHOP_OWNER(1, "Shop Owner"),
    ROLE_ACCOUNTANT(2, "Accountant"),
    ROLE_STOREKEEPER(3, "Storekeeper"),
    ROLE_PROCUREMENT_CLERK(3, "Procurement Clerk"),
    ROLE_SALES_OFFICER(3, "Sales Officer");

    private final int authorityLevel;
    private final String displayName;

    RoleCode(int authorityLevel, String displayName) {
        this.authorityLevel = authorityLevel;
        this.displayName = displayName;
    }

    public int getAuthorityLevel() {
        return authorityLevel;
    }

    public String getDisplayName() {
        return displayName;
    }
}
