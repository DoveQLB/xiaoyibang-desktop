package com.xiaoyibang.ui;

import javax.swing.JComponent;
import javax.swing.Timer;
import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Point2D;
import java.awt.geom.RoundRectangle2D;

/**
 * 登录页品牌展示动画。
 *
 * <p>完整循环：三条特色逐条弹出，并以打字光标效果显现文字；三条全部出现后一起完整停留；
 * 随后特色区淡出，Sendyun 组织品牌页单独居中淡入、停留并淡出，最后进入下一轮。
 * 每个元素都有独立的充足安全边距，只对徽章做很小幅度的内部缩放，不对文字缩放或越界平移。</p>
 */
final class FeatureCarousel extends JComponent {
    private static final int ROW_HEIGHT = 54;
    private static final int ROW_GAP = 16;
    private static final int ROW_STRIDE = ROW_HEIGHT + ROW_GAP;
    private static final int CONTENT_HEIGHT = 204;
    private static final int CONTENT_WIDTH = 460;

    private static final int ROW_DURATION = 2300;
    private static final int ROW_APPEAR = 380;
    private static final int TYPE_DELAY = 180;
    private static final int[] ROW_STARTS = {0, 2050, 4100};
    private static final int FEATURES_COMPLETE = ROW_STARTS[2] + ROW_DURATION; // 6400
    private static final int FEATURES_TOGETHER_END = 8500;
    private static final int FEATURES_FADE_END = 9150;
    private static final int BRAND_IN_START = 9500;
    private static final int BRAND_IN_END = 10200;
    private static final int BRAND_OUT_START = 12500;
    private static final int BRAND_OUT_END = 13150;
    private static final int CYCLE_MILLIS = 14000;

    private static final String[] BADGES = {"01", "02", "03"};
    private static final String[] TITLES = {"实名信用", "担保记账", "协同流转"};
    private static final String[] DETAILS = {
            "实名认证，对外昵称保护隐私",
            "冻结、放款、退款三态互斥",
            "闲置交易与代取任务一屏完成"
    };

    private final Timer timer;
    private final SendyunBranding branding = new SendyunBranding();
    private long startedAt;

    FeatureCarousel() {
        setOpaque(false);
        setPreferredSize(new Dimension(CONTENT_WIDTH, CONTENT_HEIGHT));
        setMinimumSize(new Dimension(300, CONTENT_HEIGHT));
        setMaximumSize(new Dimension(CONTENT_WIDTH, CONTENT_HEIGHT));
        timer = new Timer(31, e -> {
            if (isShowing()) repaint();
        });
        timer.setCoalesce(true);
    }

    @Override
    public void addNotify() {
        super.addNotify();
        startedAt = System.currentTimeMillis();
        if (!timer.isRunning()) timer.start();
    }

    @Override
    public void removeNotify() {
        timer.stop();
        super.removeNotify();
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        if (startedAt == 0) startedAt = System.currentTimeMillis();
        long elapsed = Math.floorMod(System.currentTimeMillis() - startedAt, CYCLE_MILLIS);
        int width = Math.max(300, getWidth());
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.setClip(0, 0, getWidth(), getHeight());

        if (elapsed < FEATURES_FADE_END) {
            double groupAlpha = elapsed < FEATURES_TOGETHER_END ? 1.0
                    : 1.0 - smooth((elapsed - FEATURES_TOGETHER_END)
                    / (double) (FEATURES_FADE_END - FEATURES_TOGETHER_END));
            for (int i = 0; i < BADGES.length; i++) paintFeature(g, i, width, i * ROW_STRIDE, elapsed, groupAlpha);
        } else if (elapsed >= BRAND_IN_START && elapsed < BRAND_OUT_END) {
            paintBrandPage(g, width, Math.max(CONTENT_HEIGHT, getHeight()), elapsed);
        }
        g.dispose();
    }

    private void paintFeature(Graphics2D g, int index, int width, int rowY, long elapsed, double groupAlpha) {
        long local = elapsed - ROW_STARTS[index];
        if (local < 0) return;

        double appear = clamp(local / (double) ROW_APPEAR);
        double appearSmooth = smooth(appear);
        double popScale = backOut(appear);
        double alpha = groupAlpha * Math.min(1.0, appear / 0.62);
        if (alpha <= 0.002) return;

        boolean complete = local >= ROW_DURATION;
        boolean allTogether = elapsed >= FEATURES_COMPLETE;
        double focus = complete ? (allTogether ? 1.0 : 0.78) : 1.0;
        double pulse = 0.5 + 0.5 * Math.sin(local * 0.0034);

        // 仅做纵向 8px 的安全弹出位移；第三行底部预留了 10px 空白，所以不会触及组件下边界。
        Graphics2D row = (Graphics2D) g.create();
        row.setComposite(AlphaComposite.SrcOver.derive((float) clamp(alpha)));
        row.translate(0, (1.0 - appearSmooth) * 8.0);
        paintFeatureRow(row, index, width, rowY, local, complete, focus, pulse, popScale);
        row.dispose();
    }

