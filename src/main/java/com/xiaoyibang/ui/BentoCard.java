package com.xiaoyibang.ui;

import javax.swing.Timer;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/** Bento 仪表盘可交互圆角块：悬停轻抬并带一次柔和过冲，点击时回弹。 */
final class BentoCard extends RoundedPanel {
    private final Runnable action;
    private boolean hovering;
    private boolean pressed;
    private double spring;
    private double velocity;
    private double press;
    private final Timer timer;

    BentoCard(Color fill, Color gradientEnd, Color border, int radius, Runnable action) {
        super(new java.awt.BorderLayout(), fill, border, radius);
        this.action = action;
        setGradientEnd(gradientEnd);
        setElevated(fill.getAlpha() > 0);
        timer = new Timer(16, e -> tick());
        timer.setCoalesce(true);
        setCursor(Cursor.getPredefinedCursor(action == null ? Cursor.DEFAULT_CURSOR : Cursor.HAND_CURSOR));
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovering = true;
                start();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovering = false;
                pressed = false;
                start();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (action == null || !javax.swing.SwingUtilities.isLeftMouseButton(e)) return;
                pressed = true;
                start();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                boolean click = pressed && contains(e.getPoint());
                pressed = false;
                hovering = contains(e.getPoint());
                start();
                if (click) action.run();
            }
        });
    }

    private void start() {
        if (!timer.isRunning()) timer.start();
    }

    private void tick() {
        double target = hovering ? 1.0 : 0.0;
        velocity += (target - spring) * 0.25;
        velocity *= 0.72;
        spring += velocity;
        press += ((pressed ? 1.0 : 0.0) - press) * 0.36;
        if (Math.abs(target - spring) < 0.002 && Math.abs(velocity) < 0.002 && Math.abs(press) < 0.002) {
            spring = target;
            velocity = 0;
            if (!pressed) press = 0;
            timer.stop();
        }
        repaint();
    }

    @Override
    public void paint(Graphics g) {
        // 外框、阴影与圆角尺寸保持固定，绝不参与缩放或越界平移，避免相邻模块穿模。
        Graphics2D frame = (Graphics2D) g.create();
        frame.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        super.paintComponent(frame);
        super.paintBorder(frame);
        frame.dispose();

        // 仅内部内容做弹簧回弹：悬停轻微上提，按下内收，离开时自然回落。
        // 过渡位移最大约 2px，且严格裁剪在原卡片内部。
        double rise = Math.max(-0.28, Math.min(1.12, spring));
        double offset = -2.0 * rise + 1.15 * press;
        Graphics2D content = (Graphics2D) g.create();
        content.setClip(0, 0, getWidth(), getHeight());
        content.translate(0, offset);
        super.paintChildren(content);
        content.dispose();
    }
}
