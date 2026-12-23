package com.xiaoyibang.entity;

import java.time.LocalDateTime;

public class Message {
    public long id;
    public String bizType;
    public long bizId;
    public long senderId;
    public String senderName;
    public String content;
    public LocalDateTime createdAt;
}
