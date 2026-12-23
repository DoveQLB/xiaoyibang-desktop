package com.xiaoyibang.ui;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.Consumer;

/** 顶栏暗色模式开关：太阳/月亮图标，滑块带短弹簧动画。 */
final class ThemeToggle extends JComponent {
    private final Consumer<Boolean> onChange;
    private boolean selected;
    private double position;
    private double velocity;
    private final Timer timer;

    ThemeToggle(boolean selected, Consumer<Boolean> onChange) {
        this.selected = selected;
        this.position = selected ? 1 : 0;
        this.onChange = onChange;
        setPreferredSize(new Dimension(58, 32));
        setMinimumSize(new Dimension(58, 32));
        setMaximumSize(new Dimension(58, 32));
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(selected ? "切换为亮色模式" : "切换为暗色模式");
        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (!javax.swing.SwingUtilities.isLeftMouseButton(e)) return;
                ThemeToggle.this.selected = !ThemeToggle.this.selected;
                setToolTipText(ThemeToggle.this.selected ? "切换为亮色模式" : "切换为暗色模式");
                if (!timer.isRunning()) timer.start();
                onChange.accept(ThemeToggle.this.selected);
            }
        });
    }

    private void tick() {
        double target = selected ? 1 : 0;
        velocity += (target - position) * 0.3;
        velocity *= 0.68;
        position += velocity;
        if (Math.abs(target - position) < 0.002 && Math.abs(velocity) < 0.002) {
            position = target;
            velocity = 0;
            timer.stop();
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int w = getWidth(), h = getHeight();
        Color track = selected ? new Color(0x355C35) : new Color(0xFFE39A);
        g2.setColor(new Color(70, 55, 15, 22));
        g2.fillRoundRect(1, 3, w - 2, h - 3, h, h);
        g2.setColor(track);
        g2.fillRoundRect(0, 1, w - 1, h - 4, h - 4, h - 4);
        g2.setColor(selected ? new Color(0x79A85A) : new Color(0xD9A621));
        g2.drawRoundRect(0, 1, w - 1, h - 4, h - 4, h - 4);

        int knob = h - 10;
        int x = 5 + (int) Math.round((w - knob - 10) * position);
        int y = 4;
        g2.setColor(new Color(70, 50, 8, 28));
        g2.fillOval(x + 1, y + 2, knob, knob);
        g2.setColor(new Color(0xFFF3B0));
        g2.fillOval(x, y, knob, knob);
        g2.setColor(new Color(0x49350A));
        if (!selected) {
            // 太阳
            int cx = x + knob / 2, cy = y + knob / 2;
            g2.fillOval(cx - 5, cy - 5, 10, 10);
            g2.setStroke(new java.awt.BasicStroke(2f, java.awt.BasicStroke.CAP_ROUND, java.awt.BasicStroke.JOIN_ROUND));
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                g2.drawLine(cx + (int) Math.round(Math.cos(a) * 8), cy + (int) Math.round(Math.sin(a) * 8),
                        cx + (int) Math.round(Math.cos(a) * 10.5), cy + (int) Math.round(Math.sin(a) * 10.5));
            }
        } else {
            // 月牙：用重叠圆形成，不依赖字体中的特殊符号。
            g2.fillOval(x + 7, y + 6, 15, 15);
            g2.setColor(new Color(0xFFF3B0));
            g2.fillOval(x + 12, y + 4, 14, 14);
        }
        g2.dispose();
    }
}
