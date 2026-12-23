package com.xiaoyibang.ui;

import com.xiaoyibang.entity.TrustLog;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JTable;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.util.List;

public class TrustPanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JLabel score = Ui.label("60", 48, Font.BOLD, Theme.PRIMARY);
    private final JLabel level = Ui.label("", 14, Font.BOLD, Theme.TEXT);
    private final JLabel hint = Ui.label("", 12, Font.PLAIN, Theme.MUTED);
    private final JProgressBar bar = new JProgressBar(0, 100);
    private final JTable table = new JTable();

    public TrustPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        add(Ui.pageHeader("信任分", "初始 60 分，履约加分、无故取消扣分、有效投诉扣 10 分；低于 40 分限制发布。"), BorderLayout.NORTH);
        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        RoundedPanel hero = Ui.card();
        hero.setLayout(new BorderLayout(24, 0));
        hero.setAlignmentX(Component.LEFT_ALIGNMENT);
        hero.setMaximumSize(new Dimension(Integer.MAX_VALUE, 150));
        JPanel scoreBox = new JPanel();
        scoreBox.setOpaque(false);
        scoreBox.setLayout(new BoxLayout(scoreBox, BoxLayout.Y_AXIS));
        scoreBox.add(score);
        scoreBox.add(Ui.label("当前信任分 / 100", 12, Font.PLAIN, Theme.MUTED));
        hero.add(scoreBox, BorderLayout.WEST);
        JPanel meter = new JPanel();
        meter.setOpaque(false);
        meter.setLayout(new BoxLayout(meter, BoxLayout.Y_AXIS));
        meter.add(level);
        meter.add(Box.createVerticalStrut(10));
        bar.setStringPainted(true);
        bar.setFont(Theme.font(Font.BOLD, 11));
        bar.setBackground(Theme.CHART_TRACK);
        bar.setBorderPainted(false);
        bar.setPreferredSize(new Dimension(520, 18));
        bar.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        meter.add(bar);
        meter.add(Box.createVerticalStrut(9));
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        meter.add(hint);
        hero.add(meter, BorderLayout.CENTER);
        center.add(hero);
        center.add(Box.createVerticalStrut(16));
        RoundedPanel logs = Ui.card();
        logs.setLayout(new BorderLayout(0, 10));
        logs.setAlignmentX(Component.LEFT_ALIGNMENT);
        logs.add(Ui.label("信任分流水", 16, Font.BOLD, Theme.TEXT), BorderLayout.NORTH);
        logs.setBorder(BorderFactory.createEmptyBorder(14, 14, 14, 14));
        logs.add(Ui.scroll(table), BorderLayout.CENTER);
        center.add(logs);
        add(center, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        try {
            var user = frame.context.authService.refresh(frame.user.id);
            int value = user.trustScore;
            score.setText(String.valueOf(value));
            Color color = value < 40 ? Theme.DANGER : value < 70 ? Theme.ACCENT : Theme.PRIMARY;
            score.setForeground(color);
            bar.setValue(value);
            bar.setForeground(color);
            bar.setString(value + " / 100");
            if (value < 40) {
                level.setText("发布受限");
                hint.setText("当前信任分低于 40 分，暂时不能发布新的闲置或代取任务；仍可完成已有订单、接单履约恢复信用。");
            } else if (value < 70) {
                level.setText("信用良好");
                hint.setText("可正常发布和交易。按时履约、及时确认可继续提升信任分。");
            } else {
                level.setText("校园信用达人");
                hint.setText("信用表现优秀，请继续保持按时履约和文明沟通。");
            }
            List<TrustLog> data = frame.context.trustService.logs(frame.user);
            Object[][] rows = new Object[data.size()][6];
            for (int i = 0; i < data.size(); i++) {
                TrustLog l = data.get(i);
                rows[i] = new Object[]{Ui.time(l.createdAt), (l.delta > 0 ? "+" : "") + l.delta, l.scoreAfter,
                        l.reason, l.bizType, l.bizId};
            }
            table.setModel(new javax.swing.table.DefaultTableModel(rows,
                    new Object[]{"时间", "分值变动", "变动后", "原因", "业务类型", "业务编号"}) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            });
            Ui.styleTable(table);
            int[] widths = {100, 75, 70, 250, 180, 75};
            for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }
}
