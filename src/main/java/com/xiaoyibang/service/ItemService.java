package com.xiaoyibang.service;

import com.xiaoyibang.common.BusinessException;
import com.xiaoyibang.common.Money;
import com.xiaoyibang.dao.Database;
import com.xiaoyibang.dao.ItemDao;
import com.xiaoyibang.dao.OrderDao;
import com.xiaoyibang.dao.TrustDao;
import com.xiaoyibang.dao.UserDao;
import com.xiaoyibang.dao.WalletDao;
import com.xiaoyibang.domain.EscrowStatus;
import com.xiaoyibang.domain.ItemStatus;
import com.xiaoyibang.domain.OrderStatus;
import com.xiaoyibang.entity.Item;
import com.xiaoyibang.entity.PurchaseOrder;
import com.xiaoyibang.entity.User;

import java.math.BigDecimal;
import java.sql.Connection;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

public class ItemService {
    private final Database db;
    private final ItemDao items = new ItemDao();
    private final OrderDao orders = new OrderDao();
    private final UserDao users = new UserDao();
    private final WalletDao wallets = new WalletDao();
    private final TrustDao trust = new TrustDao();
    private final EscrowLedger ledger = new EscrowLedger(wallets);

    public ItemService(Database db) {
        this.db = db;
    }

    public long publish(User actor, String title, String description, BigDecimal price, String category,
                        String campus, String imageName, byte[] imageData) {
        User current = requireEnabled(actor);
        if (current.trustScore < 40) {
            throw new BusinessException("信任分低于 40，已限制发布。请先完成现有任务或等待申诉处理");
        }
        String cleanTitle = required(title, "标题", 2, 80);
        String cleanDesc = required(description, "物品描述", 5, 1000);
        BigDecimal amount = Money.normalize(price, "价格", false);
        if (category == null || category.trim().isEmpty() || "全部".equals(category)) {
            throw new BusinessException("请选择物品分类");
        }
        if (campus == null || campus.trim().isEmpty()) throw new BusinessException("请选择校区");
        if (imageData != null && imageData.length > 3 * 1024 * 1024) {
            throw new BusinessException("图片不能超过 3 MB");
        }
        return db.tx(c -> {
            return items.insert(c, actor.id, cleanTitle, cleanDesc, amount,
                    category.trim(), campus.trim(), cleanImageName(imageName), imageData);
        });
    }

    public List<Item> search(String campus, String category, String keyword, boolean onlyOnSale) {
        return db.read(c -> items.search(c, campus, category, keyword, onlyOnSale ? ItemStatus.ON_SALE.code : null));
    }

    public List<Item> myItems(User actor) {
        return db.read(c -> items.listBySeller(c, actor.id));
    }

    public Item findItem(long itemId) {
        return db.read(c -> items.findById(c, itemId, false));
    }

    /** 卖家主动下架自己的在售物品，不影响信任分。 */
    public void delistOwnItem(User actor, long itemId) {
        requireEnabled(actor);
        db.tx(c -> {
            Item item = items.findById(c, itemId, true);
            if (item == null) throw new BusinessException("物品不存在");
            if (item.sellerId != actor.id) throw new BusinessException("只能下架自己发布的物品");
            if (item.status != ItemStatus.ON_SALE) {
                throw new BusinessException("只有在售且未进入交易的物品可以下架");
            }
            if (!items.changeStatus(c, item.id, item.version, ItemStatus.ON_SALE, ItemStatus.OFF_SHELF)) {
                throw new BusinessException("物品状态已变化，请刷新后重试");
            }
            return null;
        });
    }

    /** 下单并冻结担保款：锁定物品、创建订单、扣减可用余额、写入资金流水。 */
    public long buy(User buyer, long itemId) {
        requireEnabled(buyer);
        return db.tx(c -> {
            Item item = items.findById(c, itemId, true);
            if (item == null) throw new BusinessException("物品不存在");
            if (item.status != ItemStatus.ON_SALE) throw new BusinessException("该物品已下架或正在交易中");
            if (item.sellerId == buyer.id) throw new BusinessException("不能购买自己发布的物品");
            if (!items.changeStatus(c, itemId, item.version, ItemStatus.ON_SALE, ItemStatus.LOCKED)) {
                throw new BusinessException("物品状态已变化，请刷新后重试");
            }
            long orderId = orders.insert(c, nextNo("O"), itemId, buyer.id, item.sellerId, item.price);
            if (!orders.markFrozen(c, orderId, 0)) throw new BusinessException("订单担保冻结失败");
            ledger.freeze(c, buyer.id, item.price, "ESCROW_FREEZE_ORDER", orderId,
                    "购买「" + item.title + "」担保付款");
            return orderId;
        });
    }

