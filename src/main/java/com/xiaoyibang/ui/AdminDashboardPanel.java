package com.xiaoyibang.ui;

import com.xiaoyibang.entity.DashboardStats;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;

public class AdminDashboardPanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JPanel body = new JPanel();

    public AdminDashboardPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout());
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        add(Ui.scroll(body), BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        try {
            DashboardStats s = frame.context.adminService.dashboard(frame.user);
            body.removeAll();
            JPanel heading = new JPanel(new BorderLayout());
            heading.setOpaque(false);
            heading.setAlignmentX(Component.LEFT_ALIGNMENT);
            heading.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
            heading.add(Ui.pageHeader("数据统计看板", "本地 MySQL 实时汇总，不含任何联网埋点或远程数据。"), BorderLayout.WEST);
            JButton refresh = Ui.secondary("刷新数据");
            refresh.addActionListener(e -> refreshData());
            heading.add(Ui.flowRight(refresh), BorderLayout.EAST);
            body.add(heading);
            body.add(Box.createVerticalStrut(18));

            JPanel first = new JPanel(new GridLayout(1, 4, 16, 0));
            first.setOpaque(false);
            first.setAlignmentX(Component.LEFT_ALIGNMENT);
            first.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
            first.add(Ui.statCard("注册用户", String.valueOf(s.userCount), "启用 " + s.activeUserCount + " · 禁用 " + s.disabledUserCount, Theme.BLUE));
            first.add(Ui.statCard("托管池余额", Ui.money(s.escrowPool), "全体冻结担保合计", Theme.ACCENT));
            first.add(Ui.statCard("待接任务", String.valueOf(s.waitingTaskCount), "进行中 " + s.activeTaskCount + " · 完成 " + s.completedTaskCount, Theme.PRIMARY));
            first.add(Ui.statCard("待仲裁投诉", String.valueOf(s.pendingComplaintCount), s.pendingComplaintCount > 0 ? "需要管理员处理" : "当前无积压", s.pendingComplaintCount > 0 ? Theme.DANGER : Theme.SUCCESS));
            body.add(first);
            body.add(Box.createVerticalStrut(16));

            JPanel second = new JPanel(new GridLayout(1, 4, 16, 0));
            second.setOpaque(false);
            second.setAlignmentX(Component.LEFT_ALIGNMENT);
            second.setMaximumSize(new Dimension(Integer.MAX_VALUE, 110));
            second.add(Ui.statCard("在售闲置", String.valueOf(s.onSaleItemCount), "已售出 " + s.soldItemCount + " 件", Theme.PURPLE));
            second.add(Ui.statCard("进行中订单", String.valueOf(s.inProgressOrderCount), "已完成 " + s.completedOrderCount + " 笔", Theme.PRIMARY));
            second.add(Ui.statCard("风险信任分用户", String.valueOf(s.riskUserCount), "信任分低于 40", s.riskUserCount > 0 ? Theme.DANGER : Theme.SUCCESS));
            second.add(Ui.statCard("已放款成交额", Ui.money(s.transactionVolume), "闲置与代取合计", Theme.ACCENT));
            body.add(second);
            body.add(Box.createVerticalStrut(16));

            JPanel lower = new JPanel(new GridLayout(1, 2, 16, 0));
            lower.setOpaque(false);
            lower.setAlignmentX(Component.LEFT_ALIGNMENT);
            lower.setPreferredSize(new Dimension(900, 300));
            lower.setMaximumSize(new Dimension(Integer.MAX_VALUE, 300));
            lower.add(chartCard(s));
            lower.add(healthCard(s));
            body.add(lower);
            body.add(Box.createVerticalStrut(8));
            body.revalidate();
            body.repaint();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private JPanel chartCard(DashboardStats s) {
        RoundedPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 8));
        card.add(Ui.label("业务状态分布", 16, Font.BOLD, Theme.TEXT), BorderLayout.NORTH);
        Chart chart = new Chart(new String[]{"在售物品", "已售物品", "待接任务", "进行中任务", "完成订单", "待仲裁"}, new int[]{
                s.onSaleItemCount, s.soldItemCount, s.waitingTaskCount, s.activeTaskCount, s.completedOrderCount, s.pendingComplaintCount});
        card.add(chart, BorderLayout.CENTER);
        return card;
    }

    private JPanel healthCard(DashboardStats s) {
        RoundedPanel card = Ui.card();
        card.setLayout(new BorderLayout(0, 14));
        card.add(Ui.label("平台健康提示", 16, Font.BOLD, Theme.TEXT), BorderLayout.NORTH);
        JPanel list = new JPanel();
        list.setOpaque(false);
        list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
        list.add(item("担保资金", s.pendingComplaintCount > 0 ? "有 " + s.pendingComplaintCount + " 条投诉待仲裁，建议优先处理冻结款。"
                : "担保争议已清空，托管池 " + Ui.money(s.escrowPool) + "。", s.pendingComplaintCount > 0 ? Theme.ACCENT : Theme.SUCCESS));
        list.add(Box.createVerticalStrut(18));
        list.add(item("用户信用", s.riskUserCount > 0 ? s.riskUserCount + " 位用户信任分低于 40，发布权限已由服务层自动限制。"
                : "暂无低信任分用户，发布权限正常。", s.riskUserCount > 0 ? Theme.DANGER : Theme.SUCCESS));
        list.add(Box.createVerticalStrut(18));
        list.add(item("内容生态", "在售 " + s.onSaleItemCount + " 件闲置，待接任务 " + s.waitingTaskCount + " 个；可随时进入内容审核巡检。", Theme.BLUE));
        list.add(Box.createVerticalStrut(18));
        list.add(item("运行方式", "全部数据来自本机 MySQL；应用不使用 HTTP、Web 容器、邮件或第三方支付。", Theme.PRIMARY));
        list.add(Box.createVerticalGlue());
        card.add(list, BorderLayout.CENTER);
        return card;
    }

    private JPanel item(String title, String detail, Color color) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        JLabel dot = Ui.label("●", 16, Font.BOLD, color);
        row.add(dot, BorderLayout.WEST);
        JLabel text = Ui.label("<html><b>" + title + "</b><br><span style='font-size:11px'>" + Ui.escapeHtml(detail) + "</span></html>",
                13, Font.PLAIN, Theme.MUTED);
        row.add(text, BorderLayout.CENTER);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 52));
        return row;
    }

    private static final class Chart extends JComponent {
        private final String[] names;
        private final int[] values;
        private final Color[] colors = {Theme.PRIMARY, Theme.PURPLE, Theme.BLUE, Theme.ACCENT, Theme.SUCCESS, Theme.DANGER};

        Chart(String[] names, int[] values) {
            this.names = names;
            this.values = values;
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int left = 72, right = 18, top = 10, bottom = 12;
            int w = getWidth() - left - right;
            int h = getHeight() - top - bottom;
            int max = 1;
            for (int v : values) max = Math.max(max, v);
            int rowH = h / Math.max(1, names.length);
            for (int i = 0; i < names.length; i++) {
                int y = top + i * rowH;
                g2.setFont(Theme.font(Font.PLAIN, 12));
                g2.setColor(Theme.MUTED);
                g2.drawString(names[i], 0, y + 18);
                g2.setColor(Theme.CHART_TRACK);
                g2.fillRoundRect(left, y + 5, w, 14, 10, 10);
                int bar = values[i] == 0 ? 0 : Math.max(10, (int) Math.round(w * values[i] / (double) max));
                g2.setColor(colors[i % colors.length]);
                g2.fillRoundRect(left, y + 5, bar, 14, 10, 10);
                g2.setColor(Theme.TEXT);
                g2.setFont(Theme.font(Font.BOLD, 12));
                g2.drawString(String.valueOf(values[i]), Math.min(left + bar + 7, getWidth() - 24), y + 18);
            }
            g2.dispose();
        }
    }
}
