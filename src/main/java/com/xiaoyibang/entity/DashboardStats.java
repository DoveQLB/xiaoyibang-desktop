package com.xiaoyibang.entity;

import java.math.BigDecimal;

public class DashboardStats {
    public int userCount;
    public int activeUserCount;
    public int disabledUserCount;
    public int riskUserCount;
    public int onSaleItemCount;
    public int soldItemCount;
    public int waitingTaskCount;
    public int activeTaskCount;
    public int completedTaskCount;
    public int inProgressOrderCount;
    public int completedOrderCount;
    public int pendingComplaintCount;
    public BigDecimal escrowPool = BigDecimal.ZERO;
    public BigDecimal transactionVolume = BigDecimal.ZERO;
}
