package com.xiaoyibang.ui;

import com.xiaoyibang.domain.ItemStatus;
import com.xiaoyibang.entity.DelegateTask;
import com.xiaoyibang.entity.Item;
import com.xiaoyibang.entity.PurchaseOrder;
import com.xiaoyibang.entity.User;
import com.xiaoyibang.entity.Wallet;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.math.BigDecimal;
import java.time.LocalTime;
import java.util.List;

/**
 * 新视觉工作台：高密度 Bento 圆角模块拼接。
 * 沿用青绿、薄荷、琥珀与少量蓝紫辅助色，通过渐变、高光、阴影和弹簧交互营造层次。
 */
public class DashboardPanel extends JPanel implements Refreshable {
    private static Color c(int light, int dark) {
        return new Color(Theme.isDark() ? dark : light);
    }
    private static final Color MINT_1 = new Color(0xF1F8C7);
    private static final Color MINT_2 = new Color(0xDDEC93);
    private static final Color BLUE_1 = new Color(0xFFF9C9);
    private static final Color BLUE_2 = new Color(0xFFE97A);
    private static final Color AMBER_1 = new Color(0xFFF1D4);
    private static final Color AMBER_2 = new Color(0xFFD383);
    private static final Color VIOLET_1 = new Color(0xEEF5C3);
    private static final Color VIOLET_2 = new Color(0xD4E77C);
    private final MainFrame frame;
    private final JPanel body = new JPanel();

