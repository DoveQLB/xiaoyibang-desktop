package com.xiaoyibang.ui;

import com.xiaoyibang.config.AppContext;
import com.xiaoyibang.domain.CategoryCatalog;
import com.xiaoyibang.entity.User;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JCheckBox;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;

public class LoginFrame extends JFrame {
    private final AppContext context;
    private final CardLayout formCards = new CardLayout();
    private final JPanel forms = new JPanel(formCards);
    private RoundedButton loginTab;
    private RoundedButton registerTab;
    private JLabel authTitle;
    private final JTextField loginNo = Ui.textField(20);
    private final JPasswordField loginPassword = passwordField();
    private final JTextField regNo = Ui.textField(20);
    private final JTextField regName = Ui.textField(20);
    private final JTextField regNickname = Ui.textField(20);
    private final JComboBox<String> regCampus = Ui.combo(CategoryCatalog.CAMPUS.toArray(new String[0]));
    private final JTextField regDorm = Ui.textField(20);
    private final JPasswordField regPassword = passwordField();
    private final JPasswordField regConfirm = passwordField();
    private final JCheckBox loginAgree = agreementCheckBox();
    private final JCheckBox registerAgree = agreementCheckBox();
    private JButton loginButton;
    private JButton registerButton;

    public LoginFrame(AppContext context) {
        super("校易帮 · 校园闲置流转与代取协同系统");
        this.context = context;
        AppIcons.apply(this);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(1000, 680));
        setSize(1040, 710);
        setLocationRelativeTo(null);
        setContentPane(buildContent());
        getRootPane().setDefaultButton(buildHiddenDefault());
        loginPassword.addActionListener(e -> doLogin());
        regConfirm.addActionListener(e -> doRegister());
    }

    private JButton buildHiddenDefault() {
        JButton hidden = new JButton();
        hidden.setVisible(false);
        return hidden;
    }

    private JComponent buildContent() {
        JPanel root = new JPanel(new GridLayout(1, 2));
        root.add(buildHero());
        root.add(buildRight());
        return root;
    }

    private JComponent buildHero() {
        GradientPanel hero = new GradientPanel(null, new Color(0x28351F), new Color(0x586426));
        hero.setLayout(new BoxLayout(hero, BoxLayout.Y_AXIS));
        hero.setBorder(BorderFactory.createEmptyBorder(76, 58, 54, 54));

        JLabel mark = new JLabel(AppIcons.logo(82));
        mark.setAlignmentX(Component.LEFT_ALIGNMENT);
        mark.setMaximumSize(new Dimension(82, 82));
        mark.setPreferredSize(new Dimension(82, 82));
        hero.add(mark);
        hero.add(Box.createVerticalStrut(23));

        JLabel title = Ui.label("校易帮", 46, Font.BOLD, Color.WHITE);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        hero.add(title);
        hero.add(Box.createVerticalStrut(10));
        JLabel subtitle = Ui.label("校园闲置流转与代取协同系统", 19, Font.BOLD, new Color(0xFFF0A6));
        subtitle.setAlignmentX(Component.LEFT_ALIGNMENT);
        hero.add(subtitle);
        hero.add(Box.createVerticalStrut(16));

        JLabel desc = Ui.label("<html>把闲置交给需要的人，<br>把顺路变成可信赖的互助。</html>", 15, Font.PLAIN,
                new Color(0xF0F0C4));
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);
        hero.add(desc);
        hero.add(Box.createVerticalStrut(38));
        FeatureCarousel features = new FeatureCarousel();
        features.setAlignmentX(Component.LEFT_ALIGNMENT);
        hero.add(features);
        hero.add(Box.createVerticalGlue());

        JLabel footer = Ui.label("单机桌面版  ·  Swing + MySQL 8  ·  无需联网", 12, Font.PLAIN,
                new Color(0xD9E78E));
        footer.setAlignmentX(Component.LEFT_ALIGNMENT);
        hero.add(footer);
        return hero;
    }

    private JComponent buildRight() {
        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(Theme.isDark() ? Theme.BG : new Color(0xF8F9F8));
        right.setBorder(BorderFactory.createEmptyBorder(46, 54, 46, 54));

        RoundedPanel card = new RoundedPanel(new BorderLayout(), Theme.SURFACE, Theme.BORDER, 24);
        card.setBorder(BorderFactory.createEmptyBorder(26, 34, 26, 34));

        JPanel top = new JPanel(new BorderLayout());
        top.setOpaque(false);
        authTitle = Ui.label("欢迎回来", 25, Font.BOLD, Theme.TEXT);
        top.add(authTitle, BorderLayout.WEST);
        card.add(top, BorderLayout.NORTH);

        forms.setOpaque(false);
        forms.add(buildLoginForm(), "LOGIN");
        forms.add(buildRegisterForm(), "REGISTER");
        card.add(forms, BorderLayout.CENTER);
        right.add(card, BorderLayout.CENTER);
        return right;
    }

    private JComponent buildLoginForm() {
        JPanel panel = transparentBox();
        panel.add(Box.createVerticalStrut(18));
        loginTab = tabButton("登录", true);
        registerTab = tabButton("注册新账号", false);
        JPanel tabs = new JPanel(new GridLayout(1, 2, 8, 0));
        tabs.setOpaque(false);
        tabs.setAlignmentX(Component.LEFT_ALIGNMENT);
        tabs.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        tabs.add(loginTab);
        tabs.add(registerTab);
        panel.add(tabs);
        panel.add(Box.createVerticalStrut(26));

        panel.add(fieldLabel("学号 / 管理员账号"));
        panel.add(Box.createVerticalStrut(7));
        loginNo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        loginNo.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(loginNo);
        panel.add(Box.createVerticalStrut(18));
        panel.add(fieldLabel("密码"));
        panel.add(Box.createVerticalStrut(7));
        loginPassword.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        loginPassword.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(loginPassword);
        panel.add(Box.createVerticalStrut(24));

        loginButton = Ui.primary("登 录");
        loginButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        loginButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        loginButton.setEnabled(false);
        loginButton.setToolTipText("请先勾选同意《校易帮用户服务与隐私协议》");
        loginButton.addActionListener(e -> doLogin());
        panel.add(loginButton);
        panel.add(Box.createVerticalStrut(22));

        JPanel demos = new JPanel(new GridLayout(1, 2, 8, 0));
        demos.setOpaque(false);
        demos.setAlignmentX(Component.LEFT_ALIGNMENT);
        demos.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        JButton student = Ui.secondary("填入学生演示");
        student.setFont(Theme.font(Font.BOLD, 12));
        student.addActionListener(e -> {
            loginNo.setText("20250001");
            loginPassword.setText("User@123");
        });
        JButton admin = Ui.secondary("填入管理员");
        admin.setFont(Theme.font(Font.BOLD, 12));
        admin.addActionListener(e -> {
            loginNo.setText("admin");
            loginPassword.setText("Admin@123");
        });
        demos.add(student);
        demos.add(admin);
        panel.add(demos);
        panel.add(Box.createVerticalStrut(14));
        JLabel hint = Ui.label("<html>演示学生：20250001 / User@123<br>管理员：admin / Admin@123</html>",
                11, Font.PLAIN, Theme.MUTED);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(hint);
        panel.add(Box.createVerticalStrut(8));
        panel.add(agreementRow(loginAgree, loginButton));
        panel.add(Box.createVerticalGlue());
        loginTab.addActionListener(e -> showForm("LOGIN"));
        registerTab.addActionListener(e -> showForm("REGISTER"));
        return panel;
    }

    private JComponent buildRegisterForm() {
        JPanel panel = transparentBox();
        panel.add(Box.createVerticalStrut(10));
        RoundedButton regLogin = tabButton("登录", false);
        RoundedButton regRegister = tabButton("注册新账号", true);
        JPanel tabs = new JPanel(new GridLayout(1, 2, 8, 0));
        tabs.setOpaque(false);
        tabs.setAlignmentX(Component.LEFT_ALIGNMENT);
        tabs.setMaximumSize(new Dimension(Integer.MAX_VALUE, 42));
        tabs.add(regLogin);
        tabs.add(regRegister);
        panel.add(tabs);
        panel.add(Box.createVerticalStrut(12));

        // 两列四行：实名信息用于认证，昵称作为交易与留言中的对外身份。
        JPanel fields = new JPanel(new GridLayout(4, 2, 12, 8));
        fields.setOpaque(false);
        fields.setAlignmentX(Component.LEFT_ALIGNMENT);
        fields.setMaximumSize(new Dimension(Integer.MAX_VALUE, 254));
        fields.add(compactField("学号", regNo));
        fields.add(compactField("对外昵称（可自定义）", regNickname));
        fields.add(compactField("真实姓名（实名）", regName));
        fields.add(compactField("校区", regCampus));
        fields.add(compactField("宿舍楼", regDorm));
        fields.add(compactField("密码（至少 8 位）", regPassword));
        fields.add(compactField("确认密码", regConfirm));
        JPanel privacy = transparentBox();
        JLabel tip = Ui.label("<html>昵称用于公开展示；<br>真实姓名仅管理员可见。</html>", 10, Font.PLAIN, Theme.MUTED);
        tip.setAlignmentX(Component.LEFT_ALIGNMENT);
        privacy.add(tip);
        fields.add(privacy);
        panel.add(fields);
        panel.add(Box.createVerticalStrut(12));

        registerButton = Ui.primary("创建账号");
        registerButton.setAlignmentX(Component.LEFT_ALIGNMENT);
        registerButton.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        registerButton.setEnabled(false);
        registerButton.setToolTipText("请先勾选同意《校易帮用户服务与隐私协议》");
        registerButton.addActionListener(e -> doRegister());
        panel.add(registerButton);
        JLabel note = Ui.label("体验金仅用于本地担保记账，不涉及真实支付。", 11, Font.PLAIN, Theme.MUTED);
        note.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(Box.createVerticalStrut(8));
        panel.add(note);
        panel.add(Box.createVerticalStrut(8));
        panel.add(agreementRow(registerAgree, registerButton));
        panel.add(Box.createVerticalGlue());
        regLogin.addActionListener(e -> showForm("LOGIN"));
        regRegister.addActionListener(e -> showForm("REGISTER"));
        return panel;
    }

    private JPanel compactField(String label, JComponent field) {
        JPanel panel = transparentBox();
        JLabel caption = fieldLabel(label);
        caption.setMaximumSize(new Dimension(Integer.MAX_VALUE, 20));
        panel.add(caption);
        panel.add(Box.createVerticalStrut(4));
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        field.setPreferredSize(new Dimension(140, 38));
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(field);
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    private static JPanel transparentBox() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    private static JLabel fieldLabel(String text) {
        JLabel label = Ui.label(text, 12, Font.BOLD, Theme.TEXT);
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        return label;
    }

    private static RoundedButton tabButton(String text, boolean active) {
        RoundedButton button = new RoundedButton(text,
                active ? Theme.PRIMARY_SOFT : new Color(0, 0, 0, 0),
                active ? Theme.PRIMARY_SOFT : (Theme.isDark() ? new Color(0x2D3329) : new Color(0xF7F0DA)),
                active ? Theme.PRIMARY : Theme.MUTED, null, 12);
        return button;
    }

    private static JPasswordField passwordField() {
        return Ui.passwordField(20);
    }

    private static JCheckBox agreementCheckBox() {
        JCheckBox box = new JCheckBox("我已阅读并同意");
        box.setOpaque(false);
        box.setFocusPainted(false);
        box.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        box.setFont(Theme.font(Font.PLAIN, 11));
        box.setForeground(Theme.MUTED);
        box.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
        return box;
    }

    private JPanel agreementRow(JCheckBox box, JButton submit) {
        JPanel row = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        row.add(box);
        JButton link = Ui.ghost("《校易帮用户服务与隐私协议》");
        link.setFont(Theme.font(Font.BOLD, 11));
        link.setForeground(Theme.PRIMARY);
        link.setBorder(BorderFactory.createEmptyBorder(3, 0, 3, 0));
        link.setToolTipText("点击查看协议全文");
        link.addActionListener(e -> AgreementDialog.show(javax.swing.SwingUtilities.getWindowAncestor(this)));
        row.add(link);
        box.addActionListener(e -> {
            submit.setEnabled(box.isSelected());
            submit.setToolTipText(box.isSelected() ? null : "请先勾选同意《校易帮用户服务与隐私协议》");
        });
        return row;
    }

    private void showForm(String name) {
        if ("REGISTER".equals(name)) {
            authTitle.setText("创建校园账号");
            loginTab.setColors(new Color(0, 0, 0, 0), Theme.isDark() ? new Color(0x3A3320) : new Color(0xFFF0C2));
            loginTab.setForeground(Theme.MUTED);
            registerTab.setColors(Theme.PRIMARY_SOFT, Theme.PRIMARY_SOFT);
            registerTab.setForeground(Theme.PRIMARY);
        } else {
            authTitle.setText("欢迎回来");
            registerTab.setColors(new Color(0, 0, 0, 0), Theme.isDark() ? new Color(0x3A3320) : new Color(0xFFF0C2));
            registerTab.setForeground(Theme.MUTED);
            loginTab.setColors(Theme.PRIMARY_SOFT, Theme.PRIMARY_SOFT);
            loginTab.setForeground(Theme.PRIMARY);
        }
        formCards.show(forms, name);
    }

    private void doLogin() {
        try {
            if (!loginAgree.isSelected()) {
                Ui.info(this, "请先阅读并勾选同意《校易帮用户服务与隐私协议》，再继续登录。");
                return;
            }
            User user = context.authService.login(loginNo.getText(), new String(loginPassword.getPassword()));
            dispose();
            new MainFrame(context, user).setVisible(true);
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private void doRegister() {
        try {
            if (!registerAgree.isSelected()) {
                Ui.info(this, "请先阅读并勾选同意《校易帮用户服务与隐私协议》，再创建账号。");
                return;
            }
            User user = context.authService.register(regNo.getText(), regName.getText(), regNickname.getText(),
                    (String) regCampus.getSelectedItem(), regDorm.getText(),
                    new String(regPassword.getPassword()), new String(regConfirm.getPassword()));
            Ui.info(this, "注册成功，对外昵称为「" + user.displayName() + "」。\n已创建钱包并发放 200 元本地体验金，请使用学号和密码登录。");
            loginNo.setText(user.studentNo);
            loginPassword.setText("");
            showForm("LOGIN");
            loginPassword.requestFocusInWindow();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }
}
