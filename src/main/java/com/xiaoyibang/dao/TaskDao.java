package com.xiaoyibang.dao;

import com.xiaoyibang.domain.EscrowStatus;
import com.xiaoyibang.domain.TaskStatus;
import com.xiaoyibang.entity.DelegateTask;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

public class TaskDao {
    private static final String SELECT = "SELECT t.id,t.task_no,t.publisher_id,"
            + "COALESCE(NULLIF(TRIM(pub.nickname),''),pub.name) publisher_name,"
            + "pub.name publisher_real_name,pub.student_no publisher_student_no,"
            + "t.runner_id,COALESCE(NULLIF(TRIM(run.nickname),''),run.name) runner_name,"
            + "run.name runner_real_name,run.student_no runner_student_no,"
            + "t.title,t.description,t.pickup_location,t.delivery_location,"
            + "t.campus,t.category,t.reward,t.status,t.version,t.escrow_status,t.pay_version,t.deadline,"
            + "t.cancel_reason,t.accepted_at,t.picked_at,t.delivered_at,t.completed_at,t.created_at "
            + "FROM delegate_task t JOIN `user` pub ON pub.id=t.publisher_id "
            + "LEFT JOIN `user` run ON run.id=t.runner_id ";

    public long insert(Connection c, String taskNo, long publisherId, String title, String description,
                       String pickup, String delivery, String campus, String category, BigDecimal reward,
                       LocalDateTime deadline) throws SQLException {
        String sql = "INSERT INTO delegate_task(task_no,publisher_id,title,description,pickup_location,"
                + "delivery_location,campus,category,reward,deadline,status,version,escrow_status,pay_version) "
                + "VALUES (?,?,?,?,?,?,?,?,?,?,0,0,0,0)";
        try (PreparedStatement ps = c.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, taskNo);
            ps.setLong(2, publisherId);
            ps.setString(3, title);
            ps.setString(4, description);
            ps.setString(5, pickup);
            ps.setString(6, delivery);
            ps.setString(7, campus);
            ps.setString(8, category);
            ps.setBigDecimal(9, reward);
            Jdbc.setTime(ps, 10, deadline);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                keys.next();
                return keys.getLong(1);
            }
        }
    }

    public DelegateTask findById(Connection c, long id, boolean forUpdate) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE t.id=? " + (forUpdate ? "FOR UPDATE" : ""))) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    public List<DelegateTask> searchHall(Connection c, String campus, String category, String keyword)
            throws SQLException {
        StringBuilder sql = new StringBuilder(SELECT).append("WHERE t.status=0 ");
        List<Object> args = new ArrayList<>();
        if (campus != null && !campus.isEmpty() && !"全部".equals(campus) && !"全部校区".equals(campus)) {
            sql.append("AND t.campus=? ");
            args.add(campus);
        }
        if (category != null && !category.isEmpty() && !"全部".equals(category)) {
            sql.append("AND t.category=? ");
            args.add(category);
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append("AND (t.title LIKE ? OR t.description LIKE ? OR t.pickup_location LIKE ? "
                    + "OR t.delivery_location LIKE ?) ");
            String like = "%" + keyword.trim() + "%";
            args.add(like);
            args.add(like);
            args.add(like);
            args.add(like);
        }
        sql.append("ORDER BY CASE WHEN t.reward>0 THEN 0 ELSE 1 END,t.created_at DESC,t.id DESC");
        return query(c, sql.toString(), args);
    }

    public List<DelegateTask> listByPublisher(Connection c, long publisherId) throws SQLException {
        List<DelegateTask> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE t.publisher_id=? ORDER BY t.created_at DESC")) {
            ps.setLong(1, publisherId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(map(rs));
            }
        }
        return result;
    }

    public List<DelegateTask> listByRunner(Connection c, long runnerId) throws SQLException {
        List<DelegateTask> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(SELECT + "WHERE t.runner_id=? ORDER BY t.accepted_at DESC")) {
            ps.setLong(1, runnerId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(map(rs));
            }
        }
        return result;
    }

    public List<DelegateTask> listAll(Connection c, String keyword) throws SQLException {
        String like = "%" + (keyword == null ? "" : keyword.trim()) + "%";
        String sql = SELECT + "WHERE (t.title LIKE ? OR t.task_no LIKE ? OR pub.nickname LIKE ? "
                + "OR pub.name LIKE ? OR pub.student_no LIKE ? OR run.nickname LIKE ? "
                + "OR run.name LIKE ? OR run.student_no LIKE ?) "
                + "AND t.status IN (0,1,2,3) ORDER BY t.created_at DESC";
        List<Object> args = new ArrayList<>();
        args.add(like);
        args.add(like);
        args.add(like);
        args.add(like);
        args.add(like);
        args.add(like);
        args.add(like);
        args.add(like);
        return query(c, sql, args);
    }

    private List<DelegateTask> query(Connection c, String sql, List<Object> args) throws SQLException {
        List<DelegateTask> result = new ArrayList<>();
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < args.size(); i++) ps.setObject(i + 1, args.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) result.add(map(rs));
            }
        }
        return result;
    }

    /**
     * 防重复接单核心 SQL：只有仍为待接单且版本号匹配时更新，影响行数必须为 1。
     * InnoDB 行锁与 version 乐观锁共同保证两个接单者至多一个成功。
     */
    public boolean tryAccept(Connection c, long taskId, long runnerId, int expectedVersion) throws SQLException {
        String sql = "UPDATE delegate_task SET runner_id=?,status=1,version=version+1,accepted_at=NOW() "
                + "WHERE id=? AND status=0 AND version=? AND publisher_id<>?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, runnerId);
            ps.setLong(2, taskId);
            ps.setInt(3, expectedVersion);
            ps.setLong(4, runnerId);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean markPicked(Connection c, long taskId, long runnerId, int expectedVersion) throws SQLException {
        return advance(c, taskId, runnerId, expectedVersion, 1, 2, "picked_at");
    }

    public boolean markDelivered(Connection c, long taskId, long runnerId, int expectedVersion) throws SQLException {
        return advance(c, taskId, runnerId, expectedVersion, 2, 3, "delivered_at");
    }

    private boolean advance(Connection c, long taskId, long runnerId, int expectedVersion, int from, int to,
                            String timeColumn) throws SQLException {
        String sql = "UPDATE delegate_task SET status=?,version=version+1," + timeColumn + "=NOW() "
                + "WHERE id=? AND runner_id=? AND status=? AND version=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, to);
            ps.setLong(2, taskId);
            ps.setLong(3, runnerId);
            ps.setInt(4, from);
            ps.setInt(5, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean markFrozen(Connection c, long taskId, int expectedVersion) throws SQLException {
        String sql = "UPDATE delegate_task SET escrow_status=1,pay_version=pay_version+1 "
                + "WHERE id=? AND status=0 AND escrow_status=0 AND pay_version=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, taskId);
            ps.setInt(2, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean markCompletedReleased(Connection c, long taskId, int expectedVersion) throws SQLException {
        String sql = "UPDATE delegate_task SET status=4,version=version+1,escrow_status=2,pay_version=pay_version+1,"
                + "completed_at=NOW() WHERE id=? AND status=3 AND escrow_status=1 AND pay_version=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, taskId);
            ps.setInt(2, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean markCompletedUnfunded(Connection c, long taskId, int expectedVersion) throws SQLException {
        String sql = "UPDATE delegate_task SET status=4,version=version+1,completed_at=NOW() "
                + "WHERE id=? AND status=3 AND escrow_status=0 AND version=?";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, taskId);
            ps.setInt(2, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean forceCompletedReleased(Connection c, long taskId, int expectedVersion) throws SQLException {
        String sql = "UPDATE delegate_task SET status=4,version=version+1,escrow_status=2,pay_version=pay_version+1,"
                + "completed_at=NOW() WHERE id=? AND escrow_status=1 AND pay_version=? AND status IN (1,2,3)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, taskId);
            ps.setInt(2, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean markRefunded(Connection c, long taskId, int expectedVersion, String reason) throws SQLException {
        String sql = "UPDATE delegate_task SET status=5,version=version+1,escrow_status=3,pay_version=pay_version+1,"
                + "cancel_reason=? WHERE id=? AND escrow_status=1 AND pay_version=? AND status IN (0,1,2,3)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, reason);
            ps.setLong(2, taskId);
            ps.setInt(3, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean markCancelledUnfunded(Connection c, long taskId, int expectedVersion, String reason)
            throws SQLException {
        String sql = "UPDATE delegate_task SET status=5,version=version+1,cancel_reason=?,completed_at=NULL "
                + "WHERE id=? AND escrow_status=0 AND version=? AND status IN (0,1,2,3)";
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, reason);
            ps.setLong(2, taskId);
            ps.setInt(3, expectedVersion);
            return ps.executeUpdate() == 1;
        }
    }

    private DelegateTask map(ResultSet rs) throws SQLException {
        DelegateTask t = new DelegateTask();
        t.id = rs.getLong("id");
        t.taskNo = rs.getString("task_no");
        t.publisherId = rs.getLong("publisher_id");
        t.publisherName = rs.getString("publisher_name");
        t.publisherRealName = rs.getString("publisher_real_name");
        t.publisherStudentNo = rs.getString("publisher_student_no");
        long runnerId = rs.getLong("runner_id");
        t.runnerId = rs.wasNull() ? null : runnerId;
        t.runnerName = rs.getString("runner_name");
        t.runnerRealName = rs.getString("runner_real_name");
        t.runnerStudentNo = rs.getString("runner_student_no");
        t.title = rs.getString("title");
        t.description = rs.getString("description");
        t.pickupLocation = rs.getString("pickup_location");
        t.deliveryLocation = rs.getString("delivery_location");
        t.campus = rs.getString("campus");
        t.category = rs.getString("category");
        t.reward = rs.getBigDecimal("reward");
        t.status = TaskStatus.of(rs.getInt("status"));
        t.version = rs.getInt("version");
        t.escrowStatus = EscrowStatus.of(rs.getInt("escrow_status"));
        t.payVersion = rs.getInt("pay_version");
        Timestamp deadline = rs.getTimestamp("deadline");
        t.deadline = deadline == null ? null : deadline.toLocalDateTime();
        t.cancelReason = rs.getString("cancel_reason");
        t.acceptedAt = Jdbc.time(rs, "accepted_at");
        t.pickedAt = Jdbc.time(rs, "picked_at");
        t.deliveredAt = Jdbc.time(rs, "delivered_at");
        t.completedAt = Jdbc.time(rs, "completed_at");
        t.createdAt = Jdbc.time(rs, "created_at");
        return t;
    }
}
