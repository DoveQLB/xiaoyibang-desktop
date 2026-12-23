package com.xiaoyibang.ui;

import javax.swing.border.AbstractBorder;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.RenderingHints;

/** 所有输入控件的统一圆角矩形边框，聚焦时以主题金色高亮。 */
final class RoundedInputBorder extends AbstractBorder {
    private final Color fill;
    private final Color border;
    private final int radius;
    private final Insets insets;

    RoundedInputBorder(Color fill, Color border, int radius, Insets insets) {
        this.fill = fill;
        this.border = border;
        this.radius = radius;
        this.insets = insets;
    }

    @Override
    public Insets getBorderInsets(Component c) {
        return new Insets(insets.top, insets.left, insets.bottom, insets.right);
    }

    @Override
    public Insets getBorderInsets(Component c, Insets dest) {
        dest.set(insets.top, insets.left, insets.bottom, insets.right);
        return dest;
    }

    @Override
    public void paintBorder(Component c, Graphics graphics, int x, int y, int width, int height) {
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        // 只画描边。背景必须由控件在文字之前绘制，否则会覆盖已输入内容。
        boolean focused = c.isFocusOwner();
        g.setColor(focused ? Theme.PRIMARY_LIGHT : border);
        g.setStroke(new BasicStroke(focused ? 2.0f : 1.0f));
        float inset = focused ? 1.0f : 0.5f;
        g.drawRoundRect(x + (int) inset, y + (int) inset,
                width - 1 - (int) (inset * 2), height - 1 - (int) (inset * 2), radius, radius);
        g.dispose();
    }
}
