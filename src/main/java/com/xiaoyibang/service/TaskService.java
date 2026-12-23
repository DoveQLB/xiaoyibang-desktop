package com.xiaoyibang.service;

import com.xiaoyibang.common.BusinessException;
import com.xiaoyibang.common.Money;
import com.xiaoyibang.dao.Database;
import com.xiaoyibang.dao.TaskDao;
import com.xiaoyibang.dao.TrustDao;
import com.xiaoyibang.dao.UserDao;
import com.xiaoyibang.dao.WalletDao;
import com.xiaoyibang.domain.EscrowStatus;
import com.xiaoyibang.domain.TaskStatus;
import com.xiaoyibang.entity.DelegateTask;
import com.xiaoyibang.entity.User;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

public class TaskService {
    private final Database db;
    private final TaskDao tasks = new TaskDao();
    private final UserDao users = new UserDao();
    private final WalletDao wallets = new WalletDao();
    private final TrustDao trust = new TrustDao();
    private final EscrowLedger ledger = new EscrowLedger(wallets);

    public TaskService(Database db) {
        this.db = db;
    }

    /** 发布代办任务；有赏金时在同一事务内冻结发布者余额。 */
    public long publish(User publisher, String title, String description, String pickup, String delivery,
                        String campus, String category, BigDecimal reward, LocalDateTime deadline) {
        User current = requireEnabled(publisher);
        if (current.trustScore < 40) {
            throw new BusinessException("信任分低于 40，已限制发布。请先完成现有任务或等待申诉处理");
        }
        String t = required(title, "任务标题", 2, 80);
        String d = required(description, "任务说明", 5, 1000);
        String p = required(pickup, "取件地点", 2, 120);
        String to = required(delivery, "送达地点", 2, 120);
        if (campus == null || campus.trim().isEmpty()) throw new BusinessException("请选择校区");
        if (category == null || category.trim().isEmpty() || "全部".equals(category)) {
            throw new BusinessException("请选择任务类型");
        }
        if (deadline != null && !deadline.isAfter(LocalDateTime.now())) {
            throw new BusinessException("期望完成时间应晚于当前时间");
        }
        BigDecimal amount = Money.normalize(reward == null ? BigDecimal.ZERO : reward, "赏金", true);
        return db.tx(c -> {
            long taskId = tasks.insert(c, nextNo(), publisher.id, t, d, p, to, campus.trim(),
                    category.trim(), amount, deadline);
            if (amount.signum() > 0) {
                if (!tasks.markFrozen(c, taskId, 0)) throw new BusinessException("任务担保冻结失败");
                ledger.freeze(c, publisher.id, amount, "ESCROW_FREEZE_TASK", taskId,
                        "发布代取任务「" + t + "」赏金冻结");
            }
            return taskId;
        });
    }

    /**
     * 抢单入口。expectedVersion 是用户看到任务时的版本号；过期版本或已被抢的任务无法更新。
     * UPDATE 影响行数不为 1 时统一抛出业务异常。
     */
    public void accept(User runner, long taskId, int expectedVersion) {
        requireEnabled(runner);
        db.tx(c -> {
            boolean accepted = tasks.tryAccept(c, taskId, runner.id, expectedVersion);
            if (!accepted) {
                DelegateTask current = tasks.findById(c, taskId, false);
                if (current == null) throw new BusinessException("任务不存在");
                if (current.publisherId == runner.id) throw new BusinessException("不能接取自己发布的任务");
                if (current.status != TaskStatus.WAITING) {
                    throw new BusinessException("手慢了，该任务已被接单或已取消");
                }
                throw new BusinessException("任务已被其他同学抢先接单，防重复接单已生效");
            }
            return null;
        });
    }

    public void markPicked(User runner, long taskId, int expectedVersion) {
        requireEnabled(runner);
        db.tx(c -> {
            if (!tasks.markPicked(c, taskId, runner.id, expectedVersion)) {
                throw new BusinessException("状态推进失败：仅接单人可以按顺序标记已取件");
            }
            return null;
        });
    }

    public void markDelivered(User runner, long taskId, int expectedVersion) {
        requireEnabled(runner);
        db.tx(c -> {
            if (!tasks.markDelivered(c, taskId, runner.id, expectedVersion)) {
                throw new BusinessException("状态推进失败：请先取件，再由接单人标记已送达");
            }
            return null;
        });
    }

    /** 发布者确认送达并放款；有赏金时同时释放托管资金。 */
    public void confirm(User publisher, long taskId) {
        requireEnabled(publisher);
        db.tx(c -> {
            DelegateTask task = tasks.findById(c, taskId, true);
            if (task == null) throw new BusinessException("任务不存在");
            if (task.publisherId != publisher.id) throw new BusinessException("只有发布者可以确认完成");
            if (task.status != TaskStatus.DELIVERED) {
                throw new BusinessException("任务尚未送达，不能越级确认完成");
            }
            if (task.reward.signum() > 0) {
                if (task.escrowStatus != EscrowStatus.FROZEN || task.runnerId == null) {
                    throw new BusinessException("任务担保状态异常，无法放款");
                }
                ledger.release(c, task.publisherId, task.runnerId, task.reward,
                        "ESCROW_RELEASE_OUT_TASK", "ESCROW_RELEASE_IN_TASK", task.id,
                        "确认任务 " + task.taskNo + " 完成，赏金放款");
                if (!tasks.markCompletedReleased(c, task.id, task.payVersion)) {
                    throw new BusinessException("任务担保状态已变化，无法重复放款");
                }
            } else if (!tasks.markCompletedUnfunded(c, task.id, task.version)) {
                throw new BusinessException("任务状态已变化，无法重复确认");
            }
            trust.changeScore(c, task.runnerId, 2, "代取任务按时完成", "TASK_COMPLETE_REWARD", task.id);
            trust.changeScore(c, task.publisherId, 1, "及时确认任务完成", "TASK_CONFIRM_REWARD", task.id);
            return null;
        });
    }

