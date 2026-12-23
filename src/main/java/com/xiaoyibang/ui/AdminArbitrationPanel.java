package com.xiaoyibang.ui;

import com.xiaoyibang.domain.EscrowStatus;
import com.xiaoyibang.entity.Complaint;
import com.xiaoyibang.entity.DelegateTask;
import com.xiaoyibang.entity.PurchaseOrder;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.GridLayout;
import java.util.ArrayList;
import java.util.List;

public class AdminArbitrationPanel extends JPanel implements Refreshable {
    private static final String[] DECISION_CODES = {"REFUND", "RELEASE", "NONE"};
    private static final String[] DECISION_LABELS = {"退款给付款方（REFUND）", "放款给收款方（RELEASE）", "仅处理信用，不调整担保（NONE）"};
    private final MainFrame frame;
    private final JComboBox<String> status = Ui.combo("全部投诉", "待仲裁", "已处理");
    private final JTextField keyword = Ui.textField(18);
    private final JTable table = new JTable();
    private final List<Complaint> rows = new ArrayList<>();
    private final JTextArea detail = new JTextArea();
    private final JComboBox<String> decision = Ui.combo(DECISION_LABELS);
    private final JCheckBox valid = new JCheckBox("投诉有效（被投诉人扣 10 分信任分）", true);
    private final JTextArea note = Ui.textArea(3, 28);
    private final JButton submit = Ui.primary("提交仲裁裁定");
    private final JLabel hint = Ui.label("请选择一条投诉", 12, Font.BOLD, Theme.PRIMARY);

