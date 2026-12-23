package com.xiaoyibang.domain;

public enum OrderStatus {
    IN_PROGRESS(0, "担保交易中"), COMPLETED(1, "已完成"), CANCELLED(2, "已取消");

    public final int code;
    public final String label;

    OrderStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static OrderStatus of(int code) {
        for (OrderStatus value : values()) if (value.code == code) return value;
        throw new IllegalArgumentException("未知订单状态：" + code);
    }
}
