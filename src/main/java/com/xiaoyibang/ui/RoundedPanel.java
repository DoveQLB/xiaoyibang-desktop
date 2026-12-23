package com.xiaoyibang.ui;

import javax.swing.JPanel;
import java.awt.Color;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;

public class RoundedPanel extends JPanel {
    private Color fill;
    private Color border;
    private Color gradientEnd;
    private boolean elevated;
    private final int radius;

    public RoundedPanel(LayoutManager layout, Color fill, Color border, int radius) {
        super(layout);
        this.fill = fill;
        this.border = border;
        this.gradientEnd = fill;
        this.radius = radius;
        setOpaque(false);
    }

    public void setFill(Color fill) {
        this.fill = fill;
        if (gradientEnd == null) gradientEnd = fill;
        repaint();
    }

    public void setBorderColor(Color border) {
        this.border = border;
        repaint();
    }

    /** 让纯色卡片带有非常轻的纵向渐变，提升模块的渲染层次。 */
    public void setGradientEnd(Color gradientEnd) {
        this.gradientEnd = gradientEnd;
        repaint();
    }

    /** 为内容卡片启用柔和悬浮阴影；小型徽标、输入容器可保持关闭。 */
    public void setElevated(boolean elevated) {
        this.elevated = elevated;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int width = getWidth();
        int height = getHeight();
        if (elevated && fill != null && fill.getAlpha() > 0) {
            // 不依赖大范围模糊的轻量悬浮阴影，滚动与缩放时依然流畅。
            g2.setColor(new Color(83, 62, 10, 8));
            g2.fillRoundRect(2, 4, width - 4, height - 4, radius + 2, radius + 2);
            g2.setColor(new Color(83, 62, 10, 11));
            g2.fillRoundRect(1, 2, width - 2, height - 4, radius + 1, radius + 1);
        }
        if (fill != null) {
            int bodyHeight = elevated ? height - 4 : height - 1;
            Color end = gradientEnd == null ? fill : gradientEnd;
            if (fill.getAlpha() > 0 && (fill.getRGB() != end.getRGB())) {
                g2.setPaint(new java.awt.GradientPaint(0, 0, fill, 0, bodyHeight, end));
            } else {
                g2.setColor(fill);
            }
            g2.fillRoundRect(0, 0, width - 1, bodyHeight, radius, radius);
        }
        if (border != null) {
            g2.setColor(border);
            g2.drawRoundRect(0, 0, width - 1, elevated ? height - 5 : height - 1, radius, radius);
        }
        g2.dispose();
        super.paintComponent(g);
    }
}
