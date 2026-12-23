package com.xiaoyibang.entity;

import java.time.LocalDateTime;

public class AuditLog {
    public long id;
    public long operatorId;
    public String operatorName;
    public String action;
    public String targetType;
    public long targetId;
    public String detail;
    public LocalDateTime createdAt;
}
