package com.xiaoyibang.ui;

import com.xiaoyibang.entity.PurchaseOrder;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSplitPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.util.ArrayList;
import java.util.List;

/**
 * 管理端订单查询：普通学生界面只出现对外昵称；本页仅管理员可进入，
 * 同时展示每笔订单的业务信息、买卖双方昵称和实名身份信息。
 */
public class AdminOrdersPanel extends JPanel implements Refreshable {
    private final MainFrame frame;
    private final JTextField keyword = Ui.textField(24);
    private final JTable table = new JTable();
    private final List<PurchaseOrder> rows = new ArrayList<>();
    private final JLabel hint = Ui.label("请选择一笔订单查看完整信息", 12, Font.BOLD, Theme.PRIMARY);
    private final JLabel count = Ui.label("", 12, Font.PLAIN, Theme.MUTED);
    private final JTextArea detail = new JTextArea();

    public AdminOrdersPanel(MainFrame frame) {
        this.frame = frame;
        setOpaque(false);
        setLayout(new BorderLayout(0, 16));

        JPanel top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(Ui.pageHeader("订单信息查询",
                "管理员可核对每笔订单的状态与担保信息，并同时查看买卖双方的对外昵称、真实姓名和学号；普通用户界面仅显示昵称。"));
        top.add(Box.createVerticalStrut(14));
        top.add(filters());
        add(top, BorderLayout.NORTH);

        Ui.styleTable(table);
        table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) showSelected();
        });
        RoundedPanel tableCard = Ui.card();
        tableCard.setLayout(new BorderLayout(0, 8));
        tableCard.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        tableCard.add(Ui.scroll(table), BorderLayout.CENTER);
        tableCard.add(count, BorderLayout.SOUTH);

        RoundedPanel detailCard = Ui.card();
        detailCard.setLayout(new BorderLayout(0, 10));
        detailCard.setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        detailCard.add(hint, BorderLayout.NORTH);
        detail.setEditable(false);
        detail.setLineWrap(true);
        detail.setWrapStyleWord(true);
        detail.setFont(Theme.font(Font.PLAIN, 13));
        detail.setForeground(Theme.TEXT);
        detail.setOpaque(false);
        detail.setBorder(null);
        detailCard.add(Ui.areaScroll(detail), BorderLayout.CENTER);

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, tableCard, detailCard);
        // 订单表可独立滚动；给下方身份详情留出足够高度，保证买卖双方信息无需滚动即可核对。
        split.setResizeWeight(0.44);
        split.setDividerSize(12);
        split.setBorder(null);
        split.setOpaque(false);
        add(split, BorderLayout.CENTER);
    }

    private JPanel filters() {
        RoundedPanel bar = Ui.card();
        bar.setLayout(new GridBagLayout());
        bar.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));
        GridBagConstraints g = new GridBagConstraints();
        g.gridy = 0;
        g.insets = new java.awt.Insets(0, 0, 0, 10);
        bar.add(Ui.label("订单 / 物品 / 昵称 / 实名", 12, Font.BOLD, Theme.TEXT), g);
        g.gridx = 1;
        keyword.setPreferredSize(new Dimension(310, 38));
        keyword.addActionListener(e -> refreshData());
        bar.add(keyword, g);
        JButton search = Ui.primary("查询全部订单");
        search.addActionListener(e -> refreshData());
        g.gridx = 2;
        bar.add(search, g);
        g.gridx = 3;
        g.weightx = 1;
        g.anchor = GridBagConstraints.EAST;
        JButton reset = Ui.secondary("清空条件");
        reset.addActionListener(e -> {
            keyword.setText("");
            refreshData();
        });
        bar.add(reset, g);
        return bar;
    }

    @Override
    public void refreshData() {
        try {
            List<PurchaseOrder> data = frame.context.adminService.allOrders(frame.user, keyword.getText());
            rows.clear();
            rows.addAll(data);
            Object[][] values = new Object[rows.size()][10];
            for (int i = 0; i < rows.size(); i++) {
                PurchaseOrder o = rows.get(i);
                values[i] = new Object[]{
                        o.orderNo, o.itemTitle, Ui.money(o.amount), o.status.label, o.escrowStatus.label,
                        o.buyerNickname, identity(o.buyerRealName, o.buyerStudentNo),
                        o.sellerNickname, identity(o.sellerRealName, o.sellerStudentNo), Ui.time(o.createdAt)
                };
            }
            table.setModel(new javax.swing.table.DefaultTableModel(values, new Object[]{
                    "订单号", "物品", "金额", "订单状态", "担保状态",
                    "买家昵称", "买家实名 / 学号", "卖家昵称", "卖家实名 / 学号", "下单时间"
            }) {
                @Override
                public boolean isCellEditable(int row, int column) {
                    return false;
                }
            });
            Ui.styleTable(table);
            table.setAutoResizeMode(JTable.AUTO_RESIZE_OFF);
            int[] widths = {155, 190, 78, 100, 88, 105, 165, 105, 165, 105};
            for (int i = 0; i < widths.length; i++) table.getColumnModel().getColumn(i).setPreferredWidth(widths[i]);
            count.setText("共 " + rows.size() + " 笔订单；表格可横向滚动，点击任一行查看完整交易与身份信息。");
            if (!rows.isEmpty()) {
                table.setRowSelectionInterval(0, 0);
                showSelected();
            } else {
                hint.setText("没有符合条件的订单");
                detail.setText("");
            }
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private static String identity(String realName, String studentNo) {
        return (realName == null ? "—" : realName) + " / " + (studentNo == null ? "—" : studentNo);
    }

    private PurchaseOrder current() {
        int i = table.getSelectedRow();
        return i < 0 || i >= rows.size() ? null : rows.get(i);
    }

    private void showSelected() {
        PurchaseOrder o = current();
        if (o == null) return;
        hint.setText("订单 #" + o.id + "  ·  " + o.orderNo + "  ·  " + o.status.label + " / " + o.escrowStatus.label);
        detail.setText(
                "【订单信息】\n"
                        + "订单号：" + o.orderNo + "    金额：" + Ui.money(o.amount) + " 元\n"
                        + "关联物品：#" + o.itemId + "「" + o.itemTitle + "」\n"
                        + "订单状态：" + o.status.label + "    担保状态：" + o.escrowStatus.label
                        + "    担保版本：v" + o.payVersion + "\n"
                        + "下单时间：" + Ui.time(o.createdAt) + "    支付时间：" + Ui.time(o.paidAt)
                        + "    结算时间：" + Ui.time(o.settledAt) + "\n"
                        + "取消 / 退款原因：" + (o.cancelReason == null || o.cancelReason.isEmpty() ? "—" : o.cancelReason) + "\n\n"
                        + "【买家：对外昵称与实名身份】\n"
                        + "对外昵称：" + o.buyerNickname + "    真实姓名：" + o.buyerRealName
                        + "    学号 / 账号：" + o.buyerStudentNo + "    用户 ID：" + o.buyerId + "\n\n"
                        + "【卖家：对外昵称与实名身份】\n"
                        + "对外昵称：" + o.sellerNickname + "    真实姓名：" + o.sellerRealName
                        + "    学号 / 账号：" + o.sellerStudentNo + "    用户 ID：" + o.sellerId);
        detail.setCaretPosition(0);
    }
}
