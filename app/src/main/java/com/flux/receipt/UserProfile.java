package com.flux.receipt;

public final class UserProfile {
    public final String userId;
    public final String userName;
    public final String roleName;
    public final String userType;
    public final String phone;
    public final String logisticsOrganization;
    public final String permissionType;
    public final String permissionOrganizationCode;

    public UserProfile(
            String userId,
            String userName,
            String roleName,
            String userType,
            String phone,
            String logisticsOrganization,
            String permissionType,
            String permissionOrganizationCode
    ) {
        this.userId = safe(userId);
        this.userName = safe(userName);
        this.roleName = safe(roleName);
        this.userType = safe(userType);
        this.phone = safe(phone);
        this.logisticsOrganization = safe(logisticsOrganization);
        this.permissionType = safe(permissionType);
        this.permissionOrganizationCode = safe(permissionOrganizationCode);
    }

    public String displayUserName() {
        return userName.isEmpty() ? "未提供用户名" : userName;
    }

    public String displayLogisticsOrganization() {
        return logisticsOrganization.isEmpty() ? "未提供物流机构" : logisticsOrganization;
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
