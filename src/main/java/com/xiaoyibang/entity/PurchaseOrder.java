package com.xiaoyibang.entity;

import com.xiaoyibang.domain.EscrowStatus;
import com.xiaoyibang.domain.OrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class PurchaseOrder {
    public long id;
    public String orderNo;
    public long itemId;
    public String itemTitle;
    public long buyerId;
    /** 订单列表面向普通用户展示的买家昵称。 */
    public String buyerName;
    public String buyerNickname;
    public String buyerRealName;
    public String buyerStudentNo;
    public long sellerId;
    /** 订单列表面向普通用户展示的卖家昵称。 */
    public String sellerName;
    public String sellerNickname;
    public String sellerRealName;
    public String sellerStudentNo;
    public BigDecimal amount;
    public OrderStatus status;
    public EscrowStatus escrowStatus;
    public int payVersion;
    public String cancelReason;
    public LocalDateTime paidAt;
    public LocalDateTime settledAt;
    public LocalDateTime createdAt;
}
