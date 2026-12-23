package com.xiaoyibang.domain;

public enum EscrowStatus {
    NONE(0, "未冻结"), FROZEN(1, "托管中"), RELEASED(2, "已放款"), REFUNDED(3, "已退款");

    public final int code;
    public final String label;

    EscrowStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static EscrowStatus of(int code) {
        for (EscrowStatus value : values()) if (value.code == code) return value;
        throw new IllegalArgumentException("未知担保状态：" + code);
    }
}
