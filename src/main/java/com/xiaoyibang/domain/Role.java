package com.xiaoyibang.domain;

public enum Role {
    USER("普通学生"), ADMIN("系统管理员");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
