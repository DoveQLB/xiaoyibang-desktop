package com.xiaoyibang.service;

import com.xiaoyibang.common.BusinessException;
import com.xiaoyibang.dao.Database;
import com.xiaoyibang.dao.MessageDao;
import com.xiaoyibang.dao.OrderDao;
import com.xiaoyibang.dao.TaskDao;
import com.xiaoyibang.dao.UserDao;
import com.xiaoyibang.entity.Message;
import com.xiaoyibang.entity.PurchaseOrder;
import com.xiaoyibang.entity.DelegateTask;
import com.xiaoyibang.entity.User;

import java.util.List;

public class MessageService {
    private final Database db;
    private final MessageDao messages = new MessageDao();
    private final OrderDao orders = new OrderDao();
    private final TaskDao tasks = new TaskDao();
    private final UserDao users = new UserDao();

    public MessageService(Database db) {
        this.db = db;
    }

    public void send(User actor, String bizType, long bizId, String content) {
        String text = content == null ? "" : content.trim();
        if (text.isEmpty() || text.length() > 500) throw new BusinessException("留言内容应为 1 至 500 个字符");
        db.tx(c -> {
            User current = users.findById(c, actor.id, false);
            if (current == null || !current.enabled) throw new BusinessException("账号不存在或已被禁用");
            requireParticipant(c, actor.id, bizType, bizId);
            messages.insert(c, bizType, bizId, actor.id, text);
            return null;
        });
    }

    public List<Message> list(User actor, String bizType, long bizId) {
        return db.read(c -> {
            requireParticipant(c, actor.id, bizType, bizId);
            return messages.list(c, bizType, bizId);
        });
    }

    private void requireParticipant(java.sql.Connection c, long userId, String bizType, long bizId)
            throws java.sql.SQLException {
        if ("ORDER".equals(bizType)) {
            PurchaseOrder order = orders.findById(c, bizId, false);
            if (order == null) throw new BusinessException("订单不存在");
            if (order.buyerId != userId && order.sellerId != userId) {
                throw new BusinessException("只有订单参与方可以查看或发送留言");
            }
        } else if ("TASK".equals(bizType)) {
            DelegateTask task = tasks.findById(c, bizId, false);
            if (task == null) throw new BusinessException("任务不存在");
            if (task.publisherId != userId && (task.runnerId == null || task.runnerId != userId)) {
                throw new BusinessException("只有任务发布者和接单人参与沟通");
            }
        } else {
            throw new BusinessException("不支持的留言业务类型");
        }
    }
}