    /** 确认收货：托管款放给卖家，物品成交，并按规则记录双方信任分。 */
    public void confirmReceipt(User actor, long orderId) {
        requireEnabled(actor);
        db.tx(c -> {
            PurchaseOrder order = orders.findById(c, orderId, true);
            if (order == null) throw new BusinessException("订单不存在");
            if (order.buyerId != actor.id) throw new BusinessException("只有买家可以确认收货");
            if (order.status != OrderStatus.IN_PROGRESS || order.escrowStatus != EscrowStatus.FROZEN) {
                throw new BusinessException("订单当前状态不能确认收货");
            }
            ledger.release(c, order.buyerId, order.sellerId, order.amount,
                    "ESCROW_RELEASE_OUT_ORDER", "ESCROW_RELEASE_IN_ORDER", order.id,
                    "确认收货，订单 " + order.orderNo + " 放款");
            if (!orders.markReleased(c, order.id, order.payVersion)) {
                throw new BusinessException("订单担保状态已变化，无法重复放款");
            }
            Item item = items.findById(c, order.itemId, true);
            if (item == null || !items.changeStatus(c, item.id, item.version, ItemStatus.LOCKED, ItemStatus.SOLD)) {
                throw new BusinessException("物品成交状态更新失败");
            }
            trust.changeScore(c, order.sellerId, 2, "闲置交易按时履约", "ORDER_COMPLETE_REWARD", order.id);
            trust.changeScore(c, order.buyerId, 1, "及时确认收货", "ORDER_CONFIRM_REWARD", order.id);
            return null;
        });
    }

    /** 取消交易：全额退回买家冻结款，物品重新在售，无故取消方扣 5 分。 */
    public void cancelOrder(User actor, long orderId, String reason) {
        requireEnabled(actor);
        db.tx(c -> {
            PurchaseOrder order = orders.findById(c, orderId, true);
            if (order == null) throw new BusinessException("订单不存在");
            if (actor.id != order.buyerId && actor.id != order.sellerId) {
                throw new BusinessException("你不是该订单的参与方");
            }
            if (order.status != OrderStatus.IN_PROGRESS || order.escrowStatus != EscrowStatus.FROZEN) {
                throw new BusinessException("订单已结束，不能取消");
            }
            String cancelReason = reason == null || reason.trim().isEmpty() ? "无故取消" : reason.trim();
            ledger.refund(c, order.buyerId, order.amount, "ESCROW_REFUND_ORDER", order.id,
                    "取消订单 " + order.orderNo + "，冻结款退回");
            if (!orders.markRefunded(c, order.id, order.payVersion, cancelReason)) {
                throw new BusinessException("订单担保状态已变化，无法重复退款");
            }
            Item item = items.findById(c, order.itemId, true);
            if (item != null && !items.changeStatus(c, item.id, item.version, ItemStatus.LOCKED, ItemStatus.ON_SALE)) {
                throw new BusinessException("物品重新上架失败");
            }
            trust.changeScore(c, actor.id, -5, "闲置交易无故取消：" + cancelReason,
                    "ORDER_CANCEL_PENALTY", order.id);
            return null;
        });
    }

    public List<PurchaseOrder> ordersBought(User actor) {
        return db.read(c -> orders.listByBuyer(c, actor.id));
    }

    public List<PurchaseOrder> ordersSold(User actor) {
        return db.read(c -> orders.listBySeller(c, actor.id));
    }

    public PurchaseOrder findOrder(long orderId) {
        return db.read(c -> orders.findById(c, orderId, false));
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

    private static String cleanImageName(String value) {
        if (value == null || value.trim().isEmpty()) return null;
        String name = value.replace('\\', '/');
        name = name.substring(name.lastIndexOf('/') + 1);
        return name.length() > 160 ? name.substring(name.length() - 160) : name;
    }

    private static String nextNo(String prefix) {
        return "XYB" + prefix + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMddHHmmssSSS"))
                + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
    }
}
