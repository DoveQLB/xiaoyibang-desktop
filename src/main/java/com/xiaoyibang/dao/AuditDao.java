package com.xiaoyibang.dao;

import com.xiaoyibang.entity.AuditLog;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class AuditDao {
    public void insert(Connection c, long operatorId, String action, String targetType, long targetId, String detail)
            throws SQLException {
        String sql = "INSERT INTO audit_log(operator_id,action,target_type,target_id,detail) VALUES (?,?,?,?,?)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, operatorId);
            ps.setString(2, action);
            ps.setString(3, targetType);
            ps.setLong(4, targetId);
            ps.setString(5, detail);
            ps.executeUpdate();
        }
    }

    public List<AuditLog> list(Connection c, String keyword) throws SQLException {
        String k = keyword == null ? "" : keyword.trim();
        String like = "%" + k + "%";
        String sql = "SELECT a.id,a.operator_id,u.name operator_name,a.action,a.target_type,a.target_id,a.detail,"
                + "a.created_at FROM audit_log a JOIN `user` u ON u.id=a.operator_id "
                + "WHERE (?='' OR u.name LIKE ? OR a.action LIKE ? OR a.detail LIKE ?) ORDER BY a.id DESC";
        List<AuditLog> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, k);
            ps.setString(2, like);
            ps.setString(3, like);
            ps.setString(4, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    AuditLog a = new AuditLog();
                    a.id = rs.getLong("id");
                    a.operatorId = rs.getLong("operator_id");
                    a.operatorName = rs.getString("operator_name");
                    a.action = rs.getString("action");
                    a.targetType = rs.getString("target_type");
                    a.targetId = rs.getLong("target_id");
                    a.detail = rs.getString("detail");
                    a.createdAt = Jdbc.time(rs, "created_at");
                    result.add(a);
                }
            }
        }
        return result;
    }
}
