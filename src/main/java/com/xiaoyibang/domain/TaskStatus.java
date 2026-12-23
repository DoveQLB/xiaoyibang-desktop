package com.xiaoyibang.domain;

public enum TaskStatus {
    WAITING(0, "待接单"), ACCEPTED(1, "已接单"), PICKED_UP(2, "已取件"),
    DELIVERED(3, "已送达"), COMPLETED(4, "已完成"), CANCELLED(5, "已取消");

    public final int code;
    public final String label;

    TaskStatus(int code, String label) {
        this.code = code;
        this.label = label;
    }

    public static TaskStatus of(int code) {
        for (TaskStatus value : values()) if (value.code == code) return value;
        throw new IllegalArgumentException("未知任务状态：" + code);
    }

    /** 严格状态机：只允许下一步，正常流程不能越级或回退。 */
    public boolean canAdvanceTo(TaskStatus next) {
        switch (this) {
            case WAITING: return next == ACCEPTED || next == CANCELLED;
            case ACCEPTED: return next == PICKED_UP || next == CANCELLED;
            case PICKED_UP: return next == DELIVERED || next == CANCELLED;
            case DELIVERED: return next == COMPLETED || next == CANCELLED;
            default: return false;
        }
    }
}
