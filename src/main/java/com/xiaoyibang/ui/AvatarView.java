package com.xiaoyibang.ui;

import com.xiaoyibang.entity.User;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;

/** 圆形头像：优先显示用户上传图片，否则显示姓名首字。 */
final class AvatarView extends JComponent {
    private User user;
    private BufferedImage photo;

    AvatarView(User user, int size) {
        setOpaque(false);
        setPreferredSize(new Dimension(size, size));
        setMinimumSize(new Dimension(size, size));
        setMaximumSize(new Dimension(size, size));
        setUser(user);
    }

    void setUser(User user) {
        this.user = user;
        photo = null;
        if (user != null && user.avatar != null && user.avatar.length > 0) {
            try {
                photo = ImageIO.read(new ByteArrayInputStream(user.avatar));
            } catch (Exception ignored) {
            }
        }
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        int s = Math.min(getWidth(), getHeight());
        int x = (getWidth() - s) / 2, y = (getHeight() - s) / 2;
        g2.setClip(new java.awt.geom.Ellipse2D.Float(x + 1, y + 1, s - 2, s - 2));
        if (photo != null) {
            // 居中裁切为正方形并铺满圆形区域。
            int side = Math.min(photo.getWidth(), photo.getHeight());
            int sx = (photo.getWidth() - side) / 2;
            int sy = (photo.getHeight() - side) / 2;
            g2.drawImage(photo, x, y, x + s, y + s, sx, sy, sx + side, sy + side, null);
        } else {
            boolean admin = user != null && user.isAdmin();
            g2.setColor(admin ? Theme.ACCENT : Theme.PRIMARY);
            g2.fillOval(x, y, s, s);
            String shown = user == null ? "" : user.displayName();
            String initial = shown == null || shown.isEmpty() ? "校" : shown.substring(0, 1);
            g2.setColor(new Color(0x352706));
            g2.setFont(Theme.font(Font.BOLD, Math.max(14, (int) (s * 0.4))));
            FontMetrics fm = g2.getFontMetrics();
            g2.drawString(initial, x + (s - fm.stringWidth(initial)) / 2,
                    y + (s - fm.getHeight()) / 2 + fm.getAscent());
        }
        g2.setClip(null);
        g2.setStroke(new BasicStroke(Math.max(1.5f, s / 32f)));
        g2.setColor(Theme.isDark() ? new Color(0x5B633D) : new Color(0xFFFFFF));
        g2.drawOval(x + 1, y + 1, s - 2, s - 2);
        g2.dispose();
    }
}
