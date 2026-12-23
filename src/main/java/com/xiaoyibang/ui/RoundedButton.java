package com.xiaoyibang.ui;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.Timer;

public class RoundedButton extends JButton {
    private Color normal;
    private Color hover;
    private Color borderColor;
    private final int radius;
    private boolean hovering;
    private boolean pressed;
    private double hoverSpring;
    private double hoverVelocity;
    private double pressSpring;
    private final Timer springTimer;

    public RoundedButton(String text, Color normal, Color hover, Color foreground, Color borderColor, int radius) {
        super(text);
        this.normal = normal;
        this.hover = hover;
        this.borderColor = borderColor;
        this.radius = radius;
        setForeground(foreground);
        setFont(Theme.font(java.awt.Font.BOLD, 13));
        setBorder(BorderFactory.createEmptyBorder(9, 16, 9, 16));
        setContentAreaFilled(false);
        setFocusPainted(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setOpaque(false);
        springTimer = new Timer(16, e -> tickSpring());
        springTimer.setCoalesce(true);
        addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                hovering = isEnabled();
                startSpring();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hovering = false;
                pressed = false;
                startSpring();
            }

            @Override
            public void mousePressed(MouseEvent e) {
                if (!isEnabled() || !javax.swing.SwingUtilities.isLeftMouseButton(e)) return;
                pressed = true;
                startSpring();
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                pressed = false;
                hovering = contains(e.getPoint()) && isEnabled();
                startSpring();
            }
        });
    }

    public void setColors(Color normal, Color hover) {
        this.normal = normal;
        this.hover = hover;
        repaint();
    }

    private void startSpring() {
        if (!springTimer.isRunning()) springTimer.start();
    }

    /** 临界阻尼附近的弹簧参数：进入时轻微过冲，离开时柔和回落。 */
    private void tickSpring() {
        double target = hovering && isEnabled() ? 1.0 : 0.0;
        hoverVelocity += (target - hoverSpring) * 0.27;
        hoverVelocity *= 0.72;
        hoverSpring += hoverVelocity;
        double pressTarget = pressed && isEnabled() ? 1.0 : 0.0;
        pressSpring += (pressTarget - pressSpring) * 0.34;
        if (Math.abs(target - hoverSpring) < 0.002 && Math.abs(hoverVelocity) < 0.002
                && Math.abs(pressTarget - pressSpring) < 0.003) {
            hoverSpring = target;
            hoverVelocity = 0;
            pressSpring = pressTarget;
            springTimer.stop();
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D background = (Graphics2D) g.create();
        background.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Color color = !isEnabled() ? new Color(0xCBD5E1) : (getModel().isRollover() || getModel().isPressed() ? hover : normal);
        boolean visible = color.getAlpha() > 0;
        int width = getWidth();
        int height = getHeight();
        // 只允许按下时轻微内收（<=1.0），悬停不放大背景，永远不越过组件边界。
        double pressScale = 1.0 - 0.018 * Math.max(0, Math.min(1.0, pressSpring));
        background.translate(width / 2.0, height / 2.0);
        background.scale(pressScale, pressScale);
        background.translate(-width / 2.0, -height / 2.0);
        if (visible) {
            // 阴影通过透明度与很短的偏移体现回弹，位移仍保留在自身边界内。
            double lift = Math.max(0, Math.min(1.08, hoverSpring));
            int shadowAlpha = (int) (16 + 20 * lift);
            background.setColor(new Color(83, 62, 10, shadowAlpha));
            background.fillRoundRect(2, 3 + (int) Math.round(1.0 * lift), width - 4, height - 4, radius, radius);
            Color top = blend(color, Color.WHITE, 0.11 + 0.05 * lift);
            Color bottom = blend(color, Color.BLACK, 0.05);
            background.setPaint(new GradientPaint(0, 0, top, 0, height, bottom));
            background.fillRoundRect(0, 0, width - 1, height - 3, radius, radius);
        }
        if (borderColor != null && isEnabled()) {
            background.setColor(borderColor);
            background.drawRoundRect(0, 0, width - 1, height - 3, radius, radius);
        }
        background.dispose();

        // 文字的“Q 弹”只在固定背景内做约 1px 的上下回弹，并裁剪到按钮内部。
        double bounce = Math.max(-0.25, Math.min(1.1, hoverSpring));
        double textOffset = -0.85 * bounce + 1.05 * Math.max(0, pressSpring);
        Graphics2D content = (Graphics2D) g.create();
        content.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        content.setClip(0, 0, width, height);
        content.translate(0, textOffset);
        super.paintComponent(content);
        content.dispose();
    }

    private static Color blend(Color a, Color b, double amount) {
        return new Color(
                (int) Math.round(a.getRed() + (b.getRed() - a.getRed()) * amount),
                (int) Math.round(a.getGreen() + (b.getGreen() - a.getGreen()) * amount),
                (int) Math.round(a.getBlue() + (b.getBlue() - a.getBlue()) * amount),
                a.getAlpha());
    }
}
