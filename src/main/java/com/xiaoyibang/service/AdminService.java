package com.xiaoyibang.service;

import com.xiaoyibang.common.BusinessException;
import com.xiaoyibang.dao.AuditDao;
import com.xiaoyibang.dao.ComplaintDao;
import com.xiaoyibang.dao.Database;
import com.xiaoyibang.dao.ItemDao;
import com.xiaoyibang.dao.OrderDao;
import com.xiaoyibang.dao.StatsDao;
import com.xiaoyibang.dao.TaskDao;
import com.xiaoyibang.dao.TrustDao;
import com.xiaoyibang.dao.UserDao;
import com.xiaoyibang.dao.WalletDao;
import com.xiaoyibang.domain.EscrowStatus;
import com.xiaoyibang.domain.ItemStatus;
import com.xiaoyibang.domain.OrderStatus;
import com.xiaoyibang.domain.Role;
import com.xiaoyibang.domain.TaskStatus;
import com.xiaoyibang.entity.AuditLog;
import com.xiaoyibang.entity.Complaint;
import com.xiaoyibang.entity.DashboardStats;
import com.xiaoyibang.entity.DelegateTask;
import com.xiaoyibang.entity.Item;
import com.xiaoyibang.entity.PurchaseOrder;
import com.xiaoyibang.entity.TrustLog;
import com.xiaoyibang.entity.User;
import com.xiaoyibang.entity.WalletLog;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** 管理端业务：每个入口先做服务层权限校验，不只依赖界面隐藏按钮。 */
public class AdminService {
    private final Database db;
    private final UserDao users = new UserDao();
    private final ItemDao items = new ItemDao();
    private final TaskDao tasks = new TaskDao();
    private final OrderDao orders = new OrderDao();
    private final WalletDao wallets = new WalletDao();
    private final TrustDao trust = new TrustDao();
    private final ComplaintDao complaints = new ComplaintDao();
    private final AuditDao audits = new AuditDao();
    private final StatsDao stats = new StatsDao();
    private final EscrowLedger ledger = new EscrowLedger(wallets);

    public AdminService(Database db) {
        this.db = db;
    }

    public DashboardStats dashboard(User actor) {
        requireAdmin(actor);
        return db.read(stats::load);
    }

    public List<User> listUsers(User actor, String keyword) {
        requireAdmin(actor);
        return db.read(c -> users.listAll(c, keyword));
    }

    public void setUserEnabled(User actor, long userId, boolean enabled) {
        requireAdmin(actor);
        db.tx(c -> {
            User target = users.findById(c, userId, true);
            if (target == null) throw new BusinessException("用户不存在");
            if (target.id == actor.id) throw new BusinessException("不能禁用当前登录的管理员账号");
            if (target.role == Role.ADMIN && !enabled) throw new BusinessException("系统管理员账号不可禁用");
            if (target.enabled == enabled) throw new BusinessException(enabled ? "该账号已经是启用状态" : "该账号已经被禁用");
            if (!users.setEnabled(c, userId, enabled)) throw new BusinessException("用户状态更新失败");
            audits.insert(c, actor.id, enabled ? "ENABLE_USER" : "DISABLE_USER", "USER", userId,
                    (enabled ? "启用用户：" : "禁用用户：") + target.name + "（昵称：" + target.displayName()
                            + "，学号：" + target.studentNo + "）");
            return null;
        });
    }

    public List<Item> itemsForModeration(User actor, String keyword) {
        requireAdmin(actor);
        return db.read(c -> items.search(c, null, null, keyword, null));
    }

    public void delistItem(User actor, long itemId, String reason) {
        delistItem(actor, itemId, reason, 0);
    }

    /**
     * 下架违规物品；trustPenalty 为 0 时不扣分，大于 0 时在同一事务内扣除发布者信任分并写流水。
     */
    public void delistItem(User actor, long itemId, String reason, int trustPenalty) {
        requireAdmin(actor);
        String why = normalizeReason(reason, "内容违规");
        validatePenalty(trustPenalty);
        db.tx(c -> {
            Item item = items.findById(c, itemId, true);
            if (item == null) throw new BusinessException("物品不存在");
            if (item.status != ItemStatus.ON_SALE) throw new BusinessException("只有在售物品可以直接下架");
            if (!items.changeStatus(c, item.id, item.version, ItemStatus.ON_SALE, ItemStatus.OFF_SHELF)) {
                throw new BusinessException("物品状态已变化，请刷新后重试");
            }
            if (trustPenalty > 0) {
                trust.changeScore(c, item.sellerId, -trustPenalty, "违规物品下架：" + why,
                        "MODERATION_ITEM_PENALTY", item.id);
            }
            audits.insert(c, actor.id, "DELIST_ITEM", "ITEM", item.id,
                    "下架物品「" + item.title + "」，原因：" + why
                            + (trustPenalty > 0 ? "，扣除发布者信任分 " + trustPenalty + " 分" : "，不扣信任分"));
            return null;
        });
    }

