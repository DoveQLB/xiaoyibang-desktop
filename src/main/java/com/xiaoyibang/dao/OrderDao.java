package com.xiaoyibang.dao;

import com.xiaoyibang.domain.EscrowStatus;
import com.xiaoyibang.domain.OrderStatus;
import com.xiaoyibang.entity.PurchaseOrder;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class OrderDao {
    private static final String SELECT = "SELECT o.id,o.order_no,o.item_id,i.title item_title,o.buyer_id,"
            + "COALESCE(NULLIF(TRIM(buyer.nickname),''),buyer.name) buyer_name,"
            + "buyer.name buyer_real_name,buyer.student_no buyer_student_no,o.seller_id,"
            + "COALESCE(NULLIF(TRIM(seller.nickname),''),seller.name) seller_name,"
            + "seller.name seller_real_name,seller.student_no seller_student_no,o.amount,o.status,o.escrow_status,"
            + "o.pay_version,o.cancel_reason,o.paid_at,o.settled_at,o.created_at "
            + "FROM purchase_order o JOIN item i ON i.id=o.item_id "
            + "JOIN `user` buyer ON buyer.id=o.buyer_id JOIN `user` seller ON seller.id=o.seller_id ";

    public long insert(Connection c, String orderNo, long itemId, long buyerId, long sellerId, BigDecimal amount)
            throws SQLException {
        String sql = "INSERT INTO purchase_order(order_no,item_id,buyer_id,seller_id,amount,status,escrow_status,pay_version) "
                + "VALUES (?,?,?,?,?,0,0,0)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, orderNo);
            ps.setLong(2, itemId);
            ps.setLong(3, buyerId);
            ps.setLong(4, sellerId);
            ps.setBigDecimal(5, amount);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public PurchaseOrder findById(Connection c, long id, boolean forUpdate) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE o.id=? " + (forUpdate ? "FOR UPDATE" : ""))) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public List<PurchaseOrder> listByBuyer(Connection c, long buyerId) throws SQLException {
        return list(c, "WHERE o.buyer_id=? ORDER BY o.created_at DESC", buyerId);
    }

    public List<PurchaseOrder> listBySeller(Connection c, long sellerId) throws SQLException {
        return list(c, "WHERE o.seller_id=? ORDER BY o.created_at DESC", sellerId);
    }

    public List<PurchaseOrder> listAll(Connection c) throws SQLException {
        return listAll(c, "");
    }

    /** 管理端全量订单检索：可匹配订单、物品、双方昵称/实名/学号与状态。 */
    public List<PurchaseOrder> listAll(Connection c, String keyword) throws SQLException {
        String k = keyword == null ? "" : keyword.trim();
        String like = "%" + k + "%";
        String sql = SELECT + "WHERE (?='' OR o.order_no LIKE ? OR i.title LIKE ? OR buyer.nickname LIKE ? "
                + "OR buyer.name LIKE ? OR buyer.student_no LIKE ? OR seller.nickname LIKE ? "
                + "OR seller.name LIKE ? OR seller.student_no LIKE ?) ORDER BY o.created_at DESC,o.id DESC";
        List<PurchaseOrder> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 1; i <= 9; i++) ps.setString(i, i == 1 ? k : like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(map(rs));
            }
        }
        return result;
    }

    private List<PurchaseOrder> list(Connection c, String tail, long userId) throws SQLException {
        List<PurchaseOrder> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(SELECT + tail)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(map(rs));
            }
        }
        return result;
    }

    /** 付款冻结后推进订单担保版本，条件更新防止重复记账。 */
    public boolean markFrozen(Connection c, long orderId, int expectedVersion) throws SQLException {
        String sql = "UPDATE purchase_order SET escrow_status=1,pay_version=pay_version+1,paid_at=NOW() "
                + "WHERE id=? AND status=0 AND escrow_status=0 AND pay_version=?";
        return conditional(c, sql, orderId, expectedVersion);
    }

    /** 放款：只有托管中的订单能成功，且版本不匹配时影响行数为 0。 */
    public boolean markReleased(Connection c, long orderId, int expectedVersion) throws SQLException {
        String sql = "UPDATE purchase_order SET escrow_status=2,pay_version=pay_version+1,status=1,settled_at=NOW() "
                + "WHERE id=? AND status=0 AND escrow_status=1 AND pay_version=?";
        return conditional(c, sql, orderId, expectedVersion);
    }

    /** 退款：与放款条件互斥，只能有一个成功。 */
    public boolean markRefunded(Connection c, long orderId, int expectedVersion, String reason) throws SQLException {
        String sql = "UPDATE purchase_order SET escrow_status=3,pay_version=pay_version+1,status=2,"
                + "settled_at=NOW(),cancel_reason=? WHERE id=? AND status=0 AND escrow_status=1 AND pay_version=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, reason);
            ps.setLong(2, orderId);
            ps.setInt(3, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean forceReleased(Connection c, long orderId, int expectedVersion) throws SQLException {
        String sql = "UPDATE purchase_order SET escrow_status=2,pay_version=pay_version+1,status=1,settled_at=NOW() "
                + "WHERE id=? AND escrow_status=1 AND pay_version=?";
        return conditional(c, sql, orderId, expectedVersion);
    }

    public boolean forceRefunded(Connection c, long orderId, int expectedVersion, String reason) throws SQLException {
        String sql = "UPDATE purchase_order SET escrow_status=3,pay_version=pay_version+1,status=2,"
                + "settled_at=NOW(),cancel_reason=? WHERE id=? AND escrow_status=1 AND pay_version=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, reason);
            ps.setLong(2, orderId);
            ps.setInt(3, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    private boolean conditional(Connection c, String sql, long id, int expectedVersion) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.setInt(2, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    private PurchaseOrder map(ResultSet rs) throws SQLException {
        PurchaseOrder o = new PurchaseOrder();
        o.id = rs.getLong("id");
        o.orderNo = rs.getString("order_no");
        o.itemId = rs.getLong("item_id");
        o.itemTitle = rs.getString("item_title");
        o.buyerId = rs.getLong("buyer_id");
        o.buyerName = rs.getString("buyer_name");
        o.buyerNickname = o.buyerName;
        o.buyerRealName = rs.getString("buyer_real_name");
        o.buyerStudentNo = rs.getString("buyer_student_no");
        o.sellerId = rs.getLong("seller_id");
        o.sellerName = rs.getString("seller_name");
        o.sellerNickname = o.sellerName;
        o.sellerRealName = rs.getString("seller_real_name");
        o.sellerStudentNo = rs.getString("seller_student_no");
        o.amount = rs.getBigDecimal("amount");
        o.status = OrderStatus.of(rs.getInt("status"));
        o.escrowStatus = EscrowStatus.of(rs.getInt("escrow_status"));
        o.payVersion = rs.getInt("pay_version");
        o.cancelReason = rs.getString("cancel_reason");
        o.paidAt = Jdbc.time(rs, "paid_at");
        o.settledAt = Jdbc.time(rs, "settled_at");
        o.createdAt = Jdbc.time(rs, "created_at");
        return o;
    }
}
