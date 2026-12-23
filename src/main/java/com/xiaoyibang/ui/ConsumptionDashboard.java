package com.xiaoyibang.ui;

import com.xiaoyibang.entity.WalletLog;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.geom.Arc2D;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/** 个人资料页的消费仪表盘，完全基于当前用户的钱包担保流水实时计算。 */
final class ConsumptionDashboard extends RoundedPanel {
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MM-dd");
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm");
    private static Color softCardFill() {
        return Theme.isDark() ? new Color(0x252B22) : new Color(0xFFFCF2);
    }

    private static Color softCardBorder() {
        return Theme.isDark() ? new Color(0x3B4334) : new Color(0xF0E4C2);
    }

    private final MainFrame frame;
    private final JLabel spendValue = valueLabel();
    private final JLabel refundValue = valueLabel();
    private final JLabel netValue = valueLabel();
    private final TrendChart trendChart = new TrendChart();
    private final CategoryChart categoryChart = new CategoryChart();
    private final JPanel recentList = new JPanel();

    ConsumptionDashboard(MainFrame frame) {
        super(new BorderLayout(0, 11), Theme.SURFACE, Theme.BORDER, 18);
        this.frame = frame;
        setBorder(BorderFactory.createEmptyBorder(19, 20, 18, 20));

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JPanel titles = vertical();
        titles.add(Ui.label("消费仪表盘", 17, Font.BOLD, Theme.TEXT));
        titles.add(Box.createVerticalStrut(3));
        titles.add(Ui.label("基于本机担保流水 · 最近 30 天", 11, Font.PLAIN, Theme.MUTED));
        header.add(titles, BorderLayout.WEST);
        RoundedPanel badge = new RoundedPanel(new BorderLayout(), Theme.PRIMARY_SOFT, null, 12);
        badge.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        badge.add(Ui.label("实时统计", 11, Font.BOLD, Theme.PRIMARY));
        header.add(badge, BorderLayout.EAST);
        add(header, BorderLayout.NORTH);

        JPanel body = vertical();
        JPanel stats = new JPanel(new GridLayout(1, 3, 8, 0));
        stats.setOpaque(false);
        stats.add(statTile("近30天支出", spendValue,
                Theme.isDark() ? new Color(0x40351D) : new Color(0xFFF3B6), Theme.ACCENT));
        stats.add(statTile("已退回", refundValue,
                Theme.isDark() ? new Color(0x2E3821) : new Color(0xEFF6C9), Theme.SUCCESS));
        stats.add(statTile("净消费", netValue,
                Theme.isDark() ? new Color(0x402B1E) : new Color(0xFFE7D0),
                Theme.isDark() ? new Color(0xFF9A55) : new Color(0xD95F0B)));
        stats.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
        stats.setPreferredSize(new Dimension(420, 76));
        body.add(stats);
        body.add(Box.createVerticalStrut(10));

        RoundedPanel trendCard = softCard();
        trendCard.setLayout(new BorderLayout(0, 2));
        trendCard.add(Ui.label("近 7 天消费趋势", 13, Font.BOLD, Theme.TEXT), BorderLayout.NORTH);
        trendChart.setPreferredSize(new Dimension(360, 142));
        trendChart.setMinimumSize(new Dimension(180, 118));
        trendCard.add(trendChart, BorderLayout.CENTER);
        trendCard.setMaximumSize(new Dimension(Integer.MAX_VALUE, 178));
        trendCard.setPreferredSize(new Dimension(420, 178));
        body.add(trendCard);
        body.add(Box.createVerticalStrut(10));

        JPanel bottom = new JPanel(new GridLayout(1, 2, 10, 0));
        bottom.setOpaque(false);
        bottom.setMaximumSize(new Dimension(Integer.MAX_VALUE, 143));
        bottom.setPreferredSize(new Dimension(420, 143));

        RoundedPanel categoryCard = softCard();
        categoryCard.setLayout(new BorderLayout(0, 2));
        categoryCard.add(Ui.label("消费构成", 13, Font.BOLD, Theme.TEXT), BorderLayout.NORTH);
        categoryChart.setPreferredSize(new Dimension(190, 105));
        categoryCard.add(categoryChart, BorderLayout.CENTER);
        bottom.add(categoryCard);

        RoundedPanel recentCard = softCard();
        recentCard.setLayout(new BorderLayout(0, 5));
        recentCard.add(Ui.label("最近消费记录", 13, Font.BOLD, Theme.TEXT), BorderLayout.NORTH);
        recentList.setOpaque(false);
        recentList.setLayout(new BoxLayout(recentList, BoxLayout.Y_AXIS));
        recentCard.add(recentList, BorderLayout.CENTER);
        bottom.add(recentCard);
        body.add(bottom);
        add(body, BorderLayout.CENTER);
    }

