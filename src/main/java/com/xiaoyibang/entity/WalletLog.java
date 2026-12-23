package com.xiaoyibang.entity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class WalletLog {
    public long id;
    public long userId;
    public String userName;
    public String bizType;
    public long bizId;
    public BigDecimal balanceChange;
    public BigDecimal frozenChange;
    public BigDecimal balanceAfter;
    public BigDecimal frozenAfter;
    public String remark;
    public LocalDateTime createdAt;
}