    public List<DelegateTask> tasksForModeration(User actor, String keyword) {
        requireAdmin(actor);
        return db.read(c -> tasks.listAll(c, keyword));
    }

    /** 对尚未有人接单的违规任务下架并原路退回冻结赏金。 */
    public void delistTask(User actor, long taskId, String reason) {
        delistTask(actor, taskId, reason, 0);
    }

    /** 下架未接单违规任务；可选择同时扣除发布者信任分，退款、扣分与审计同一事务提交。 */
    public void delistTask(User actor, long taskId, String reason, int trustPenalty) {
        requireAdmin(actor);
        String why = normalizeReason(reason, "内容违规");
        validatePenalty(trustPenalty);
        db.tx(c -> {
            DelegateTask task = tasks.findById(c, taskId, true);
            if (task == null) throw new BusinessException("任务不存在");
            if (task.status != TaskStatus.WAITING) {
                throw new BusinessException("任务已被接单，请通过投诉仲裁处理");
            }
            if (task.reward.signum() > 0) {
                ledger.refund(c, task.publisherId, task.reward, "MODERATION_REFUND_TASK", task.id,
                        "管理员下架任务，赏金退回");
                if (!tasks.markRefunded(c, task.id, task.payVersion, "管理员下架：" + why)) {
                    throw new BusinessException("任务状态已变化，无法下架");
                }
            } else if (!tasks.markCancelledUnfunded(c, task.id, task.version, "管理员下架：" + why)) {
                throw new BusinessException("任务状态已变化，无法下架");
            }
            if (trustPenalty > 0) {
                trust.changeScore(c, task.publisherId, -trustPenalty, "违规任务下架：" + why,
                        "MODERATION_TASK_PENALTY", task.id);
            }
            audits.insert(c, actor.id, "DELIST_TASK", "TASK", task.id,
                    "下架任务「" + task.title + "」，原因：" + why
                            + (trustPenalty > 0 ? "，扣除发布者信任分 " + trustPenalty + " 分" : "，不扣信任分"));
            return null;
        });
    }

    public List<Complaint> listComplaints(User actor, Integer status, String keyword) {
        requireAdmin(actor);
        return db.read(c -> complaints.listAll(c, status, keyword));
    }

    /**
     * 投诉仲裁。REFUND/RELEASE 只适用于仍在托管中的担保；NONE 用于仅处理信用或已结算交易。
     * valid=true 时对被投诉人扣 10 分；最终裁定、担保动作与审计日志同一事务提交。
     */
    public void arbitrate(User actor, long complaintId, String decision, boolean valid, String note) {
        requireAdmin(actor);
        String normalized = decision == null ? "NONE" : decision.trim().toUpperCase();
        if (!normalized.equals("REFUND") && !normalized.equals("RELEASE") && !normalized.equals("NONE")) {
            throw new BusinessException("不支持的仲裁结果：" + decision);
        }
        String handleNote = normalizeReason(note, "管理员裁定");
        db.tx(c -> {
            Complaint complaint = complaints.findById(c, complaintId, true);
            if (complaint == null) throw new BusinessException("投诉不存在");
            if (complaint.status != 0) throw new BusinessException("该投诉已经仲裁，不能重复处理");
            if ("ORDER".equals(complaint.bizType)) arbitrateOrder(c, complaint, normalized, handleNote);
            else if ("TASK".equals(complaint.bizType)) arbitrateTask(c, complaint, normalized, handleNote);
            else throw new BusinessException("投诉关联的业务类型无效");
            if (valid) {
                trust.changeScore(c, complaint.targetUserId, -10,
                        "有效投诉：" + abbreviate(complaint.reason, 120), "COMPLAINT_PENALTY", complaint.id);
            }
            if (!complaints.resolve(c, complaint.id, normalized, valid, handleNote, actor.id)) {
                throw new BusinessException("投诉状态已变化，不能重复仲裁");
            }
            audits.insert(c, actor.id, "ARBITRATION", "COMPLAINT", complaint.id,
                    "投诉#" + complaint.id + " 裁定=" + normalized + "，有效=" + valid + "，说明=" + handleNote);
            return null;
        });
    }

