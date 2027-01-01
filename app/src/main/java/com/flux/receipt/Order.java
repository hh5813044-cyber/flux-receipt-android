package com.flux.receipt;

import java.util.Objects;

public final class Order {
    public final String orderStatus;
    public final String ownerCode;
    public final String originalOrderNo;
    public final String orderAttribute;
    public final String imageStatus;
    public final String waybillNo;
    public final String receivingCompany;
    public final String receivingAddress;
    public final String signStatus;
    public final String orderDate;
    public final String dispatcher;
    public final String ownerName;
    public final String quantity;
    public final String remark;
    public final String orderNo;
    public final String signTime;
    public final String keyId;

    public Order(
            String orderStatus,
            String ownerCode,
            String originalOrderNo,
            String orderAttribute,
            String imageStatus,
            String waybillNo,
            String receivingCompany,
            String receivingAddress,
            String signStatus,
            String orderDate,
            String dispatcher,
            String ownerName,
            String quantity,
            String remark,
            String orderNo,
            String signTime,
            String keyId) {
        this.orderStatus = safe(orderStatus);
        this.ownerCode = safe(ownerCode);
        this.originalOrderNo = safe(originalOrderNo);
        this.orderAttribute = safe(orderAttribute);
        this.imageStatus = safe(imageStatus);
        this.waybillNo = safe(waybillNo);
        this.receivingCompany = safe(receivingCompany);
        this.receivingAddress = safe(receivingAddress);
        this.signStatus = safe(signStatus);
        this.orderDate = safe(orderDate);
        this.dispatcher = safe(dispatcher);
        this.ownerName = safe(ownerName);
        this.quantity = safe(quantity);
        this.remark = safe(remark);
        this.orderNo = safe(orderNo);
        this.signTime = safe(signTime);
        this.keyId = safe(keyId).isEmpty() ? this.orderNo : safe(keyId);
    }

    public boolean hasUploadedImage() {
        return "已上传".equals(imageStatus);
    }

    public String displayOwnerName() {
        return ownerName.isEmpty() ? "未提供货主名称" : ownerName;
    }

    public boolean sameOrder(Order other) {
        return other != null && Objects.equals(keyId, other.keyId);
    }

    private static String safe(String value) {
        return value == null ? "" : value.trim();
    }
}
