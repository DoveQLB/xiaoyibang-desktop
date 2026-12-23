package com.xiaoyibang.ui;

import java.awt.Color;
import java.awt.Font;
import java.util.prefs.Preferences;

/** 全局主题：黄橙绿亮色模式与暖黑橄榄暗色模式，可在运行时切换。 */
public final class Theme {
    public static Color BG;
    public static Color SURFACE;
    public static Color FIELD;
    public static Color SIDEBAR;
    public static Color SIDEBAR_HOVER;
    public static Color PRIMARY;
    public static Color PRIMARY_LIGHT;
    public static Color PRIMARY_SOFT;
    public static Color ACCENT;
    public static Color ACCENT_SOFT;
    public static Color DANGER;
    public static Color DANGER_SOFT;
    public static Color SUCCESS;
    public static Color BLUE;
    public static Color PURPLE;
    public static Color TEXT;
    public static Color MUTED;
    public static Color FAINT;
    public static Color BORDER;
    public static Color TABLE_ALT;
    public static Color CHART_TRACK;
    private static boolean dark;

    static {
        apply(false);
    }

    private Theme() {
    }

    public static boolean isDark() {
        return dark;
    }

    public static void initializeFromPreferences() {
        dark = Preferences.userNodeForPackage(Theme.class).getBoolean("darkMode", false);
        apply(dark);
    }

    public static void setDark(boolean value) {
        dark = value;
        apply(value);
        Preferences.userNodeForPackage(Theme.class).putBoolean("darkMode", value);
    }

    private static void apply(boolean darkMode) {
        if (!darkMode) {
            BG = new Color(0xF4F6F6);
            SURFACE = Color.WHITE;
            FIELD = Color.WHITE;
            SIDEBAR = new Color(0x202D22);
            SIDEBAR_HOVER = new Color(0x33412D);
            PRIMARY = new Color(0xD99A00);
            PRIMARY_LIGHT = new Color(0xFFD447);
            PRIMARY_SOFT = new Color(0xFFF3BD);
            ACCENT = new Color(0xF97316);
            ACCENT_SOFT = new Color(0xFFEAD2);
            DANGER = new Color(0xC2412D);
            DANGER_SOFT = new Color(0xFFEFE9);
            SUCCESS = new Color(0x4E9F3D);
            BLUE = new Color(0x6D9F3A);
            PURPLE = new Color(0x8A9A2B);
            TEXT = new Color(0x2B2716);
            MUTED = new Color(0x77745C);
            FAINT = new Color(0xA39D82);
            BORDER = new Color(0xEADDB8);
            TABLE_ALT = new Color(0xFFFCF0);
            CHART_TRACK = new Color(0xE5ECF1);
        } else {
            BG = new Color(0x151914);
            SURFACE = new Color(0x20251E);
            FIELD = new Color(0x272C24);
            SIDEBAR = new Color(0x10150F);
            SIDEBAR_HOVER = new Color(0x293522);
            PRIMARY = new Color(0xF6BD18);
            PRIMARY_LIGHT = new Color(0xFFD44A);
            PRIMARY_SOFT = new Color(0x3A331C);
            ACCENT = new Color(0xFF8A3D);
            ACCENT_SOFT = new Color(0x3C2A1F);
            DANGER = new Color(0xFF7666);
            DANGER_SOFT = new Color(0x3D231F);
            SUCCESS = new Color(0x8CC84B);
            BLUE = new Color(0x91C95A);
            PURPLE = new Color(0xD1B33F);
            TEXT = new Color(0xF4F1DA);
            MUTED = new Color(0xB8B69D);
            FAINT = new Color(0x8D8C78);
            BORDER = new Color(0x3B4135);
            TABLE_ALT = new Color(0x252A22);
            CHART_TRACK = new Color(0x363D32);
        }
    }

    public static Font font(int style, int size) {
        return new Font("Microsoft YaHei UI", style, size);
    }
}
