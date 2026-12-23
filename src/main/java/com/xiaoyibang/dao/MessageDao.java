package com.xiaoyibang.dao;

import com.xiaoyibang.entity.Message;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class MessageDao {
    public void insert(Connection c, String bizType, long bizId, long senderId, String content) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO message(biz_type,biz_id,sender_id,content) VALUES (?,?,?,?)")) {
            ps.setString(1, bizType);
            ps.setLong(2, bizId);
            ps.setLong(3, senderId);
            ps.setString(4, content);
            ps.executeUpdate();
        }
    }

    public List<Message> list(Connection c, String bizType, long bizId) throws SQLException {
        String sql = "SELECT m.id,m.biz_type,m.biz_id,m.sender_id,"
                + "COALESCE(NULLIF(TRIM(u.nickname),''),u.name) sender_name,m.content,m.created_at "
                + "FROM message m JOIN `user` u ON u.id=m.sender_id "
                + "WHERE m.biz_type=? AND m.biz_id=? ORDER BY m.id ASC";
        List<Message> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, bizType);
            ps.setLong(2, bizId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Message m = new Message();
                    m.id = rs.getLong("id");
                    m.bizType = rs.getString("biz_type");
                    m.bizId = rs.getLong("biz_id");
                    m.senderId = rs.getLong("sender_id");
                    m.senderName = rs.getString("sender_name");
                    m.content = rs.getString("content");
                    m.createdAt = Jdbc.time(rs, "created_at");
                    result.add(m);
                }
            }
        }
        return result;
    }
}
