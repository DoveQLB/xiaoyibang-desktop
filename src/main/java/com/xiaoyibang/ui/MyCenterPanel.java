package com.xiaoyibang.ui;

import com.xiaoyibang.domain.ItemStatus;
import com.xiaoyibang.domain.TaskStatus;
import com.xiaoyibang.entity.DelegateTask;
import com.xiaoyibang.entity.Item;
import com.xiaoyibang.entity.PurchaseOrder;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JPanel;
import javax.swing.JTabbedPane;
import javax.swing.JTable;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.util.ArrayList;
import java.util.List;

public class MyCenterPanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JTabbedPane tabs = new JTabbedPane();
    private final ItemsTab itemsTab;
    private final OrderTab boughtTab;
    private final OrderTab soldTab;
    private final PublishedTasksTab publishedTab;
    private final RunnerTasksTab runnerTab;

    public MyCenterPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        add(Ui.pageHeader("个人中心", "集中处理我的发布、买入卖出、接单进度、留言与投诉。"), BorderLayout.NORTH);
        itemsTab = new ItemsTab();
        boughtTab = new OrderTab(true);
        soldTab = new OrderTab(false);
        publishedTab = new PublishedTasksTab();
        runnerTab = new RunnerTasksTab();
        tabs.setFont(Theme.font(Font.BOLD, 13));
        tabs.setBackground(Theme.SURFACE);
        tabs.setForeground(Theme.TEXT);
        tabs.setBorder(BorderFactory.createLineBorder(Theme.BORDER));
        tabs.addTab("  我发布的闲置  ", wrap(itemsTab));
        tabs.addTab("  买到的  ", wrap(boughtTab));
        tabs.addTab("  卖出的  ", wrap(soldTab));
        tabs.addTab("  我发布的任务  ", wrap(publishedTab));
        tabs.addTab("  我接到的任务  ", wrap(runnerTab));
        add(tabs, BorderLayout.CENTER);
    }

    private JPanel wrap(JPanel content) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setBackground(Theme.SURFACE);
        panel.setBorder(BorderFactory.createEmptyBorder(14, 14, 12, 14));
        panel.add(content, BorderLayout.CENTER);
        return panel;
    }

    @Override
    public void refreshData() {
        try {
            var ctx = frame.context;
            itemsTab.refresh(ctx.itemService.myItems(frame.user));
            boughtTab.refresh(ctx.itemService.ordersBought(frame.user));
            soldTab.refresh(ctx.itemService.ordersSold(frame.user));
            publishedTab.refresh(ctx.taskService.publishedBy(frame.user));
            runnerTab.refresh(ctx.taskService.acceptedBy(frame.user));
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private JTable buildTable(JTable table, Object[][] rows, Object[] columns, int[] widths) {
        table.setModel(new javax.swing.table.DefaultTableModel(rows, columns) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        });
        Ui.styleTable(table);
        for (int i = 0; i < widths.length && i < table.getColumnCount(); i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
        return table;
    }

    private JPanel withActions(JTable table, Component... actions) {
        JPanel panel = new JPanel(new BorderLayout(0, 10));
        panel.setOpaque(false);
        RoundedPanel tableCard = new RoundedPanel(new BorderLayout(), Theme.SURFACE, Theme.BORDER, 14);
        tableCard.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 4));
        tableCard.add(Ui.scroll(table), BorderLayout.CENTER);
        panel.add(tableCard, BorderLayout.CENTER);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bar.setOpaque(false);
        for (Component action : actions) bar.add(action);
        panel.add(bar, BorderLayout.SOUTH);
        return panel;
    }

    private JButton button(String text, boolean primary) {
        JButton b = primary ? Ui.primary(text) : Ui.secondary(text);
        b.setFont(Theme.font(Font.BOLD, 12));
        return b;
    }

    private final class ItemsTab extends JPanel {
        private final JTable table = new JTable();
        private final List<Item> rows = new ArrayList<>();
        private final JButton delist = button("下架我的物品", false);

        ItemsTab() {
            setOpaque(false);
            setLayout(new BorderLayout());
            delist.addActionListener(e -> delist());
            add(withActions(table, delist), BorderLayout.CENTER);
            table.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) updateButtons();
            });
        }

        void refresh(List<Item> data) {
            rows.clear();
            rows.addAll(data);
            Object[][] values = new Object[rows.size()][7];
            for (int i = 0; i < rows.size(); i++) {
                Item x = rows.get(i);
                values[i] = new Object[]{"#" + x.id, x.title, Ui.money(x.price), x.category, x.campus,
                        x.status.label, Ui.time(x.createdAt)};
            }
            buildTable(table, values, new Object[]{"编号", "物品", "价格", "分类", "校区", "状态", "发布时间"},
                    new int[]{55, 220, 85, 95, 95, 80, 105});
            updateButtons();
        }

        private Item current() {
            int i = table.getSelectedRow();
            return i < 0 || i >= rows.size() ? null : rows.get(i);
        }

        private void updateButtons() {
            Item item = current();
            delist.setEnabled(item != null && item.status == ItemStatus.ON_SALE);
        }

        private void delist() {
            Item item = current();
            if (item == null) return;
            if (!Ui.confirm(this, "下架「" + item.title + "」？\n\n下架后其他同学将无法购买，本次主动下架不扣信任分。")) return;
            try {
                frame.context.itemService.delistOwnItem(frame.user, item.id);
                Ui.info(this, "物品已下架，可在当前列表查看状态。");
                frame.refreshUserAndPage();
            } catch (RuntimeException ex) {
                Ui.error(this, ex);
                refreshData();
            }
        }
    }

    private final class OrderTab extends JPanel {
        private final boolean buying;
        private final JTable table = new JTable();
        private final List<PurchaseOrder> rows = new ArrayList<>();
        private final JButton confirm = button("确认收货并放款", true);
        private final JButton cancel = button("取消订单", false);
        private final JButton chat = button("留言沟通", false);
        private final JButton complaint = button("投诉", false);

        OrderTab(boolean buying) {
            this.buying = buying;
            setOpaque(false);
            setLayout(new BorderLayout());
            if (!buying) confirm.setVisible(false);
            confirm.addActionListener(e -> confirm());
            cancel.addActionListener(e -> cancel());
            chat.addActionListener(e -> {
                PurchaseOrder o = current();
                if (o != null) ChatDialog.show(frame, "ORDER", o.id, o.itemTitle);
            });
            complaint.addActionListener(e -> {
                PurchaseOrder o = current();
                if (o != null) ComplaintDialog.show(frame, "ORDER", o.id, o.itemTitle);
            });
            add(withActions(table, confirm, cancel, chat, complaint), BorderLayout.CENTER);
            table.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) updateButtons();
            });
        }

        void refresh(List<PurchaseOrder> data) {
            rows.clear();
            rows.addAll(data);
            Object[][] values = new Object[rows.size()][7];
            for (int i = 0; i < rows.size(); i++) {
                PurchaseOrder o = rows.get(i);
                values[i] = new Object[]{o.orderNo, o.itemTitle, Ui.money(o.amount),
                        buying ? o.sellerName : o.buyerName, o.status.label, o.escrowStatus.label, Ui.time(o.createdAt)};
            }
            buildTable(table, values, new Object[]{"订单号", "物品", "金额", buying ? "卖家" : "买家", "订单状态", "担保状态", "下单时间"},
                    new int[]{140, 175, 80, 75, 105, 85, 95});
            updateButtons();
        }

        private PurchaseOrder current() {
            int i = table.getSelectedRow();
            return i < 0 || i >= rows.size() ? null : rows.get(i);
        }

        private void updateButtons() {
            PurchaseOrder o = current();
            boolean active = o != null && o.status.code == 0;
            confirm.setEnabled(buying && active);
            cancel.setEnabled(active);
            chat.setEnabled(o != null);
            complaint.setEnabled(o != null && o.status.code != 2);
        }

        private void confirm() {
            PurchaseOrder o = current();
            if (o == null) return;
            if (!Ui.confirm(this, "确认已收到「" + o.itemTitle + "」？\n\n确认后 " + Ui.money(o.amount)
                    + " 元将从冻结托管放款给卖家，且不可撤销。")) return;
            try {
                frame.context.itemService.confirmReceipt(frame.user, o.id);
                Ui.info(this, "交易完成，担保款已放款。双方信任分已按规则更新。");
                frame.refreshUserAndPage();
            } catch (RuntimeException ex) {
                Ui.error(this, ex);
                refreshData();
            }
        }

        private void cancel() {
            PurchaseOrder o = current();
            if (o == null) return;
            String reason = Ui.input(this, "请输入取消原因（留空视为无故取消，将扣 5 分信任分）：");
            if (reason == null) return;
            if (!Ui.confirm(this, "取消后冻结款将全额退回买家，物品重新上架。\n取消方信任分会扣 5 分，是否继续？")) return;
            try {
                frame.context.itemService.cancelOrder(frame.user, o.id, reason);
                Ui.info(this, "订单已取消，担保款已退回买家可用余额。");
                frame.refreshUserAndPage();
            } catch (RuntimeException ex) {
                Ui.error(this, ex);
                refreshData();
            }
        }
    }

    private final class PublishedTasksTab extends JPanel {
        private final JTable table = new JTable();
        private final List<DelegateTask> rows = new ArrayList<>();
        private final JButton confirm = button("确认完成并放款", true);
        private final JButton cancel = button("取消任务", false);
        private final JButton chat = button("留言沟通", false);
        private final JButton complaint = button("投诉", false);

        PublishedTasksTab() {
            setOpaque(false);
            setLayout(new BorderLayout());
            confirm.addActionListener(e -> confirm());
            cancel.addActionListener(e -> cancel());
            chat.addActionListener(e -> {
                DelegateTask t = current();
                if (t != null) ChatDialog.show(frame, "TASK", t.id, t.title);
            });
            complaint.addActionListener(e -> {
                DelegateTask t = current();
                if (t != null) ComplaintDialog.show(frame, "TASK", t.id, t.title);
            });
            add(withActions(table, confirm, cancel, chat, complaint), BorderLayout.CENTER);
            table.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) updateButtons();
            });
        }

        void refresh(List<DelegateTask> data) {
            rows.clear();
            rows.addAll(data);
            Object[][] values = new Object[rows.size()][8];
            for (int i = 0; i < rows.size(); i++) {
                DelegateTask t = rows.get(i);
                values[i] = new Object[]{t.taskNo, t.title, t.runnerName == null ? "等待接单" : t.runnerName,
                        Ui.money(t.reward), t.status.label, t.escrowStatus.label, "v" + t.version, Ui.time(t.createdAt)};
            }
            buildTable(table, values, new Object[]{"任务号", "任务", "接单人", "赏金", "状态", "担保", "版本", "发布时间"},
                    new int[]{135, 170, 70, 72, 80, 80, 50, 90});
            updateButtons();
        }

        private DelegateTask current() {
            int i = table.getSelectedRow();
            return i < 0 || i >= rows.size() ? null : rows.get(i);
        }

        private void updateButtons() {
            DelegateTask t = current();
            confirm.setEnabled(t != null && t.status == TaskStatus.DELIVERED);
            cancel.setText(t != null && t.status == TaskStatus.WAITING ? "下架任务" : "取消任务");
            cancel.setEnabled(t != null && t.status.code <= 3);
            chat.setEnabled(t != null && t.runnerId != null);
            complaint.setEnabled(t != null && t.runnerId != null && t.status != TaskStatus.CANCELLED);
        }

        private void confirm() {
            DelegateTask t = current();
            if (t == null) return;
            if (!Ui.confirm(this, "确认任务「" + t.title + "」已送达？\n\n确认后赏金 " + Ui.money(t.reward)
                    + " 元将放款给 " + t.runnerName + "，且不可撤销。")) return;
            try {
                frame.context.taskService.confirm(frame.user, t.id);
                Ui.info(this, "任务完成，赏金已放款，双方信任分已更新。");
                frame.refreshUserAndPage();
            } catch (RuntimeException ex) {
                Ui.error(this, ex);
                refreshData();
            }
        }

        private void cancel() {
            DelegateTask t = current();
            if (t == null) return;
            if (t.status == TaskStatus.WAITING) {
                if (!Ui.confirm(this, "下架任务「" + t.title + "」？\n\n任务尚未被接单，"
                        + (t.reward.signum() > 0 ? "冻结赏金 " + Ui.money(t.reward) + " 元将全额退回，" : "")
                        + "本次主动下架不扣信任分。")) return;
                try {
                    frame.context.taskService.withdrawOwnTask(frame.user, t.id);
                    Ui.info(this, "任务已下架" + (t.reward.signum() > 0 ? "，冻结赏金已退回可用余额。" : "。"));
                    frame.refreshUserAndPage();
                } catch (RuntimeException ex) {
                    Ui.error(this, ex);
                    refreshData();
                }
                return;
            }
            String reason = Ui.input(this, "请输入取消原因（已有人接单后取消将扣 5 分；留空视为无故取消）：");
            if (reason == null) return;
            if (!Ui.confirm(this, "取消后冻结赏金将全额退回。已有人接单时取消方扣 5 分，是否继续？")) return;
            try {
                frame.context.taskService.cancel(frame.user, t.id, reason);
                Ui.info(this, "任务已取消，冻结赏金已按规则退回。");
                frame.refreshUserAndPage();
            } catch (RuntimeException ex) {
                Ui.error(this, ex);
                refreshData();
            }
        }
    }

    private final class RunnerTasksTab extends JPanel {
        private final JTable table = new JTable();
        private final List<DelegateTask> rows = new ArrayList<>();
        private final JButton picked = button("标记已取件", true);
        private final JButton delivered = button("标记已送达", true);
        private final JButton cancel = button("取消任务", false);
        private final JButton chat = button("留言沟通", false);
        private final JButton complaint = button("投诉", false);

        RunnerTasksTab() {
            setOpaque(false);
            setLayout(new BorderLayout());
            picked.addActionListener(e -> advance(true));
            delivered.addActionListener(e -> advance(false));
            cancel.addActionListener(e -> cancel());
            chat.addActionListener(e -> {
                DelegateTask t = current();
                if (t != null) ChatDialog.show(frame, "TASK", t.id, t.title);
            });
            complaint.addActionListener(e -> {
                DelegateTask t = current();
                if (t != null) ComplaintDialog.show(frame, "TASK", t.id, t.title);
            });
            add(withActions(table, picked, delivered, cancel, chat, complaint), BorderLayout.CENTER);
            table.getSelectionModel().addListSelectionListener(e -> {
                if (!e.getValueIsAdjusting()) updateButtons();
            });
        }

        void refresh(List<DelegateTask> data) {
            rows.clear();
            rows.addAll(data);
            Object[][] values = new Object[rows.size()][8];
            for (int i = 0; i < rows.size(); i++) {
                DelegateTask t = rows.get(i);
                values[i] = new Object[]{t.taskNo, t.title, t.publisherName, Ui.money(t.reward), t.status.label,
                        t.escrowStatus.label, "v" + t.version, Ui.time(t.acceptedAt)};
            }
            buildTable(table, values, new Object[]{"任务号", "任务", "发布者", "赏金", "状态", "担保", "版本", "接单时间"},
                    new int[]{135, 175, 70, 72, 80, 80, 50, 95});
            updateButtons();
        }

        private DelegateTask current() {
            int i = table.getSelectedRow();
            return i < 0 || i >= rows.size() ? null : rows.get(i);
        }

        private void updateButtons() {
            DelegateTask t = current();
            picked.setEnabled(t != null && t.status == TaskStatus.ACCEPTED);
            delivered.setEnabled(t != null && t.status == TaskStatus.PICKED_UP);
            cancel.setEnabled(t != null && t.status.code >= 1 && t.status.code <= 3);
            chat.setEnabled(t != null);
            complaint.setEnabled(t != null && t.status != TaskStatus.CANCELLED);
        }

        private void advance(boolean pick) {
            DelegateTask t = current();
            if (t == null) return;
            try {
                if (pick) frame.context.taskService.markPicked(frame.user, t.id, t.version);
                else frame.context.taskService.markDelivered(frame.user, t.id, t.version);
                Ui.info(this, pick ? "已标记取件，下一步请送达后标记「已送达」。" : "已标记送达，等待发布者确认后赏金入账。");
                frame.refreshUserAndPage();
            } catch (RuntimeException ex) {
                Ui.error(this, ex);
                refreshData();
            }
        }

        private void cancel() {
            DelegateTask t = current();
            if (t == null) return;
            String reason = Ui.input(this, "请输入取消原因（接单后取消将扣 5 分信任分，留空视为无故取消）：");
            if (reason == null) return;
            if (!Ui.confirm(this, "取消后任务终止，发布者冻结赏金退回。接单人扣 5 分，是否继续？")) return;
            try {
                frame.context.taskService.cancel(frame.user, t.id, reason);
                Ui.info(this, "已取消任务，信任分与担保款已按规则处理。");
                frame.refreshUserAndPage();
            } catch (RuntimeException ex) {
                Ui.error(this, ex);
                refreshData();
            }
        }
    }
}
