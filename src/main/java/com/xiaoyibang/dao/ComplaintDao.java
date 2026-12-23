package com.xiaoyibang.dao;

import com.xiaoyibang.entity.Complaint;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class ComplaintDao {
    private static final String SELECT = "SELECT c.id,c.complainant_id,"
            + "COALESCE(NULLIF(TRIM(cp.nickname),''),cp.name) complainant_name,"
            + "cp.name complainant_real_name,cp.student_no complainant_student_no,c.target_user_id,"
            + "COALESCE(NULLIF(TRIM(tu.nickname),''),tu.name) target_name,"
            + "tu.name target_real_name,tu.student_no target_student_no,c.biz_type,c.biz_id,"
            + "COALESCE(i.title,t.title,CONCAT(c.biz_type,' #',c.biz_id)) biz_title,"
            + "c.reason,c.evidence,c.status,c.decision,c.valid,c.handle_note,c.handled_by,hd.name handler_name,"
            + "c.handled_at,c.created_at FROM complaint c JOIN `user` cp ON cp.id=c.complainant_id "
            + "JOIN `user` tu ON tu.id=c.target_user_id LEFT JOIN `user` hd ON hd.id=c.handled_by "
            + "LEFT JOIN purchase_order o ON c.biz_type='ORDER' AND o.id=c.biz_id "
            + "LEFT JOIN item i ON i.id=o.item_id "
            + "LEFT JOIN delegate_task t ON c.biz_type='TASK' AND t.id=c.biz_id ";

    public long insert(Connection c, long complainantId, long targetId, String bizType, long bizId,
                       String reason, String evidence) throws SQLException {
        String sql = "INSERT INTO complaint(complainant_id,target_user_id,biz_type,biz_id,reason,evidence,status) "
                + "VALUES (?,?,?,?,?,?,0)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, complainantId);
            ps.setLong(2, targetId);
            ps.setString(3, bizType);
            ps.setLong(4, bizId);
            ps.setString(5, reason);
            ps.setString(6, evidence);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public int pendingCount(Connection c, long complainantId, String bizType, long bizId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM complaint WHERE complainant_id=? AND biz_type=? AND biz_id=? AND status=0")) {
            ps.setLong(1, complainantId);
            ps.setString(2, bizType);
            ps.setLong(3, bizId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    public Complaint findById(Connection c, long id, boolean forUpdate) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE c.id=? "
                + (forUpdate ? "FOR UPDATE" : ""))) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public List<Complaint> listAll(Connection c, Integer status, String keyword) throws SQLException {
        String k = keyword == null ? "" : keyword.trim();
        String like = "%" + k + "%";
        String sql = SELECT + "WHERE (? IS NULL OR c.status=?) AND (?='' OR cp.nickname LIKE ? OR cp.name LIKE ? "
                + "OR cp.student_no LIKE ? OR tu.nickname LIKE ? OR tu.name LIKE ? OR tu.student_no LIKE ? "
                + "OR c.reason LIKE ? OR c.biz_type LIKE ?) ORDER BY c.status ASC,c.created_at DESC";
        List<Complaint> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            if (status == null) ps.setObject(1, null);
            else ps.setInt(1, status);
            if (status == null) ps.setObject(2, null);
            else ps.setInt(2, status);
            ps.setString(3, k);
            ps.setString(4, like);
            ps.setString(5, like);
            ps.setString(6, like);
            ps.setString(7, like);
            ps.setString(8, like);
            ps.setString(9, like);
            ps.setString(10, like);
            ps.setString(11, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(map(rs));
            }
        }
        return result;
    }

    public boolean resolve(Connection c, long id, String decision, boolean valid, String note, long handlerId)
            throws SQLException {
        String sql = "UPDATE complaint SET status=1,decision=?,valid=?,handle_note=?,handled_by=?,handled_at=NOW() "
                + "WHERE id=? AND status=0";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, decision);
            ps.setInt(2, valid ? 1 : 0);
            ps.setString(3, note);
            ps.setLong(4, handlerId);
            ps.setLong(5, id);
            return ps.executeUpdate() == 1;
        }
    }

    private Complaint map(ResultSet rs) throws SQLException {
        Complaint c = new Complaint();
        c.id = rs.getLong("id");
        c.complainantId = rs.getLong("complainant_id");
        c.complainantName = rs.getString("complainant_name");
        c.complainantRealName = rs.getString("complainant_real_name");
        c.complainantStudentNo = rs.getString("complainant_student_no");
        c.targetUserId = rs.getLong("target_user_id");
        c.targetName = rs.getString("target_name");
        c.targetRealName = rs.getString("target_real_name");
        c.targetStudentNo = rs.getString("target_student_no");
        c.bizType = rs.getString("biz_type");
        c.bizId = rs.getLong("biz_id");
        c.bizTitle = rs.getString("biz_title");
        c.reason = rs.getString("reason");
        c.evidence = rs.getString("evidence");
        c.status = rs.getInt("status");
        c.decision = rs.getString("decision");
        boolean hasValid = rs.getBoolean("valid");
        c.valid = rs.wasNull() ? null : hasValid;
        c.handleNote = rs.getString("handle_note");
        long handler = rs.getLong("handled_by");
        c.handledBy = rs.wasNull() ? null : handler;
        c.handlerName = rs.getString("handler_name");
        c.handledAt = Jdbc.time(rs, "handled_at");
        c.createdAt = Jdbc.time(rs, "created_at");
        return c;
    }
}