    private void paintFeatureRow(Graphics2D g, int index, int width, int y, long local,
                                 boolean complete, double focus, double pulse, double popScale) {
        double easedFocus = smooth(focus);
        // 聚光底板严格位于当前行的 [y+1, y+ROW_HEIGHT-1] 内，绝不侵入相邻行。
        if (easedFocus > 0.01) {
            RoundRectangle2D plate = new RoundRectangle2D.Double(1.5, y + 1.0, Math.max(20, width - 4.0),
                    ROW_HEIGHT - 2.0, 17, 17);
            int topAlpha = (int) Math.min(105, (34 + 62 * easedFocus + (complete ? 5 * pulse : 0)) * easedFocus);
            int bottomAlpha = (int) Math.min(50, (10 + 29 * easedFocus) * easedFocus);
            g.setPaint(new GradientPaint(0, y + 1, new Color(255, 225, 140, topAlpha),
                    width, y + ROW_HEIGHT, new Color(255, 181, 83, bottomAlpha)));
            g.fill(plate);
            g.setStroke(new BasicStroke(1.15f));
            g.setColor(new Color(255, 231, 155, (int) Math.min(150, 28 + 92 * easedFocus)));
            g.draw(plate);
        }

        // 水平只移动 7px；起始位置保留 4px 安全边距，徽章和文字均不会越出组件。
        double xShift = -7.0 * (1.0 - easedFocus);
        double badgeX = 10.0 + xShift;
        double badgeY = y + 10.5;
        double badgeW = 38.0, badgeH = 32.0;
        // 徽章仅做小幅内部缩放，中心固定在行内；最大尺寸不足 44px，远小于行高 54px。
        double badgeScale = (0.80 + 0.20 * popScale) * (1.0 + 0.045 * easedFocus + 0.012 * easedFocus * pulse);
        Graphics2D badge = (Graphics2D) g.create();
        badge.translate(badgeX + badgeW / 2.0, badgeY + badgeH / 2.0);
        badge.scale(badgeScale, badgeScale);
        badge.translate(-(badgeX + badgeW / 2.0), -(badgeY + badgeH / 2.0));
        Color badgeTop = blend(new Color(0xD8C982), new Color(0xFFE77C), easedFocus);
        Color badgeBottom = blend(new Color(0xBBA451), new Color(0xFFC13D), easedFocus);
        badge.setPaint(new GradientPaint((float) badgeX, (float) badgeY, badgeTop,
                (float) badgeX, (float) (badgeY + badgeH), badgeBottom));
        badge.fill(new RoundRectangle2D.Double(badgeX, badgeY, badgeW, badgeH, 8, 8));
        badge.setColor(blend(new Color(0x51471D), new Color(0x302407), easedFocus));
        badge.setFont(Theme.font(Font.BOLD, 12));
        FontMetrics badgeMetrics = badge.getFontMetrics();
        String badgeText = BADGES[index];
        badge.drawString(badgeText, (float) (badgeX + (badgeW - badgeMetrics.stringWidth(badgeText)) / 2.0),
                (float) (badgeY + (badgeH + badgeMetrics.getAscent() - badgeMetrics.getDescent()) / 2.0 - 0.5));
        badge.dispose();

        float tx = (float) (62.0 + xShift);
        int titleLength = TITLES[index].length();
        int detailLength = DETAILS[index].length();
        int totalChars = titleLength + detailLength;
        double typeProgress = complete ? 1.0 : clamp((local - TYPE_DELAY)
                / (double) (ROW_DURATION - TYPE_DELAY - 120));
        int typed = (int) Math.floor(typeProgress * totalChars);
        if (typeProgress >= 1.0) typed = totalChars;
        int shownTitle = Math.min(titleLength, typed);
        int shownDetail = Math.max(0, Math.min(detailLength, typed - titleLength));
        String titleText = TITLES[index].substring(0, shownTitle);
        String detailText = DETAILS[index].substring(0, shownDetail);

        g.setFont(Theme.font(Font.BOLD, 15));
        g.setColor(blend(new Color(224, 223, 194), new Color(255, 253, 238), easedFocus));
        g.drawString(titleText, tx, y + 22.0f);
        FontMetrics titleMetrics = g.getFontMetrics();

        g.setFont(Theme.font(Font.PLAIN, 12));
        g.setColor(blend(new Color(196, 202, 158), new Color(255, 242, 190), easedFocus));
        g.drawString(detailText, tx, y + 42.0f);
        FontMetrics detailMetrics = g.getFontMetrics();

        // 打字光标：标题阶段位于标题末尾，随后转到说明行末尾；柔和明灭而不闪烁抢眼。
        if (!complete && local >= TYPE_DELAY) {
            boolean titleStage = shownDetail == 0;
            float cursorX = titleStage ? tx + titleMetrics.stringWidth(titleText) + 2.2f
                    : tx + detailMetrics.stringWidth(detailText) + 2.2f;
            float cursorTop = titleStage ? y + 8.0f : y + 29.0f;
            float cursorHeight = titleStage ? 17.0f : 15.0f;
            boolean visible = (local % 560) < 390;
            if (visible) {
                g.setColor(new Color(255, 224, 118, 235));
                g.fill(new RoundRectangle2D.Double(cursorX, cursorTop, 1.8, cursorHeight, 1.8, 1.8));
            }
        } else if (!complete && local < TYPE_DELAY) {
            boolean visible = (local % 560) < 390;
            if (visible) {
                g.setColor(new Color(255, 224, 118, 225));
                g.fill(new RoundRectangle2D.Double(tx + 1, y + 8.0, 1.8, 17.0, 1.8, 1.8));
            }
        }

        if (complete) {
            int dotAlpha = (int) Math.min(200, (155 + 35 * pulse) * easedFocus);
            g.setColor(new Color(255, 223, 108, dotAlpha));
            double dotSize = 4.6 + 0.8 * pulse * easedFocus;
            g.fill(new Ellipse2D.Double(tx + titleMetrics.stringWidth(TITLES[index]) + 8, y + 14.5, dotSize, dotSize));
        }
    }

