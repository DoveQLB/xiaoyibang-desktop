package com.xiaoyibang.domain;

public enum ItemStatus {
    ON_SALE(0, "在售"), LOCKED(1, "交易中"), SOLD(2, "已售出"), OFF_SHELF(3, "已下架");

    public final int code;
    public final String label;

    ItemStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static ItemStatus of(int code) {
        for (ItemStatus value : values()) if (value.code == code) return value;
        throw new IllegalArgumentException("未知物品状态：" + code);
    }
}
