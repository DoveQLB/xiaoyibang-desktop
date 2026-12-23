package com.xiaoyibang.ui;

import com.xiaoyibang.entity.Wallet;
import com.xiaoyibang.entity.WalletLog;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTable;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.util.List;

public class WalletPanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JPanel stats = new JPanel(new GridLayout(1, 3, 16, 0));
    private final JTable table = new JTable();

    public WalletPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        JPanel heading = new JPanel(new BorderLayout());
        heading.setOpaque(false);
        heading.add(Ui.pageHeader("钱包与担保", "所有金额均为本地虚拟记账；冻结余额合计即系统托管池。"), BorderLayout.WEST);
        JButton refresh = Ui.secondary("刷新流水");
        refresh.addActionListener(e -> refreshData());
        heading.add(Ui.flowRight(refresh), BorderLayout.EAST);
        top.add(heading);
        top.add(Box.createVerticalStrut(16));
        stats.setOpaque(false);
        stats.setPreferredSize(new Dimension(900, 112));
        stats.setMaximumSize(new Dimension(Integer.MAX_VALUE, 112));
        top.add(stats);
        add(top, BorderLayout.NORTH);
        RoundedPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 10));
        card.add(Ui.label("资金流水", 16, Font.BOLD, Theme.TEXT), BorderLayout.NORTH);
        card.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        card.add(Ui.scroll(table), BorderLayout.CENTER);
        add(card, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        try {
            Wallet wallet = frame.context.walletService.get(frame.user);
            stats.removeAll();
            stats.add(Ui.statCard("可用余额", Ui.money(wallet.balance), "可用于担保付款", Theme.PRIMARY));
            stats.add(Ui.statCard("冻结金额", Ui.money(wallet.frozen), "交易结算前不可动用", Theme.ACCENT));
            stats.add(Ui.statCard("系统托管池", Ui.money(frame.context.walletService.escrowPool()), "全体用户冻结额合计", Theme.BLUE));
            stats.revalidate();
            stats.repaint();
            List<WalletLog> logs = frame.context.walletService.logs(frame.user);
            Object[][] rows = new Object[logs.size()][7];
            for (int i = 0; i < logs.size(); i++) {
                WalletLog l = logs.get(i);
                rows[i] = new Object[]{Ui.time(l.createdAt), l.bizType, signed(l.balanceChange), signed(l.frozenChange),
                        Ui.money(l.balanceAfter), Ui.money(l.frozenAfter), l.remark};
            }
            table.setModel(new javax.swing.table.DefaultTableModel(rows,
                    new Object[]{"时间", "业务类型", "可用变动", "冻结变动", "可用余额", "冻结余额", "说明"}) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            });
            Ui.styleTable(table);
            int[] widths = {95, 170, 85, 85, 85, 85, 260};
            for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private String signed(java.math.BigDecimal value) {
        if (value == null || value.signum() == 0) return "0.00";
        return (value.signum() > 0 ? "+" : "") + value.toPlainString();
    }
}
