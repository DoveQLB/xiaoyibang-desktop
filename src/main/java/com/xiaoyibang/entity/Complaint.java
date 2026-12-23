package com.xiaoyibang.entity;

import java.time.LocalDateTime;

public class Complaint {
    public long id;
    public long complainantId;
    /** 管理员列表中的投诉人对外昵称。 */
    public String complainantName;
    public String complainantRealName;
    public String complainantStudentNo;
    public long targetUserId;
    /** 管理员列表中的被投诉人对外昵称；实名身份另存于 identity 字段。 */
    public String targetName;
    public String targetRealName;
    public String targetStudentNo;
    public String bizType;
    public long bizId;
    public String bizTitle;
    public String reason;
    public String evidence;
    public int status;
    public String decision;
    public Boolean valid;
    public String handleNote;
    public Long handledBy;
    public String handlerName;
    public LocalDateTime handledAt;
    public LocalDateTime createdAt;
}
