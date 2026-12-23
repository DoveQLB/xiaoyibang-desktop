package com.xiaoyibang.ui;

import com.xiaoyibang.domain.ItemStatus;
import com.xiaoyibang.domain.TaskStatus;
import com.xiaoyibang.entity.DelegateTask;
import com.xiaoyibang.entity.Item;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.List;

public class AdminModerationPanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JTextField keyword = Ui.textField(20);
    private final JTable itemTable = new JTable();
    private final JTable taskTable = new JTable();
    private final List<Item> items = new ArrayList<>();
    private final List<DelegateTask> tasks = new ArrayList<>();
    private final JButton delistItem = Ui.danger("下架违规物品");
    private final JButton delistTask = Ui.danger("下架任务并退赏金");
    private final JLabel itemCount = Ui.label("", 12, Font.PLAIN, Theme.MUTED);
    private final JLabel taskCount = Ui.label("", 12, Font.PLAIN, Theme.MUTED);

    public AdminModerationPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(Ui.pageHeader("内容审核", "管理员可核对发布者昵称与实名身份；下架违规内容时可选择同时扣除信任分（5–20 分），未接单任务下架会退回冻结赏金。"));
        top.add(Box.createVerticalStrut(14));
        top.add(filters());
        add(top, BorderLayout.NORTH);
        JTabbedPane tabs = new JTabbedPane();
        tabs.setFont(Theme.font(Font.BOLD, 13));
        tabs.addTab("闲置物品", itemTab());
        tabs.addTab("代取任务", taskTab());
        add(tabs, BorderLayout.CENTER);
        itemTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateButtons();
        });
        taskTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) updateButtons();
        });
    }

    private JPanel filters() {
        RoundedPanel bar = Ui.card();
        bar.setLayout(new GridBagLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.insets = new java.awt.Insets(0, 0, 0, 10);
        bar.add(Ui.label("标题 / 昵称 / 实名 / 学号", 12, Font.BOLD, Theme.TEXT), g);
        g.gridx = 1;
        keyword.setPreferredSize(new Dimension(280, 38));
        keyword.addActionListener(e -> refreshData());
        bar.add(keyword, g);
        JButton search = Ui.primary("检索");
        search.addActionListener(e -> refreshData());
        g.gridx = 2;
        bar.add(search, g);
        g.gridx = 3;
        g.anchor = GridBagConstraints.EAST;
        g.weightx = 1;
        JButton reset = Ui.secondary("清空条件");
        reset.addActionListener(e -> {
            keyword.setText("");
            refreshData();
        });
        bar.add(reset, g);
        return bar;
    }

    private JPanel itemTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(Theme.SURFACE);
        panel.setBorder(BorderFactory.createEmptyBorder(14, 14, 12, 14));
        panel.add(Ui.scroll(itemTable), BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(itemCount, BorderLayout.WEST);
        JButton refresh = Ui.secondary("刷新");
        refresh.addActionListener(e -> refreshData());
        delistItem.addActionListener(e -> delistItem());
        bottom.add(Ui.flowRight(refresh, delistItem), BorderLayout.EAST);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    private JPanel taskTab() {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setBackground(Theme.SURFACE);
        panel.setBorder(BorderFactory.createEmptyBorder(14, 14, 12, 14));
        panel.add(Ui.scroll(taskTable), BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout());
        bottom.setOpaque(false);
        bottom.add(taskCount, BorderLayout.WEST);
        JButton refresh = Ui.secondary("刷新");
        refresh.addActionListener(e -> refreshData());
        delistTask.addActionListener(e -> delistTask());
        bottom.add(Ui.flowRight(refresh, delistTask), BorderLayout.EAST);
        panel.add(bottom, BorderLayout.SOUTH);
        return panel;
    }

    @Override
    public void refreshData() {
        try {
            List<Item> its = frame.context.adminService.itemsForModeration(frame.user, keyword.getText());
            items.clear();
            items.addAll(its);
            Object[][] itemRows = new Object[items.size()][8];
            for (int i = 0; i < items.size(); i++) {
                Item x = items.get(i);
                itemRows[i] = new Object[]{"#" + x.id, x.title,
                        x.sellerName + " · " + x.sellerRealName + " / " + x.sellerStudentNo,
                        Ui.money(x.price), x.category, x.campus, x.status.label, Ui.time(x.createdAt)};
            }
            setModel(itemTable, itemRows, new Object[]{"ID", "物品", "卖家昵称 · 实名 / 学号", "价格", "分类", "校区", "状态", "发布时间"},
                    new int[]{48, 185, 235, 75, 85, 80, 75, 100});
            itemCount.setText("共 " + items.size() + " 件物品，仅在售物品可直接下架");
            List<DelegateTask> ts = frame.context.adminService.tasksForModeration(frame.user, keyword.getText());
            tasks.clear();
            tasks.addAll(ts);
            Object[][] taskRows = new Object[tasks.size()][8];
            for (int i = 0; i < tasks.size(); i++) {
                DelegateTask t = tasks.get(i);
                taskRows[i] = new Object[]{t.taskNo, t.title,
                        t.publisherName + " · " + t.publisherRealName + " / " + t.publisherStudentNo,
                        Ui.money(t.reward), t.status.label, t.escrowStatus.label,
                        t.runnerName == null ? "—" : t.runnerName + " · " + t.runnerRealName + " / " + t.runnerStudentNo,
                        Ui.time(t.createdAt)};
            }
            setModel(taskTable, taskRows, new Object[]{"任务号", "任务", "发布者昵称 · 实名 / 学号", "赏金", "状态", "担保", "接单人称谓 · 实名 / 学号", "发布时间"},
                    new int[]{135, 165, 230, 68, 72, 72, 230, 100});
            taskCount.setText("共 " + tasks.size() + " 个未结束任务，仅待接单任务可直接下架");
            updateButtons();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private void setModel(JTable table, Object[][] rows, Object[] cols, int[] widths) {
        table.setModel(new javax.swing.table.DefaultTableModel(rows, cols) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        });
        Ui.styleTable(table);
        for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
    }

    private Item currentItem() {
        int i = itemTable.getSelectedRow();
        return i < 0 || i >= items.size() ? null : items.get(i);
    }

    private DelegateTask currentTask() {
        int i = taskTable.getSelectedRow();
        return i < 0 || i >= tasks.size() ? null : tasks.get(i);
    }

    private void updateButtons() {
        Item i = currentItem();
        delistItem.setEnabled(i != null && i.status == ItemStatus.ON_SALE);
        DelegateTask t = currentTask();
        delistTask.setEnabled(t != null && t.status == TaskStatus.WAITING);
    }

    private void delistItem() {
        Item item = currentItem();
        if (item == null) return;
        ModerationChoice choice = askModeration("下架违规物品", "下架原因（将写入审计日志）：", "同时扣除发布者信任分");
        if (choice == null) return;
        try {
            frame.context.adminService.delistItem(frame.user, item.id, choice.reason, choice.penalty);
            Ui.info(this, "物品已下架" + (choice.penalty > 0 ? "，并扣除发布者 " + choice.penalty + " 分信任分。" : "，本次未扣信任分。")
                    + "\n处理结果与审计日志已保存。");
            refreshData();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private void delistTask() {
        DelegateTask task = currentTask();
        if (task == null) return;
        ModerationChoice choice = askModeration("下架违规任务", "下架原因。若有冻结赏金，将全额退回发布者：", "同时扣除发布者信任分");
        if (choice == null) return;
        if (!Ui.confirm(this, "下架任务「" + task.title + "」？\n"
                + (task.reward.signum() > 0 ? "冻结赏金 " + Ui.money(task.reward) + " 元将退回发布者。\n" : "该任务为免费互助，无冻结赏金。\n")
                + (choice.penalty > 0 ? "发布者信任分将扣除 " + choice.penalty + " 分。" : "本次不扣信任分。"))) return;
        try {
            frame.context.adminService.delistTask(frame.user, task.id, choice.reason, choice.penalty);
            Ui.info(this, "任务已下架，赏金退款与审计日志已在同一事务完成。");
            refreshData();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private ModerationChoice askModeration(String title, String reasonHint, String penaltyText) {
        JTextField reason = Ui.textField(24);
        JComboBox<String> points = Ui.combo("5 分", "10 分", "15 分", "20 分");
        points.setSelectedIndex(1);
        points.setEnabled(false);
        JCheckBox deduct = new JCheckBox(penaltyText);
        deduct.setOpaque(false);
        deduct.setForeground(Theme.TEXT);
        deduct.setFont(Theme.font(Font.BOLD, 12));
        deduct.addActionListener(e -> points.setEnabled(deduct.isSelected()));

        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.add(Ui.label(reasonHint, 12, Font.BOLD, Theme.TEXT));
        panel.add(Box.createVerticalStrut(6));
        panel.add(reason);
        panel.add(Box.createVerticalStrut(12));
        panel.add(deduct);
        panel.add(Box.createVerticalStrut(6));
        JPanel pointsRow = new JPanel(new BorderLayout(8, 0));
        pointsRow.setOpaque(false);
        pointsRow.add(Ui.label("扣分额度", 12, Font.BOLD, Theme.TEXT), BorderLayout.WEST);
        pointsRow.add(points, BorderLayout.CENTER);
        panel.add(pointsRow);
        int result = JOptionPane.showConfirmDialog(this, panel, title,
                JOptionPane.OK_CANCEL_OPTION, JOptionPane.WARNING_MESSAGE);
        if (result != JOptionPane.OK_OPTION) return null;
        int penalty = deduct.isSelected() ? Integer.parseInt(((String) points.getSelectedItem()).replace(" 分", "")) : 0;
        return new ModerationChoice(reason.getText(), penalty);
    }

    private static final class ModerationChoice {
        final String reason;
        final int penalty;

        ModerationChoice(String reason, int penalty) {
            this.reason = reason;
            this.penalty = penalty;
        }
    }
}
