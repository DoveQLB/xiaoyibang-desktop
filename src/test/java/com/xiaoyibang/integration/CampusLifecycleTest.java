package com.xiaoyibang.integration;

import com.xiaoyibang.common.BusinessException;
import com.xiaoyibang.config.AppContext;
import com.xiaoyibang.domain.EscrowStatus;
import com.xiaoyibang.domain.ItemStatus;
import com.xiaoyibang.domain.OrderStatus;
import com.xiaoyibang.domain.TaskStatus;
import com.xiaoyibang.entity.DelegateTask;
import com.xiaoyibang.entity.Item;
import com.xiaoyibang.entity.PurchaseOrder;
import com.xiaoyibang.entity.User;
import com.xiaoyibang.entity.Wallet;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestMethodOrder;
import org.junit.jupiter.api.MethodOrderer;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** 真实 MySQL 8 集成测试，覆盖四层调用链与关键事务/并发/权限机制。 */
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CampusLifecycleTest {
    private static AppContext ctx;
    private static User admin;
    private static final String PREFIX = "T" + Long.toString(System.currentTimeMillis(), 36).toUpperCase();
    private static final AtomicInteger SEQ = new AtomicInteger();

    @BeforeAll
    static void setUp() {
        ctx = AppContext.create();
        admin = ctx.authService.login("admin", "Admin@123");
    }

    @Test
    @org.junit.jupiter.api.Order(1)
    void registrationLoginAndWelcomeLedgerPersist() {
        User user = account("REG", "注册测试");
        assertEquals(60, user.trustScore);
        assertTrue(user.passwordHash.startsWith("pbkdf2$"));
        assertFalse(user.passwordHash.contains("User@123"));
        User login = ctx.authService.login(user.studentNo, "User@123");
        assertEquals(user.id, login.id);
        Wallet wallet = ctx.walletService.get(user);
        money("200.00", wallet.balance);
        money("0.00", wallet.frozen);
        assertEquals(1, ctx.walletService.logs(user).size());
        assertEquals("WELCOME_BONUS", ctx.walletService.logs(user).get(0).bizType);
        assertThrows(BusinessException.class, () -> ctx.authService.login(user.studentNo, "bad-pass"));
    }

    @Test
    @org.junit.jupiter.api.Order(2)
    void escrowReleaseRefundAndIdempotency() {
        User seller = account("SELL", "卖家甲");
        User buyer = account("BUY", "买家甲");
        long itemId = ctx.itemService.publish(seller, "担保测试教材", "用于验证冻结与放款流程的测试商品。",
                moneyValue("50.00"), "教材资料", "东湖校区", null, null);
        long orderId = ctx.itemService.buy(buyer, itemId);
        Wallet buyerFrozen = ctx.walletService.get(buyer);
        money("150.00", buyerFrozen.balance);
        money("50.00", buyerFrozen.frozen);
        PurchaseOrder frozen = ctx.itemService.findOrder(orderId);
        assertEquals(OrderStatus.IN_PROGRESS, frozen.status);
        assertEquals(EscrowStatus.FROZEN, frozen.escrowStatus);

        ctx.itemService.confirmReceipt(buyer, orderId);
        Wallet buyerAfter = ctx.walletService.get(buyer);
        Wallet sellerAfter = ctx.walletService.get(seller);
        money("150.00", buyerAfter.balance);
        money("0.00", buyerAfter.frozen);
        money("250.00", sellerAfter.balance);
        money("0.00", sellerAfter.frozen);
        PurchaseOrder released = ctx.itemService.findOrder(orderId);
        assertEquals(OrderStatus.COMPLETED, released.status);
        assertEquals(EscrowStatus.RELEASED, released.escrowStatus);
        assertEquals(ItemStatus.SOLD, ctx.itemService.findItem(itemId).status);
        assertEquals(61, ctx.authService.refresh(buyer.id).trustScore);
        assertEquals(62, ctx.authService.refresh(seller.id).trustScore);
        assertThrows(BusinessException.class, () -> ctx.itemService.confirmReceipt(buyer, orderId));
        money("150.00", ctx.walletService.get(buyer).balance);
        money("250.00", ctx.walletService.get(seller).balance);

        long secondItem = ctx.itemService.publish(seller, "退款测试耳机", "用于验证取消后担保款退回与重新上架的测试商品。",
                moneyValue("30.00"), "数码配件", "东湖校区", null, null);
        long refundOrder = ctx.itemService.buy(buyer, secondItem);
        money("120.00", ctx.walletService.get(buyer).balance);
        money("30.00", ctx.walletService.get(buyer).frozen);
        ctx.itemService.cancelOrder(buyer, refundOrder, "临时改变计划");
        money("150.00", ctx.walletService.get(buyer).balance);
        money("0.00", ctx.walletService.get(buyer).frozen);
        PurchaseOrder refunded = ctx.itemService.findOrder(refundOrder);
        assertEquals(OrderStatus.CANCELLED, refunded.status);
        assertEquals(EscrowStatus.REFUNDED, refunded.escrowStatus);
        assertEquals(ItemStatus.ON_SALE, ctx.itemService.findItem(secondItem).status);
        assertEquals(56, ctx.authService.refresh(buyer.id).trustScore);
        assertThrows(BusinessException.class, () -> ctx.itemService.cancelOrder(buyer, refundOrder, "重复退款"));
        money("150.00", ctx.walletService.get(buyer).balance);

        long expensive = ctx.itemService.publish(seller, "余额不足测试台灯", "价格高于测试买家可用余额，用于验证事务完整回滚。",
                moneyValue("300.00"), "生活用品", "东湖校区", null, null);
        assertThrows(BusinessException.class, () -> ctx.itemService.buy(buyer, expensive));
        assertEquals(ItemStatus.ON_SALE, ctx.itemService.findItem(expensive).status);
        money("150.00", ctx.walletService.get(buyer).balance);
        assertTrue(ctx.itemService.ordersBought(buyer).stream().noneMatch(o -> o.itemId == expensive));
    }

    @Test
    @org.junit.jupiter.api.Order(3)
    void trustBelowFortyBlocksPublishing() {
        User user = account("LOW", "低分用户");
        ctx.db.tx(c -> {
            try (java.sql.PreparedStatement ps = c.prepareStatement("UPDATE `user` SET trust_score=39 WHERE id=?")) {
                ps.setLong(1, user.id);
                ps.executeUpdate();
            }
        });
        BusinessException itemError = assertThrows(BusinessException.class,
                () -> ctx.itemService.publish(user, "不应发布的物品", "信任分低于四十时应当被业务层拦截。",
                        moneyValue("10.00"), "其他闲置", "东湖校区", null, null));
        assertTrue(itemError.getMessage().contains("信任分低于 40"));
        BusinessException taskError = assertThrows(BusinessException.class,
                () -> ctx.taskService.publish(user, "不应发布的任务", "信任分低于四十时不能发布任何任务。",
                        "东湖驿站", "明德楼", "东湖校区", "快递代取", moneyValue("1.00"), LocalDateTime.now().plusHours(2)));
        assertTrue(taskError.getMessage().contains("信任分低于 40"));
    }

    @Test
    @org.junit.jupiter.api.Order(4)
    void concurrentAcceptOnlyOneRunnerWinsAndStateMachineAdvances() throws Exception {
        User publisher = account("PUB", "发布者乙");
        User runnerA = account("RUNA", "接单人甲");
        User runnerB = account("RUNB", "接单人乙");
        long taskId = ctx.taskService.publish(publisher, "并发抢单测试任务", "两名同学同时接单，只允许一人成功，其他请求必须收到业务异常。",
                "东区驿站", "明德楼", "东湖校区", "快递代取", moneyValue("20.00"), LocalDateTime.now().plusHours(4));
        DelegateTask before = ctx.taskService.findTask(taskId);
        assertEquals(0, before.version);
        assertEquals(1, before.payVersion, "冻结赏金后担保版本应从 0 递增为 1");
        assertEquals(EscrowStatus.FROZEN, before.escrowStatus);
        money("180.00", ctx.walletService.get(publisher).balance);
        money("20.00", ctx.walletService.get(publisher).frozen);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch go = new CountDownLatch(1);
        AtomicReference<User> winner = new AtomicReference<>();
        java.util.concurrent.Callable<Boolean> a = () -> race(runnerA, taskId, before.version, ready, go, winner);
        java.util.concurrent.Callable<Boolean> b = () -> race(runnerB, taskId, before.version, ready, go, winner);
        Future<Boolean> fa = pool.submit(a);
        Future<Boolean> fb = pool.submit(b);
        assertTrue(ready.await(5, TimeUnit.SECONDS));
        go.countDown();
        int successes = (fa.get(10, TimeUnit.SECONDS) ? 1 : 0) + (fb.get(10, TimeUnit.SECONDS) ? 1 : 0);
        pool.shutdownNow();
        assertEquals(1, successes, "同一版本任务只能有一个接单人成功");
        assertNotNull(winner.get());
        DelegateTask accepted = ctx.taskService.findTask(taskId);
        assertEquals(TaskStatus.ACCEPTED, accepted.status);
        assertEquals(winner.get().id, accepted.runnerId);
        assertEquals(1, accepted.version);
        User loser = winner.get().id == runnerA.id ? runnerB : runnerA;
        assertThrows(BusinessException.class, () -> ctx.taskService.accept(loser, taskId, 0));

        assertThrows(BusinessException.class, () -> ctx.taskService.markDelivered(winner.get(), taskId, 0));
        ctx.taskService.markPicked(winner.get(), taskId, 1);
        assertEquals(TaskStatus.PICKED_UP, ctx.taskService.findTask(taskId).status);
        ctx.taskService.markDelivered(winner.get(), taskId, 2);
        assertEquals(TaskStatus.DELIVERED, ctx.taskService.findTask(taskId).status);
        ctx.taskService.confirm(publisher, taskId);
        DelegateTask done = ctx.taskService.findTask(taskId);
        assertEquals(TaskStatus.COMPLETED, done.status);
        assertEquals(EscrowStatus.RELEASED, done.escrowStatus);
        money("0.00", ctx.walletService.get(publisher).frozen);
        money("180.00", ctx.walletService.get(publisher).balance);
        money("220.00", ctx.walletService.get(winner.get()).balance);
        assertEquals(61, ctx.authService.refresh(publisher.id).trustScore);
        assertEquals(62, ctx.authService.refresh(winner.get().id).trustScore);
        assertThrows(BusinessException.class, () -> ctx.taskService.confirm(publisher, taskId));
        money("220.00", ctx.walletService.get(winner.get()).balance);
    }

    @Test
    @org.junit.jupiter.api.Order(5)
    void cancelAfterAcceptRefundsAndPenalizesCanceller() {
        User publisher = account("CANCELP", "取消发布");
        User runner = account("CANCELR", "取消接单");
        long taskId = ctx.taskService.publish(publisher, "取消退款测试任务", "接单后由发布者取消，应退回冻结赏金并扣除发布者五分。",
                "西区驿站", "图书馆", "西苑校区", "快递代取", moneyValue("15.00"), LocalDateTime.now().plusHours(5));
        ctx.taskService.accept(runner, taskId, 0);
        ctx.taskService.cancel(publisher, taskId, "临时无法完成");
        DelegateTask task = ctx.taskService.findTask(taskId);
        assertEquals(TaskStatus.CANCELLED, task.status);
        assertEquals(EscrowStatus.REFUNDED, task.escrowStatus);
        money("200.00", ctx.walletService.get(publisher).balance);
        money("0.00", ctx.walletService.get(publisher).frozen);
        money("200.00", ctx.walletService.get(runner).balance);
        assertEquals(55, ctx.authService.refresh(publisher.id).trustScore);
        assertThrows(BusinessException.class, () -> ctx.taskService.cancel(publisher, taskId, "重复取消"));
    }

    @Test
    @org.junit.jupiter.api.Order(6)
    void rolePermissionAndUserDisableAreEnforcedInServiceLayer() {
        User normal = account("ROLE", "权限测试");
        assertThrows(SecurityException.class, () -> ctx.adminService.dashboard(normal));
        assertThrows(SecurityException.class, () -> ctx.adminService.listUsers(normal, ""));
        assertNotNull(ctx.adminService.dashboard(admin));
        ctx.adminService.setUserEnabled(admin, normal.id, false);
        assertThrows(BusinessException.class, () -> ctx.authService.login(normal.studentNo, "User@123"));
        assertThrows(BusinessException.class, () -> ctx.itemService.publish(normal, "禁用后发布", "账号被禁用后不能发布内容。",
                moneyValue("1.00"), "其他闲置", "东湖校区", null, null));
        ctx.adminService.setUserEnabled(admin, normal.id, true);
        assertEquals(normal.id, ctx.authService.login(normal.studentNo, "User@123").id);
        assertTrue(ctx.adminService.auditLogs(admin, normal.name).size() >= 2);
    }

    @Test
    @org.junit.jupiter.api.Order(7)
    void arbitrationRefundReleaseAndTrustPenaltyAreAtomicAndSingleUse() {
        User seller = account("ARBS", "仲裁卖家");
        User buyer = account("ARBB", "仲裁买家");
        long itemId = ctx.itemService.publish(seller, "仲裁退款测试物品", "买家发起投诉后由管理员裁定退款，物品下架并扣卖家十分。",
                moneyValue("40.00"), "数码配件", "东湖校区", null, null);
        long orderId = ctx.itemService.buy(buyer, itemId);
        long complaintId = ctx.complaintService.file(buyer, "ORDER", orderId, "商品与描述明显不符，申请管理员核实并退款。", "本地测试证据");
        ctx.adminService.arbitrate(admin, complaintId, "REFUND", true, "证据充分，支持退款");
        PurchaseOrder refunded = ctx.itemService.findOrder(orderId);
        assertEquals(OrderStatus.CANCELLED, refunded.status);
        assertEquals(EscrowStatus.REFUNDED, refunded.escrowStatus);
        assertEquals(ItemStatus.OFF_SHELF, ctx.itemService.findItem(itemId).status);
        money("200.00", ctx.walletService.get(buyer).balance);
        money("0.00", ctx.walletService.get(buyer).frozen);
        money("200.00", ctx.walletService.get(seller).balance);
        assertEquals(50, ctx.authService.refresh(seller.id).trustScore);
        assertThrows(BusinessException.class, () -> ctx.adminService.arbitrate(admin, complaintId, "REFUND", true, "重复"));
        money("200.00", ctx.walletService.get(buyer).balance);

        User seller2 = account("ARBS2", "放款卖家");
        User buyer2 = account("ARBB2", "放款买家");
        long item2 = ctx.itemService.publish(seller2, "仲裁放款测试键盘", "卖家投诉买家后由管理员裁定继续放款，验证互斥的另一分支。",
                moneyValue("25.00"), "数码配件", "东湖校区", null, null);
        long order2 = ctx.itemService.buy(buyer2, item2);
        long complaint2 = ctx.complaintService.file(seller2, "ORDER", order2, "买家已当面验收但拒绝确认，申请管理员核实放款。", "沟通留言记录");
        ctx.adminService.arbitrate(admin, complaint2, "RELEASE", true, "交付属实，支持放款");
        PurchaseOrder released = ctx.itemService.findOrder(order2);
        assertEquals(OrderStatus.COMPLETED, released.status);
        assertEquals(EscrowStatus.RELEASED, released.escrowStatus);
        assertEquals(ItemStatus.SOLD, ctx.itemService.findItem(item2).status);
        money("175.00", ctx.walletService.get(buyer2).balance);
        money("0.00", ctx.walletService.get(buyer2).frozen);
        money("225.00", ctx.walletService.get(seller2).balance);
        assertEquals(50, ctx.authService.refresh(buyer2.id).trustScore);
        assertThrows(BusinessException.class, () -> ctx.adminService.arbitrate(admin, complaint2, "RELEASE", true, "重复"));
    }

    @Test
    @org.junit.jupiter.api.Order(8)
    void moderationDelistsItemAndRefundsOpenTask() {
        User publisher = account("MOD", "审核测试");
        long item = ctx.itemService.publish(publisher, "违规物品测试", "用于验证管理员下架物品并写入审计日志。",
                moneyValue("12.00"), "其他闲置", "东湖校区", null, null);
        ctx.adminService.delistItem(admin, item, "测试违规内容", 10);
        assertEquals(ItemStatus.OFF_SHELF, ctx.itemService.findItem(item).status);
        assertEquals(50, ctx.authService.refresh(publisher.id).trustScore);
        assertThrows(BusinessException.class, () -> ctx.adminService.delistItem(admin, item, "重复下架"));

        long task = ctx.taskService.publish(publisher, "违规任务测试", "用于验证未接单违规任务下架时自动退回冻结赏金。",
                "东区驿站", "明德楼", "东湖校区", "快递代取", moneyValue("18.00"), LocalDateTime.now().plusHours(3));
        money("182.00", ctx.walletService.get(publisher).balance);
        money("18.00", ctx.walletService.get(publisher).frozen);
        ctx.adminService.delistTask(admin, task, "任务内容不合规", 5);
        DelegateTask cancelled = ctx.taskService.findTask(task);
        assertEquals(TaskStatus.CANCELLED, cancelled.status);
        assertEquals(EscrowStatus.REFUNDED, cancelled.escrowStatus);
        money("200.00", ctx.walletService.get(publisher).balance);
        money("0.00", ctx.walletService.get(publisher).frozen);
        assertEquals(45, ctx.authService.refresh(publisher.id).trustScore);
        assertThrows(BusinessException.class, () -> ctx.adminService.delistTask(admin, task, "重复下架"));
        assertTrue(ctx.adminService.auditLogs(admin, "DELIST_TASK").stream().anyMatch(l -> l.targetId == task));
    }

    @Test
    @org.junit.jupiter.api.Order(9)
    void userCanDelistOwnItemAndWithdrawUnacceptedTaskWithoutPenalty() {
        User owner = account("SELF", "自主下架");
        User other = account("OTHER", "其他用户");
        long item = ctx.itemService.publish(owner, "用户自主下架测试物品", "卖家可以主动下架自己仍在售的物品。",
                moneyValue("15.00"), "其他闲置", "哈东校区", null, null);
        assertThrows(BusinessException.class, () -> ctx.itemService.delistOwnItem(other, item));
        ctx.itemService.delistOwnItem(owner, item);
        assertEquals(ItemStatus.OFF_SHELF, ctx.itemService.findItem(item).status);
        assertEquals(60, ctx.authService.refresh(owner.id).trustScore);
        assertThrows(BusinessException.class, () -> ctx.itemService.delistOwnItem(owner, item));

        long task = ctx.taskService.publish(owner, "用户自主下架测试任务", "尚未有人接单时，发布者可下架并退回全部冻结赏金。",
                "哈东校区驿站", "明德楼", "哈东校区", "快递代取", moneyValue("12.00"), LocalDateTime.now().plusHours(3));
        money("188.00", ctx.walletService.get(owner).balance);
        money("12.00", ctx.walletService.get(owner).frozen);
        assertThrows(BusinessException.class, () -> ctx.taskService.withdrawOwnTask(other, task));
        ctx.taskService.withdrawOwnTask(owner, task);
        DelegateTask withdrawn = ctx.taskService.findTask(task);
        assertEquals(TaskStatus.CANCELLED, withdrawn.status);
        assertEquals(EscrowStatus.REFUNDED, withdrawn.escrowStatus);
        money("200.00", ctx.walletService.get(owner).balance);
        money("0.00", ctx.walletService.get(owner).frozen);
        assertEquals(60, ctx.authService.refresh(owner.id).trustScore);
        assertThrows(BusinessException.class, () -> ctx.taskService.withdrawOwnTask(owner, task));
    }

    @Test
    @org.junit.jupiter.api.Order(10)
    void avatarPersistsInMysqlAndCampusCatalogUsesNewNames() {
        User user = account("AVATAR", "头像测试");
        byte[] tinyPng = new byte[]{(byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00, 0x01};
        User updated = ctx.authService.updateAvatar(user, tinyPng);
        assertArrayEquals(tinyPng, updated.avatar);
        assertEquals("image/png", updated.avatarMime);
        assertArrayEquals(tinyPng, ctx.authService.refresh(user.id).avatar);
        assertThrows(BusinessException.class, () -> ctx.authService.updateAvatar(user, new byte[]{1, 2, 3}));
        assertEquals(java.util.Arrays.asList("哈东校区", "江北校区"), com.xiaoyibang.domain.CategoryCatalog.CAMPUS);
    }

    @Test
    @org.junit.jupiter.api.Order(11)
    void nicknameIsPublicWhileAdminOrdersExposeNicknameAndVerifiedIdentity() {
        User sellerAccount = account("NICKS", "实名卖家");
        User seller = ctx.authService.updateProfile(sellerAccount, "星河旧书店", "哈东校区", "明德楼 2 栋");
        User buyerAccount = account("NICKB", "实名买家");
        User buyer = ctx.authService.updateProfile(buyerAccount, "晚风同学", "哈东校区", "博学楼 1 栋");
        assertEquals("实名卖家", seller.name);
        assertEquals("星河旧书店", seller.nickname);
        assertEquals("晚风同学", buyer.nickname);

        // 留空时自动使用匿名昵称，不把实名直接暴露给其他用户。
        String defaultNo = (PREFIX + "DEF" + SEQ.incrementAndGet()).replaceAll("[^A-Za-z0-9]", "");
        if (defaultNo.length() > 20) defaultNo = defaultNo.substring(defaultNo.length() - 20);
        User anonymous = ctx.authService.register(defaultNo, "隐私实名", "", "东湖校区", "测试楼",
                "User@123", "User@123");
        assertTrue(anonymous.nickname.startsWith("同学"));
        assertNotEquals(anonymous.name, anonymous.nickname);
        assertThrows(BusinessException.class,
                () -> ctx.authService.updateProfile(buyer, "超过二十个字符的昵称用于验证输入长度限制是否生效", "哈东校区", "博学楼 1 栋"));
        assertThrows(BusinessException.class,
                () -> ctx.authService.updateProfile(buyer, "换行\n昵称", "哈东校区", "博学楼 1 栋"));

        long itemId = ctx.itemService.publish(seller, "昵称隐私保护测试教材", "公开展示应使用卖家自定义昵称而非真实姓名。",
                moneyValue("22.00"), "教材资料", "哈东校区", null, null);
        Item listed = ctx.itemService.findItem(itemId);
        assertEquals("星河旧书店", listed.sellerName);
        assertNotEquals(seller.name, listed.sellerName);

        long orderId = ctx.itemService.buy(buyer, itemId);
        PurchaseOrder order = ctx.itemService.findOrder(orderId);
        assertEquals("晚风同学", order.buyerNickname);
        assertEquals("星河旧书店", order.sellerNickname);
        assertEquals(buyer.name, order.buyerRealName);
        assertEquals(seller.name, order.sellerRealName);
        assertEquals(buyer.studentNo, order.buyerStudentNo);
        assertEquals(seller.studentNo, order.sellerStudentNo);

        ctx.messageService.send(buyer, "ORDER", orderId, "公开展示的留言昵称测试");
        assertEquals("晚风同学", ctx.messageService.list(buyer, "ORDER", orderId).get(0).senderName);

        // 只有管理员服务可以取得带实名身份的订单视图，且可按昵称或实名检索。
        assertTrue(ctx.adminService.allOrders(admin, "晚风同学").stream().anyMatch(o -> o.id == orderId));
        assertTrue(ctx.adminService.allOrders(admin, "实名卖家").stream().anyMatch(o -> o.id == orderId));
        assertThrows(SecurityException.class, () -> ctx.adminService.allOrders(buyer, "晚风同学"));
        assertTrue(ctx.adminService.listUsers(admin, "晚风同学").stream().anyMatch(u -> u.id == buyer.id));

        // 修改昵称立即同步到公开列表，实名资料保持不变。
        ctx.authService.updateProfile(seller, "海风小店", "哈东校区", "明德楼 2 栋");
        assertEquals("海风小店", ctx.itemService.findItem(itemId).sellerName);
        assertEquals("实名卖家", ctx.authService.refresh(seller.id).name);
    }

    private static boolean race(User runner, long taskId, int expectedVersion, CountDownLatch ready, CountDownLatch go,
                                AtomicReference<User> winner) throws Exception {
        ready.countDown();
        go.await(5, TimeUnit.SECONDS);
        try {
            ctx.taskService.accept(runner, taskId, expectedVersion);
            winner.set(runner);
            return true;
        } catch (BusinessException ex) {
            return false;
        }
    }

    private static User account(String tag, String name) {
        String no = (PREFIX + tag + SEQ.incrementAndGet()).replaceAll("[^A-Za-z0-9]", "");
        if (no.length() > 20) no = no.substring(no.length() - 20);
        return ctx.authService.register(no, name, "东湖校区", "测试楼 1 栋", "User@123", "User@123");
    }

    private static BigDecimal moneyValue(String value) {
        return new BigDecimal(value);
    }

    private static void money(String expected, BigDecimal actual) {
        assertNotNull(actual);
        assertEquals(0, new BigDecimal(expected).compareTo(actual), "期望 " + expected + "，实际 " + actual);
    }
}
