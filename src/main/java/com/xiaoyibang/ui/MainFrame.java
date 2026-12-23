package com.xiaoyibang.ui;

import com.xiaoyibang.config.AppContext;
import com.xiaoyibang.domain.Role;
import com.xiaoyibang.entity.User;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;

public class MainFrame extends JFrame {
    private static final String PUBLIC_WEBSITE = "https://cnsendyun.com/";
    final AppContext context;
    User user;
    private final CardLayout cards = new CardLayout();
    private final JPanel content = new JPanel(cards);
    private final Map<String, JComponent> pages = new LinkedHashMap<>();
    private final Map<String, RoundedButton> navItems = new LinkedHashMap<>();
    private final JLabel headerTitle = Ui.label("", 18, Font.BOLD, Theme.TEXT);
    private final JLabel headerSub = Ui.label("", 12, Font.PLAIN, Theme.MUTED);
    private final JLabel userName = Ui.label("", 13, Font.BOLD, Color.WHITE);
    private AvatarView avatarView;
    private String currentKey;

    public MainFrame(AppContext context, User user) {
        super("校易帮 · 校园闲置流转与代取协同系统");
        this.context = context;
        this.user = user;
        AppIcons.apply(this);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1180, 760));
        setSize(1400, 880);
        setLocationRelativeTo(null);
        setContentPane(buildRoot());
        if (user.role == Role.ADMIN) {
            register("adminDashboard", "数据看板", "全局统计 · 托管资金 · 风险概览", new AdminDashboardPanel(this));
            register("adminUsers", "用户管理", "启用禁用 · 信任分查看", new AdminUsersPanel(this));
            register("adminOrders", "订单查询", "全部订单 · 买卖双方昵称与实名身份", new AdminOrdersPanel(this));
            register("adminModeration", "内容审核", "闲置物品与任务下架", new AdminModerationPanel(this));
            register("adminArbitration", "投诉仲裁", "信用裁定 · 担保放款或退款", new AdminArbitrationPanel(this));
            register("adminLogs", "日志查询", "资金流水 · 信任分流水 · 管理审计", new AdminLogsPanel(this));
            showPage("adminDashboard");
        } else {
            register("dashboard", "工作台", "今天的校园互助概览", new DashboardPanel(this));
            register("market", "闲置集市", "浏览筛选 · 担保购买", new MarketPanel(this));
            register("publishItem", "发布闲置", "图片与文字 · 快速上架", new PublishItemPanel(this));
            register("taskHall", "任务大厅", "发现顺路任务 · 抢单接取", new TaskHallPanel(this));
            register("publishTask", "发布任务", "悬赏冻结 · 等待同学接单", new PublishTaskPanel(this));
            register("myCenter", "个人中心", "我的发布 · 订单 · 接单 · 留言", new MyCenterPanel(this));
            register("wallet", "钱包与担保", "可用余额 · 冻结金额 · 资金流水", new WalletPanel(this));
            register("trust", "信任分", "每一次履约都有记录", new TrustPanel(this));
            register("profile", "个人资料", "昵称、头像、校区与宿舍信息", new ProfilePanel(this));
            showPage("dashboard");
        }
    }

    private JComponent buildRoot() {
        JPanel root = new JPanel(new BorderLayout());
        root.setBackground(Theme.BG);
        root.add(buildSidebar(), BorderLayout.WEST);
        root.add(buildMain(), BorderLayout.CENTER);
        return root;
    }

    private JComponent buildSidebar() {
        JPanel side = new JPanel(new BorderLayout());
        side.setBackground(Theme.SIDEBAR);
        side.setPreferredSize(new Dimension(228, 800));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.setBorder(BorderFactory.createEmptyBorder(28, 20, 12, 18));
        // 整个品牌区都是可点击入口，但保持透明，不显示按钮边框或底色。
        JButton brand = new JButton();
        brand.setLayout(new FlowLayout(FlowLayout.LEFT, 0, 0));
        brand.setContentAreaFilled(false);
        brand.setBorderPainted(false);
        brand.setFocusPainted(false);
        brand.setOpaque(false);
        brand.setRolloverEnabled(false);
        brand.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        brand.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        brand.setPreferredSize(new Dimension(190, 44));
        brand.setMaximumSize(new Dimension(190, 44));
        brand.setToolTipText("访问校易帮官网");
        JLabel mark = new JLabel(AppIcons.logo(40));
        mark.setHorizontalAlignment(SwingConstants.CENTER);
        mark.setPreferredSize(new Dimension(40, 40));
        brand.add(mark);
        brand.add(javax.swing.Box.createHorizontalStrut(11));
        JPanel brandText = new JPanel();
        brandText.setOpaque(false);
        brandText.setLayout(new BoxLayout(brandText, BoxLayout.Y_AXIS));
        brandText.add(Ui.label("校易帮", 20, Font.BOLD, new Color(0xFFF9DC)));
        brandText.add(Ui.label("CAMPUS LINK", 9, Font.BOLD, new Color(0xC8CE8A)));
        brand.add(brandText);
        brand.setAlignmentX(Component.LEFT_ALIGNMENT);
        brand.addActionListener(e -> openPublicWebsite());
        top.add(brand);
        top.add(Box.createVerticalStrut(26));
        JLabel section = Ui.label(user.role == Role.ADMIN ? "管理控制台" : "校园服务", 10, Font.BOLD,
                new Color(0xADB77D));
        section.setAlignmentX(Component.LEFT_ALIGNMENT);
        top.add(section);
        top.add(Box.createVerticalStrut(10));

        String[] items = user.role == Role.ADMIN
                ? new String[]{"adminDashboard:数据看板", "adminUsers:用户管理", "adminOrders:订单查询", "adminModeration:内容审核",
                "adminArbitration:投诉仲裁", "adminLogs:日志查询"}
                : new String[]{"dashboard:工作台", "market:闲置集市", "publishItem:发布闲置",
                "taskHall:任务大厅", "publishTask:发布任务", "myCenter:个人中心",
                "wallet:钱包与担保", "trust:信任分", "profile:个人资料"};
        for (String item : items) {
            String[] p = item.split(":", 2);
            JComponent nav = navButton(p[1], p[0]);
            navItems.put(p[0], (RoundedButton) nav);
            nav.setAlignmentX(Component.LEFT_ALIGNMENT);
            top.add(nav);
            top.add(Box.createVerticalStrut(6));
        }
        side.add(top, BorderLayout.NORTH);

        JPanel bottom = new JPanel();
        bottom.setOpaque(false);
        bottom.setLayout(new BoxLayout(bottom, BoxLayout.Y_AXIS));
        bottom.setBorder(BorderFactory.createEmptyBorder(10, 18, 24, 18));
        RoundedPanel account = new RoundedPanel(new BorderLayout(10, 0), new Color(0x2D3A28), null, 16);
        account.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        account.setAlignmentX(Component.LEFT_ALIGNMENT);
        account.setMaximumSize(new Dimension(192, 70));
        avatarView = new AvatarView(user, 40);
        account.add(avatarView, BorderLayout.WEST);
        JPanel who = new JPanel();
        who.setOpaque(false);
        who.setLayout(new BoxLayout(who, BoxLayout.Y_AXIS));
        userName.setText(user.displayName());
        who.add(userName);
        who.add(Box.createVerticalStrut(3));
        who.add(Ui.label(user.role == Role.ADMIN ? "系统管理员" : user.studentNo, 11, Font.PLAIN,
                new Color(0xC8CEA1)));
        account.add(who, BorderLayout.CENTER);
        bottom.add(account);
        bottom.add(Box.createVerticalStrut(10));
        JButton logout = new RoundedButton("退出 / 切换账号", new Color(0x2D3A28), new Color(0x425235),
                new Color(0xFFF5C8), null, 14);
        logout.setMaximumSize(new Dimension(192, 40));
        logout.setAlignmentX(Component.LEFT_ALIGNMENT);
        logout.addActionListener(e -> logout());
        bottom.add(logout);
        side.add(bottom, BorderLayout.SOUTH);
        return side;
    }

    private JComponent navButton(String text, String key) {
        RoundedButton button = new RoundedButton(text, new Color(0, 0, 0, 0), Theme.SIDEBAR_HOVER,
                new Color(0xE5E0B8), null, 15);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setFont(Theme.font(Font.BOLD, 13));
        button.setBorder(BorderFactory.createEmptyBorder(10, 14, 10, 14));
        button.setMaximumSize(new Dimension(196, 42));
        button.setPreferredSize(new Dimension(196, 42));
        button.setAlignmentX(Component.LEFT_ALIGNMENT);
        button.addActionListener(e -> showPage(key));
        return button;
    }

    private JComponent buildMain() {
        JPanel main = new JPanel(new BorderLayout());
        main.setBackground(Theme.BG);
        JPanel header = new JPanel(new BorderLayout());
        header.setBackground(Theme.SURFACE);
        header.setPreferredSize(new Dimension(100, 68));
        header.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER),
                BorderFactory.createEmptyBorder(12, 28, 12, 28)));
        JPanel heading = new JPanel();
        heading.setOpaque(false);
        heading.setLayout(new BoxLayout(heading, BoxLayout.Y_AXIS));
        heading.add(headerTitle);
        heading.add(Box.createVerticalStrut(3));
        heading.add(headerSub);
        header.add(heading, BorderLayout.WEST);

        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 6));
        right.setOpaque(false);
        ThemeToggle toggle = new ThemeToggle(Theme.isDark(), this::switchTheme);
        right.add(toggle);
        RoundedPanel rolePill = new RoundedPanel(new BorderLayout(),
                user.role == Role.ADMIN ? Theme.ACCENT_SOFT : Theme.PRIMARY_SOFT, null, 14);
        rolePill.setBorder(BorderFactory.createEmptyBorder(8, 13, 8, 13));
        rolePill.add(Ui.label(user.role == Role.ADMIN ? "管理员" : "在校学生", 12, Font.BOLD,
                user.role == Role.ADMIN ? Theme.ACCENT : Theme.PRIMARY));
        right.add(rolePill);
        header.add(right, BorderLayout.EAST);
        main.add(header, BorderLayout.NORTH);

        content.setBackground(Theme.BG);
        content.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
        main.add(content, BorderLayout.CENTER);
        return main;
    }

    private void register(String key, String title, String subtitle, JComponent page) {
        pages.put(key, page);
        JPanel wrapper = new JPanel(new BorderLayout());
        wrapper.setOpaque(false);
        wrapper.putClientProperty("title", title);
        wrapper.putClientProperty("subtitle", subtitle);
        wrapper.add(page, BorderLayout.CENTER);
        content.add(wrapper, key);
    }

    void showPage(String key) {
        if (!pages.containsKey(key)) return;
        currentKey = key;
        cards.show(content, key);
        JComponent page = pages.get(key);
        headerTitle.setText(String.valueOf(((JComponent) page.getParent()).getClientProperty("title")));
        headerSub.setText(String.valueOf(((JComponent) page.getParent()).getClientProperty("subtitle")));
        for (Map.Entry<String, RoundedButton> entry : navItems.entrySet()) {
            RoundedButton button = entry.getValue();
            if (entry.getKey().equals(key)) {
                button.setColors(Theme.PRIMARY_LIGHT, Theme.PRIMARY);
                button.setForeground(new Color(0x352706));
            } else {
                button.setColors(new Color(0, 0, 0, 0), Theme.SIDEBAR_HOVER);
                button.setForeground(new Color(0xE5E0B8));
            }
        }
        if (page instanceof Refreshable) ((Refreshable) page).refreshData();
        content.revalidate();
        content.repaint();
    }

    void refreshUserAndPage() {
        user = context.authService.refresh(user.id);
        userName.setText(user.displayName());
        if (avatarView != null) avatarView.setUser(user);
        if (currentKey != null) {
            JComponent page = pages.get(currentKey);
            if (page instanceof Refreshable) ((Refreshable) page).refreshData();
        }
    }

    void toast(String message) {
        Ui.info(this, message);
    }

    private void switchTheme(boolean dark) {
        String keepPage = currentKey;
        Theme.setDark(dark);
        dispose();
        SwingUtilities.invokeLater(() -> {
            MainFrame next = new MainFrame(context, user);
            if (keepPage != null) next.showPage(keepPage);
            next.setVisible(true);
        });
    }

    private void openPublicWebsite() {
        try {
            if (!Desktop.isDesktopSupported() || !Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Ui.info(this, "当前系统无法自动打开浏览器，请访问：" + PUBLIC_WEBSITE);
                return;
            }
            Desktop.getDesktop().browse(URI.create(PUBLIC_WEBSITE));
        } catch (Exception ex) {
            Ui.info(this, "浏览器启动失败，请手动访问：" + PUBLIC_WEBSITE);
        }
    }

    private void logout() {
        if (!Ui.confirm(this, "退出当前账号并返回登录页？本地 MySQL 中的数据会保留。")) return;
        dispose();
        new LoginFrame(context).setVisible(true);
    }
}
