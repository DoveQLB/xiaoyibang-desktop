package com.xiaoyibang.ui;

import javax.swing.JPanel;
import javax.swing.Timer;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.GradientPaint;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Path2D;
import java.awt.geom.QuadCurve2D;

/**
 * 登录页循环海滩海景动画。
 *
 * <p>全部画面由 Swing 在本地实时绘制，不加载网络图片或视频：天空与海面渐变、
 * 呼吸的夕阳光晕、缓慢漂移的云、来回航行的帆船、周期性涌动的海浪、拍岸泡沫、
 * 微摆的棕榈叶共同构成连续循环。文字区叠加柔和深色蒙层，保证白色文案清晰可读。</p>
 */
public class GradientPanel extends JPanel {
    private final Timer timer;
    private double phase;

    public GradientPanel(LayoutManager layout, Color start, Color end) {
        super(layout);
        setOpaque(true);
        timer = new Timer(32, e -> {
            phase += 0.026;
            if (isShowing()) repaint();
        });
        timer.setCoalesce(true);
    }

    @Override
    public void addNotify() {
        super.addNotify();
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
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        Graphics2D g = (Graphics2D) graphics.create();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);

        double horizon = h * 0.545;
        double shore = h * 0.795;
        paintSky(g, w, h, horizon);
        paintSun(g, w, h);
        paintClouds(g, w, h);
        paintGulls(g, w, h);
        paintDistantCoast(g, w, h, horizon);
        paintOceanAndWaves(g, w, h, horizon, shore);
        paintBeachAndFoam(g, w, h, shore);
        paintPalm(g, w, h, shore);
        paintReadabilityVeil(g, w, h);
        g.dispose();
    }

    /** 从深海蓝过渡到暖橙天际，色带保持沉静，避免压过前景白色文字。 */
    private void paintSky(Graphics2D g, int w, int h, double horizon) {
        g.setPaint(new GradientPaint(0, 0, new Color(0x123554), 0, (float) horizon, new Color(0xE7A56B)));
        g.fillRect(0, 0, w, (int) Math.ceil(horizon) + 2);
        double glow = 0.5 + 0.5 * Math.sin(phase * 0.52);
        g.setPaint(new GradientPaint(0, (float) (horizon * 0.25), new Color(95, 170, 195, 42),
                w, (float) horizon, new Color(255, 206, 142, (int) (46 + 20 * glow))));
        g.fillRect(0, 0, w, (int) Math.ceil(horizon) + 2);
    }

    private void paintSun(Graphics2D g, int w, int h) {
        double breathe = 0.5 + 0.5 * Math.sin(phase * 0.68);
        double cx = w * 0.735 + Math.sin(phase * 0.27) * w * 0.008;
        double cy = h * 0.235 + Math.sin(phase * 0.43) * h * 0.006;
        double r = Math.min(w * 0.095, h * 0.070);
        for (int i = 5; i >= 1; i--) {
            double rr = r * (1.7 + i * 0.38 + breathe * 0.13);
            int alpha = Math.max(3, 30 - i * 4);
            g.setColor(new Color(255, 208, 112, alpha));
            g.fill(new Ellipse2D.Double(cx - rr, cy - rr, rr * 2, rr * 2));
        }
        g.setPaint(new GradientPaint((float) (cx - r), (float) (cy - r), new Color(0xFFF4C7),
                (float) (cx + r), (float) (cy + r), new Color(0xFFB65F)));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2));
        g.setColor(new Color(255, 247, 210, 150));
        g.fill(new Ellipse2D.Double(cx - r * 0.68, cy - r * 0.68, r * 0.68, r * 0.68));
    }

    private void paintClouds(Graphics2D g, int w, int h) {
        drawCloud(g, drift(w, w * 0.14, 9.0, 0.40), h * 0.15, w * 0.26, h * 0.036, 58);
        drawCloud(g, drift(w, w * 0.70, 6.0, 0.31), h * 0.105, w * 0.21, h * 0.028, 44);
        drawCloud(g, drift(w, w * 0.42, 4.0, 0.22), h * 0.31, w * 0.17, h * 0.024, 32);
    }

    private double drift(int w, double base, double speed, double offset) {
        double span = w + 230;
        return ((base + phase * speed + offset * span) % span) - 115;
    }

    private void drawCloud(Graphics2D g, double x, double y, double width, double height, int alpha) {
        g.setColor(new Color(255, 240, 222, alpha));
        g.fill(new Ellipse2D.Double(x - width * 0.50, y - height * 0.18, width, height * 0.55));
        g.fill(new Ellipse2D.Double(x - width * 0.30, y - height * 0.55, width * 0.43, height * 0.85));
        g.fill(new Ellipse2D.Double(x - width * 0.02, y - height * 0.72, width * 0.40, height));
        g.fill(new Ellipse2D.Double(x + width * 0.18, y - height * 0.35, width * 0.34, height * 0.62));
        g.setColor(new Color(255, 221, 188, Math.max(8, alpha / 3)));
        g.fill(new Ellipse2D.Double(x - width * 0.34, y + height * 0.12, width * 0.72, height * 0.28));
    }

    private void paintGulls(Graphics2D g, int w, int h) {
        double x = drift(w, w * 0.18, 2.6, 0.68);
        drawGull(g, x, h * 0.31, Math.max(5, w * 0.014), 0.0);
        drawGull(g, x + w * 0.075, h * 0.28, Math.max(4, w * 0.011), 1.2);
    }

    private void drawGull(Graphics2D g, double x, double y, double size, double offset) {
        double flap = Math.sin(phase * 1.15 + offset) * size * 0.34;
        g.setStroke(new BasicStroke((float) Math.max(1.1, size * 0.15), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.setColor(new Color(255, 240, 219, 178));
        Path2D wing = new Path2D.Double();
        wing.moveTo(x - size, y + flap);
        wing.quadTo(x - size * 0.42, y - size * 0.48 + flap * 0.25, x, y);
        wing.quadTo(x + size * 0.42, y - size * 0.48 + flap * 0.25, x + size, y + flap);
        g.draw(wing);
    }

    private void paintDistantCoast(Graphics2D g, int w, int h, double horizon) {
        Path2D far = new Path2D.Double();
        far.moveTo(0, horizon);
        for (int x = 0; x <= w; x += 10) {
            double ridge = h * (0.038 + 0.024 * Math.sin(x * 0.013 + 0.7)
                    + 0.013 * Math.sin(x * 0.031 + 1.8));
            far.lineTo(x, horizon - ridge * Math.exp(-Math.pow((x - w * 0.16) / (w * 0.27), 2)));
        }
        far.lineTo(w, horizon);
        far.closePath();
        g.setColor(new Color(31, 74, 92, 150));
        g.fill(far);

        Path2D near = new Path2D.Double();
        near.moveTo(w, horizon);
        for (int x = w; x >= 0; x -= 10) {
            double ridge = h * (0.022 + 0.018 * Math.sin(x * 0.018 + 2.4)
                    + 0.008 * Math.sin(x * 0.05));
            near.lineTo(x, horizon - ridge * Math.exp(-Math.pow((x - w * 0.86) / (w * 0.20), 2)));
        }
        near.lineTo(0, horizon);
        near.closePath();
        g.setColor(new Color(24, 64, 78, 190));
        g.fill(near);
    }

    private void paintOceanAndWaves(Graphics2D g, int w, int h, double horizon, double shore) {
        g.setPaint(new GradientPaint(0, (float) horizon, new Color(0x185D78),
                0, (float) shore, new Color(0x47A8B4)));
        g.fillRect(0, (int) horizon, w, h - (int) horizon);

        // 夕阳在海面上的金色倒影，随波光呼吸并轻微错位。
        double sunX = w * 0.735;
        for (int i = 0; i < 10; i++) {
            double t = i / 9.0;
            double y = horizon + 5 + t * (shore - horizon) * 0.72;
            double rr = (w * 0.025 + t * w * 0.095) * (0.72 + 0.22 * Math.sin(phase * 1.35 + i * 1.17));
            double xx = sunX + Math.sin(phase * 0.74 + i * 1.61) * (5 + t * 16);
            g.setColor(new Color(255, 210, 128, Math.max(12, 72 - i * 5)));
            g.fill(new java.awt.geom.RoundRectangle2D.Double(xx - rr, y, rr * 2, Math.max(2, 1.5 + t * 2.3), 4, 4));
        }

        // 多层正弦波从远到近推进，远浪细密、近浪宽缓；每一层都是周期函数。
        int layers = 8;
        for (int layer = 0; layer < layers; layer++) {
            double t = (layer + 1) / (double) layers;
            double base = horizon + (shore - horizon) * (0.10 + t * 0.82);
            double amplitude = (1.2 + t * 8.5) * (h / 720.0);
            double wavelength = w / (2.35 + layer * 0.31);
            double speed = 0.72 + layer * 0.105;
            Path2D crest = new Path2D.Double();
            crest.moveTo(0, base + waveY(0, wavelength, amplitude, speed, layer));
            for (int x = 8; x <= w + 8; x += 8) {
                crest.lineTo(x, base + waveY(x, wavelength, amplitude, speed, layer));
            }
            Path2D fill = (Path2D) crest.clone();
            fill.lineTo(w, h);
            fill.lineTo(0, h);
            fill.closePath();
            int alpha = 34 + layer * 8;
            g.setColor(new Color(15, 95, 121, alpha));
            g.fill(fill);
            g.setStroke(new BasicStroke((float) (1.0 + t * 1.4), BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(222, 247, 244, 42 + layer * 6));
            g.draw(crest);
            // 浪尖的细碎高光，位置随相位平移，表现水面折光。
            g.setColor(new Color(255, 250, 224, 37 + layer * 4));
            for (int k = 0; k < 5; k++) {
                double x = (k * w * 0.197 + phase * (7.0 + layer * 1.9) + layer * 57) % (w + 60) - 30;
                double y = base + waveY(x, wavelength, amplitude, speed, layer) - 1.2;
                g.fill(new java.awt.geom.RoundRectangle2D.Double(x, y, w * (0.025 + t * 0.034), 1.3 + t, 3, 3));
            }
        }

        // 靠近天际的帆船：左右缓慢往返并随浪轻微起伏，形成海景尺度参照。
        double boatX = w * (0.59 + 0.055 * Math.sin(phase * 0.21));
        double boatY = horizon + (shore - horizon) * 0.12 + Math.sin(phase * 0.90) * 1.5;
        paintSailboat(g, boatX, boatY, Math.max(0.78, w / 520.0));
    }

    private double waveY(double x, double wavelength, double amplitude, double speed, int layer) {
        double theta = x / wavelength * Math.PI * 2.0 + phase * speed + layer * 0.77;
        return Math.sin(theta) * amplitude
                + Math.sin(theta * 0.51 - phase * 0.37 + layer) * amplitude * 0.34;
    }

    private void paintSailboat(Graphics2D g, double x, double y, double scale) {
        g.setColor(new Color(255, 244, 218, 208));
        Path2D sail = new Path2D.Double();
        sail.moveTo(x, y - 27 * scale);
        sail.lineTo(x + 16 * scale, y - 6 * scale);
        sail.lineTo(x, y - 6 * scale);
        sail.closePath();
        g.fill(sail);
        Path2D jib = new Path2D.Double();
        jib.moveTo(x - 2 * scale, y - 23 * scale);
        jib.lineTo(x - 13 * scale, y - 6 * scale);
        jib.lineTo(x - 2 * scale, y - 6 * scale);
        jib.closePath();
        g.setColor(new Color(255, 218, 166, 190));
        g.fill(jib);
        g.setColor(new Color(31, 52, 64, 210));
        g.fill(new java.awt.geom.RoundRectangle2D.Double(x - 17 * scale, y - 5 * scale, 35 * scale,
                6 * scale, 4 * scale, 4 * scale));
        g.setColor(new Color(255, 232, 193, 70));
        g.fill(new Ellipse2D.Double(x - 21 * scale, y + 2 * scale, 43 * scale, 3 * scale));
    }

    private double shoreY(double x, double w, double shore, int h) {
        double sway = Math.sin(x * 0.013 + phase * 1.55) * (h * 0.012)
                + Math.sin(x * 0.031 - phase * 1.12) * (h * 0.006);
        double lap = (0.5 + 0.5 * Math.sin(phase * 1.24 + x * 0.006)) * h * 0.010;
        return shore + sway + lap;
    }

    private void paintBeachAndFoam(Graphics2D g, int w, int h, double shore) {
        Path2D sand = new Path2D.Double();
        sand.moveTo(0, shoreY(0, w, shore, h));
        for (int x = 6; x <= w + 6; x += 6) sand.lineTo(x, shoreY(Math.min(w, x), w, shore, h));
        sand.lineTo(w, h);
        sand.lineTo(0, h);
        sand.closePath();
        g.setPaint(new GradientPaint(0, (float) shore, new Color(0xB88A5A), 0, h, new Color(0x76543A)));
        g.fill(sand);

        // 湿沙倒影和沙滩颗粒纹理，全部为本地轻量绘制。
        g.setColor(new Color(255, 221, 169, 42));
        for (int i = 0; i < 7; i++) {
            double y = shore + h * (0.025 + i * 0.021);
            double xx = w * 0.735 + Math.sin(phase * 0.58 + i) * (8 + i * 2);
            g.fill(new Ellipse2D.Double(xx - w * (0.08 + i * 0.012), y, w * (0.16 + i * 0.024), 2.2));
        }
        for (int i = 0; i < 42; i++) {
            double x = (i * 83.7 + 17 * Math.sin(i * 1.9)) % w;
            double y = shore + h * 0.055 + ((i * 47.3) % (h * 0.18));
            int alpha = 18 + (i % 4) * 7;
            g.setColor(i % 3 == 0 ? new Color(255, 230, 188, alpha) : new Color(66, 43, 31, alpha));
            g.fill(new Ellipse2D.Double(x, y, 2.0 + i % 3, 1.2 + i % 2));
        }

        // 拍岸浪花：多条半透明泡沫线沿动态岸线推进，泡沫大小随进退呼吸。
        double wash = 0.5 + 0.5 * Math.sin(phase * 1.25);
        for (int k = 0; k < 4; k++) {
            Path2D foam = new Path2D.Double();
            double offset = k * (2.2 + wash * 2.1);
            for (int x = 0; x <= w + 5; x += 5) {
                double xx = Math.min(w, x);
                double yy = shoreY(xx, w, shore, h) - offset + Math.sin(xx * 0.055 + phase * 2.1 + k) * 1.8;
                if (x == 0) foam.moveTo(x, yy);
                else foam.lineTo(x, yy);
            }
            g.setStroke(new BasicStroke((float) (3.4 - k * 0.65 + wash * 1.3), BasicStroke.CAP_ROUND,
                    BasicStroke.JOIN_ROUND));
            g.setColor(new Color(245, 252, 247, 138 - k * 25));
            g.draw(foam);
        }
        g.setColor(new Color(250, 255, 250, 72 + (int) (30 * wash)));
        for (int i = 0; i < 22; i++) {
            double x = ((i * 79.0 + phase * (5.0 + i % 4) * (i % 2 == 0 ? 1 : -1)) % w + w) % w;
            double y = shoreY(x, w, shore, h) - 2 - (i % 4) * 1.2 + Math.sin(phase * 1.8 + i) * 1.4;
            double r = 1.0 + (i % 4) * 0.65 + wash * 0.55;
            if (i % 3 == 0) g.draw(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
            else g.fill(new Ellipse2D.Double(x - r, y - r, r * 2, r * 2));
        }
    }

    /** 右侧棕榈剪影与海风联动，只作边缘景深，不形成抢夺注意力的高对比图形。 */
    private void paintPalm(Graphics2D g, int w, int h, double shore) {
        double baseX = w * 0.925;
        double baseY = Math.min(h * 0.955, shore + h * 0.16);
        double topX = w * 0.815 + Math.sin(phase * 0.34) * 2.2;
        double topY = h * 0.39 + Math.cos(phase * 0.42) * 1.6;
        Color dark = new Color(11, 38, 45, 176);
        g.setColor(dark);
        g.setStroke(new BasicStroke(9.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        QuadCurve2D trunk = new QuadCurve2D.Double(baseX, baseY, w * 0.855, baseY - (baseY - topY) * 0.55, topX, topY);
        g.draw(trunk);
        g.setStroke(new BasicStroke(5.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new QuadCurve2D.Double(baseX + 2, baseY - 2, w * 0.87, baseY - (baseY - topY) * 0.56, topX + 2, topY + 4));

        g.setStroke(new BasicStroke(5.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        String[] dirs = {"E", "SE", "S", "SW", "W", "NW", "N", "NE"};
        for (int i = 0; i < dirs.length; i++) {
            double angle = Math.toRadians(8 + i * 46);
            double sway = Math.sin(phase * 0.84 + i * 0.83) * 5.0;
            double len = w * (0.105 + 0.025 * Math.sin(i * 1.7));
            double endX = topX + Math.cos(angle) * len + sway;
            double endY = topY + Math.sin(angle) * len * 0.62 + Math.cos(phase * 0.91 + i) * 4.2;
            double ctrlX = topX + Math.cos(angle) * len * 0.52;
            double ctrlY = topY + Math.sin(angle) * len * 0.20 - h * 0.045;
            QuadCurve2D leaf = new QuadCurve2D.Double(topX, topY, ctrlX, ctrlY, endX, endY);
            g.draw(leaf);
            // 叶片刻痕：从主叶脉向外的小短羽，频率跟随叶子摆动。
            g.setStroke(new BasicStroke(2.0f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            for (int k = 2; k <= 4; k++) {
                double t = k / 5.0;
                double qx = (1 - t) * (1 - t) * topX + 2 * (1 - t) * t * ctrlX + t * t * endX;
                double qy = (1 - t) * (1 - t) * topY + 2 * (1 - t) * t * ctrlY + t * t * endY;
                double side = k % 2 == 0 ? 1 : -1;
                g.draw(new java.awt.geom.Line2D.Double(qx, qy, qx + side * 7, qy + 8 + sway * 0.18));
            }
            g.setStroke(new BasicStroke(5.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        }
    }

    /** 轻微暗角与纵向色调统一，让不同亮度区域的白色标题、功能说明和页脚保持一致对比度。 */
    private void paintReadabilityVeil(Graphics2D g, int w, int h) {
        g.setPaint(new GradientPaint(0, 0, new Color(5, 20, 35, 42), 0, h, new Color(4, 20, 30, 94)));
        g.fillRect(0, 0, w, h);
        g.setPaint(new GradientPaint(0, 0, new Color(5, 25, 43, 93), (float) (w * 0.78), 0, new Color(5, 25, 43, 12)));
        g.fillRect(0, 0, w, h);
    }
}
