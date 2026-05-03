package com.cansee.app;

import java.awt.*;

public class UIConstants {
    public static boolean isDarkTheme = true;

    // Material Design 3 Inspired Color Palette
    public static final Color PRIMARY = new Color(92, 107, 192);       // #5C6BC0 - Indigo
    public static final Color PRIMARY_DARK = new Color(57, 76, 175);    // #394CAF
    public static final Color PRIMARY_LIGHT = new Color(121, 134, 203); // #7986CB

    public static final Color SECONDARY = new Color(87, 92, 127);      // #575C7F
    public static final Color ACCENT_GREEN = new Color(76, 175, 80);    // #4CAF50
    public static final Color ACCENT_ORANGE = new Color(255, 152, 0);   // #FF9800
    public static final Color ACCENT_RED = new Color(244, 67, 54);      // #F44336

    // Dark Theme Colors
    public static final Color BG_COLOR_DARK = new Color(30, 30, 36);
    public static final Color SURFACE_DARK = new Color(38, 38, 45);
    public static final Color SURFACE_CONTAINER_DARK = new Color(48, 48, 56);
    public static final Color PANEL_DARK = new Color(45, 45, 52);
    public static final Color CARD_DARK = new Color(55, 55, 64);
    public static final Color TEXT_DARK = new Color(230, 230, 235);
    public static final Color TEXT_SECONDARY_DARK = new Color(175, 175, 185);
    public static final Color BORDER_DARK = new Color(75, 75, 85);
    public static final Color INPUT_BG_DARK = new Color(58, 58, 68);
    public static final Color HOVER_DARK = new Color(68, 68, 78);

    // Light Theme Colors
    public static final Color BG_COLOR_LIGHT = new Color(250, 248, 255);    // #FAF8FF
    public static final Color SURFACE_LIGHT = new Color(255, 255, 255);
    public static final Color SURFACE_CONTAINER_LIGHT = new Color(240, 238, 245);
    public static final Color PANEL_LIGHT = new Color(240, 240, 245);
    public static final Color CARD_LIGHT = new Color(255, 255, 255);
    public static final Color TEXT_LIGHT = new Color(35, 35, 40);
    public static final Color TEXT_SECONDARY_LIGHT = new Color(100, 100, 108);
    public static final Color BORDER_LIGHT = new Color(200, 200, 210);
    public static final Color INPUT_BG_LIGHT = new Color(230, 228, 235);
    public static final Color HOVER_LIGHT = new Color(235, 233, 240);

    // Legacy color mappings for compatibility
    public static final Color BG_COLOR = BG_COLOR_DARK;
    public static final Color PANEL_COLOR = PANEL_DARK;
    public static final Color BUTTON_BLUE = PRIMARY;
    public static final Color BUTTON_GREEN = ACCENT_GREEN;
    public static final Color BUTTON_GRAY = new Color(130, 130, 140);
    public static final Color TEXT_COLOR = TEXT_DARK;
    public static final Color LABEL_COLOR = TEXT_SECONDARY_DARK;
    public static final Color ORANGE_COLOR = ACCENT_ORANGE;
    public static final Color BORDER_COLOR = BORDER_DARK;
    public static final Color INPUT_BG_COLOR = INPUT_BG_DARK;
    public static final Color INPUT_DARK_BG = INPUT_BG_DARK;

    private static final Color BG_LIGHT = BG_COLOR_LIGHT;
    private static final Color PANEL_LIGHT_LEGACY = PANEL_LIGHT;
    private static final Color TEXT_LIGHT_LEGACY = TEXT_LIGHT;
    private static final Color LABEL_LIGHT_LEGACY = TEXT_SECONDARY_LIGHT;
    private static final Color BORDER_LIGHT_LEGACY = BORDER_LIGHT;
    private static final Color INPUT_BG_LIGHT_LEGACY = INPUT_BG_LIGHT;
    private static final Color INPUT_DARK_BG_LIGHT = INPUT_BG_LIGHT;

    // Public methods for dynamic theming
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
    public static Color inputDarkBg() { return isDarkTheme ? INPUT_BG_DARK : INPUT_BG_LIGHT; }
    public static Color hover() { return isDarkTheme ? HOVER_DARK : HOVER_LIGHT; }

    // Legacy methods
    public static Color inputDarkBgLegacy() { return isDarkTheme ? INPUT_BG_DARK : INPUT_DARK_BG_LIGHT; }

    // Rounded corners
    public static final int ROUND_SMALL = 6;
    public static final int ROUND_MEDIUM = 10;
    public static final int ROUND_LARGE = 16;

    // Elevation shadows
    public static final int SHADOW_SMALL = 2;
    public static final int SHADOW_MEDIUM = 4;
    public static final int SHADOW_LARGE = 8;

    // Typography
    public static final String FONT_NAME = "Microsoft YaHei";
    public static final Font TITLE_FONT = new Font(FONT_NAME, Font.BOLD, 20);
    public static final Font HEADING_FONT = new Font(FONT_NAME, Font.BOLD, 16);
    public static final Font LABEL_FONT = new Font(FONT_NAME, Font.PLAIN, 14);
    public static final Font BODY_FONT = new Font(FONT_NAME, Font.PLAIN, 14);
    public static final Font SMALL_FONT = new Font(FONT_NAME, Font.PLAIN, 13);
    public static final Font TINY_FONT = new Font(FONT_NAME, Font.PLAIN, 12);
    public static final Font BUTTON_FONT = new Font(FONT_NAME, Font.BOLD, 14);

    public static final double ZOOM_STEP = 0.1;
    public static final double MIN_ZOOM = 0.1;
    public static final double MAX_ZOOM = 5.0;

    public static final int PREVIEW_WIDTH = 200;
    public static final int PREVIEW_HEIGHT = 200;
    public static final int COMBO_WIDTH = 220;
    public static final int COMBO_HEIGHT = 36;
    public static final int SCALE_COMBO_WIDTH = 80;
    public static final int BUTTON_WIDTH = 110;
    public static final int BUTTON_HEIGHT = 40;
    public static final int FOLDER_LABEL_WIDTH = 200;
    public static final int FOLDER_LABEL_HEIGHT = 28;

    public static final String APP_TITLE = "Real-ESRGAN 超分辨率工具";
    public static final String STATUS_READY = "请导入低分辨率图片  |  滚轮缩放 | 鼠标拖动";
    public static final String STATUS_LOADED = "已加载 %d 个模型  |  滚轮缩放 | 鼠标拖动";
    public static final String STATUS_IMPORTED = "已导入: %s  |  滚轮缩放 | 鼠标拖动";
    public static final String STATUS_PROCESSING = "正在处理中，请稍候...";
    public static final String STATUS_COMPLETE = "处理完成!  |  滚轮缩放 | 鼠标拖动";
    public static final String STATUS_ERROR_PREFIX = "处理出错: ";

    public static final String[] IMAGE_EXTENSIONS = {"jpg", "jpeg", "png", "webp", "bmp", "gif"};

    public static String getShortPath(String path) {
        if (path.length() > 35) {
            return "..." + path.substring(path.length() - 32);
        }
        return path;
    }

    public static boolean isImageFile(String fileName) {
        if (fileName == null) return false;
        String lower = fileName.toLowerCase();
        for (String ext : IMAGE_EXTENSIONS) {
            if (lower.endsWith("." + ext)) return true;
        }
        return false;
    }
}