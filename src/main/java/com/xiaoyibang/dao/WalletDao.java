package com.xiaoyibang.dao;

import com.xiaoyibang.entity.Wallet;
import com.xiaoyibang.entity.WalletLog;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class WalletDao {
    public void ensureWallet(Connection c, long userId, BigDecimal initialBalance, String remark) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT IGNORE INTO wallet(user_id,balance,frozen,version) VALUES (?,?,0,0)")) {
            ps.setLong(1, userId);
            ps.setBigDecimal(2, initialBalance);
            int inserted = ps.executeUpdate();
            if (inserted == 1 && initialBalance.signum() > 0) {
                addLog(c, userId, "WELCOME_BONUS", userId, initialBalance, BigDecimal.ZERO,
                        initialBalance, BigDecimal.ZERO, remark);
            }
        }
    }

    public Wallet findForUpdate(Connection c, long userId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT user_id,balance,frozen,version FROM wallet WHERE user_id=? FOR UPDATE")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("钱包不存在：" + userId);
                Wallet w = new Wallet();
                w.userId = rs.getLong("user_id");
                w.balance = rs.getBigDecimal("balance");
                w.frozen = rs.getBigDecimal("frozen");
                w.version = rs.getInt("version");
                return w;
            }
        }
    }

    public Wallet find(Connection c, long userId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT user_id,balance,frozen,version FROM wallet WHERE user_id=?")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                Wallet w = new Wallet();
                w.userId = rs.getLong("user_id");
                w.balance = rs.getBigDecimal("balance");
                w.frozen = rs.getBigDecimal("frozen");
                w.version = rs.getInt("version");
                return w;
            }
        }
    }

    /** 原子冻结：余额充足才扣减可用余额并增加冻结额。 */
    public boolean freeze(Connection c, Wallet locked, BigDecimal amount) throws SQLException {
        String sql = "UPDATE wallet SET balance=balance-?,frozen=frozen+?,version=version+1 "
                + "WHERE user_id=? AND version=? AND balance>=? AND frozen>=0";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            ps.setBigDecimal(2, amount);
            ps.setLong(3, locked.userId);
            ps.setInt(4, locked.version);
            ps.setBigDecimal(5, amount);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean releaseFromFrozen(Connection c, Wallet locked, BigDecimal amount) throws SQLException {
        String sql = "UPDATE wallet SET frozen=frozen-?,version=version+1 WHERE user_id=? AND version=? AND frozen>=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            ps.setLong(2, locked.userId);
            ps.setInt(3, locked.version);
            ps.setBigDecimal(4, amount);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean refundFromFrozen(Connection c, Wallet locked, BigDecimal amount) throws SQLException {
        String sql = "UPDATE wallet SET balance=balance+?,frozen=frozen-?,version=version+1 "
                + "WHERE user_id=? AND version=? AND frozen>=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            ps.setBigDecimal(2, amount);
            ps.setLong(3, locked.userId);
            ps.setInt(4, locked.version);
            ps.setBigDecimal(5, amount);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean creditBalance(Connection c, Wallet locked, BigDecimal amount) throws SQLException {
        String sql = "UPDATE wallet SET balance=balance+?,version=version+1 WHERE user_id=? AND version=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setBigDecimal(1, amount);
            ps.setLong(2, locked.userId);
            ps.setInt(3, locked.version);
            return ps.executeUpdate() == 1;
        }
    }

    public void addLog(Connection c, long userId, String bizType, long bizId, BigDecimal balanceChange,
                       BigDecimal frozenChange, BigDecimal balanceAfter, BigDecimal frozenAfter, String remark)
            throws SQLException {
        String sql = "INSERT INTO wallet_log(user_id,biz_type,biz_id,balance_change,frozen_change,balance_after,"
                + "frozen_after,remark) VALUES (?,?,?,?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setString(2, bizType);
            ps.setLong(3, bizId);
            ps.setBigDecimal(4, balanceChange);
            ps.setBigDecimal(5, frozenChange);
            ps.setBigDecimal(6, balanceAfter);
            ps.setBigDecimal(7, frozenAfter);
            ps.setString(8, remark);
            ps.executeUpdate();
        }
    }

    public List<WalletLog> logsByUser(Connection c, long userId) throws SQLException {
        return logs(c, "WHERE wl.user_id=? ", userId, null);
    }

    public List<WalletLog> allLogs(Connection c, String keyword) throws SQLException {
        return logs(c, "WHERE (?='' OR u.name LIKE ? OR wl.biz_type LIKE ? OR wl.remark LIKE ?) ",
                null, keyword == null ? "" : keyword.trim());
    }

    private List<WalletLog> logs(Connection c, String where, Long userId, String keyword) throws SQLException {
        String sql = "SELECT wl.id,wl.user_id,u.name user_name,wl.biz_type,wl.biz_id,wl.balance_change,"
                + "wl.frozen_change,wl.balance_after,wl.frozen_after,wl.remark,wl.created_at "
                + "FROM wallet_log wl JOIN `user` u ON u.id=wl.user_id " + where + "ORDER BY wl.id DESC";
        List<WalletLog> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (userId != null) {
                ps.setLong(1, userId);
            } else {
                String k = keyword == null ? "" : keyword.trim();
                String like = "%" + k + "%";
                ps.setString(1, k);
                ps.setString(2, like);
                ps.setString(3, like);
                ps.setString(4, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    WalletLog l = new WalletLog();
                    l.id = rs.getLong("id");
                    l.userId = rs.getLong("user_id");
                    l.userName = rs.getString("user_name");
                    l.bizType = rs.getString("biz_type");
                    l.bizId = rs.getLong("biz_id");
                    l.balanceChange = rs.getBigDecimal("balance_change");
                    l.frozenChange = rs.getBigDecimal("frozen_change");
                    l.balanceAfter = rs.getBigDecimal("balance_after");
                    l.frozenAfter = rs.getBigDecimal("frozen_after");
                    l.remark = rs.getString("remark");
                    l.createdAt = Jdbc.time(rs, "created_at");
                    result.add(l);
                }
            }
        }
        return result;
    }

    public BigDecimal totalFrozen(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT COALESCE(SUM(frozen),0) FROM wallet");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getBigDecimal(1);
        }
    }
}
