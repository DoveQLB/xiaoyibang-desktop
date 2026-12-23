package com.xiaoyibang.dao;

import com.xiaoyibang.entity.DashboardStats;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

public class StatsDao {
    public DashboardStats load(Connection c) throws SQLException {
        String sql = "SELECT "
                + "(SELECT COUNT(*) FROM `user`) user_count,"
                + "(SELECT COUNT(*) FROM `user` WHERE enabled=1) active_user_count,"
                + "(SELECT COUNT(*) FROM `user` WHERE enabled=0) disabled_user_count,"
                + "(SELECT COUNT(*) FROM `user` WHERE trust_score<40) risk_user_count,"
                + "(SELECT COUNT(*) FROM item WHERE status=0) on_sale_count,"
                + "(SELECT COUNT(*) FROM item WHERE status=2) sold_count,"
                + "(SELECT COUNT(*) FROM delegate_task WHERE status=0) waiting_task_count,"
                + "(SELECT COUNT(*) FROM delegate_task WHERE status IN (1,2,3)) active_task_count,"
                + "(SELECT COUNT(*) FROM delegate_task WHERE status=4) completed_task_count,"
                + "(SELECT COUNT(*) FROM purchase_order WHERE status=0) active_order_count,"
                + "(SELECT COUNT(*) FROM purchase_order WHERE status=1) completed_order_count,"
                + "(SELECT COUNT(*) FROM complaint WHERE status=0) pending_complaint_count,"
                + "(SELECT COALESCE(SUM(frozen),0) FROM wallet) escrow_pool,"
                + "(SELECT COALESCE((SELECT SUM(amount) FROM purchase_order WHERE escrow_status=2),0)+"
                + "COALESCE((SELECT SUM(reward) FROM delegate_task WHERE escrow_status=2),0)) volume";
        try (PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            rs.next();
            DashboardStats s = new DashboardStats();
            s.userCount = rs.getInt("user_count");
            s.activeUserCount = rs.getInt("active_user_count");
            s.disabledUserCount = rs.getInt("disabled_user_count");
            s.riskUserCount = rs.getInt("risk_user_count");
            s.onSaleItemCount = rs.getInt("on_sale_count");
            s.soldItemCount = rs.getInt("sold_count");
            s.waitingTaskCount = rs.getInt("waiting_task_count");
            s.activeTaskCount = rs.getInt("active_task_count");
            s.completedTaskCount = rs.getInt("completed_task_count");
            s.inProgressOrderCount = rs.getInt("active_order_count");
            s.completedOrderCount = rs.getInt("completed_order_count");
            s.pendingComplaintCount = rs.getInt("pending_complaint_count");
            s.escrowPool = rs.getBigDecimal("escrow_pool");
            s.transactionVolume = rs.getBigDecimal("volume");
            return s;
        }
    }
}
