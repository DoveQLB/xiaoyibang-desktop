package com.xiaoyibang.entity;

import com.xiaoyibang.domain.EscrowStatus;
import com.xiaoyibang.domain.TaskStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class DelegateTask {
    public long id;
    public String taskNo;
    public long publisherId;
    /** 对外展示的发布者昵称。 */
    public String publisherName;
    public String publisherRealName;
    public String publisherStudentNo;
    public Long runnerId;
    /** 对外展示的接单人昵称；未接单时为空。 */
    public String runnerName;
    public String runnerRealName;
    public String runnerStudentNo;
    public String title;
    public String description;
    public String pickupLocation;
    public String deliveryLocation;
    public String campus;
    public String category;
    public BigDecimal reward;
    public TaskStatus status;
    public int version;
    public EscrowStatus escrowStatus;
    public int payVersion;
    public LocalDateTime deadline;
    public String cancelReason;
    public LocalDateTime acceptedAt;
    public LocalDateTime pickedAt;
    public LocalDateTime deliveredAt;
    public LocalDateTime completedAt;
    public LocalDateTime createdAt;

    public boolean isOpen() {
        return status == TaskStatus.WAITING;
    }
}