    private void arbitrateOrder(Connection c, Complaint complaint, String decision, String note)
            throws SQLException {
        PurchaseOrder order = orders.findById(c, complaint.bizId, true);
        if (order == null) throw new BusinessException("投诉关联的订单不存在");
        if (order.escrowStatus == EscrowStatus.FROZEN) {
            if (order.status != OrderStatus.IN_PROGRESS) throw new BusinessException("订单状态与担保状态不一致");
            if ("REFUND".equals(decision)) {
                ledger.refund(c, order.buyerId, order.amount, "ARBITRATION_REFUND_ORDER", order.id,
                        "投诉仲裁退款，订单 " + order.orderNo);
                if (!orders.forceRefunded(c, order.id, order.payVersion, "投诉仲裁退款：" + note)) {
                    throw new BusinessException("订单担保已变化，不能重复退款");
                }
                Item item = items.findById(c, order.itemId, true);
                if (item != null) items.changeStatus(c, item.id, item.version, ItemStatus.LOCKED, ItemStatus.OFF_SHELF);
            } else if ("RELEASE".equals(decision)) {
                ledger.release(c, order.buyerId, order.sellerId, order.amount,
                        "ARBITRATION_RELEASE_OUT_ORDER", "ARBITRATION_RELEASE_IN_ORDER", order.id,
                        "投诉仲裁放款，订单 " + order.orderNo);
                if (!orders.forceReleased(c, order.id, order.payVersion)) {
                    throw new BusinessException("订单担保已变化，不能重复放款");
                }
                Item item = items.findById(c, order.itemId, true);
                if (item != null) items.changeStatus(c, item.id, item.version, ItemStatus.LOCKED, ItemStatus.SOLD);
            } else {
                throw new BusinessException("订单担保仍在托管中，请选择退款或放款");
            }
        } else if (!"NONE".equals(decision)) {
            throw new BusinessException("该订单担保已结算，只能选择不调整担保（NONE）");
        }
    }

    private void arbitrateTask(Connection c, Complaint complaint, String decision, String note)
            throws SQLException {
        DelegateTask task = tasks.findById(c, complaint.bizId, true);
        if (task == null) throw new BusinessException("投诉关联的任务不存在");
        if (task.escrowStatus == EscrowStatus.FROZEN) {
            if ("REFUND".equals(decision)) {
                ledger.refund(c, task.publisherId, task.reward, "ARBITRATION_REFUND_TASK", task.id,
                        "投诉仲裁退回赏金，任务 " + task.taskNo);
                if (!tasks.markRefunded(c, task.id, task.payVersion, "投诉仲裁退款：" + note)) {
                    throw new BusinessException("任务担保已变化，不能重复退款");
                }
            } else if ("RELEASE".equals(decision)) {
                if (task.runnerId == null) throw new BusinessException("任务尚无接单人，不能放款");
                ledger.release(c, task.publisherId, task.runnerId, task.reward,
                        "ARBITRATION_RELEASE_OUT_TASK", "ARBITRATION_RELEASE_IN_TASK", task.id,
                        "投诉仲裁放款，任务 " + task.taskNo);
                if (!tasks.forceCompletedReleased(c, task.id, task.payVersion)) {
                    throw new BusinessException("任务担保已变化，不能重复放款");
                }
            } else {
                throw new BusinessException("任务赏金仍在托管中，请选择退款或放款");
            }
        } else if (!"NONE".equals(decision)) {
            throw new BusinessException("该任务担保已结算，只能选择不调整担保（NONE）");
        }
    }

    public List<WalletLog> walletLogs(User actor, String keyword) {
        requireAdmin(actor);
        return db.read(c -> wallets.allLogs(c, keyword));
    }

    public List<TrustLog> trustLogs(User actor, String keyword) {
        requireAdmin(actor);
        return db.read(c -> trust.allLogs(c, keyword));
    }

    public List<AuditLog> auditLogs(User actor, String keyword) {
        requireAdmin(actor);
        return db.read(c -> audits.list(c, keyword));
    }

    public List<PurchaseOrder> allOrders(User actor) {
        requireAdmin(actor);
        return db.read(orders::listAll);
    }

    /** 管理端按订单号、物品、买家/卖家昵称、实名或学号检索全部订单。 */
    public List<PurchaseOrder> allOrders(User actor, String keyword) {
        requireAdmin(actor);
        String key = keyword == null ? "" : keyword.trim();
        return db.read(c -> orders.listAll(c, key));
    }

    private void requireAdmin(User actor) {
        User current = actor == null ? null : db.read(c -> users.findById(c, actor.id, false));
        if (current == null || current.role != Role.ADMIN || !current.enabled) {
            throw new SecurityException("权限不足：该操作仅管理员可用");
        }
    }

    private static String normalizeReason(String value, String fallback) {
        String v = value == null ? "" : value.trim();
        if (v.isEmpty()) v = fallback;
        if (v.length() > 300) throw new BusinessException("说明不能超过 300 个字符");
        return v;
    }

    private static String abbreviate(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max) + "…";
    }

    private static void validatePenalty(int points) {
        if (points < 0 || points > 50) throw new BusinessException("扣分必须在 0 至 50 分之间");
    }
}
