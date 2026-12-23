package com.xiaoyibang.entity;

import com.xiaoyibang.domain.ItemStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Item {
    public long id;
    public long sellerId;
    /** 对外展示的卖家昵称。 */
    public String sellerName;
    public String sellerRealName;
    public String sellerStudentNo;
    public String title;
    public String description;
    public BigDecimal price;
    public String category;
    public String campus;
    public String imageName;
    public byte[] imageData;
    public ItemStatus status;
    public int version;
    public LocalDateTime createdAt;
    public LocalDateTime updatedAt;
}
