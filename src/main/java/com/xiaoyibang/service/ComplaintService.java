package com.xiaoyibang.service;

import com.xiaoyibang.common.BusinessException;
import com.xiaoyibang.dao.ComplaintDao;
import com.xiaoyibang.dao.Database;
import com.xiaoyibang.dao.OrderDao;
import com.xiaoyibang.dao.TaskDao;
import com.xiaoyibang.dao.UserDao;
import com.xiaoyibang.entity.DelegateTask;
import com.xiaoyibang.entity.PurchaseOrder;
import com.xiaoyibang.entity.User;

public class ComplaintService {
    private final Database db;
    private final ComplaintDao complaints = new ComplaintDao();
    private final OrderDao orders = new OrderDao();
    private final TaskDao tasks = new TaskDao();
    private final UserDao users = new UserDao();

    public ComplaintService(Database db) {
        this.db = db;
    }

    public long file(User actor, String bizType, long bizId, String reason, String evidence) {
        String why = reason == null ? "" : reason.trim();
        String proof = evidence == null ? "" : evidence.trim();
        if (why.length() < 5 || why.length() > 500) throw new BusinessException("投诉原因应为 5 至 500 个字符");
        if (proof.length() > 500) throw new BusinessException("证据说明不能超过 500 个字符");
        return db.tx(c -> {
            User current = users.findById(c, actor.id, false);
            if (current == null || !current.enabled) throw new BusinessException("账号不存在或已被禁用");
            long targetId;
            if ("ORDER".equals(bizType)) {
                PurchaseOrder order = orders.findById(c, bizId, false);
                if (order == null) throw new BusinessException("订单不存在");
                if (actor.id == order.buyerId) targetId = order.sellerId;
                else if (actor.id == order.sellerId) targetId = order.buyerId;
                else throw new BusinessException("只有订单参与方可以发起投诉");
            } else if ("TASK".equals(bizType)) {
                DelegateTask task = tasks.findById(c, bizId, false);
                if (task == null) throw new BusinessException("任务不存在");
                if (task.runnerId == null) throw new BusinessException("任务尚未被接单，暂不能投诉对方");
                if (actor.id == task.publisherId) targetId = task.runnerId;
                else if (actor.id == task.runnerId) targetId = task.publisherId;
                else throw new BusinessException("只有任务参与方可以发起投诉");
            } else {
                throw new BusinessException("不支持的投诉业务类型");
            }
            if (complaints.pendingCount(c, actor.id, bizType, bizId) > 0) {
                throw new BusinessException("该交易已有待处理投诉，请耐心等待管理员仲裁");
            }
            return complaints.insert(c, actor.id, targetId, bizType, bizId, why, proof);
        });
    }
}
