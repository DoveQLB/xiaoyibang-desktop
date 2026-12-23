package com.xiaoyibang.dao;

import com.xiaoyibang.domain.ItemStatus;
import com.xiaoyibang.entity.Item;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class ItemDao {
    private static final String SELECT = "SELECT i.id,i.seller_id,"
            + "COALESCE(NULLIF(TRIM(u.nickname),''),u.name) seller_name,"
            + "u.name seller_real_name,u.student_no seller_student_no,i.title,i.description,"
            + "i.price,i.category,i.campus,i.image_name,i.image_data,i.status,i.version,i.created_at,i.updated_at "
            + "FROM item i JOIN `user` u ON u.id=i.seller_id ";

    public long insert(Connection c, long sellerId, String title, String description, java.math.BigDecimal price,
                       String category, String campus, String imageName, byte[] imageData) throws SQLException {
        String sql = "INSERT INTO item(seller_id,title,description,price,category,campus,image_name,image_data,status) "
                + "VALUES (?,?,?,?,?,?,?,?,0)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, sellerId);
            ps.setString(2, title);
            ps.setString(3, description);
            ps.setBigDecimal(4, price);
            ps.setString(5, category);
            ps.setString(6, campus);
            ps.setString(7, imageName);
            ps.setBytes(8, imageData);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public Item findById(Connection c, long id, boolean forUpdate) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE i.id=? " + (forUpdate ? "FOR UPDATE" : ""))) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public List<Item> search(Connection c, String campus, String category, String keyword, Integer status)
            throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE 1=1 ");
        List<Object> args = new ArrayList<>();
        if (campus != null && !campus.isEmpty() && !"全部".equals(campus)) {
            sql.append("AND i.campus=? ");
            args.add(campus);
        }
        if (category != null && !category.isEmpty() && !"全部".equals(category)) {
            sql.append("AND i.category=? ");
            args.add(category);
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            String like = "%" + keyword.trim() + "%";
            if (status == null) {
                // 管理端审核可按昵称、实名或学号定位发布者。
                sql.append("AND (i.title LIKE ? OR i.description LIKE ? OR u.nickname LIKE ? "
                        + "OR u.name LIKE ? OR u.student_no LIKE ?) ");
                args.add(like); args.add(like); args.add(like); args.add(like); args.add(like);
            } else {
                // 公共集市不提供实名或学号检索，避免从搜索结果反推身份。
                sql.append("AND (i.title LIKE ? OR i.description LIKE ? "
                        + "OR COALESCE(NULLIF(TRIM(u.nickname),''),u.name) LIKE ?) ");
                args.add(like); args.add(like); args.add(like);
            }
        }
        if (status != null) {
            sql.append("AND i.status=? ");
            args.add(status);
        }
        sql.append("ORDER BY i.created_at DESC, i.id DESC");
        List<Item> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(map(rs));
            }
        }
        return result;
    }

    public List<Item> listBySeller(Connection c, long sellerId) throws SQLException {
        List<Item> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE i.seller_id=? ORDER BY i.created_at DESC")) {
            ps.setLong(1, sellerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(map(rs));
            }
        }
        return result;
    }

    public boolean changeStatus(Connection c, long id, int expectedVersion, ItemStatus from, ItemStatus to)
            throws SQLException {
        String sql = "UPDATE item SET status=?,version=version+1 WHERE id=? AND status=? AND version=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, to.code);
            ps.setLong(2, id);
            ps.setInt(3, from.code);
            ps.setInt(4, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    private Item map(ResultSet rs) throws SQLException {
        Item item = new Item();
        item.id = rs.getLong("id");
        item.sellerId = rs.getLong("seller_id");
        item.sellerName = rs.getString("seller_name");
        item.sellerRealName = rs.getString("seller_real_name");
        item.sellerStudentNo = rs.getString("seller_student_no");
        item.title = rs.getString("title");
        item.description = rs.getString("description");
        item.price = rs.getBigDecimal("price");
        item.category = rs.getString("category");
        item.campus = rs.getString("campus");
        item.imageName = rs.getString("image_name");
        item.imageData = rs.getBytes("image_data");
        item.status = ItemStatus.of(rs.getInt("status"));
        item.version = rs.getInt("version");
        item.createdAt = Jdbc.time(rs, "created_at");
        item.updatedAt = Jdbc.time(rs, "updated_at");
        return item;
    }
}
