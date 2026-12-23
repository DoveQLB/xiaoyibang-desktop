package com.xiaoyibang.entity;

import java.time.LocalDateTime;

public class TrustLog {
    public long id;
    public long userId;
    public String userName;
    public int delta;
    public int scoreAfter;
    public String reason;
    public String bizType;
    public long bizId;
    public LocalDateTime createdAt;
}
