package com.xiaoyibang.ui;

import com.xiaoyibang.domain.CategoryCatalog;
import com.xiaoyibang.entity.Wallet;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class PublishTaskPanel extends JPanel implements Refreshable {
    private static final DateTimeFormatter DATE_LABEL = DateTimeFormatter.ofPattern("M月d日 E", Locale.CHINA);
    private static final DateTimeFormatter TIME_VALUE = DateTimeFormatter.ofPattern("HH:mm");
    private final MainFrame frame;
    private final JTextField title = Ui.textField(24);
    private final JTextField pickup = Ui.textField(24);
    private final JTextField delivery = Ui.textField(24);
    private final JComboBox<String> category = Ui.combo(CategoryCatalog.TASK.subList(1, CategoryCatalog.TASK.size()).toArray(new String[0]));
    private final JComboBox<String> campus = Ui.combo(CategoryCatalog.CAMPUS.toArray(new String[0]));
    private final JTextField reward = Ui.textField(12);
    private final JCheckBox deadlineEnabled = new JCheckBox("设置期望完成时间（可选）");
    private final JComboBox<String> deadlineDate = Ui.combo(new String[0]);
    private final JComboBox<String> deadlineTime = Ui.combo(timeOptions());
    private final List<LocalDate> selectableDates = new ArrayList<>();
    private final JTextArea description = Ui.textArea(5, 30);
    private final JLabel balanceHint = Ui.label("", 12, Font.PLAIN, Theme.MUTED);

    public PublishTaskPanel(MainFrame frame) {
        this.frame = frame;
        refreshDeadlineOptions();
        deadlineDate.setEnabled(false);
        deadlineTime.setEnabled(false);
        deadlineEnabled.setOpaque(false);
        deadlineEnabled.setForeground(Theme.TEXT);
        deadlineEnabled.setFont(Theme.font(Font.BOLD, 12));
        deadlineEnabled.addActionListener(e -> {
            deadlineDate.setEnabled(deadlineEnabled.isSelected());
            deadlineTime.setEnabled(deadlineEnabled.isSelected());
        });
        setOpaque(false);
        setLayout(new BorderLayout(0, 18));
        add(Ui.pageHeader("发布代取任务", "赏金由发布者先冻结托管，任务确认完成后放款给接单人。"), BorderLayout.NORTH);
        RoundedPanel card = Ui.card();
        card.setLayout(new GridLayout(1, 2, 32, 0));
        card.add(leftForm());
        card.add(rightForm());
        add(card, BorderLayout.CENTER);
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        balanceHint.setText("");
        footer.add(balanceHint, BorderLayout.WEST);
        JButton reset = Ui.secondary("清空表单");
        reset.addActionListener(e -> clear());
        JButton submit = Ui.primary("确认发布并托管赏金");
        submit.addActionListener(e -> submit());
        footer.add(Ui.flowRight(reset, submit), BorderLayout.EAST);
        add(footer, BorderLayout.SOUTH);
    }

    private JPanel leftForm() {
        JPanel panel = vertical();
        panel.setBorder(BorderFactory.createEmptyBorder(4, 4, 4, 10));
        addField(panel, "任务标题", title, "例如：帮取顺丰快递到明德楼");
        addField(panel, "取件地点", pickup, "例如：东区菜鸟驿站 3 号货架");
        addField(panel, "送达地点", delivery, "例如：明德楼 3 栋楼下");
        panel.add(Ui.label("任务说明", 13, Font.BOLD, Theme.TEXT));
        panel.add(Box.createVerticalStrut(7));
        JScrollPane scroll = Ui.areaScroll(description);
        scroll.setAlignmentX(Component.LEFT_ALIGNMENT);
        scroll.setMaximumSize(new Dimension(Integer.MAX_VALUE, 145));
        scroll.setPreferredSize(new Dimension(400, 145));
        panel.add(scroll);
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    private JPanel rightForm() {
        JPanel panel = vertical();
        panel.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 4));
        JPanel choice = new JPanel(new GridLayout(1, 2, 12, 0));
        choice.setOpaque(false);
        choice.add(Ui.comboWrap("任务类型", category));
        choice.add(Ui.comboWrap("所在校区", campus));
        choice.setAlignmentX(Component.LEFT_ALIGNMENT);
        choice.setMaximumSize(new Dimension(Integer.MAX_VALUE, 70));
        panel.add(choice);
        panel.add(Box.createVerticalStrut(16));
        addField(panel, "赏金（元）", reward, "填写 0 表示免费互助；有赏金会立即冻结");
        panel.add(Ui.label("期望完成时间（可选）", 13, Font.BOLD, Theme.TEXT));
        panel.add(Box.createVerticalStrut(5));
        deadlineEnabled.setAlignmentX(Component.LEFT_ALIGNMENT);
        deadlineEnabled.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        panel.add(deadlineEnabled);
        JPanel deadlineRow = new JPanel(new GridLayout(1, 2, 10, 0));
        deadlineRow.setOpaque(false);
        deadlineRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        deadlineRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        deadlineRow.add(deadlineDate);
        deadlineRow.add(deadlineTime);
        panel.add(deadlineRow);
        panel.add(Box.createVerticalStrut(15));
        RoundedPanel note = Ui.softCard(Theme.PRIMARY_SOFT);
        note.setAlignmentX(Component.LEFT_ALIGNMENT);
        note.setMaximumSize(new Dimension(Integer.MAX_VALUE, 102));
        JLabel noteText = Ui.label("<html><b>担保说明</b><br>发布后赏金进入冻结托管；<br>送达并由你确认后，赏金自动入账给接单人。</html>",
                12, Font.PLAIN, Theme.PRIMARY);
        note.add(noteText, BorderLayout.CENTER);
        panel.add(note);
        panel.add(Box.createVerticalGlue());
        return panel;
    }

    private JPanel vertical() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        return panel;
    }

    private void addField(JPanel panel, String label, JTextField field, String hint) {
        panel.add(Ui.label(label, 13, Font.BOLD, Theme.TEXT));
        panel.add(Box.createVerticalStrut(7));
        field.setToolTipText(hint);
        field.setAlignmentX(Component.LEFT_ALIGNMENT);
        field.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        panel.add(field);
        panel.add(Box.createVerticalStrut(16));
    }

    @Override
    public void refreshData() {
        refreshDeadlineOptions();
        deadlineDate.setEnabled(deadlineEnabled.isSelected());
        deadlineTime.setEnabled(deadlineEnabled.isSelected());
        try {
            Wallet wallet = frame.context.walletService.get(frame.user);
            balanceHint.setText("当前可用余额 " + Ui.money(wallet.balance) + " 元 · 冻结 " + Ui.money(wallet.frozen) + " 元");
        } catch (RuntimeException ex) {
            balanceHint.setText("");
        }
    }

    private void submit() {
        try {
            BigDecimal amount;
            try {
                String text = reward.getText().trim();
                amount = new BigDecimal(text.isEmpty() ? "0" : text);
            } catch (NumberFormatException ex) {
                throw new IllegalArgumentException("赏金格式不正确，请输入数字");
            }
            LocalDateTime due = null;
            if (deadlineEnabled.isSelected()) {
                int index = deadlineDate.getSelectedIndex();
                if (index < 0 || index >= selectableDates.size()) {
                    throw new IllegalArgumentException("请选择期望完成日期");
                }
                LocalTime time = LocalTime.parse((String) deadlineTime.getSelectedItem(), TIME_VALUE);
                due = LocalDateTime.of(selectableDates.get(index), time);
                if (!due.isAfter(LocalDateTime.now())) {
                    throw new IllegalArgumentException("期望完成时间必须晚于当前时间");
                }
            }
            frame.context.taskService.publish(frame.user, title.getText(), description.getText(), pickup.getText(),
                    delivery.getText(), (String) campus.getSelectedItem(), (String) category.getSelectedItem(), amount, due);
            clear();
            Ui.info(this, "任务已发布，当前可在「任务大厅」被其他同学接取。");
            frame.showPage("taskHall");
        } catch (RuntimeException ex) {
            Ui.error(this, ex);
        }
    }

    private void clear() {
        title.setText("");
        pickup.setText("");
        delivery.setText("");
        reward.setText("");
        deadlineEnabled.setSelected(false);
        refreshDeadlineOptions();
        deadlineTime.setSelectedItem("18:00");
        deadlineDate.setEnabled(false);
        deadlineTime.setEnabled(false);
        description.setText("");
        refreshData();
    }

    /** 只提供明天起连续 7 天的日期，彻底避免手工输入格式错误。 */
    private void refreshDeadlineOptions() {
        LocalDate first = LocalDate.now().plusDays(1);
        if (!selectableDates.isEmpty() && selectableDates.get(0).equals(first)) return;
        selectableDates.clear();
        deadlineDate.removeAllItems();
        for (int i = 0; i < 7; i++) {
            LocalDate date = first.plusDays(i);
            selectableDates.add(date);
            deadlineDate.addItem((i == 0 ? "明天 · " : "") + date.format(DATE_LABEL));
        }
        deadlineDate.setSelectedIndex(0);
        deadlineTime.setSelectedItem("18:00");
    }

    private static String[] timeOptions() {
        List<String> values = new ArrayList<>();
        for (int minutes = 6 * 60; minutes <= 23 * 60 + 30; minutes += 30) {
            values.add(LocalTime.of(minutes / 60, minutes % 60).format(TIME_VALUE));
        }
        return values.toArray(new String[0]);
    }
}