    public AdminArbitrationPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));
        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(Ui.pageHeader("投诉仲裁", "裁定信任分，并决定托管中的担保款放款或退款；处理结果不可重复执行。"));
        top.add(Box.createVerticalStrut(14));
        top.add(filters());
        add(top, BorderLayout.NORTH);

        Ui.styleTable(table);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) selectRow();
        });
        RoundedPanel tableCard = Ui.card();
        tableCard.setLayout(new BorderLayout());
        tableCard.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        tableCard.add(Ui.scroll(table), BorderLayout.CENTER);

        RoundedPanel detailCard = Ui.card();
        detailCard.setLayout(new BorderLayout(0, 12));
        JPanel detailHeader = new JPanel(new BorderLayout());
        detailHeader.setOpaque(false);
        detailHeader.add(hint, BorderLayout.WEST);
        detailCard.add(detailHeader, BorderLayout.NORTH);
        detailCard.add(buildDecisionForm(), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableCard, detailCard);
        split.setResizeWeight(0.58);
        split.setDividerSize(12);
        split.setBorder(null);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);
        submit.addActionListener(e -> arbitrate());
    }

    private JPanel filters() {
        RoundedPanel bar = Ui.card();
        bar.setLayout(new GridBagLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.insets = new java.awt.Insets(0, 0, 0, 10);
        bar.add(Ui.label("状态", 12, Font.BOLD, Theme.TEXT), g);
        g.gridx = 1;
        bar.add(status, g);
        g.gridx = 2;
        bar.add(Ui.label("关键词", 12, Font.BOLD, Theme.TEXT), g);
        g.gridx = 3;
        keyword.setPreferredSize(new Dimension(240, 38));
        keyword.addActionListener(e -> refreshData());
        bar.add(keyword, g);
        JButton search = Ui.primary("查询");
        search.addActionListener(e -> refreshData());
        g.gridx = 4;
        bar.add(search, g);
        g.gridx = 5;
        g.weightx = 1;
        g.anchor = GridBagConstraints.EAST;
        JButton reset = Ui.secondary("重置");
        reset.addActionListener(e -> {
            status.setSelectedIndex(0);
            keyword.setText("");
            refreshData();
        });
        bar.add(reset, g);
        return bar;
    }

    private JPanel buildDecisionForm() {
        JPanel panel = new JPanel(new BorderLayout(16, 0));
        panel.setOpaque(false);
        detail.setEditable(false);
        detail.setLineWrap(true);
        detail.setWrapStyleWord(true);
        detail.setFont(Theme.font(Font.PLAIN, 13));
        detail.setForeground(Theme.TEXT);
        detail.setBackground(new Color(0, 0, 0, 0));
        detail.setBorder(null);
        JScrollPane detailScroll = Ui.areaScroll(detail);
        detailScroll.setPreferredSize(new Dimension(420, 170));
        panel.add(detailScroll, BorderLayout.CENTER);

        JPanel form = new JPanel();
        form.setOpaque(false);
        form.setLayout(new BoxLayout(form, BoxLayout.Y_AXIS));
        form.setPreferredSize(new Dimension(390, 170));
        form.add(Ui.label("担保处理", 12, Font.BOLD, Theme.TEXT));
        form.add(Box.createVerticalStrut(5));
        decision.setAlignmentX(Component.LEFT_ALIGNMENT);
        decision.setMaximumSize(new Dimension(Integer.MAX_VALUE, 38));
        form.add(decision);
        form.add(Box.createVerticalStrut(8));
        valid.setOpaque(false);
        valid.setFont(Theme.font(Font.BOLD, 12));
        valid.setForeground(Theme.DANGER);
        valid.setAlignmentX(Component.LEFT_ALIGNMENT);
        form.add(valid);
        form.add(Box.createVerticalStrut(7));
        form.add(Ui.label("裁定说明（写入投诉记录与审计日志）", 12, Font.BOLD, Theme.TEXT));
        form.add(Box.createVerticalStrut(4));
        JScrollPane noteScroll = Ui.areaScroll(note);
        noteScroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        noteScroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 62));
        form.add(noteScroll);
        form.add(Box.createVerticalStrut(8));
        submit.setAlignmentX(Component.LEFT_ALIGNMENT);
        submit.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        form.add(submit);
        panel.add(form, BorderLayout.EAST);
        return panel;
    }

    @Override
    public void refreshData() {
        try {
            Integer statusCode = status.getSelectedIndex() == 0 ? null : status.getSelectedIndex() == 1 ? 0 : 1;
            List<Complaint> data = frame.context.adminService.listComplaints(frame.user, statusCode, keyword.getText());
            rows.clear();
            rows.addAll(data);
            Object[][] values = new Object[rows.size()][8];
            for (int i = 0; i < rows.size(); i++) {
                Complaint c = rows.get(i);
                values[i] = new Object[]{"#" + c.id, c.complainantName + " → " + c.targetName,
                        ("ORDER".equals(c.bizType) ? "订单" : "任务") + " · " + c.bizTitle,
                        c.reason, c.status == 0 ? "待仲裁" : "已处理", decisionLabel(c.decision),
                        c.handlerName == null ? "—" : c.handlerName, Ui.time(c.createdAt)};
            }
            table.setModel(new javax.swing.table.DefaultTableModel(values,
                    new Object[]{"编号", "投诉人 → 被投诉人", "关联业务", "投诉原因", "状态", "裁定", "处理人", "提交时间"}) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            });
            Ui.styleTable(table);
            int[] widths = {50, 135, 190, 210, 75, 135, 70, 95};
            for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            if (!rows.isEmpty()) table.setRowSelectionInterval(0, 0);
            else showEmpty();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private void showEmpty() {
        hint.setText("暂无符合条件的投诉");
        detail.setText("");
        setFormEnabled(false);
    }

    private Complaint current() {
        int i = table.getSelectedRow();
        return i < 0 || i >= rows.size() ? null : rows.get(i);
    }

    private void selectRow() {
        Complaint c = current();
        if (c == null) {
            showEmpty();
            return;
        }
        boolean pending = c.status == 0;
        hint.setText("投诉 #" + c.id + "  ·  " + (pending ? "待仲裁" : "已处理") + "  ·  " + escrowState(c));
        detail.setText("投诉人：昵称「" + c.complainantName + "」 · 实名 " + c.complainantRealName
                + " · 学号 " + c.complainantStudentNo + "\n"
                + "被投诉人：昵称「" + c.targetName + "」 · 实名 " + c.targetRealName
                + " · 学号 " + c.targetStudentNo + "\n"
                + "关联业务：" + ("ORDER".equals(c.bizType) ? "订单" : "任务") + " #" + c.bizId + " · " + c.bizTitle + "\n"
                + "提交时间：" + Ui.time(c.createdAt) + "\n\n投诉原因：\n" + c.reason + "\n\n证据 / 补充：" +
                (c.evidence == null || c.evidence.isEmpty() ? "未提供" : c.evidence)
                + (pending ? "" : "\n\n处理结果：" + decisionLabel(c.decision) + "，投诉" + (Boolean.TRUE.equals(c.valid) ? "有效" : "无效")
                + "\n裁定说明：" + (c.handleNote == null ? "—" : c.handleNote)
                + "\n处理人：" + (c.handlerName == null ? "—" : c.handlerName) + "  ·  " + Ui.time(c.handledAt)));
        detail.setCaretPosition(0);
        setFormEnabled(pending);
        if (pending) {
            valid.setSelected(true);
            note.setText("");
            decision.setSelectedIndex(escrowState(c).endsWith("托管中") ? 0 : 2);
        }
    }

    private void setFormEnabled(boolean enabled) {
        decision.setEnabled(enabled);
        valid.setEnabled(enabled);
        note.setEnabled(enabled);
        submit.setEnabled(enabled);
    }

    private String escrowState(Complaint c) {
        try {
            if ("ORDER".equals(c.bizType)) {
                PurchaseOrder o = frame.context.itemService.findOrder(c.bizId);
                return o == null ? "业务不存在" : "担保：" + o.escrowStatus.label;
            }
            DelegateTask t = frame.context.taskService.findTask(c.bizId);
            return t == null ? "业务不存在" : "担保：" + t.escrowStatus.label;
        } catch (RuntimeException ex) {
            return "担保状态未知";
        }
    }

    private void arbitrate() {
        Complaint c = current();
        if (c == null || c.status != 0) return;
        String code = DECISION_CODES[decision.getSelectedIndex()];
        String summary = "投诉 #" + c.id + "：" + decision.getSelectedItem()
                + (valid.isSelected() ? "\n投诉有效，被投诉人 " + c.targetName + "（实名 " + c.targetRealName
                + " / 学号 " + c.targetStudentNo + "）扣 10 分。" : "\n投诉无效，不扣信任分。");
        if (!Ui.confirm(this, summary + "\n\n裁定提交后不可重复执行，是否确认？")) return;
        try {
            frame.context.adminService.arbitrate(frame.user, c.id, code, valid.isSelected(), note.getText());
            Ui.info(this, "仲裁完成：信任分、担保款与审计日志已在同一数据库事务中提交。");
            refreshData();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private static String decisionLabel(String code) {
        if (code == null) return "—";
        switch (code) {
            case "REFUND": return "退款 REFUND";
            case "RELEASE": return "放款 RELEASE";
            case "NONE": return "不调整担保 NONE";
            default: return code;
        }
    }
}