    void refreshData() {
        List<WalletLog> logs = frame.context.walletService.logs(frame.user);
        LocalDateTime cutoff = LocalDateTime.now().minusDays(30);
        LocalDate today = LocalDate.now();
        LocalDate start = today.minusDays(6);

        BigDecimal spend = BigDecimal.ZERO;
        BigDecimal refund = BigDecimal.ZERO;
        BigDecimal orderSpend = BigDecimal.ZERO;
        BigDecimal taskSpend = BigDecimal.ZERO;
        BigDecimal[] daily = new BigDecimal[7];
        for (int i = 0; i < daily.length; i++) daily[i] = BigDecimal.ZERO;
        List<WalletLog> recent = new ArrayList<>();

        for (WalletLog log : logs) {
            if (log.createdAt == null || log.balanceChange == null) continue;
            String type = log.bizType == null ? "" : log.bizType.toUpperCase();
            BigDecimal change = log.balanceChange;
            boolean spending = change.signum() < 0 && type.contains("FREEZE")
                    && (type.contains("ORDER") || type.contains("TASK"));
            boolean refunded = change.signum() > 0 && type.contains("REFUND");
            if ((spending || refunded) && recent.size() < 3) recent.add(log);
            if (log.createdAt.isBefore(cutoff)) continue;

            BigDecimal amount = change.abs();
            if (spending) {
                spend = spend.add(amount);
                if (type.contains("TASK")) taskSpend = taskSpend.add(amount);
                else orderSpend = orderSpend.add(amount);
                LocalDate day = log.createdAt.toLocalDate();
                if (!day.isBefore(start) && !day.isAfter(today)) {
                    int index = (int) (today.toEpochDay() - day.toEpochDay());
                    daily[6 - index] = daily[6 - index].add(amount);
                }
            } else if (refunded) {
                refund = refund.add(amount);
                if (type.contains("TASK")) taskSpend = taskSpend.subtract(amount).max(BigDecimal.ZERO);
                else if (type.contains("ORDER")) orderSpend = orderSpend.subtract(amount).max(BigDecimal.ZERO);
            }
        }

        BigDecimal net = spend.subtract(refund).max(BigDecimal.ZERO);
        spendValue.setText(Ui.money(spend));
        refundValue.setText(Ui.money(refund));
        netValue.setText(Ui.money(net));
        trendChart.setData(start, daily);
        categoryChart.setData(orderSpend, taskSpend);
        rebuildRecent(recent);
    }

    private JPanel statTile(String title, JLabel value, Color fill, Color accent) {
        RoundedPanel tile = new RoundedPanel(new BorderLayout(), fill, null, 13);
        tile.setBorder(BorderFactory.createEmptyBorder(9, 11, 9, 11));
        JPanel texts = vertical();
        texts.add(Ui.label(title, 11, Font.PLAIN, Theme.MUTED));
        texts.add(Box.createVerticalStrut(3));
        value.setForeground(accent);
        texts.add(value);
        tile.add(texts, BorderLayout.CENTER);
        return tile;
    }

    private static JLabel valueLabel() {
        return Ui.label("¥0.00", 19, Font.BOLD, Theme.TEXT);
    }

    private static RoundedPanel softCard() {
        RoundedPanel card = new RoundedPanel(new BorderLayout(), softCardFill(), softCardBorder(), 13);
        card.setBorder(BorderFactory.createEmptyBorder(10, 12, 9, 12));
        return card;
    }

