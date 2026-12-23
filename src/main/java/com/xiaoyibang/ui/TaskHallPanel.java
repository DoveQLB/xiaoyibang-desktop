package com.xiaoyibang.ui;

import com.xiaoyibang.domain.CategoryCatalog;
import com.xiaoyibang.domain.TaskStatus;
import com.xiaoyibang.entity.DelegateTask;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.List;

public class TaskHallPanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JTextField keyword = Ui.textField(18);
    private final JComboBox<String> campus = Ui.comboWithFirst("全部校区", CategoryCatalog.CAMPUS);
    private final JComboBox<String> category = Ui.combo(CategoryCatalog.TASK.toArray(new String[0]));
    private final JTable table = new JTable();
    private final List<DelegateTask> rows = new ArrayList<>();
    private final JPanel detail = new JPanel(new BorderLayout());
    private DelegateTask selected;

    public TaskHallPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(Ui.pageHeader("任务大厅", "按校区和类型筛选，接单动作带 version 乐观锁，先到先得。"));
        top.add(Box.createVerticalStrut(14));
        top.add(buildFilters());
        add(top, BorderLayout.NORTH);

        Ui.styleTable(table);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) selectRow();
        });
        RoundedPanel left = Ui.card();
        left.setLayout(new BorderLayout());
        left.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        left.add(Ui.scroll(table), BorderLayout.CENTER);
        RoundedPanel right = Ui.card();
        right.setLayout(new BorderLayout());
        right.setPreferredSize(new Dimension(380, 500));
        detail.setOpaque(false);
        right.add(detail, BorderLayout.CENTER);
        JSplitPane split = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, left, right);
        split.setResizeWeight(0.68);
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
        keyword.setPreferredSize(new Dimension(230, 38));
        g.gridx = 1;
        bar.add(keyword, g);
        g.gridx = 2;
        bar.add(Ui.label("校区", 12, Font.BOLD, Theme.TEXT), g);
        g.gridx = 3;
        bar.add(campus, g);
        g.gridx = 4;
        bar.add(Ui.label("类型", 12, Font.BOLD, Theme.TEXT), g);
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
        g.anchor = GridBagConstraints.EAST;
        JButton publish = Ui.ghost("发布新任务 →");
        publish.addActionListener(e -> frame.showPage("publishTask"));
        bar.add(publish, g);
        return bar;
    }

    @Override
    public void refreshData() {
        try {
            List<DelegateTask> data = frame.context.taskService.hall((String) campus.getSelectedItem(),
                    (String) category.getSelectedItem(), keyword.getText());
            rows.clear();
            rows.addAll(data);
            Object[][] values = new Object[rows.size()][6];
            for (int i = 0; i < rows.size(); i++) {
                DelegateTask t = rows.get(i);
                values[i] = new Object[]{t.title, t.category, t.pickupLocation + " → " + t.deliveryLocation,
                        Ui.money(t.reward), t.campus, Ui.time(t.createdAt)};
            }
            table.setModel(new javax.swing.table.DefaultTableModel(values,
                    new Object[]{"任务", "类型", "取送路线", "赏金", "校区", "发布时间"}) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            });
            Ui.styleTable(table);
            int[] widths = {180, 90, 230, 80, 90, 95};
            for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            if (!rows.isEmpty()) {
                table.setRowSelectionInterval(0, 0);
                selectRow();
            } else {
                selected = null;
                detail.removeAll();
                JPanel empty = new JPanel(new GridBagLayout());
                empty.setOpaque(false);
                empty.add(Ui.label("当前没有符合条件的待接任务", 14, Font.PLAIN, Theme.MUTED));
                detail.add(empty, BorderLayout.CENTER);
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
        JPanel tag = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.LEFT, 0, 0));
        tag.setOpaque(false);
        tag.setAlignmentX(Component.LEFT_ALIGNMENT);
        tag.add(badge(selected.status.label, selected.status == TaskStatus.WAITING ? Theme.BLUE : Theme.ACCENT));
        tag.add(Box.createHorizontalStrut(8));
        tag.add(badge(selected.category, Theme.PRIMARY));
        content.add(tag);
        content.add(Box.createVerticalStrut(12));
        JLabel title = Ui.label("<html>" + Ui.escapeHtml(selected.title) + "</html>", 19, Font.BOLD, Theme.TEXT);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(title);
        content.add(Box.createVerticalStrut(8));
        JLabel reward = Ui.label(Ui.money(selected.reward), 27, Font.BOLD, Theme.ACCENT);
        reward.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(reward);
        content.add(Box.createVerticalStrut(14));
        content.add(route("取", selected.pickupLocation, Theme.PRIMARY));
        content.add(Box.createVerticalStrut(8));
        content.add(route("送", selected.deliveryLocation, Theme.ACCENT));
        content.add(Box.createVerticalStrut(14));
        JLabel meta = Ui.label("发布者 " + selected.publisherName + "  ·  " + selected.campus
                + (selected.deadline == null ? "" : "  ·  期望 " + Ui.time(selected.deadline)), 12, Font.PLAIN, Theme.MUTED);
        meta.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(meta);
        content.add(Box.createVerticalStrut(12));
        JTextArea desc = Ui.textArea(5, 24);
        desc.setText(selected.description);
        desc.setEditable(false);
        desc.setBackground(Theme.TABLE_ALT);
        desc.setMaximumSize(new Dimension(Integer.MAX_VALUE, 125));
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(desc);
        content.add(Box.createVerticalGlue());
        JButton accept = Ui.primary("立即接单  ·  v" + selected.version);
        accept.setMaximumSize(new Dimension(Integer.MAX_VALUE, 44));
        accept.setAlignmentX(Component.LEFT_ALIGNMENT);
        accept.setEnabled(selected.status == TaskStatus.WAITING && selected.publisherId != frame.user.id);
        if (selected.publisherId == frame.user.id) accept.setText("这是我发布的任务");
        accept.addActionListener(e -> accept());
        content.add(accept);
        detail.add(content, BorderLayout.CENTER);
        detail.revalidate();
        detail.repaint();
    }

    private JComponent route(String mark, String text, Color color) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 34));
        JLabel m = badge(mark, color);
        row.add(m, BorderLayout.WEST);
        row.add(Ui.label(text, 13, Font.PLAIN, Theme.TEXT), BorderLayout.CENTER);
        return row;
    }

    private JLabel badge(String text, Color color) {
        JLabel label = Ui.label(text, 11, Font.BOLD, color);
        label.setOpaque(true);
        label.setBackground(new Color(color.getRed(), color.getGreen(), color.getBlue(), 26));
        label.setBorder(BorderFactory.createEmptyBorder(4, 9, 4, 9));
        return label;
    }

    private void accept() {
        if (selected == null) return;
        if (!Ui.confirm(this, "确认接取「" + selected.title + "」？\n\n"
                + "接单后请按“已取件 → 已送达”推进，发布者确认后赏金才会入账。")) return;
        try {
            frame.context.taskService.accept(frame.user, selected.id, selected.version);
            Ui.info(this, "接单成功！请到「个人中心 → 我接到的任务」推进进度。");
            frame.refreshUserAndPage();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
            refreshData();
        }
    }
}
