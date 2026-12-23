package com.xiaoyibang.dao;

import com.xiaoyibang.domain.Role;
import com.xiaoyibang.entity.User;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class UserDao {
    private static final String COLUMNS = "id, student_no, password_hash, name, nickname, campus, dorm_building, "
            + "trust_score, role, avatar, avatar_mime, enabled, created_at";

    public User findByStudentNo(Connection c, String studentNo, boolean forUpdate) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM `user` WHERE student_no=? " + (forUpdate ? "FOR UPDATE" : "");
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, studentNo);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public User findById(Connection c, long id, boolean forUpdate) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM `user` WHERE id=? " + (forUpdate ? "FOR UPDATE" : "");
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public long insert(Connection c, String studentNo, String hash, String name, String nickname, String campus,
                       String dorm, String role) throws SQLException {
        String sql = "INSERT INTO `user`(student_no,password_hash,name,nickname,campus,dorm_building,trust_score,role,enabled) "
                + "VALUES (?,?,?,?,?,?,60,?,1)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, studentNo);
            ps.setString(2, hash);
            ps.setString(3, name);
            ps.setString(4, nickname);
            ps.setString(5, campus);
            ps.setString(6, dorm);
            ps.setString(7, role);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public List<User> listAll(Connection c, String keyword) throws SQLException {
        String like = "%" + (keyword == null ? "" : keyword.trim()) + "%";
        String sql = "SELECT " + COLUMNS + " FROM `user` WHERE student_no LIKE ? OR name LIKE ? OR nickname LIKE ? "
                + "ORDER BY CASE WHEN role='ADMIN' THEN 0 ELSE 1 END, id DESC";
        List<User> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, like);
            ps.setString(2, like);
            ps.setString(3, like);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(map(rs));
            }
        }
        return result;
    }

    public boolean setEnabled(Connection c, long id, boolean enabled) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE `user` SET enabled=? WHERE id=?")) {
            ps.setInt(1, enabled ? 1 : 0);
            ps.setLong(2, id);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean updateProfile(Connection c, long id, String nickname, String campus, String dorm) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE `user` SET nickname=?,campus=?,dorm_building=? WHERE id=?")) {
            ps.setString(1, nickname);
            ps.setString(2, campus);
            ps.setString(3, dorm);
            ps.setLong(4, id);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean updateAvatar(Connection c, long id, byte[] data, String mime) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("UPDATE `user` SET avatar=?,avatar_mime=? WHERE id=?")) {
            ps.setBytes(1, data);
            ps.setString(2, mime);
            ps.setLong(3, id);
            return ps.executeUpdate() == 1;
        }
    }

    private User map(ResultSet rs) throws SQLException {
        User u = new User();
        u.id = rs.getLong("id");
        u.studentNo = rs.getString("student_no");
        u.passwordHash = rs.getString("password_hash");
        u.name = rs.getString("name");
        u.nickname = rs.getString("nickname");
        u.campus = rs.getString("campus");
        u.dormBuilding = rs.getString("dorm_building");
        u.trustScore = rs.getInt("trust_score");
        u.role = Role.valueOf(rs.getString("role"));
        u.avatar = rs.getBytes("avatar");
        u.avatarMime = rs.getString("avatar_mime");
        u.enabled = rs.getBoolean("enabled");
        u.createdAt = Jdbc.time(rs, "created_at");
        return u;
    }
}