    private static JPanel vertical() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    private void rebuildRecent(List<WalletLog> logs) {
        recentList.removeAll();
        if (logs.isEmpty()) {
            JLabel empty = Ui.label("暂无消费记录", 12, Font.PLAIN, Theme.MUTED);
            empty.setAlignmentX(Component.LEFT_ALIGNMENT);
            recentList.add(Box.createVerticalGlue());
            recentList.add(empty);
            recentList.add(Box.createVerticalGlue());
            recentList.revalidate();
            recentList.repaint();
            return;
        }
        for (WalletLog log : logs) {
            boolean refund = log.balanceChange.signum() > 0;
            boolean task = log.bizType != null && log.bizType.toUpperCase().contains("TASK");
            String title = refund ? (task ? "任务赏金退回" : "闲置交易退款") : (task ? "发布代取任务" : "购买闲置物品");
            String remark = log.remark == null ? "" : log.remark;
            JPanel row = new JPanel(new BorderLayout(6, 0));
            row.setOpaque(false);
            row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 31));
            JPanel texts = vertical();
            texts.add(Ui.label(title, 11, Font.BOLD, Theme.TEXT));
            texts.add(Ui.label(log.createdAt == null ? "" : log.createdAt.format(TIME), 9, Font.PLAIN, Theme.FAINT));
            row.add(texts, BorderLayout.CENTER);
            JLabel amount = Ui.label((refund ? "+" : "−") + Ui.money(log.balanceChange.abs()), 12, Font.BOLD,
                    refund ? Theme.SUCCESS : Theme.ACCENT);
            amount.setToolTipText(remark);
            row.add(amount, BorderLayout.EAST);
            recentList.add(row);
            recentList.add(Box.createVerticalStrut(3));
        }
        recentList.revalidate();
        recentList.repaint();
    }

    /** 轻量自绘柱状图，不引入任何在线图表或 Web 组件。 */
    private static final class TrendChart extends JComponent {
        private LocalDate start = LocalDate.now().minusDays(6);
        private BigDecimal[] values = zeroDays();

        void setData(LocalDate start, BigDecimal[] values) {
            this.start = start;
            this.values = values;
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int width = getWidth();
            int height = getHeight();
            int left = 39, right = 8, top = 16, bottom = 23;
            int plotW = Math.max(1, width - left - right);
            int plotH = Math.max(1, height - top - bottom);
            double maxValue = 10;
            for (BigDecimal value : values) maxValue = Math.max(maxValue, value.doubleValue());
            int chartMax = chartMax(maxValue);

            g2.setFont(Theme.font(Font.PLAIN, 10));
            for (int i = 0; i <= 2; i++) {
                int y = top + plotH - (int) Math.round(plotH * i / 2.0);
                g2.setColor(Theme.CHART_TRACK);
                g2.drawLine(left, y, width - right, y);
                g2.setColor(Theme.FAINT);
                String label = "¥" + Math.round(chartMax * i / 2.0);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(label, left - fm.stringWidth(label) - 5, y + 4);
            }

            boolean any = false;
            int slot = plotW / 7;
            int barW = Math.max(8, Math.min(24, (int) (slot * 0.48)));
            for (int i = 0; i < 7; i++) {
                LocalDate day = start.plusDays(i);
                double value = values[i].doubleValue();
                any |= value > 0;
                int barH = (int) Math.round(plotH * value / chartMax);
                int x = left + i * slot + (slot - barW) / 2;
                int y = top + plotH - barH;
                boolean today = i == 6;
                g2.setColor(today ? Theme.ACCENT : Theme.PRIMARY);
                if (barH > 0) g2.fillRoundRect(x, y, barW, Math.max(3, barH), 7, 7);
                g2.setFont(Theme.font(Font.BOLD, 10));
                g2.setColor(Theme.TEXT);
                if (value > 0) {
                    String label = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
                    FontMetrics fm = g2.getFontMetrics();
                    g2.drawString("¥" + label, x + barW / 2 - fm.stringWidth("¥" + label) / 2, Math.max(11, y - 4));
                }
                g2.setFont(Theme.font(today ? Font.BOLD : Font.PLAIN, 9));
                g2.setColor(today ? Theme.ACCENT : Theme.MUTED);
                String label = today ? "今天" : day.format(DAY);
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(label, x + barW / 2 - fm.stringWidth(label) / 2, height - 6);
            }
            if (!any) {
                g2.setFont(Theme.font(Font.PLAIN, 11));
                g2.setColor(Theme.MUTED);
                String empty = "近7天暂无消费";
                FontMetrics fm = g2.getFontMetrics();
                g2.drawString(empty, left + (plotW - fm.stringWidth(empty)) / 2, top + plotH / 2);
            }
            g2.dispose();
        }

        private static int chartMax(double value) {
            if (value <= 10) return 10;
            if (value <= 20) return 20;
            if (value <= 50) return 50;
            if (value <= 100) return 100;
            return (int) (Math.ceil(value / 50.0) * 50);
        }

        private static BigDecimal[] zeroDays() {
            BigDecimal[] values = new BigDecimal[7];
            for (int i = 0; i < values.length; i++) values[i] = BigDecimal.ZERO;
            return values;
        }
    }

    /** 环形消费构成图：闲置购物与代取/代送赏金。 */
    private static final class CategoryChart extends JComponent {
        private BigDecimal order = BigDecimal.ZERO;
        private BigDecimal task = BigDecimal.ZERO;

        void setData(BigDecimal order, BigDecimal task) {
            this.order = order.max(BigDecimal.ZERO);
            this.task = task.max(BigDecimal.ZERO);
            repaint();
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int height = getHeight();
            int diameter = Math.max(56, Math.min(82, height - 12));
            int cx = 8 + diameter / 2;
            int cy = height / 2;
            int radius = diameter / 2 - 8;
            g2.setStroke(new BasicStroke(12, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.setColor(Theme.CHART_TRACK);
            g2.drawOval(cx - radius, cy - radius, radius * 2, radius * 2);

            double orderValue = order.doubleValue();
            double taskValue = task.doubleValue();
            double total = orderValue + taskValue;
            if (total > 0) {
                double taskAngle = 360.0 * taskValue / total;
                g2.setColor(Theme.PRIMARY);
                g2.draw(new Arc2D.Double(cx - radius, cy - radius, radius * 2, radius * 2, 90, -(360 - taskAngle), Arc2D.OPEN));
                if (taskValue > 0) {
                    g2.setColor(Theme.ACCENT);
                    g2.draw(new Arc2D.Double(cx - radius, cy - radius, radius * 2, radius * 2, 90, -taskAngle, Arc2D.OPEN));
                }
            }
            g2.setFont(Theme.font(Font.BOLD, 10));
            g2.setColor(Theme.MUTED);
            String center = total > 0 ? "已消费" : "暂无";
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(center, cx - fm.stringWidth(center) / 2, cy + 4);

            int legendX = cx + radius + 22;
            int legendW = Math.max(20, getWidth() - legendX - 4);
            drawLegend(g2, legendX, cy - 20, legendW, "闲置购物", order, total, Theme.PRIMARY);
            drawLegend(g2, legendX, cy + 10, legendW, "任务赏金", task, total, Theme.ACCENT);
            g2.dispose();
        }

        private static void drawLegend(Graphics2D g2, int x, int y, int width, String name, BigDecimal value,
                                       double total, Color color) {
            g2.setColor(color);
            g2.fillOval(x, y - 7, 7, 7);
            g2.setColor(Theme.TEXT);
            g2.setFont(Theme.font(Font.BOLD, 10));
            g2.drawString(name, x + 11, y);
            int percent = total <= 0 ? 0 : value.multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(total), 0, RoundingMode.HALF_UP).intValue();
            g2.setColor(Theme.MUTED);
            g2.setFont(Theme.font(Font.PLAIN, 10));
            String detail = Ui.money(value) + "  " + percent + "%";
            if (g2.getFontMetrics().stringWidth(detail) > width - 11) {
                detail = Ui.money(value);
            }
            g2.drawString(detail, x + 11, y + 14);
        }
    }
}
