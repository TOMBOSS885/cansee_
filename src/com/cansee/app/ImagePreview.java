package com.cansee.app;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.beans.PropertyChangeEvent;
import java.beans.PropertyChangeListener;
import java.io.File;
import javax.imageio.ImageIO;
import com.cansee.util.VideoProcessor;

public class ImagePreview extends JComponent implements PropertyChangeListener {
    private ImageIcon icon;
    private Image image;
    private JFileChooser fileChooser;

    public ImagePreview(JFileChooser fileChooser) {
        this.fileChooser = fileChooser;
        this.icon = null;
        setPreferredSize(new Dimension(UIConstants.PREVIEW_WIDTH, UIConstants.PREVIEW_HEIGHT));
        setBackground(new Color(40, 40, 40));
        setBorder(BorderFactory.createLineBorder(UIConstants.BORDER_COLOR));
        fileChooser.addPropertyChangeListener(this);
    }

    @Override
    public void propertyChange(PropertyChangeEvent e) {
        if (e.getPropertyName().equals(JFileChooser.SELECTED_FILE_CHANGED_PROPERTY)) {
            File file = (File) e.getNewValue();
            if (file != null) {
                if (UIConstants.isImageFile(file.getName())) {
                    icon = loadImageIcon(file);
                    if (icon != null && icon.getIconWidth() > 0 && icon.getIconHeight() > 0) {
                        image = icon.getImage().getScaledInstance(
                                UIConstants.PREVIEW_WIDTH, UIConstants.PREVIEW_HEIGHT, Image.SCALE_SMOOTH);
                    } else {
                        image = null;
                        icon = null;
                    }
                    repaint();
                } else if (VideoProcessor.isVideoFile(file.getName())) {
                    File previewFile = VideoProcessor.extractPreviewFrame(
                            file.getAbsolutePath(),
                            System.getProperty("java.io.tmpdir") + "/video_preview_" + System.currentTimeMillis() + ".jpg");
                    if (previewFile != null && previewFile.exists()) {
                        icon = loadImageIcon(previewFile);
                        if (icon != null && icon.getIconWidth() > 0 && icon.getIconHeight() > 0) {
                            image = icon.getImage().getScaledInstance(
                                    UIConstants.PREVIEW_WIDTH, UIConstants.PREVIEW_HEIGHT, Image.SCALE_SMOOTH);
                        } else {
                            image = null;
                            icon = null;
                        }
                    } else {
                        image = null;
                    }
                    repaint();
                } else {
                    image = null;
                    repaint();
                }
            } else {
                image = null;
                repaint();
            }
        }
    }

    private ImageIcon loadImageIcon(File file) {
        try {
            BufferedImage buf = ImageIO.read(file);
            if (buf != null) {
                return new ImageIcon(buf);
            }
        } catch (Exception ignored) {}
        // Fallback: try Toolkit-based ImageIcon (won't work for WebP)
        ImageIcon fallback = new ImageIcon(file.getAbsolutePath());
        if (fallback.getIconWidth() > 0 && fallback.getIconHeight() > 0) {
            return fallback;
        }
        return null;
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        Graphics2D g2d = (Graphics2D) g;
        g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);

        g.setColor(new Color(40, 40, 40));
        g.fillRect(0, 0, getWidth(), getHeight());

        if (image != null) {
            int iconWidth = icon.getIconWidth();
            int iconHeight = icon.getIconHeight();

            double scale = Math.min((double) UIConstants.PREVIEW_WIDTH / iconWidth,
                                    (double) UIConstants.PREVIEW_HEIGHT / iconHeight);
            if (scale > 1) scale = 1;

            int drawWidth = (int) (iconWidth * scale);
            int drawHeight = (int) (iconHeight * scale);
            int x = (UIConstants.PREVIEW_WIDTH - drawWidth) / 2;
            int y = (UIConstants.PREVIEW_HEIGHT - drawHeight) / 2;

            g2d.drawImage(image, x, y, drawWidth, drawHeight, this);

            g.setColor(UIConstants.LABEL_COLOR);
            g.setFont(UIConstants.TINY_FONT);
            String info = iconWidth + " x " + iconHeight;
            g.drawString(info, 5, UIConstants.PREVIEW_HEIGHT - 5);
        } else {
            g.setColor(new Color(120, 120, 120));
            g.setFont(UIConstants.LABEL_FONT);
            String text = "预览";
            int textWidth = g.getFontMetrics().stringWidth(text);
            g.drawString(text, (UIConstants.PREVIEW_WIDTH - textWidth) / 2, UIConstants.PREVIEW_HEIGHT / 2);
        }
    }
}