package com.xiaoyibang.ui;

import com.xiaoyibang.entity.TrustLog;
import com.xiaoyibang.entity.User;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.List;

public class AdminUsersPanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JTextField keyword = Ui.textField(18);
    private final JTable table = new JTable();
    private final List<User> rows = new ArrayList<>();
    private final JButton toggle = Ui.primary("禁用账号");
    private final JButton logs = Ui.secondary("查看信任流水");

    public AdminUsersPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(Ui.pageHeader("用户管理", "管理员可同时核对对外昵称与实名身份（学号、真实姓名）；禁用后该账号无法登录、发布或参与新操作。"));
        top.add(Box.createVerticalStrut(14));
        top.add(filters());
        add(top, BorderLayout.NORTH);
        RoundedPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 10));
        card.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        card.add(Ui.scroll(table), BorderLayout.CENTER);
        JPanel actions = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 0));
        actions.setOpaque(false);
        logs.addActionListener(e -> showTrust());
        toggle.addActionListener(e -> toggle());
        actions.add(logs);
        actions.add(toggle);
        card.add(actions, BorderLayout.SOUTH);
        add(card, BorderLayout.CENTER);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateButtons();
        });
    }

    private JPanel filters() {
        RoundedPanel bar = Ui.card();
        bar.setLayout(new GridBagLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.insets = new java.awt.Insets(0, 0, 0, 10);
        bar.add(Ui.label("昵称 / 真实姓名 / 学号", 12, Font.BOLD, Theme.TEXT), g);
        g.gridx = 1;
        keyword.setPreferredSize(new Dimension(260, 38));
        keyword.addActionListener(e -> refreshData());
        bar.add(keyword, g);
        JButton search = Ui.primary("查询");
        search.addActionListener(e -> refreshData());
        g.gridx = 2;
        bar.add(search, g);
        g.gridx = 3;
        g.weightx = 1;
        g.anchor = GridBagConstraints.EAST;
        JButton reset = Ui.secondary("重置");
        reset.addActionListener(e -> {
            keyword.setText("");
            refreshData();
        });
        bar.add(reset, g);
        return bar;
    }

    @Override
    public void refreshData() {
        try {
            List<User> data = frame.context.adminService.listUsers(frame.user, keyword.getText());
            rows.clear();
            rows.addAll(data);
            Object[][] values = new Object[rows.size()][9];
            for (int i = 0; i < rows.size(); i++) {
                User u = rows.get(i);
                values[i] = new Object[]{u.id, u.studentNo, u.displayName(), u.name, u.role.label(), u.campus,
                        u.trustScore + (u.trustScore < 40 ? "  低于 40" : ""), u.enabled ? "已启用" : "已禁用", Ui.time(u.createdAt)};
            }
            table.setModel(new javax.swing.table.DefaultTableModel(values,
                    new Object[]{"ID", "学号 / 账号", "对外昵称", "真实姓名（实名）", "角色", "校区", "信任分", "状态", "注册时间"}) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            });
            Ui.styleTable(table);
            int[] widths = {45, 115, 110, 115, 90, 95, 115, 80, 105};
            for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            updateButtons();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private User current() {
        int i = table.getSelectedRow();
        return i < 0 || i >= rows.size() ? null : rows.get(i);
    }

    private void updateButtons() {
        User u = current();
        logs.setEnabled(u != null);
        toggle.setEnabled(u != null && !u.isAdmin());
        toggle.setText(u != null && u.enabled ? "禁用账号" : "启用账号");
    }

    private void toggle() {
        User u = current();
        if (u == null) return;
        boolean enable = !u.enabled;
        if (!Ui.confirm(this, (enable ? "重新启用 " : "禁用 ") + u.name + "（昵称：" + u.displayName()
                + "，学号：" + u.studentNo + "）？\n"
                + (enable ? "启用后该账号可重新登录。" : "禁用后该账号将无法登录或继续新业务操作，历史流水保留。"))) return;
        try {
            frame.context.adminService.setUserEnabled(frame.user, u.id, enable);
            Ui.info(this, "账号状态已更新，并写入管理员审计日志。");
            refreshData();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private void showTrust() {
        User u = current();
        if (u == null) return;
        try {
            List<TrustLog> data = frame.context.adminService.trustLogs(frame.user, u.name);
            Object[][] values = new Object[data.size()][5];
            for (int i = 0; i < data.size(); i++) {
                TrustLog l = data.get(i);
                values[i] = new Object[]{Ui.time(l.createdAt), (l.delta > 0 ? "+" : "") + l.delta, l.scoreAfter,
                        l.reason, l.bizType + " #" + l.bizId};
            }
            JTable detail = Ui.table(new Object[]{"时间", "变动", "变动后", "原因", "业务"}, values);
            int[] widths = {100, 60, 70, 240, 150};
            for (int i = 0; i < widths.length; i++) detail.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            JDialog dialog = new JDialog(frame, "信任分记录 · " + u.name + "（" + u.displayName() + "）", true);
            JPanel root = new JPanel(new BorderLayout(0, 12));
            root.setBackground(Theme.SURFACE);
            root.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
            root.add(Ui.label(u.name + "（昵称：" + u.displayName() + "，学号：" + u.studentNo
                    + "）当前信任分：" + u.trustScore + " 分（低于 40 限制发布）", 15, Font.BOLD, Theme.TEXT), BorderLayout.NORTH);
            root.add(Ui.scroll(detail), BorderLayout.CENTER);
            dialog.setContentPane(root);
            dialog.setSize(760, 480);
            dialog.setLocationRelativeTo(frame);
            dialog.setVisible(true);
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }
}
