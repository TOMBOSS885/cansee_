package com.cansee.app;

import javafx.scene.paint.Color;
import javafx.scene.text.Font;

/**
 * JavaFX-specific UI constants with JavaFX Color types.
 * Dark mode: pure black bg + white text
 * Light mode: pure white bg + black text
 */
public class UIConstantsFX {
    public static boolean isDarkTheme = true;

    // Primary accent (always the same regardless of theme)
    public static final Color PRIMARY = new Color(92/255.0, 107/255.0, 192/255.0, 1.0);        // #5C6BC0
    public static final Color PRIMARY_DARK = new Color(57/255.0, 76/255.0, 175/255.0, 1.0);   // #394CAF
    public static final Color PRIMARY_LIGHT = new Color(121/255.0, 134/255.0, 203/255.0, 1.0); // #7986CB
    public static final Color ACCENT_GREEN = new Color(76/255.0, 175/255.0, 80/255.0, 1.0);   // #4CAF50
    public static final Color ACCENT_ORANGE = new Color(255/255.0, 152/255.0, 0/255.0, 1.0);   // #FF9800
    public static final Color ACCENT_RED = new Color(244/255.0, 67/255.0, 54/255.0, 1.0);      // #F44336

    // ─── DARK THEME: Black bg + White text ───
    public static final Color BG_COLOR_DARK          = new Color(0, 0, 0, 1.0);      // #000000 pure black
    public static final Color SURFACE_DARK            = new Color(18/255.0, 18/255.0, 18/255.0, 1.0);  // #121212
    public static final Color SURFACE_CONTAINER_DARK  = new Color(28/255.0, 28/255.0, 28/255.0, 1.0);  // #1C1C1C
    public static final Color PANEL_DARK             = new Color(22/255.0, 22/255.0, 22/255.0, 1.0);  // #161616
    public static final Color CARD_DARK              = new Color(30/255.0, 30/255.0, 30/255.0, 1.0);  // #1E1E1E
    public static final Color TEXT_DARK              = new Color(1.0, 1.0, 1.0, 1.0);              // #FFFFFF pure white
    public static final Color TEXT_SECONDARY_DARK    = new Color(180/255.0, 180/255.0, 180/255.0, 1.0); // #B4B4B4
    public static final Color BORDER_DARK            = new Color(60/255.0, 60/255.0, 60/255.0, 1.0);  // #3C3C3C
    public static final Color INPUT_BG_DARK          = new Color(25/255.0, 25/255.0, 25/255.0, 1.0);  // #191919
    public static final Color HOVER_DARK             = new Color(38/255.0, 38/255.0, 38/255.0, 1.0);  // #262626

    // ─── LIGHT THEME: White bg + Black text ───
    public static final Color BG_COLOR_LIGHT          = new Color(1.0, 1.0, 1.0, 1.0);              // #FFFFFF pure white
    public static final Color SURFACE_LIGHT           = new Color(252/255.0, 252/255.0, 252/255.0, 1.0); // #FCFCFC
    public static final Color SURFACE_CONTAINER_LIGHT = new Color(245/255.0, 245/255.0, 245/255.0, 1.0); // #F5F5F5
    public static final Color PANEL_LIGHT            = new Color(250/255.0, 250/255.0, 250/255.0, 1.0); // #FAFAFA
    public static final Color CARD_LIGHT             = new Color(255/255.0, 255/255.0, 255/255.0, 1.0); // #FFFFFF
    public static final Color TEXT_LIGHT             = new Color(0.0, 0.0, 0.0, 1.0);              // #000000 pure black
    public static final Color TEXT_SECONDARY_LIGHT   = new Color(90/255.0, 90/255.0, 90/255.0, 1.0);  // #5A5A5A
    public static final Color BORDER_LIGHT           = new Color(200/255.0, 200/255.0, 200/255.0, 1.0); // #C8C8C8
    public static final Color INPUT_BG_LIGHT         = new Color(248/255.0, 248/255.0, 248/255.0, 1.0); // #F8F8F8
    public static final Color HOVER_LIGHT            = new Color(238/255.0, 238/255.0, 238/255.0, 1.0); // #EEEEEE

    // Dynamic accessors
    public static Color bg() { return isDarkTheme ? BG_COLOR_DARK : BG_COLOR_LIGHT; }
    public static Color surface() { return isDarkTheme ? SURFACE_DARK : SURFACE_LIGHT; }
    public static Color surfaceContainer() { return isDarkTheme ? SURFACE_CONTAINER_DARK : SURFACE_CONTAINER_LIGHT; }
    public static Color panel() { return isDarkTheme ? PANEL_DARK : PANEL_LIGHT; }
    public static Color card() { return isDarkTheme ? CARD_DARK : CARD_LIGHT; }
    public static Color text() { return isDarkTheme ? TEXT_DARK : TEXT_LIGHT; }
    public static Color textSecondary() { return isDarkTheme ? TEXT_SECONDARY_DARK : TEXT_SECONDARY_LIGHT; }
    public static Color label() { return isDarkTheme ? TEXT_SECONDARY_DARK : TEXT_SECONDARY_LIGHT; }
    public static Color border() { return isDarkTheme ? BORDER_DARK : BORDER_LIGHT; }
    public static Color inputBg() { return isDarkTheme ? INPUT_BG_DARK : INPUT_BG_LIGHT; }
    public static Color hover() { return isDarkTheme ? HOVER_DARK : HOVER_LIGHT; }

    // Typography
    public static final String FONT_NAME = "Microsoft YaHei";

    public static final String APP_TITLE = "Real-ESRGAN 超分辨率工具";
    public static final String STATUS_READY = "请导入低分辨率图片  |  滚轮缩放 | 鼠标拖动";
    public static final String STATUS_LOADED = "已加载 %d 个模型  |  滚轮缩放 | 鼠标拖动";
    public static final String STATUS_COMPLETE = "处理完成!  |  滚轮缩放 | 鼠标拖动";
    public static final String STATUS_ERROR_PREFIX = "处理出错: ";

    // Convert JavaFX Color to hex string for CSS
    public static String toHex(Color c) {
        return String.format("%02x%02x%02x", (int)(c.getRed()*255), (int)(c.getGreen()*255), (int)(c.getBlue()*255));
    }

    // Convert java.awt.Color to JavaFX Color
    public static Color fromAwtColor(java.awt.Color awtColor) {
        return new Color(awtColor.getRed()/255.0, awtColor.getGreen()/255.0, awtColor.getBlue()/255.0, 1.0);
    }
}
