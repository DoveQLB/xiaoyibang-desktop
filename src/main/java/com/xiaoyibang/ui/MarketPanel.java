package com.xiaoyibang.ui;

import com.xiaoyibang.domain.CategoryCatalog;
import com.xiaoyibang.domain.ItemStatus;
import com.xiaoyibang.entity.Item;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

public class MarketPanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JTextField keyword = Ui.textField(18);
    private final JComboBox<String> campus = Ui.comboWithFirst("全部", CategoryCatalog.CAMPUS);
    private final JComboBox<String> category = Ui.combo(CategoryCatalog.ITEM.toArray(new String[0]));
    private final JTable table = new JTable();
    private final List<Item> rows = new ArrayList<>();
    private Item selected;
    private final JPanel detail = new JPanel(new BorderLayout());

    public MarketPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(Ui.pageHeader("闲置集市", "校园好物循环利用，所有订单均由本地担保账本保障。"));
        top.add(Box.createVerticalStrut(14));
        top.add(buildFilters());
        add(top, BorderLayout.NORTH);

        Ui.styleTable(table);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) selectRow();
        });
        RoundedPanel left = Ui.card();
        left.setLayout(new BorderLayout());
        left.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        left.add(Ui.scroll(table), BorderLayout.CENTER);
        RoundedPanel right = Ui.card();
        right.setLayout(new BorderLayout());
        right.setPreferredSize(new Dimension(360, 500));
        detail.setOpaque(false);
        right.add(detail, BorderLayout.CENTER);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.7);
        split.setDividerSize(12);
        split.setBorder(null);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);
    }

    private JPanel buildFilters() {
        RoundedPanel bar = Ui.card();
        bar.setLayout(new GridBagLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.insets = new java.awt.Insets(0, 0, 0, 10);
        bar.add(Ui.label("搜索", 12, Font.BOLD, Theme.TEXT), g);
        keyword.setPreferredSize(new Dimension(250, 38));
        g.gridx = 1;
        bar.add(keyword, g);
        g.gridx = 2;
        bar.add(Ui.label("校区", 12, Font.BOLD, Theme.TEXT), g);
        g.gridx = 3;
        bar.add(campus, g);
        g.gridx = 4;
        bar.add(Ui.label("分类", 12, Font.BOLD, Theme.TEXT), g);
        g.gridx = 5;
        bar.add(category, g);
        JButton search = Ui.primary("筛选");
        search.addActionListener(e -> refreshData());
        g.gridx = 6;
        bar.add(search, g);
        JButton reset = Ui.secondary("重置");
        reset.addActionListener(e -> {
            keyword.setText("");
            campus.setSelectedIndex(0);
            category.setSelectedIndex(0);
            refreshData();
        });
        g.gridx = 7;
        bar.add(reset, g);
        g.gridx = 8;
        g.weightx = 1;
        g.gridwidth = 2;
        g.anchor = GridBagConstraints.EAST;
        JButton mine = Ui.ghost("我发布的物品 →");
        mine.addActionListener(e -> frame.showPage("myCenter"));
        bar.add(mine, g);
        return bar;
    }

    @Override
    public void refreshData() {
        try {
            List<Item> data = frame.context.itemService.search((String) campus.getSelectedItem(),
                    (String) category.getSelectedItem(), keyword.getText(), true);
            rows.clear();
            rows.addAll(data);
            Object[][] values = new Object[rows.size()][6];
            for (int i = 0; i < rows.size(); i++) {
                Item it = rows.get(i);
                values[i] = new Object[]{it.title, Ui.money(it.price), it.category, it.campus, it.sellerName, Ui.time(it.createdAt)};
            }
            table.setModel(new javax.swing.table.DefaultTableModel(values,
                    new Object[]{"物品", "价格", "分类", "校区", "卖家", "发布时间"}) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            });
            Ui.styleTable(table);
            int[] widths = {190, 80, 90, 90, 70, 100};
            for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            if (!rows.isEmpty()) {
                table.setRowSelectionInterval(0, 0);
                selectRow();
            } else {
                selected = null;
                detail.removeAll();
                detail.add(empty("暂时没有符合条件的在售物品"), BorderLayout.CENTER);
                detail.revalidate();
                detail.repaint();
            }
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private void selectRow() {
        int index = table.getSelectedRow();
        if (index < 0 || index >= rows.size()) return;
        selected = rows.get(index);
        detail.removeAll();
        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.add(imageArea(selected));
        content.add(Box.createVerticalStrut(14));
        JLabel title = Ui.label("<html>" + Ui.escapeHtml(selected.title) + "</html>", 18, Font.BOLD, Theme.TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(title);
        content.add(Box.createVerticalStrut(7));
        JLabel price = Ui.label(Ui.money(selected.price), 25, Font.BOLD, Theme.ACCENT);
        price.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(price);
        content.add(Box.createVerticalStrut(8));
        JLabel meta = Ui.label(selected.category + "  ·  " + selected.campus + "  ·  卖家 " + selected.sellerName,
                12, Font.PLAIN, Theme.MUTED);
        meta.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(meta);
        content.add(Box.createVerticalStrut(14));
        JTextArea desc = Ui.textArea(5, 24);
        desc.setText(selected.description);
        desc.setEditable(false);
        desc.setBackground(Theme.TABLE_ALT);
        desc.setMaximumSize(new Dimension(Integer.MAX_VALUE, 125));
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(desc);
        content.add(Box.createVerticalGlue());
        JButton buy = Ui.primary("立即担保购买  " + Ui.money(selected.price));
        buy.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        buy.setAlignmentX(Component.LEFT_ALIGNMENT);
        buy.setEnabled(selected.status == ItemStatus.ON_SALE && selected.sellerId != frame.user.id);
        buy.addActionListener(e -> buy());
        content.add(buy);
        detail.add(content, BorderLayout.CENTER);
        detail.revalidate();
        detail.repaint();
    }

    private JComponent imageArea(Item item) {
        JLabel label = new JLabel("", SwingConstants.CENTER);
        label.setPreferredSize(new Dimension(300, 190));
        label.setMaximumSize(new Dimension(Integer.MAX_VALUE, 190));
        label.setAlignmentX(Component.LEFT_ALIGNMENT);
        label.setOpaque(true);
        label.setBackground(Theme.isDark() ? new Color(0x3B331C) : new Color(0xFFF3BE));
        label.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        if (item.imageData != null && item.imageData.length > 0) {
            try {
                java.awt.image.BufferedImage img = javax.imageio.ImageIO.read(new ByteArrayInputStream(item.imageData));
                if (img != null) {
                    label.setIcon(new ImageIcon(img.getScaledInstance(300, 185, Image.SCALE_SMOOTH)));
                    return label;
                }
            } catch (Exception ignored) {
            }
        }
        label.setForeground(Theme.isDark() ? Theme.PRIMARY_LIGHT : Theme.PRIMARY);
        label.setFont(Theme.font(Font.BOLD, 20));
        label.setText(item.category);
        return label;
    }

    private JPanel empty(String text) {
        JPanel panel = new JPanel(new java.awt.GridBagLayout());
        panel.setOpaque(false);
        panel.add(Ui.label(text, 14, Font.PLAIN, Theme.MUTED));
        return panel;
    }

    private void buy() {
        if (selected == null) return;
        if (!Ui.confirm(this, "将使用担保方式购买「" + selected.title + "」\n\n"
                + "付款 " + Ui.money(selected.price) + " 元会从可用余额转入冻结托管，\n"
                + "确认收货后才会放款给卖家。是否继续？")) return;
        try {
            frame.context.itemService.buy(frame.user, selected.id);
            Ui.info(this, "下单成功，担保款已冻结。\n请到「个人中心」查看订单、联系卖家并确认收货。");
            frame.refreshUserAndPage();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }
}
