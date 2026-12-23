package com.xiaoyibang.entity;

import java.math.BigDecimal;

public class Wallet {
    public long userId;
    public BigDecimal balance = BigDecimal.ZERO;
    public BigDecimal frozen = BigDecimal.ZERO;
    public int version;
}
