package com.xiaoyibang.ui;

import com.xiaoyibang.common.BusinessException;
import com.xiaoyibang.dao.DataAccessException;
import com.xiaoyibang.dao.Database;

import javax.swing.BorderFactory;
import javax.swing.DefaultCellEditor;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.JTableHeader;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Window;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public final class Ui {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("MM-dd HH:mm");

    private Ui() {
    }

    public static JLabel label(String text, int size, int style, Color color) {
        JLabel label = new JLabel(text);
        label.setFont(Theme.font(style, size));
        label.setForeground(color);
        return label;
    }

    public static JLabel title(String text) {
        return label(text, 24, Font.BOLD, Theme.TEXT);
    }

    public static JLabel subtitle(String text) {
        return label(text, 13, Font.PLAIN, Theme.MUTED);
    }

    public static JButton primary(String text) {
        return new RoundedButton(text, Theme.PRIMARY_LIGHT, Theme.PRIMARY,
                new Color(0x3B2A05), null, 14);
    }

    public static JButton accent(String text) {
        return new RoundedButton(text, new Color(0xFF9A3D), Theme.ACCENT,
                new Color(0x3E2508), null, 14);
    }

    public static JButton secondary(String text) {
        return new RoundedButton(text, Theme.SURFACE,
                Theme.isDark() ? new Color(0x394131) : new Color(0xFFF0C2), Theme.TEXT, Theme.BORDER, 14);
    }

    public static JButton ghost(String text) {
        return new RoundedButton(text, new Color(0, 0, 0, 0),
                Theme.isDark() ? new Color(0x3B351F) : new Color(0xFFF0B5),
                Theme.isDark() ? Theme.PRIMARY_LIGHT : Theme.PRIMARY, null, 12);
    }

    public static JButton danger(String text) {
        return new RoundedButton(text, Theme.DANGER, new Color(0xB91C1C), Color.WHITE, null, 12);
    }

    public static RoundedPanel card() {
        RoundedPanel panel = new RoundedPanel(new BorderLayout(), Theme.SURFACE, Theme.BORDER, 22);
        panel.setGradientEnd(Theme.isDark() ? new Color(0x1D231C) : new Color(0xFFFDF5));
        panel.setElevated(true);
        panel.setBorder(BorderFactory.createEmptyBorder(18, 20, 19, 20));
        return panel;
    }

    public static RoundedPanel softCard(Color fill) {
        RoundedPanel panel = new RoundedPanel(new BorderLayout(), fill, null, 16);
        panel.setGradientEnd(new Color(
                Math.min(255, fill.getRed() + 5),
                Math.min(255, fill.getGreen() + 5),
                Math.min(255, fill.getBlue() + 5)));
        panel.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        return panel;
    }

    public static JTextField textField(int columns) {
        JTextField field = new JTextField(columns) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(getBackground());
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                super.paintComponent(g);
                g.dispose();
            }
        };
        field.setFont(Theme.font(Font.PLAIN, 14));
        field.setForeground(Theme.TEXT);
        field.setCaretColor(Theme.isDark() ? Theme.PRIMARY_LIGHT : Theme.PRIMARY);
        field.setOpaque(false);
        field.setBackground(Theme.FIELD);
        field.setBorder(new RoundedInputBorder(Theme.FIELD, Theme.BORDER, 14, new Insets(9, 12, 9, 12)));
        installFocusRepaint(field);
        field.setPreferredSize(new Dimension(field.getPreferredSize().width, 40));
        return field;
    }

    public static JTextArea textArea(int rows, int columns) {
        JTextArea area = new JTextArea(rows, columns) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(getBackground());
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                super.paintComponent(g);
                g.dispose();
            }
        };
        area.setFont(Theme.font(Font.PLAIN, 14));
        area.setForeground(Theme.TEXT);
        area.setCaretColor(Theme.isDark() ? Theme.PRIMARY_LIGHT : Theme.PRIMARY);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setOpaque(false);
        area.setBackground(Theme.FIELD);
        area.setBorder(new RoundedInputBorder(Theme.FIELD, Theme.BORDER, 14, new Insets(9, 11, 9, 11)));
        installFocusRepaint(area);
        return area;
    }

    public static JScrollPane areaScroll(JTextArea area) {
        JScrollPane scroll = new JScrollPane(area) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.FIELD);
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                super.paintComponent(g);
                g.dispose();
            }
        };
        area.setOpaque(false);
        area.setBorder(BorderFactory.createEmptyBorder(9, 11, 9, 11));
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);
        scroll.getViewport().setBackground(Theme.FIELD);
        scroll.setBorder(new RoundedInputBorder(Theme.FIELD, Theme.BORDER, 14, new Insets(0, 0, 0, 0)));
        installFocusRepaint(scroll);
        scroll.getVerticalScrollBar().setUnitIncrement(14);
        return scroll;
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static JComboBox<String> combo(String... values) {
        JComboBox<String> combo = new JComboBox<String>(values) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(Theme.FIELD);
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                super.paintComponent(g);
                g.dispose();
            }
        };
        // 系统 LAF 的下拉框编辑区经常无视 setBackground；统一用 Basic UI + 自绘暗色渲染器。
        combo.setUI(new javax.swing.plaf.basic.BasicComboBoxUI() {
            @Override
            public void paintCurrentValue(Graphics graphics, java.awt.Rectangle bounds, boolean hasFocus) {
                // Basic UI 在当前值区域可能忽略自绘 renderer；直接按主题色绘制，避免下拉框文字消失。
                Object value = combo.getSelectedItem();
                if (value == null) return;
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(java.awt.RenderingHints.KEY_TEXT_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
                g.setFont(Theme.font(Font.PLAIN, 13));
                g.setColor(combo.isEnabled() ? Theme.TEXT : Theme.FAINT);
                java.awt.FontMetrics fm = g.getFontMetrics();
                int y = bounds.y + (bounds.height - fm.getHeight()) / 2 + fm.getAscent();
                g.drawString(value.toString(), bounds.x + 8, y);
                g.dispose();
            }
        });
        combo.setOpaque(false);
        combo.setBackground(Theme.FIELD);
        combo.setFont(Theme.font(Font.PLAIN, 13));
        combo.setForeground(Theme.TEXT);
        combo.setRenderer(new javax.swing.DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(javax.swing.JList<?> list, Object value, int index,
                                                          boolean selected, boolean focused) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, selected, focused);
                label.setOpaque(index >= 0);
                label.setFont(Theme.font(Font.PLAIN, 13));
                label.setBorder(BorderFactory.createEmptyBorder(5, 8, 5, 8));
                if (selected && index >= 0) {
                    label.setBackground(Theme.isDark() ? new Color(0x4B421F) : new Color(0xFFF0A8));
                    label.setForeground(Theme.TEXT);
                } else {
                    label.setForeground(Theme.TEXT);
                }
                return label;
            }
        });
        combo.setBorder(new RoundedInputBorder(Theme.FIELD, Theme.BORDER, 14, new Insets(5, 8, 5, 8)));
        installFocusRepaint(combo);
        combo.setPreferredSize(new Dimension(combo.getPreferredSize().width + 20, 38));
        return combo;
    }

    public static javax.swing.JPasswordField passwordField(int columns) {
        javax.swing.JPasswordField field = new javax.swing.JPasswordField(columns) {
            @Override
            protected void paintComponent(Graphics graphics) {
                Graphics2D g = (Graphics2D) graphics.create();
                g.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING,
                        java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g.setColor(getBackground());
                g.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, 14, 14);
                super.paintComponent(g);
                g.dispose();
            }
        };
        field.setFont(Theme.font(Font.PLAIN, 14));
        field.setForeground(Theme.TEXT);
        field.setCaretColor(Theme.isDark() ? Theme.PRIMARY_LIGHT : Theme.PRIMARY);
        field.setOpaque(false);
        field.setBackground(Theme.FIELD);
        field.setEchoChar('●');
        field.setBorder(new RoundedInputBorder(Theme.FIELD, Theme.BORDER, 14, new Insets(9, 12, 9, 12)));
        installFocusRepaint(field);
        field.setPreferredSize(new Dimension(field.getPreferredSize().width, 40));
        return field;
    }

    private static void installFocusRepaint(JComponent component) {
        component.addFocusListener(new java.awt.event.FocusAdapter() {
            @Override
            public void focusGained(java.awt.event.FocusEvent e) {
                component.repaint();
            }

            @Override
            public void focusLost(java.awt.event.FocusEvent e) {
                component.repaint();
            }
        });
    }

    public static JComboBox<String> comboWithFirst(String first, java.util.List<String> rest) {
        String[] values = new String[rest.size() + 1];
        values[0] = first;
        for (int i = 0; i < rest.size(); i++) values[i + 1] = rest.get(i);
        return combo(values);
    }

    public static JScrollPane scroll(Component view) {
        JScrollPane scroll = new JScrollPane(view);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.getViewport().setBackground(Theme.SURFACE);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getHorizontalScrollBar().setUnitIncrement(18);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_AS_NEEDED);
        return scroll;
    }

    public static JTable table(Object[] columns, Object[][] rows) {
        DefaultTableModel model = new DefaultTableModel(rows, columns) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        JTable table = new JTable(model);
        styleTable(table);
        return table;
    }

    public static void styleTable(JTable table) {
        table.setFont(Theme.font(Font.PLAIN, 13));
        table.setForeground(Theme.TEXT);
        table.setBackground(Theme.SURFACE);
        table.setSelectionBackground(Theme.isDark() ? new Color(0x51451E) : new Color(0xFFF0A8));
        table.setSelectionForeground(Theme.TEXT);
        table.setRowHeight(40);
        table.setShowVerticalLines(false);
        table.setShowHorizontalLines(true);
        table.setGridColor(Theme.isDark() ? new Color(0x343B2F) : new Color(0xFBF2D8));
        table.setIntercellSpacing(new Dimension(0, 1));
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.setFillsViewportHeight(true);
        JTableHeader header = table.getTableHeader();
        header.setFont(Theme.font(Font.BOLD, 12));
        header.setForeground(Theme.MUTED);
        header.setBackground(Theme.isDark() ? new Color(0x2A3027) : new Color(0xFFFAE9));
        header.setPreferredSize(new Dimension(header.getPreferredSize().width, 42));
        header.setReorderingAllowed(false);
        header.setBorder(BorderFactory.createMatteBorder(0, 0, 1, 0, Theme.BORDER));
        DefaultTableCellRenderer base = new DefaultTableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object value, boolean selected,
                                                           boolean focused, int row, int col) {
                Component c = super.getTableCellRendererComponent(t, value, selected, false, row, col);
                setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 10));
                if (!selected) {
                    c.setBackground(row % 2 == 0 ? Theme.SURFACE : Theme.TABLE_ALT);
                    c.setForeground(Theme.TEXT);
                    String v = value == null ? "" : value.toString();
                    if (v.contains("已完成") || v.contains("在售") || v.contains("已启用") || v.contains("已放款")
                            || v.contains("已送达") || v.equals("有效")) c.setForeground(Theme.SUCCESS);
                    else if (v.contains("取消") || v.contains("下架") || v.contains("禁用") || v.contains("退款")
                            || v.contains("投诉") || v.contains("低于")) c.setForeground(Theme.DANGER);
                    else if (v.contains("托管") || v.contains("交易中") || v.contains("进行中")) c.setForeground(Theme.ACCENT);
                    else if (v.contains("待接单") || v.contains("待仲裁") || v.contains("待处理")) c.setForeground(Theme.BLUE);
                }
                return c;
            }
        };
        for (int i = 0; i < table.getColumnCount(); i++) {
            table.getColumnModel().getColumn(i).setCellRenderer(base);
        }
    }

    public static JPanel pageHeader(String title, String subtitle) {
        JPanel panel = new JPanel(new BorderLayout());
        panel.setOpaque(false);
        JPanel text = new JPanel();
        text.setOpaque(false);
        text.setLayout(new javax.swing.BoxLayout(text, javax.swing.BoxLayout.Y_AXIS));
        text.add(title(title));
        text.add(javax.swing.Box.createVerticalStrut(5));
        text.add(subtitle(subtitle));
        panel.add(text, BorderLayout.WEST);
        return panel;
    }

    public static RoundedPanel statCard(String title, String value, String hint, Color accent) {
        RoundedPanel card = card();
        card.setLayout(new BorderLayout(12, 0));
        RoundedPanel icon = new RoundedPanel(new BorderLayout(), new Color(accent.getRed(), accent.getGreen(), accent.getBlue(), 24),
                null, 14);
        icon.setPreferredSize(new Dimension(46, 46));
        JLabel dot = label("●", 18, Font.BOLD, accent);
        dot.setHorizontalAlignment(SwingConstants.CENTER);
        icon.add(dot, BorderLayout.CENTER);
        card.add(icon, BorderLayout.WEST);
        JPanel texts = new JPanel();
        texts.setOpaque(false);
        texts.setLayout(new javax.swing.BoxLayout(texts, javax.swing.BoxLayout.Y_AXIS));
        texts.add(label(title, 12, Font.PLAIN, Theme.MUTED));
        texts.add(javax.swing.Box.createVerticalStrut(3));
        texts.add(label(value, 24, Font.BOLD, Theme.TEXT));
        texts.add(javax.swing.Box.createVerticalStrut(1));
        texts.add(label(hint, 11, Font.PLAIN, Theme.FAINT));
        card.add(texts, BorderLayout.CENTER);
        return card;
    }

    public static void info(Component parent, String message) {
        JOptionPane.showMessageDialog(parent, message, "校易帮", JOptionPane.INFORMATION_MESSAGE);
    }

    public static void error(Component parent, Throwable error) {
        String message;
        Throwable root = error;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        if (error instanceof BusinessException || error instanceof SecurityException) {
            message = error.getMessage();
        } else if (error instanceof DataAccessException) {
            message = error.getMessage();
            if (root instanceof SQLException) {
                String state = ((SQLException) root).getSQLState();
                if ("23000".equals(state)) message = "数据已存在或仍被其他记录引用，操作未完成";
                else if ("40001".equals(state) || "HY000".equals(state) && root.getMessage() != null
                        && root.getMessage().contains("Deadlock")) message = "并发操作冲突，请刷新后重试";
            }
        } else {
            message = "操作失败：" + (root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage());
        }
        JOptionPane.showMessageDialog(parent, message, "提示", JOptionPane.WARNING_MESSAGE);
    }

    public static boolean confirm(Component parent, String message) {
        return JOptionPane.showConfirmDialog(parent, message, "请确认", JOptionPane.YES_NO_OPTION,
                JOptionPane.QUESTION_MESSAGE) == JOptionPane.YES_OPTION;
    }

    public static String input(Component parent, String message) {
        return JOptionPane.showInputDialog(parent, message, "校易帮", JOptionPane.PLAIN_MESSAGE);
    }

    public static String money(BigDecimal value) {
        if (value == null) return "¥0.00";
        return "¥" + value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    public static String time(LocalDateTime value) {
        return value == null ? "—" : value.format(TIME);
    }

    public static String text(Object value) {
        return value == null ? "" : value.toString();
    }

    public static JPanel formRow(String labelText, JComponent field) {
        JPanel row = new JPanel(new BorderLayout(12, 0));
        row.setOpaque(false);
        JLabel label = label(labelText, 13, Font.BOLD, Theme.TEXT);
        label.setPreferredSize(new Dimension(92, 38));
        row.add(label, BorderLayout.WEST);
        row.add(field, BorderLayout.CENTER);
        return row;
    }

    public static JPanel comboWrap(String labelText, JComboBox<String> combo) {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new javax.swing.BoxLayout(panel, javax.swing.BoxLayout.Y_AXIS));
        panel.add(label(labelText, 13, Font.BOLD, Theme.TEXT));
        panel.add(javax.swing.Box.createVerticalStrut(7));
        combo.setAlignmentX(Component.LEFT_ALIGNMENT);
        combo.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        panel.add(combo);
        return panel;
    }

    public static String escapeHtml(String value) {
        if (value == null) return "";
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("\n", "<br>");
    }

    public static JPanel flowRight(Component... components) {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        panel.setOpaque(false);
        for (Component component : components) panel.add(component);
        return panel;
    }
}
