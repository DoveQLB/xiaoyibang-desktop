package com.xiaoyibang.ui;

import com.xiaoyibang.entity.Message;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.time.format.DateTimeFormatter;
import java.util.List;

final class ChatDialog extends JDialog {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm");
    private final MainFrame frame;
    private final String bizType;
    private final long bizId;
    private final JTextArea transcript = Ui.textArea(14, 42);
    private final JTextField input = Ui.textField(30);

    private ChatDialog(MainFrame frame, String bizType, long bizId, String title) {
        super(frame, "留言沟通 · " + title, true);
        this.frame = frame;
        this.bizType = bizType;
        this.bizId = bizId;
        setSize(580, 520);
        setMinimumSize(new Dimension(480, 420));
        setLocationRelativeTo(frame);
        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Theme.SURFACE);
        root.setBorder(BorderFactory.createEmptyBorder(18, 18, 18, 18));
        root.add(Ui.label("仅交易参与方可见 · 留言保存在本地 MySQL", 12, Font.PLAIN, Theme.MUTED), BorderLayout.NORTH);
        transcript.setEditable(false);
        transcript.setFont(Theme.font(Font.PLAIN, 13));
        transcript.setBackground(Theme.isDark() ? new Color(0x252B22) : new Color(0xFFFBEF));
        root.add(Ui.areaScroll(transcript), BorderLayout.CENTER);
        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.setOpaque(false);
        bottom.add(input, BorderLayout.CENTER);
        JButton send = Ui.primary("发送");
        send.addActionListener(e -> send());
        input.addActionListener(e -> send());
        bottom.add(send, BorderLayout.EAST);
        root.add(bottom, BorderLayout.SOUTH);
        setContentPane(root);
        load();
    }

    static void show(MainFrame frame, String bizType, long bizId, String title) {
        new ChatDialog(frame, bizType, bizId, title).setVisible(true);
    }

    private void load() {
        try {
            List<Message> messages = frame.context.messageService.list(frame.user, bizType, bizId);
            StringBuilder text = new StringBuilder();
            if (messages.isEmpty()) {
                text.append("还没有留言。可以约定取件时间、交付地点或物品细节。");
            } else {
                for (Message m : messages) {
                    text.append(m.senderName).append("  ").append(m.createdAt.format(TIME)).append("\n")
                            .append(m.content).append("\n\n");
                }
            }
            transcript.setText(text.toString());
            transcript.setCaretPosition(transcript.getDocument().getLength());
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private void send() {
        String content = input.getText();
        try {
            frame.context.messageService.send(frame.user, bizType, bizId, content);
            input.setText("");
            load();
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }
}
