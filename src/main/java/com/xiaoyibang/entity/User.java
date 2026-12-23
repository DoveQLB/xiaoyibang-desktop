package com.xiaoyibang.entity;

import com.xiaoyibang.domain.Role;

import java.time.LocalDateTime;

public class User {
    public long id;
    public String studentNo;
    public String passwordHash;
    public String name;
    public String nickname;
    public String campus;
    public String dormBuilding;
    public int trustScore;
    public Role role;
    public byte[] avatar;
    public String avatarMime;
    public boolean enabled;
    public LocalDateTime createdAt;

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    /** 对外展示名称：优先使用用户自定义昵称，旧数据为空时才回退实名。 */
    public String displayName() {
        return nickname == null || nickname.trim().isEmpty() ? name : nickname.trim();
    }
}