    private void paintBrandPage(Graphics2D g, int width, int height, long elapsed) {
        double alpha;
        double scale;
        if (elapsed < BRAND_IN_END) {
            double t = clamp((elapsed - BRAND_IN_START) / (double) (BRAND_IN_END - BRAND_IN_START));
            alpha = smooth(t);
            scale = 0.84 + 0.16 * backOut(t);
        } else if (elapsed < BRAND_OUT_START) {
            alpha = 1.0;
            scale = 1.0 + 0.012 * Math.sin((elapsed - BRAND_IN_END) * 0.0028);
        } else {
            double t = smooth((elapsed - BRAND_OUT_START) / (double) (BRAND_OUT_END - BRAND_OUT_START));
            alpha = 1.0 - t;
            scale = 1.0 - 0.055 * t;
        }
        if (alpha <= 0.002) return;
        double centerX = width / 2.0;
        double centerY = height / 2.0;
        double glowRadius = 118.0 * scale;
        float[] fractions = {0f, 0.55f, 1f};
        Color[] colors = {
                new Color(255, 224, 139, (int) (54 * alpha)),
                new Color(255, 206, 115, (int) (22 * alpha)),
                new Color(255, 190, 92, 0)
        };
        g.setPaint(new RadialGradientPaint(new Point2D.Float((float) centerX, (float) centerY), (float) glowRadius,
                fractions, colors, java.awt.MultipleGradientPaint.CycleMethod.NO_CYCLE));
        g.fill(new Ellipse2D.Double(centerX - glowRadius, centerY - glowRadius * 0.46,
                glowRadius * 2, glowRadius * 0.92));

        Dimension preferred = branding.getPreferredSize();
        branding.setSize(preferred);
        Graphics2D brandView = (Graphics2D) g.create();
        brandView.setComposite(AlphaComposite.SrcOver.derive((float) clamp(alpha)));
        brandView.translate(centerX - preferred.width * 1.36 * scale / 2.0,
                centerY - preferred.height * 1.36 * scale / 2.0);
        brandView.scale(1.36 * scale, 1.36 * scale);
        branding.paint(brandView);
        brandView.dispose();
    }

    private static double clamp(double value) {
        return Math.max(0.0, Math.min(1.0, value));
    }

    private static double smooth(double value) {
        double t = clamp(value);
        return t * t * (3.0 - 2.0 * t);
    }

    /** 轻微过冲的弹出缓动，最终严格回到 1.0，避免徽章长期超出安全区。 */
    private static double backOut(double value) {
        double t = clamp(value) - 1.0;
        double c1 = 0.75;
        double c3 = c1 + 1.0;
        return 1.0 + c3 * t * t * t + c1 * t * t;
    }

    private static Color blend(Color from, Color to, double amount) {
        double t = clamp(amount);
        return new Color(
                (int) Math.round(from.getRed() + (to.getRed() - from.getRed()) * t),
                (int) Math.round(from.getGreen() + (to.getGreen() - from.getGreen()) * t),
                (int) Math.round(from.getBlue() + (to.getBlue() - from.getBlue()) * t),
                (int) Math.round(from.getAlpha() + (to.getAlpha() - from.getAlpha()) * t)
        );
    }
}