    public DashboardPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout());
        body.setOpaque(false);
        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        JScrollPane scroll = Ui.scroll(body);
        // 工作台直接绘制在主题背景上，避免滚动视口出现整块白色底板或亮色竖条。
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getViewport().setBackground(Theme.BG);
        scroll.setBackground(Theme.BG);
        scroll.getVerticalScrollBar().setUnitIncrement(20);
        add(scroll, BorderLayout.CENTER);
    }

    @Override
    public void refreshData() {
        body.removeAll();
        var ctx = frame.context;
        User user = ctx.authService.refresh(frame.user.id);
        Wallet wallet = ctx.walletService.get(user);
        List<DelegateTask> hall = ctx.taskService.hall(null, null, null);
        List<DelegateTask> published = ctx.taskService.publishedBy(user);
        List<DelegateTask> accepted = ctx.taskService.acceptedBy(user);
        List<PurchaseOrder> bought = ctx.itemService.ordersBought(user);
        List<Item> myItems = ctx.itemService.myItems(user);

        long onSale = myItems.stream().filter(i -> i.status == ItemStatus.ON_SALE).count();
        long publishedActive = published.stream().filter(t -> t.status.code <= 3).count();
        long boughtActive = bought.stream().filter(o -> o.status.code == 0).count();
        long acceptedActive = accepted.stream().filter(t -> t.status.code <= 3).count();

        body.add(pageGreeting(user));
        body.add(Box.createVerticalStrut(10));
        body.add(topRow(user, wallet));
        body.add(Box.createVerticalStrut(10));
        body.add(actionRow(publishedActive, boughtActive, acceptedActive));
        body.add(Box.createVerticalStrut(10));
        body.add(metricRow(onSale, publishedActive, boughtActive, acceptedActive));
        body.add(Box.createVerticalStrut(10));
        body.add(bottomRow(user, hall));
        body.add(Box.createVerticalStrut(5));
        body.revalidate();
        body.repaint();
    }

    private JComponent pageGreeting(User user) {
        int hour = LocalTime.now().getHour();
        String hello = hour < 12 ? "早上好" : hour < 18 ? "下午好" : "晚上好";
        JPanel header = Ui.pageHeader(hello + "，" + user.displayName(),
                "信任分 " + user.trustScore + " 分  ·  每一次履约都在积累你的校园信用");
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        // 24pt 主标题 + 13pt 说明需要约 58px；保留足够高度避免下半部分被下一行卡片覆盖。
        header.setMaximumSize(new Dimension(Integer.MAX_VALUE, 60));
        header.setPreferredSize(new Dimension(1000, 60));
        return header;
    }

    private JPanel topRow(User user, Wallet wallet) {
        JPanel row = row(196);
        GridBagLayout layout = (GridBagLayout) row.getLayout();
        addWeighted(row, layout, heroCard(user), 2.15, 14);
        addWeighted(row, layout, balanceCard(wallet), 1.0, 14);
        addWeighted(row, layout, escrowCard(wallet), 1.0, 0);
        return row;
    }

    private BentoCard heroCard(User user) {
        BentoCard card = new BentoCard(new Color(0x26351F), new Color(0x4F6225),
                new Color(0x687B3D), 27, () -> frame.showPage("publishItem"));
        card.setBorder(BorderFactory.createEmptyBorder(14, 20, 14, 20));
        JPanel left = column();
        JPanel brand = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        brand.setOpaque(false);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.add(new JLabel(AppIcons.logo(36)));
        brand.add(Box.createHorizontalStrut(10));
        RoundedPanel tag = new RoundedPanel(new BorderLayout(), new Color(255, 255, 255, 22),
                new Color(255, 255, 255, 34), 14);
        tag.setBorder(BorderFactory.createEmptyBorder(5, 10, 5, 10));
        tag.add(Ui.label("校易帮  ·  校园互助", 11, Font.BOLD, new Color(0xFFF3A6)));
        brand.add(tag);
        left.add(brand);
        left.add(Box.createVerticalStrut(8));
        left.add(Ui.label("<html>让闲置流动<br>让信任生长</html>", 25, Font.BOLD, Color.WHITE));
        left.add(Box.createVerticalStrut(4));
        left.add(Ui.label("闲置流转与代取协同，一站完成", 12, Font.PLAIN, new Color(0xEDF0B5)));
        left.add(Box.createVerticalGlue());
        JPanel pills = new JPanel(new FlowLayout(FlowLayout.LEFT, 7, 0));
        pills.setOpaque(false);
        pills.setAlignmentX(Component.LEFT_ALIGNMENT);
        pills.add(glassPill("信任分 " + user.trustScore, new Color(0xFFE06A), new Color(255, 255, 255, 26)));
        pills.add(glassPill(user.campus, new Color(0xDDF3A0), new Color(255, 255, 255, 18)));
        left.add(pills);
        card.add(left, BorderLayout.CENTER);

        JPanel actionWrap = new JPanel(new GridBagLayout());
        actionWrap.setOpaque(false);
        JButton publish = new RoundedButton("<html><center>＋<br><span style='font-size:10px'>去发布</span></center></html>",
                new Color(0xFFD43F), new Color(0xF5A623), new Color(0x3B2A05), null, 72);
        publish.setFont(Theme.font(Font.BOLD, 17));
        publish.setPreferredSize(new Dimension(92, 88));
        publish.setToolTipText("发布闲置物品");
        publish.addActionListener(e -> frame.showPage("publishItem"));
        actionWrap.add(publish);
        card.add(actionWrap, BorderLayout.EAST);
        return card;
    }

    private RoundedPanel glassPill(String text, Color fg, Color bg) {
        RoundedPanel pill = new RoundedPanel(new BorderLayout(), bg, new Color(255, 255, 255, 30), 15);
        pill.setBorder(BorderFactory.createEmptyBorder(6, 11, 6, 11));
        pill.add(Ui.label(text, 11, Font.BOLD, fg));
        return pill;
    }

    private BentoCard balanceCard(Wallet wallet) {
        BentoCard card = new BentoCard(c(0xFFF4B0, 0x493B17), c(0xFFE36A, 0x393015),
                c(0xEACB57, 0x6B5726), 24, () -> frame.showPage("wallet"));
        card.setBorder(BorderFactory.createEmptyBorder(14, 17, 13, 17));
        JPanel content = column();
        content.add(cardHeader("￥", "可用余额", c(0xB57D00, 0xFFCF4A), c(0xFFE79A, 0x5C4A20)));
        content.add(Box.createVerticalStrut(8));
        JLabel amount = Ui.label(Ui.money(wallet == null ? null : wallet.balance), 26, Font.BOLD, c(0x4D3A08, 0xFFF0B0));
        amount.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(amount);
        content.add(Box.createVerticalStrut(2));
        JLabel hint = Ui.label("随时可用于担保付款", 11, Font.PLAIN, c(0x7A6827, 0xD7C37B));
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(hint);
        content.add(Box.createVerticalGlue());
        JPanel foot = new JPanel(new BorderLayout());
        foot.setOpaque(false);
        foot.setAlignmentX(Component.LEFT_ALIGNMENT);
        foot.setMaximumSize(new Dimension(Integer.MAX_VALUE, 18));
        foot.add(Ui.label("本地虚拟记账", 10, Font.BOLD, c(0x9A6A00, 0xFFD45A)), BorderLayout.WEST);
        foot.add(Ui.label("查看钱包 →", 10, Font.BOLD, c(0x8B6410, 0xE8D08A)), BorderLayout.EAST);
        content.add(foot);
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private BentoCard escrowCard(Wallet wallet) {
        BentoCard card = new BentoCard(c(0xFFE8BC, 0x482E1D), c(0xFFBE6A, 0x39241A),
                c(0xF1C078, 0x70442B), 24, () -> frame.showPage("wallet"));
        card.setBorder(BorderFactory.createEmptyBorder(14, 17, 13, 17));
        JPanel content = column();
        content.add(cardHeader("冻", "冻结担保", c(0xD95F0B, 0xFF9A55), c(0xFFD29A, 0x5F3B25)));
        content.add(Box.createVerticalStrut(8));
        JLabel amount = Ui.label(Ui.money(wallet == null ? null : wallet.frozen), 26, Font.BOLD, c(0x66380A, 0xFFE6C2));
        amount.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(amount);
        content.add(Box.createVerticalStrut(2));
        JLabel hint = Ui.label("完成或退款后解除", 11, Font.PLAIN, c(0x865A2A, 0xE0B894));
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(hint);
        content.add(Box.createVerticalGlue());
        double ratio = 0;
        if (wallet != null) {
            double total = wallet.balance.add(wallet.frozen).max(BigDecimal.ONE).doubleValue();
            ratio = wallet.frozen.doubleValue() / total;
        }
        content.add(new PillBar(c(0xEA6A12, 0xFF8A3D), c(0xF7D09B, 0x5A3B27), ratio, 7));
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private JPanel cardHeader(String glyph, String title, Color accent, Color badge) {
        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        top.setOpaque(false);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        RoundedPanel badgePanel = new RoundedPanel(new BorderLayout(), badge, null, 11);
        badgePanel.setPreferredSize(new Dimension(34, 34));
        JLabel icon = Ui.label(glyph, 15, Font.BOLD, accent);
        icon.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        badgePanel.add(icon, BorderLayout.CENTER);
        top.add(badgePanel);
        top.add(Ui.label(title, 12, Font.BOLD, c(0x675A32, 0xE9DFC0)));
        return top;
    }

    private JPanel actionRow(long publishedActive, long boughtActive, long acceptedActive) {
        JPanel row = row(76);
        GridBagLayout layout = (GridBagLayout) row.getLayout();
        addWeighted(row, layout, quickActions(), 1.72, 13);
        addWeighted(row, layout, todoCard(publishedActive, boughtActive, acceptedActive), 1.0, 0);
        return row;
    }

    private BentoCard quickActions() {
        BentoCard card = new BentoCard(c(0xFFFEFA, 0x222820), c(0xFFF7DA, 0x1F241D),
                c(0xEADDB8, 0x3B4234), 24, null);
        card.setBorder(BorderFactory.createEmptyBorder(10, 15, 9, 15));
        JPanel content = new JPanel(new BorderLayout(12, 0));
        content.setOpaque(false);
        content.add(Ui.label("快捷入口", 13, Font.BOLD, Theme.TEXT), BorderLayout.WEST);
        JPanel buttons = new JPanel(new GridLayout(1, 4, 7, 0));
        buttons.setOpaque(false);
        buttons.add(quickButton("逛集市", Theme.PRIMARY_LIGHT, Theme.PRIMARY, new Color(0x352706), "market"));
        buttons.add(quickButton("发布闲置", new Color(0xE8F3B5), new Color(0xD5E982), new Color(0x4D6A18), "publishItem"));
        buttons.add(quickButton("任务大厅", new Color(0xFFE4B2), new Color(0xFFC978), new Color(0x874C08), "taskHall"));
        buttons.add(quickButton("发布任务", new Color(0xF0F3B4), new Color(0xDDE58A), new Color(0x5F6B16), "publishTask"));
        content.add(buttons, BorderLayout.CENTER);
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private JButton quickButton(String text, Color normal, Color hover, Color fg, String page) {
        RoundedButton button = new RoundedButton(text, normal, hover, fg, null, 16);
        button.setFont(Theme.font(Font.BOLD, 12));
        button.setBorder(BorderFactory.createEmptyBorder(8, 8, 8, 8));
        button.addActionListener(e -> frame.showPage(page));
        return button;
    }

    private BentoCard todoCard(long publishedActive, long boughtActive, long acceptedActive) {
        BentoCard card = new BentoCard(c(0xFFFEFA, 0x222820), c(0xFFF9E7, 0x1F241D),
                c(0xEADDB8, 0x3B4234), 24, () -> frame.showPage("myCenter"));
        card.setBorder(BorderFactory.createEmptyBorder(9, 13, 9, 13));
        JPanel content = new JPanel(new BorderLayout(10, 0));
        content.setOpaque(false);
        content.add(Ui.label("我的待办", 13, Font.BOLD, Theme.TEXT), BorderLayout.WEST);
        JPanel chips = new JPanel(new GridLayout(1, 3, 6, 0));
        chips.setOpaque(false);
        chips.add(countChip("发布", publishedActive, c(0xB57D00, 0xFFD04A), c(0xFFF0A8, 0x3B331D)));
        chips.add(countChip("买到", boughtActive, c(0xD95F0B, 0xFF9A55), c(0xFFE4C2, 0x3E2C1E)));
        chips.add(countChip("接到", acceptedActive, c(0x5D8B2D, 0x9CCC63), c(0xE8F3B8, 0x2F3A23)));
        content.add(chips, BorderLayout.CENTER);
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private JPanel countChip(String name, long count, Color accent, Color fill) {
        RoundedPanel chip = new RoundedPanel(new BorderLayout(3, 0), fill, null, 13);
        chip.setBorder(BorderFactory.createEmptyBorder(6, 8, 6, 8));
        chip.add(Ui.label(name, 10, Font.BOLD, c(0x648080, 0xCFD2AF)), BorderLayout.WEST);
        JLabel value = Ui.label(String.valueOf(count), 16, Font.BOLD, accent);
        value.setHorizontalAlignment(javax.swing.SwingConstants.RIGHT);
        chip.add(value, BorderLayout.CENTER);
        return chip;
    }

    private JPanel metricRow(long onSale, long publishedActive, long boughtActive, long acceptedActive) {
        JPanel row = row(116);
        row.setLayout(new GridLayout(1, 4, 12, 0));
        row.add(miniCard("闲", "在售闲置", onSale + " 件", "继续流转好物", c(0xF1F8C7, 0x29331F), c(0xDDEC93, 0x222C1B),
                c(0xC8DE78, 0x526135), Theme.SUCCESS, "market"));
        row.add(miniCard("发", "我发布的任务", publishedActive + " 个", "等待与进行中", c(0xFFF9C9, 0x44391C), c(0xFFE97A, 0x352C18),
                c(0xEBCE5B, 0x6C5A27), c(0xB57D00, 0xFFD04A), "myCenter"));
        row.add(miniCard("单", "我买到的订单", boughtActive + " 笔", "当前担保交易中", c(0xFFF1D4, 0x452D1C), c(0xFFD383, 0x35241A),
                c(0xEFC07B, 0x71452A), Theme.ACCENT, "myCenter"));
        row.add(miniCard("接", "我接到的任务", acceptedActive + " 个", "正在履行的互助", c(0xEEF5C3, 0x2D371F), c(0xD4E77C, 0x263019),
                c(0xC9DD79, 0x566734), c(0x6D8E24, 0xA8D25A), "myCenter"));
        return row;
    }

    private BentoCard miniCard(String glyph, String title, String value, String hint,
                               Color fill, Color end, Color border, Color accent, String page) {
        BentoCard card = new BentoCard(fill, end, border, 23, () -> frame.showPage(page));
        card.setBorder(BorderFactory.createEmptyBorder(11, 15, 10, 14));
        JPanel content = column();
        JPanel top = new JPanel(new BorderLayout(8, 0));
        top.setOpaque(false);
        top.setAlignmentX(Component.LEFT_ALIGNMENT);
        RoundedPanel badge = new RoundedPanel(new BorderLayout(), accent, null, 12);
        badge.setPreferredSize(new Dimension(36, 36));
        JLabel g = Ui.label(glyph, 14, Font.BOLD, Color.WHITE);
        g.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        badge.add(g, BorderLayout.CENTER);
        top.add(badge, BorderLayout.WEST);
        top.add(Ui.label(title, 12, Font.BOLD, c(0x5F613A, 0xE4E0C3)), BorderLayout.CENTER);
        top.add(Ui.label("→", 13, Font.BOLD, new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 180)), BorderLayout.EAST);
        content.add(top);
        content.add(Box.createVerticalStrut(6));
        content.add(Ui.label(value, 22, Font.BOLD, c(0x302B12, 0xFFF5CF)));
        content.add(Box.createVerticalStrut(1));
        content.add(Ui.label(hint, 10, Font.PLAIN, c(0x7B7750, 0xBCB998)));
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private JPanel bottomRow(User user, List<DelegateTask> hall) {
        JPanel row = row(252);
        GridBagLayout layout = (GridBagLayout) row.getLayout();
        addWeighted(row, layout, recentTasks(hall), 2.12, 14);
        addWeighted(row, layout, trustCard(user), 1.0, 0);
        return row;
    }

    private BentoCard recentTasks(List<DelegateTask> hall) {
        BentoCard card = new BentoCard(c(0xFFFEFA, 0x222820), c(0xFFF8DF, 0x1E241D),
                c(0xEADDB8, 0x3B4234), 26, () -> frame.showPage("taskHall"));
        card.setBorder(BorderFactory.createEmptyBorder(13, 17, 11, 17));
        JPanel content = new JPanel(new BorderLayout(0, 7));
        content.setOpaque(false);
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JPanel title = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        title.setOpaque(false);
        title.add(Ui.label("大厅最新任务", 15, Font.BOLD, Theme.TEXT));
        RoundedPanel count = new RoundedPanel(new BorderLayout(), Theme.PRIMARY_SOFT, null, 12);
        count.setBorder(BorderFactory.createEmptyBorder(3, 9, 3, 9));
        count.add(Ui.label(hall.size() + " 个待接", 10, Font.BOLD, new Color(0xA86F00)));
        title.add(count);
        header.add(title, BorderLayout.WEST);
        JButton more = Ui.ghost("查看全部  →");
        more.setFont(Theme.font(Font.BOLD, 11));
        more.addActionListener(e -> frame.showPage("taskHall"));
        header.add(more, BorderLayout.EAST);
        content.add(header, BorderLayout.NORTH);

        Object[][] rows = new Object[Math.min(5, hall.size())][6];
        for (int i = 0; i < rows.length; i++) {
            DelegateTask t = hall.get(i);
            rows[i] = new Object[]{t.title, t.category, t.campus, Ui.money(t.reward), t.publisherName, Ui.time(t.createdAt)};
        }
        JTable table = Ui.table(new Object[]{"任务", "类型", "校区", "赏金", "发布者", "发布时间"}, rows);
        table.setRowHeight(37);
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) frame.showPage("taskHall");
            }
        });
        JScrollPane scroll = Ui.scroll(table);
        scroll.setPreferredSize(new Dimension(700, 184));
        content.add(scroll, BorderLayout.CENTER);
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private BentoCard trustCard(User user) {
        BentoCard card = new BentoCard(new Color(0x2A3821), new Color(0x52672A),
                new Color(0x718449), 26, () -> frame.showPage("trust"));
        card.setBorder(BorderFactory.createEmptyBorder(12, 17, 11, 17));
        JPanel content = column();
        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        header.setAlignmentX(Component.LEFT_ALIGNMENT);
        header.setMaximumSize(new Dimension(Integer.MAX_VALUE, 24));
        header.add(Ui.label("信用画像", 15, Font.BOLD, Color.WHITE), BorderLayout.WEST);
        header.add(Ui.label("查看详情  →", 11, Font.BOLD, new Color(0xFFE985)), BorderLayout.EAST);
        content.add(header);
        content.add(Box.createVerticalStrut(3));
        TrustRing ring = new TrustRing(user.trustScore);
        ring.setAlignmentX(Component.CENTER_ALIGNMENT);
        ring.setPreferredSize(new Dimension(118, 118));
        ring.setMaximumSize(new Dimension(118, 118));
        content.add(ring);
        JLabel state = Ui.label(user.trustScore < 40 ? "发布受限" : user.trustScore < 70 ? "信用状态良好" : "校园信用达人",
                12, Font.BOLD, user.trustScore < 40 ? new Color(0xFFB4A8) : new Color(0xEAF3A8));
        state.setAlignmentX(Component.CENTER_ALIGNMENT);
        content.add(state);
        content.add(Box.createVerticalStrut(5));
        JPanel rules = new JPanel(new GridLayout(1, 3, 5, 0));
        rules.setOpaque(false);
        rules.setAlignmentX(Component.LEFT_ALIGNMENT);
        rules.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        rules.add(ruleChip("履约 +2", new Color(0xEAF3A8)));
        rules.add(ruleChip("确认 +1", new Color(0xFFE27A)));
        rules.add(ruleChip("投诉 −10", new Color(0xFFC0A3)));
        content.add(rules);
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    private RoundedPanel ruleChip(String text, Color fg) {
        RoundedPanel chip = new RoundedPanel(new BorderLayout(), new Color(255, 255, 255, 20),
                new Color(255, 255, 255, 28), 11);
        chip.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        JLabel label = Ui.label(text, 10, Font.BOLD, fg);
        label.setHorizontalAlignment(javax.swing.SwingConstants.CENTER);
        chip.add(label, BorderLayout.CENTER);
        return chip;
    }

    private JPanel row(int height) {
        JPanel row = new JPanel(new GridBagLayout());
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setPreferredSize(new Dimension(1000, height));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, height));
        return row;
    }

    private void addWeighted(JPanel row, GridBagLayout layout, JComponent component, double weight, int gapRight) {
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.gridx = row.getComponentCount();
        g.weightx = weight;
        g.weighty = 1;
        g.fill = GridBagConstraints.BOTH;
        g.insets = new java.awt.Insets(0, 0, 0, gapRight);
        component.setPreferredSize(new Dimension((int) (weight * 100), 100));
        layout.setConstraints(component, g);
        row.add(component);
    }

    private static JPanel column() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    /** 圆角迷你进度条。 */
    private static final class PillBar extends JComponent {
        private final Color color;
        private final Color track;
        private final double ratio;
        private final int thickness;

        PillBar(Color color, Color track, double ratio, int thickness) {
            this.color = color;
            this.track = track;
            this.ratio = Math.max(0, Math.min(1, ratio));
            this.thickness = thickness;
            setPreferredSize(new Dimension(120, thickness));
            setMaximumSize(new Dimension(Integer.MAX_VALUE, thickness));
            setAlignmentX(Component.LEFT_ALIGNMENT);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(track);
            g2.fillRoundRect(0, 0, getWidth(), thickness, thickness, thickness);
            int width = (int) Math.round(getWidth() * ratio);
            if (ratio > 0) {
                width = Math.max(thickness, width);
                g2.setColor(color);
                g2.fillRoundRect(0, 0, Math.min(getWidth(), width), thickness, thickness, thickness);
            }
            g2.dispose();
        }
    }

    /** 圆润的信用分进度环。 */
    private static final class TrustRing extends JComponent {
        private final int score;

        TrustRing(int score) {
            this.score = score;
            setOpaque(false);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int size = Math.min(getWidth(), getHeight()) - 16;
            int x = (getWidth() - size) / 2;
            int y = (getHeight() - size) / 2;
            g2.setColor(new Color(255, 255, 255, 30));
            g2.setStroke(new BasicStroke(11, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g2.drawOval(x, y, size, size);
            Color accent = score < 40 ? new Color(0xFF8D7D) : score < 70 ? new Color(0xFFD447) : new Color(0xA9D94F);
            g2.setColor(accent);
            int extent = -(int) Math.round(360 * Math.max(0, Math.min(100, score)) / 100.0);
            g2.drawArc(x, y, size, size, 90, extent);
            double rad = Math.toRadians(90 + extent);
            double cx = x + size / 2.0 + Math.cos(rad) * size / 2.0;
            double cy = y + size / 2.0 - Math.sin(rad) * size / 2.0;
            g2.setColor(new Color(255, 255, 255, 150));
            g2.fillOval((int) cx - 3, (int) cy - 3, 6, 6);
            g2.dispose();
            Graphics2D gt = (Graphics2D) g.create();
            gt.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            gt.setFont(Theme.font(Font.BOLD, 32));
            gt.setColor(Color.WHITE);
            String val = String.valueOf(score);
            java.awt.FontMetrics fm = gt.getFontMetrics();
            gt.drawString(val, getWidth() / 2 - fm.stringWidth(val) / 2, getHeight() / 2 + 3);
            gt.setFont(Theme.font(Font.PLAIN, 10));
            gt.setColor(new Color(0xE6EEB4));
            String sub = "信任分";
            fm = gt.getFontMetrics();
            gt.drawString(sub, getWidth() / 2 - fm.stringWidth(sub) / 2, getHeight() / 2 + 20);
            gt.dispose();
        }
    }
}
