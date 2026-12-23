package com.xiaoyibang.ui;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.InputStream;

/**
 * 组织品牌署名：左侧 Logo 与右侧 “Powered by / Sendyun” 双行文字。
 * Logo 顶边与 Powered 的 P 字顶端对齐，Powered by 以较小字号置于 Sendyun 上方。
 */
final class SendyunBranding extends JComponent {
    private static final Color LOGO_COLOR = new Color(255, 247, 222);
    private static final Color POWERED_COLOR = new Color(235, 228, 196, 205);
    private static final Color BRAND_COLOR = new Color(255, 248, 222);
    private static final int LOGO_HEIGHT = 34;
    private final BufferedImage mark = loadMark();

    SendyunBranding() {
        setOpaque(false);
        setPreferredSize(new Dimension(158, 36));
        setMaximumSize(new Dimension(170, 36));
        setMinimumSize(new Dimension(130, 36));
    }

    /**
     * 原图是白底黑色标志。这里按每个像素的暗部覆盖率提取标志轮廓，裁掉外围留白并着色为暖白，
     * 从而在深色海景上保持原 Logo 形状且不出现白色矩形背景；原始资源文件保持不改动。
     */
    private static BufferedImage loadMark() {
        try (InputStream in = SendyunBranding.class.getResourceAsStream("/brand/sendyun-logo.png")) {
            if (in == null) return null;
            BufferedImage raw = ImageIO.read(in);
            if (raw == null) return null;
            int minX = raw.getWidth(), minY = raw.getHeight(), maxX = -1, maxY = -1;
            for (int y = 0; y < raw.getHeight(); y++) {
                for (int x = 0; x < raw.getWidth(); x++) {
                    int argb = raw.getRGB(x, y);
                    int r = (argb >>> 16) & 0xFF, g = (argb >>> 8) & 0xFF, b = argb & 0xFF;
                    int coverage = 255 - Math.max(r, Math.max(g, b));
                    if (coverage > 12) {
                        minX = Math.min(minX, x); minY = Math.min(minY, y);
                        maxX = Math.max(maxX, x); maxY = Math.max(maxY, y);
                    }
                }
            }
            if (maxX < minX) return null;
            int pad = 3;
            minX = Math.max(0, minX - pad); minY = Math.max(0, minY - pad);
            maxX = Math.min(raw.getWidth() - 1, maxX + pad); maxY = Math.min(raw.getHeight() - 1, maxY + pad);
            int cw = maxX - minX + 1, ch = maxY - minY + 1;
            BufferedImage tinted = new BufferedImage(cw, ch, BufferedImage.TYPE_INT_ARGB);
            for (int y = 0; y < ch; y++) {
                for (int x = 0; x < cw; x++) {
                    int argb = raw.getRGB(minX + x, minY + y);
                    int r = (argb >>> 16) & 0xFF, g = (argb >>> 8) & 0xFF, b = argb & 0xFF;
                    int sourceAlpha = argb >>> 24;
                    int coverage = 255 - Math.max(r, Math.max(g, b));
                    int alpha = Math.min(255, coverage * sourceAlpha / 255);
                    tinted.setRGB(x, y, (alpha << 24) | (LOGO_COLOR.getRed() << 16)
                            | (LOGO_COLOR.getGreen() << 8) | LOGO_COLOR.getBlue());
                }
            }
            return tinted;
        } catch (Exception ignored) {
            return null;
        }
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);

        int logoW = 0;
        if (mark != null) {
            logoW = (int) Math.round(LOGO_HEIGHT * mark.getWidth() / (double) mark.getHeight());
            // Logo 顶边 y=0，与右侧 Powered 的 P 字顶部对齐。
            g.drawImage(mark, 0, 0, logoW, LOGO_HEIGHT, null);
        }
        int textX = logoW + (logoW == 0 ? 0 : 8);
        g.setFont(Theme.font(Font.PLAIN, 10));
        g.setColor(POWERED_COLOR);
        FontMetrics poweredMetrics = g.getFontMetrics();
        int poweredBaseline = poweredMetrics.getAscent();
        g.drawString("Powered by", textX, poweredBaseline);

        g.setFont(Theme.font(Font.BOLD, 18));
        g.setColor(BRAND_COLOR);
        FontMetrics brandMetrics = g.getFontMetrics();
        int brandBaseline = poweredBaseline + poweredMetrics.getDescent() + 1 + brandMetrics.getAscent();
        g.drawString("Sendyun", textX, brandBaseline);
        g.dispose();
    }
}
