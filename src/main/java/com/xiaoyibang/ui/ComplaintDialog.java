package com.xiaoyibang.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;

final class ComplaintDialog extends JDialog {
    private final MainFrame frame;
    private final String bizType;
    private final long bizId;
    private final JTextArea reason = Ui.textArea(5, 36);
    private final JTextArea evidence = Ui.textArea(4, 36);

    private ComplaintDialog(MainFrame frame, String bizType, long bizId, String title) {
        super(frame, "发起投诉 · " + title, true);
        this.frame = frame;
        this.bizType = bizType;
        this.bizId = bizId;
        setSize(560, 540);
        setResizable(false);
        setLocationRelativeTo(frame);
        JPanel root = new JPanel(new BorderLayout(0, 14));
        root.setBackground(Theme.SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(22, 24, 22, 24));
        JLabel intro = Ui.label("<html><b>提交后由管理员仲裁</b><br>有效投诉将扣被投诉人 10 分；担保争议由管理员裁定放款或退款。</html>",
                13, Font.PLAIN, Theme.TEXT);
        root.add(intro, BorderLayout.NORTH);
        JPanel fields = new JPanel();
        fields.setOpaque(false);
        fields.setLayout(new javax.swing.BoxLayout(fields, javax.swing.BoxLayout.Y_AXIS));
        fields.add(Ui.label("投诉原因（必填，5 至 500 字）", 13, Font.BOLD, Theme.TEXT));
        fields.add(javax.swing.Box.createVerticalStrut(6));
        fields.add(Ui.areaScroll(reason));
        fields.add(javax.swing.Box.createVerticalStrut(14));
        fields.add(Ui.label("证据或补充说明（选填）", 13, Font.BOLD, Theme.TEXT));
        fields.add(javax.swing.Box.createVerticalStrut(6));
        fields.add(Ui.areaScroll(evidence));
        root.add(fields, BorderLayout.CENTER);
        JPanel bottom = new JPanel(new java.awt.FlowLayout(java.awt.FlowLayout.RIGHT, 8, 0));
        bottom.setOpaque(false);
        JButton cancel = Ui.secondary("取消");
        cancel.addActionListener(e -> dispose());
        JButton submit = Ui.danger("提交投诉");
        submit.addActionListener(e -> submit());
        bottom.add(cancel);
        bottom.add(submit);
        root.add(bottom, BorderLayout.SOUTH);
        setContentPane(root);
    }

    static void show(MainFrame frame, String bizType, long bizId, String title) {
        new ComplaintDialog(frame, bizType, bizId, title).setVisible(true);
    }

    private void submit() {
        try {
            long id = frame.context.complaintService.file(frame.user, bizType, bizId, reason.getText(), evidence.getText());
            Ui.info(this, "投诉 #" + id + " 已提交，状态为待仲裁。请等待管理员处理。");
            dispose();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }
}