    /**
     * 取消任务。待接单时取消不处罚；已有人接单后取消，取消方扣 5 分。
     * 已冻结赏金全额退回发布者。
     */
    public void cancel(User actor, long taskId, String reason) {
        requireEnabled(actor);
        db.tx(c -> {
            DelegateTask task = tasks.findById(c, taskId, true);
            if (task == null) throw new BusinessException("任务不存在");
            boolean publisher = task.publisherId == actor.id;
            boolean runner = task.runnerId != null && task.runnerId == actor.id;
            if (!publisher && !runner) throw new BusinessException("你不是该任务的参与方");
            if (task.status == TaskStatus.COMPLETED || task.status == TaskStatus.CANCELLED) {
                throw new BusinessException("任务已结束，不能取消");
            }
            if (runner && task.status == TaskStatus.WAITING) throw new BusinessException("当前不能取消任务");
            String cancelReason = reason == null || reason.trim().isEmpty() ? "无故取消" : reason.trim();
            if (cancelReason.length() > 200) throw new BusinessException("取消原因不能超过 200 个字符");
            if (task.reward.signum() > 0) {
                if (task.escrowStatus != EscrowStatus.FROZEN) throw new BusinessException("任务担保状态异常");
                ledger.refund(c, task.publisherId, task.reward, "ESCROW_REFUND_TASK", task.id,
                        "取消任务 " + task.taskNo + "，赏金退回");
                if (!tasks.markRefunded(c, task.id, task.payVersion, cancelReason)) {
                    throw new BusinessException("任务状态已变化，无法重复退款");
                }
            } else if (!tasks.markCancelledUnfunded(c, task.id, task.version, cancelReason)) {
                throw new BusinessException("任务状态已变化，请刷新后重试");
            }
            if (task.status != TaskStatus.WAITING) {
                trust.changeScore(c, actor.id, -5, "代取任务无故取消：" + cancelReason,
                        "TASK_CANCEL_PENALTY", task.id);
            }
            return null;
        });
    }

    public List<DelegateTask> hall(String campus, String category, String keyword) {
        return db.read(c -> tasks.searchHall(c, campus, category, keyword));
    }

    public List<DelegateTask> publishedBy(User actor) {
        return db.read(c -> tasks.listByPublisher(c, actor.id));
    }

    public List<DelegateTask> acceptedBy(User actor) {
        return db.read(c -> tasks.listByRunner(c, actor.id));
    }

    public DelegateTask findTask(long taskId) {
        return db.read(c -> tasks.findById(c, taskId, false));
    }

    /** 发布者主动下架尚未被接单的任务：退回全部冻结赏金，不扣信用分。 */
    public void withdrawOwnTask(User actor, long taskId) {
        requireEnabled(actor);
        db.tx(c -> {
            DelegateTask task = tasks.findById(c, taskId, true);
            if (task == null) throw new BusinessException("任务不存在");
            if (task.publisherId != actor.id) throw new BusinessException("只能下架自己发布的任务");
            if (task.status != TaskStatus.WAITING) {
                throw new BusinessException("任务已被接单，不能直接下架；如确需终止请使用取消任务");
            }
            if (task.reward.signum() > 0) {
                if (task.escrowStatus != EscrowStatus.FROZEN) throw new BusinessException("任务担保状态异常");
                ledger.refund(c, task.publisherId, task.reward, "ESCROW_REFUND_TASK", task.id,
                        "发布者主动下架未接单任务，赏金退回");
                if (!tasks.markRefunded(c, task.id, task.payVersion, "发布者主动下架")) {
                    throw new BusinessException("任务状态已变化，无法下架");
                }
            } else if (!tasks.markCancelledUnfunded(c, task.id, task.version, "发布者主动下架")) {
                throw new BusinessException("任务状态已变化，无法下架");
            }
            return null;
        });
    }

    private User requireEnabled(User actor) {
        User current = actor == null ? null : db.read(c -> users.findById(c, actor.id, false));
        if (current == null || !current.enabled) throw new BusinessException("账号不存在或已被禁用");
        return current;
    }

    private static String required(String value, String field, int min, int max) {
        String v = value == null ? "" : value.trim();
        if (v.length() < min || v.length() > max) throw new BusinessException(field + "应为 " + min + " 至 " + max + " 个字符");
        return v;
    }

    private static String nextNo() {
        return "XYBT" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmssSSS"))
                + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
    }
}
