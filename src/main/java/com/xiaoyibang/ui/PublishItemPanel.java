package com.xiaoyibang.ui;

import com.xiaoyibang.domain.CategoryCatalog;

import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.filechooser.FileNameExtensionFilter;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Files;

public class PublishItemPanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JTextField title = Ui.textField(24);
    private final JTextField price = Ui.textField(12);
    private final JComboBox<String> category = Ui.combo(CategoryCatalog.ITEM.subList(1, CategoryCatalog.ITEM.size()).toArray(new String[0]));
    private final JComboBox<String> campus = Ui.combo(CategoryCatalog.CAMPUS.toArray(new String[0]));
    private final JTextArea description = Ui.textArea(5, 30);
    private final JLabel imageHint = Ui.label("尚未选择图片（可选）", 12, Font.PLAIN, Theme.MUTED);
    private final JLabel preview = new JLabel("点击左侧按钮选择本地图片\n支持 JPG / PNG / GIF / BMP，最大 3 MB", SwingConstants.CENTER);
    private byte[] imageBytes;
    private String imageName;

    public PublishItemPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 18));
        add(Ui.pageHeader("发布闲置物品", "填写真实信息，让校园里的好物继续流转。"), BorderLayout.NORTH);

        RoundedPanel card = Ui.card();
        card.setLayout(new GridLayout(1, 2, 30, 0));
        card.add(buildForm());
        card.add(buildPreview());
        add(card, BorderLayout.CENTER);

        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        JButton reset = Ui.secondary("清空表单");
        reset.addActionListener(e -> clear());
        JButton submit = Ui.primary("确认发布闲置");
        submit.addActionListener(e -> submit());
        footer.add(Ui.flowRight(reset, submit), BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    private JPanel buildForm() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 10));
        addField(panel, "物品标题", title, "例如：Java 面向对象程序设计教材");
        addField(panel, "出售价格（元）", price, "最多两位小数，例如 28.00");
        JPanel choices = new JPanel(new GridLayout(1, 2, 12, 0));
        choices.setOpaque(false);
        choices.add(Ui.comboWrap("物品分类", category));
        choices.add(Ui.comboWrap("所在校区", campus));
        choices.setAlignmentX(Component.LEFT_ALIGNMENT);
        choices.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        panel.add(choices);
        panel.add(Box.createVerticalStrut(16));
        panel.add(Ui.label("详细描述", 13, Font.BOLD, Theme.TEXT));
        panel.add(Box.createVerticalStrut(7));
        JScrollPane desc = Ui.areaScroll(description);
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);
        desc.setMaximumSize(new Dimension(Integer.MAX_VALUE, 128));
        desc.setPreferredSize(new Dimension(400, 128));
        panel.add(desc);
        panel.add(Box.createVerticalStrut(18));
        JButton choose = Ui.secondary("选择物品图片");
        choose.setAlignmentX(Component.LEFT_ALIGNMENT);
        choose.addActionListener(e -> chooseImage());
        panel.add(choose);
        panel.add(Box.createVerticalStrut(8));
        imageHint.setAlignmentX(Component.LEFT_ALIGNMENT);
        panel.add(imageHint);
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    private void addField(JPanel panel, String label, JTextField field, String tooltip) {
        panel.add(Ui.label(label, 13, Font.BOLD, Theme.TEXT));
        panel.add(Box.createVerticalStrut(7));
        field.setToolTipText(tooltip);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        panel.add(field);
        panel.add(Box.createVerticalStrut(16));
    }

    private JPanel buildPreview() {
        RoundedPanel panel = new RoundedPanel(new BorderLayout(), Theme.TABLE_ALT, Theme.BORDER, 18);
        panel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        panel.add(Ui.label("图片预览", 14, Font.BOLD, Theme.TEXT), BorderLayout.NORTH);
        preview.setFont(Theme.font(Font.PLAIN, 13));
        preview.setForeground(Theme.MUTED);
        preview.setOpaque(true);
        preview.setBackground(Theme.FIELD);
        preview.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        panel.add(preview, BorderLayout.CENTER);
        return panel;
    }

    private void chooseImage() {
        JFileChooser chooser = new JFileChooser();
        chooser.setDialogTitle("选择物品图片");
        chooser.setFileFilter(new FileNameExtensionFilter("图片文件 (*.jpg, *.jpeg, *.png, *.gif, *.bmp)",
                "jpg", "jpeg", "png", "gif", "bmp"));
        if (chooser.showOpenDialog(this) != JFileChooser.APPROVE_OPTION) return;
        File file = chooser.getSelectedFile();
        try {
            if (file.length() > 3 * 1024 * 1024) throw new IllegalArgumentException("图片不能超过 3 MB");
            BufferedImage image = ImageIO.read(file);
            if (image == null) throw new IllegalArgumentException("无法识别该图片格式");
            imageBytes = Files.readAllBytes(file.toPath());
            imageName = file.getName();
            Image scaled = image.getScaledInstance(420, 320, Image.SCALE_SMOOTH);
            preview.setText("");
            preview.setIcon(new ImageIcon(scaled));
            imageHint.setText("已选择：" + file.getName() + "（" + (file.length() / 1024) + " KB）");
        } catch (IOException | IllegalArgumentException ex) {
            Ui.error(this, ex);
        }
    }

    private void submit() {
        try {
            BigDecimal amount;
            try {
                amount = new BigDecimal(price.getText().trim());
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("价格格式不正确，请输入数字");
            }
            frame.context.itemService.publish(frame.user, title.getText(), description.getText(), amount,
                    (String) category.getSelectedItem(), (String) campus.getSelectedItem(), imageName, imageBytes);
            clear();
            Ui.info(this, "闲置物品已发布，买家下单后款项会进入担保托管。");
            frame.showPage("market");
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private void clear() {
        title.setText("");
        price.setText("");
        description.setText("");
        imageBytes = null;
        imageName = null;
        preview.setIcon(null);
        preview.setText("点击左侧按钮选择本地图片\n支持 JPG / PNG / GIF / BMP，最大 3 MB");
        imageHint.setText("尚未选择图片（可选）");
    }

    @Override
    public void refreshData() {
        // 表单保留当前草稿，切换页面不自动清空。
    }
}
