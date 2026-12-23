package com.xiaoyibang.ui;

import javax.swing.ImageIcon;
import javax.swing.JFrame;
import java.awt.Image;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;

/** 应用品牌图标：圆角 PNG 用于 Swing，ICO 随 JAR 资源一并交付供 Windows 使用。 */
public final class AppIcons {
    private static final int[] SIZES = {16, 20, 24, 32, 40, 48, 64, 128};

    private AppIcons() {
    }

    public static ImageIcon logo(int size) {
        Image image = load("/brand/xiaoyibang-logo-128.png");
        if (image == null) image = load("/brand/xiaoyibang-logo.png");
        if (image == null) return null;
        return new ImageIcon(image.getScaledInstance(size, size, Image.SCALE_SMOOTH));
    }

    public static void apply(JFrame frame) {
        List<Image> images = new ArrayList<>();
        for (int size : SIZES) {
            Image image = load("/brand/xiaoyibang-logo-" + size + ".png");
            if (image != null) images.add(image);
        }
        if (!images.isEmpty()) frame.setIconImages(images);
    }

    private static Image load(String path) {
        URL resource = AppIcons.class.getResource(path);
        return resource == null ? null : new ImageIcon(resource).getImage();
    }
}
