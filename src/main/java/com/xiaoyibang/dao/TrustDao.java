package com.xiaoyibang.dao;

import com.xiaoyibang.entity.TrustLog;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class TrustDao {
    /**
     * 在事务内修改信任分。唯一键 (user_id,biz_type,biz_id) 保证同一业务事件仅计分一次。
     * @return 是否首次计分
     */
    public boolean changeScore(Connection c, long userId, int delta, String reason, String bizType, long bizId)
            throws SQLException {
        int oldScore;
        try (PreparedStatement ps = c.prepareStatement("SELECT trust_score FROM `user` WHERE id=? FOR UPDATE")) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) throw new SQLException("用户不存在：" + userId);
                oldScore = rs.getInt(1);
            }
        }
        int next = Math.max(0, Math.min(100, oldScore + delta));
        int actual = next - oldScore;
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT IGNORE INTO trust_log(user_id,delta,score_after,reason,biz_type,biz_id) VALUES (?,?,?,?,?,?)")) {
            ps.setLong(1, userId);
            ps.setInt(2, actual);
            ps.setInt(3, next);
            ps.setString(4, reason);
            ps.setString(5, bizType);
            ps.setLong(6, bizId);
            if (ps.executeUpdate() == 0) return false;
        }
        try (PreparedStatement ps = c.prepareStatement("UPDATE `user` SET trust_score=? WHERE id=?")) {
            ps.setInt(1, next);
            ps.setLong(2, userId);
            ps.executeUpdate();
        }
        return true;
    }

    public List<TrustLog> logsByUser(Connection c, long userId) throws SQLException {
        return logs(c, userId, "");
    }

    public List<TrustLog> allLogs(Connection c, String keyword) throws SQLException {
        return logs(c, null, keyword == null ? "" : keyword.trim());
    }

    private List<TrustLog> logs(Connection c, Long userId, String keyword) throws SQLException {
        String sql = "SELECT tl.id,tl.user_id,u.name user_name,tl.delta,tl.score_after,tl.reason,tl.biz_type,"
                + "tl.biz_id,tl.created_at FROM trust_log tl JOIN `user` u ON u.id=tl.user_id "
                + (userId != null ? "WHERE tl.user_id=? " : "WHERE (?='' OR u.name LIKE ? OR tl.reason LIKE ? OR tl.biz_type LIKE ?) ")
                + "ORDER BY tl.id DESC";
        List<TrustLog> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (userId != null) {
                ps.setLong(1, userId);
            } else {
                String like = "%" + keyword + "%";
                ps.setString(1, keyword);
                ps.setString(2, like);
                ps.setString(3, like);
                ps.setString(4, like);
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    TrustLog l = new TrustLog();
                    l.id = rs.getLong("id");
                    l.userId = rs.getLong("user_id");
                    l.userName = rs.getString("user_name");
                    l.delta = rs.getInt("delta");
                    l.scoreAfter = rs.getInt("score_after");
                    l.reason = rs.getString("reason");
                    l.bizType = rs.getString("biz_type");
                    l.bizId = rs.getLong("biz_id");
                    l.createdAt = Jdbc.time(rs, "created_at");
                    result.add(l);
                }
            }
        }
        return result;
    }
}
