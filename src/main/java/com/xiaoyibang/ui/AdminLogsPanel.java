package com.xiaoyibang.ui;

import com.xiaoyibang.entity.AuditLog;
import com.xiaoyibang.entity.TrustLog;
import com.xiaoyibang.entity.WalletLog;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.List;

public class AdminLogsPanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JTextField keyword = Ui.textField(22);
    private final JTable walletTable = new JTable();
    private final JTable trustTable = new JTable();
    private final JTable auditTable = new JTable();

    public AdminLogsPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(Ui.pageHeader("日志查询", "统一查询资金流水、信任分流水与管理操作审计，所有记录只读且本地持久化。"));
        top.add(Box.createVerticalStrut(14));
        top.add(buildFilters());
        add(top, BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.font(Font.BOLD, 13));
        tabs.addTab("资金流水", tablePanel(walletTable));
        tabs.addTab("信任分流水", tablePanel(trustTable));
        tabs.addTab("管理审计日志", tablePanel(auditTable));
        add(tabs, BorderLayout.CENTER);
    }

    private JPanel buildFilters() {
        RoundedPanel bar = Ui.card();
        bar.setLayout(new GridBagLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.insets = new java.awt.Insets(0, 0, 0, 10);
        bar.add(Ui.label("关键词", 12, Font.BOLD, Theme.TEXT), g);
        g.gridx = 1;
        keyword.setPreferredSize(new Dimension(300, 38));
        keyword.addActionListener(e -> refreshData());
        bar.add(keyword, g);
        JButton search = Ui.primary("查询三类日志");
        search.addActionListener(e -> refreshData());
        g.gridx = 2;
        bar.add(search, g);
        g.gridx = 3;
        g.weightx = 1;
        g.anchor = GridBagConstraints.EAST;
        JButton reset = Ui.secondary("清空条件");
        reset.addActionListener(e -> {
            keyword.setText("");
            refreshData();
        });
        bar.add(reset, g);
        return bar;
    }

    private JPanel tablePanel(JTable table) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Theme.SURFACE);
        panel.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        panel.add(Ui.scroll(table), BorderLayout.CENTER);
        return panel;
    }

    @Override
    public void refreshData() {
        try {
            String key = keyword.getText();
            List<WalletLog> wls = frame.context.adminService.walletLogs(frame.user, key);
            Object[][] wr = new Object[wls.size()][8];
            for (int i = 0; i < wls.size(); i++) {
                WalletLog l = wls.get(i);
                wr[i] = new Object[]{"#" + l.id, Ui.time(l.createdAt), l.userName, l.bizType,
                        signed(l.balanceChange), signed(l.frozenChange), Ui.money(l.balanceAfter) + " / " + Ui.money(l.frozenAfter), l.remark};
            }
            setModel(walletTable, wr, new Object[]{"流水号", "时间", "用户", "业务类型", "可用变动", "冻结变动", "变动后(可用/冻结)", "说明"},
                    new int[]{65, 95, 70, 180, 75, 75, 185, 230});

            List<TrustLog> tls = frame.context.adminService.trustLogs(frame.user, key);
            Object[][] tr = new Object[tls.size()][7];
            for (int i = 0; i < tls.size(); i++) {
                TrustLog l = tls.get(i);
                tr[i] = new Object[]{"#" + l.id, Ui.time(l.createdAt), l.userName,
                        (l.delta > 0 ? "+" : "") + l.delta, l.scoreAfter, l.reason, l.bizType + " #" + l.bizId};
            }
            setModel(trustTable, tr, new Object[]{"流水号", "时间", "用户", "分值变动", "变动后", "原因", "业务"},
                    new int[]{65, 95, 75, 80, 70, 260, 180});

            List<AuditLog> als = frame.context.adminService.auditLogs(frame.user, key);
            Object[][] ar = new Object[als.size()][7];
            for (int i = 0; i < als.size(); i++) {
                AuditLog l = als.get(i);
                ar[i] = new Object[]{"#" + l.id, Ui.time(l.createdAt), l.operatorName, l.action,
                        l.targetType + " #" + l.targetId, l.detail, l.createdAt == null ? "—" : l.createdAt.toLocalDate().toString()};
            }
            setModel(auditTable, ar, new Object[]{"日志号", "操作时间", "管理员", "动作", "目标", "详情", "日期"},
                    new int[]{65, 100, 85, 150, 120, 330, 95});
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private void setModel(JTable table, Object[][] rows, Object[] cols, int[] widths) {
        table.setModel(new javax.swing.table.DefaultTableModel(rows, cols) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        });
        Ui.styleTable(table);
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
    }

    private String signed(java.math.BigDecimal value) {
        if (value == null || value.signum() == 0) return "0.00";
        return (value.signum() > 0 ? "+" : "") + value.toPlainString();
    }
}
