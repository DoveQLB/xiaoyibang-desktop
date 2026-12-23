package com.xiaoyibang.ui;

import com.xiaoyibang.domain.CategoryCatalog;
import com.xiaoyibang.entity.User;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.Files;

public class ProfilePanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JComboBox<String> campus = Ui.combo(CategoryCatalog.CAMPUS.toArray(new String[0]));
    private final JTextField nickname = Ui.textField(24);
    private final JTextField dorm = Ui.textField(24);
    private final AvatarView avatarView;
    private final ConsumptionDashboard dashboard;

    public ProfilePanel(MainFrame frame) {
        this.frame = frame;
        this.dashboard = new ConsumptionDashboard(frame);
        this.avatarView = new AvatarView(frame.user, 94);
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        add(Ui.pageHeader("个人资料", "自定义对外昵称并维护头像、校区与宿舍楼；真实姓名仅用于实名核验，不在公共页面展示。"), BorderLayout.NORTH);

        JPanel content = new JPanel(new BorderLayout(18, 0));
        content.setOpaque(false);
        RoundedPanel formCard = Ui.card();
        formCard.setLayout(new BorderLayout());
        formCard.setPreferredSize(new Dimension(398, 0));
        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));

        // 头像编辑区：本地选图、圆形预览、保存到 MySQL。
        JPanel profileHead = new JPanel(new BorderLayout(15, 0));
        profileHead.setOpaque(false);
        profileHead.setAlignmentX(Component.LEFT_ALIGNMENT);
        profileHead.setMaximumSize(new Dimension(Integer.MAX_VALUE, 108));
        profileHead.add(avatarView, BorderLayout.WEST);
        JPanel info = new JPanel();
        info.setOpaque(false);
        info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
        JLabel name = Ui.label(frame.user.displayName(), 21, Font.BOLD, Theme.TEXT);
        name.setAlignmentX(Component.LEFT_ALIGNMENT);
        info.add(name);
        info.add(Box.createVerticalStrut(4));
        JLabel account = Ui.label("学号 " + frame.user.studentNo + "  ·  " + frame.user.role.label(), 12, Font.PLAIN, Theme.MUTED);
        account.setAlignmentX(Component.LEFT_ALIGNMENT);
        info.add(account);
        info.add(Box.createVerticalStrut(9));
        JButton upload = Ui.secondary("更换头像");
        upload.setFont(Theme.font(Font.BOLD, 12));
        upload.setAlignmentX(Component.LEFT_ALIGNMENT);
        upload.setMaximumSize(new Dimension(128, 36));
        upload.setPreferredSize(new Dimension(112, 36));
        upload.addActionListener(e -> chooseAvatar());
        info.add(upload);
        info.add(Box.createVerticalStrut(5));
        JLabel hint = Ui.label("JPG / PNG / GIF / BMP · 不超过 2 MB", 10, Font.PLAIN, Theme.FAINT);
        hint.setAlignmentX(Component.LEFT_ALIGNMENT);
        info.add(hint);
        profileHead.add(info, BorderLayout.CENTER);
        form.add(profileHead);
        form.add(Box.createVerticalStrut(18));

        form.add(Ui.label("对外昵称", 13, Font.BOLD, Theme.TEXT));
        form.add(Box.createVerticalStrut(7));
        nickname.setAlignmentX(Component.LEFT_ALIGNMENT);
        nickname.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        form.add(nickname);
        form.add(Box.createVerticalStrut(5));
        JLabel nicknameTip = Ui.label("公开展示于集市、任务、订单与留言；1–20 个字符，可随时修改", 10, Font.PLAIN, Theme.MUTED);
        nicknameTip.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(nicknameTip);
        form.add(Box.createVerticalStrut(14));
        form.add(Ui.label("常用校区", 13, Font.BOLD, Theme.TEXT));
        form.add(Box.createVerticalStrut(7));
        campus.setAlignmentX(Component.LEFT_ALIGNMENT);
        campus.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        form.add(campus);
        form.add(Box.createVerticalStrut(16));
        form.add(Ui.label("宿舍楼", 13, Font.BOLD, Theme.TEXT));
        form.add(Box.createVerticalStrut(7));
        dorm.setAlignmentX(Component.LEFT_ALIGNMENT);
        dorm.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        form.add(dorm);
        form.add(Box.createVerticalStrut(22));
        JButton save = Ui.primary("保存个人资料");
        save.setAlignmentX(Component.LEFT_ALIGNMENT);
        save.addActionListener(e -> save());
        form.add(save);
        form.add(Box.createVerticalStrut(16));
        JLabel localNote = Ui.label("<html>实名：" + Ui.escapeHtml(frame.user.name)
                        + "（仅本人与管理员可见）<br>昵称、头像等资料直接保存在本地 MySQL。</html>",
                11, Font.PLAIN, Theme.MUTED);
        localNote.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(localNote);
        form.add(Box.createVerticalGlue());
        formCard.add(form, BorderLayout.CENTER);
        content.add(formCard, BorderLayout.WEST);
        content.add(dashboard, BorderLayout.CENTER);
        add(content, BorderLayout.CENTER);
    }

    private void chooseAvatar() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择新的头像图片");
        chooser.setFileFilter(new FileNameExtensionFilter("图片文件 (*.jpg, *.jpeg, *.png, *.gif, *.bmp)",
                "jpg", "jpeg", "png", "gif", "bmp"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        try {
            if (file.length() > 2 * 1024 * 1024) throw new IllegalArgumentException("头像图片不能超过 2 MB");
            BufferedImage image = ImageIO.read(file);
            if (image == null) throw new IllegalArgumentException("无法识别该图片格式");
            byte[] data = Files.readAllBytes(file.toPath());
            User updated = frame.context.authService.updateAvatar(frame.user, data);
            avatarView.setUser(updated);
            frame.refreshUserAndPage();
            Ui.info(this, "头像已更新，并保存到本地 MySQL。");
        } catch (Exception ex) {
            Ui.error(this, ex);
        }
    }

    @Override
    public void refreshData() {
        User user = frame.context.authService.refresh(frame.user.id);
        avatarView.setUser(user);
        nickname.setText(user.displayName());
        campus.setSelectedItem(user.campus);
        dorm.setText(user.dormBuilding);
        dashboard.refreshData();
    }

    private void save() {
        try {
            frame.context.authService.updateProfile(frame.user, nickname.getText(),
                    (String) campus.getSelectedItem(), dorm.getText());
            Ui.info(this, "个人资料已保存，新的对外昵称已同步用于交易与留言展示。");
            frame.refreshUserAndPage();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }
}
