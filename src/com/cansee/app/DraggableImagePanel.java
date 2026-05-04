package com.cansee.app;

import javax.swing.*;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

public class DraggableImagePanel extends JPanel {
    private JLabel titleLabel;
    private JLabel imageLabel;
    private JPanel imageArea;

    private Image originalImage;
    private double zoom = 1.0;
    private double fitZoom = 1.0;
    private Point dragStart;
    private Point imageOffset;
    private boolean isDragging = false;
    private boolean fastRendering = false;

    public DraggableImagePanel(String title) {
        setLayout(new BorderLayout());
        setBackground(UIConstants.card());
        setBorder(new LineBorder(UIConstants.border(), 1));

        titleLabel = new JLabel(title);
        titleLabel.setFont(UIConstants.HEADING_FONT);
        titleLabel.setForeground(UIConstants.text());
        titleLabel.setHorizontalAlignment(SwingConstants.CENTER);
        titleLabel.setBorder(BorderFactory.createEmptyBorder(12, 0, 12, 0));
        titleLabel.setBackground(UIConstants.surfaceContainer());
        titleLabel.setOpaque(true);
        add(titleLabel, BorderLayout.NORTH);

        imageArea = new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                // 根据当前主题切换深色/浅色背景
                g2.setColor(UIConstants.isDarkTheme
                    ? new Color(15, 15, 18)
                    : new Color(230, 228, 235));
                g2.fillRect(0, 0, getWidth(), getHeight());
                g2.dispose();
            }
        };
        imageArea.setLayout(null);
        // 背景色也用主题色，与 paintComponent 保持一致
        imageArea.setBackground(UIConstants.isDarkTheme
            ? new Color(15, 15, 18)
            : new Color(230, 228, 235));
        imageArea.addMouseListener(createMouseListener());
        imageArea.addMouseMotionListener(createMouseMotionListener());
        imageArea.addMouseWheelListener(createWheelListener());
        imageArea.setCursor(new Cursor(Cursor.HAND_CURSOR));

        imageLabel = new JLabel();
        imageLabel.setHorizontalAlignment(SwingConstants.CENTER);
        imageLabel.setVerticalAlignment(SwingConstants.CENTER);
        imageArea.add(imageLabel);

        add(imageArea, BorderLayout.CENTER);

        imageOffset = new Point(0, 0);

        imageArea.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                if (originalImage != null) {
                    centerImage();
                }
            }
        });
    }

    public void loadImage(File file) {
        if (file == null || !file.exists()) return;

        originalImage = loadImageFromFile(file);
        if (originalImage == null) {
            originalImage = new ImageIcon(file.getAbsolutePath()).getImage();
        }
        zoom = 1.0;
        imageOffset = new Point(0, 0);
        centerImage();
    }

    private Image loadImageFromFile(File file) {
        try {
            BufferedImage buf = ImageIO.read(file);
            if (buf != null && buf.getWidth() > 0 && buf.getHeight() > 0) {
                return buf;
            }
        } catch (Exception ignored) {}
        return null;
    }

    public void clearImage() {
        originalImage = null;
        imageLabel.setIcon(null);
        imageOffset = new Point(0, 0);
        zoom = 1.0;
    }

    public void applyTheme() {
        // 更新外层 panel 的背景和边框
        setBackground(UIConstants.card());
        setBorder(new LineBorder(UIConstants.border(), 1));

        // 更新标题栏
        titleLabel.setForeground(UIConstants.text());
        titleLabel.setBackground(UIConstants.surfaceContainer());

        // 更新图片区域背景（深色/浅色棋盘格）
        Color bgColor = UIConstants.isDarkTheme
            ? new Color(15, 15, 18)
            : new Color(230, 228, 235);
        imageArea.setBackground(bgColor);

        // 触发完整重绘
        revalidate();
        repaint();
    }

    public void setTitle(String title) {
        titleLabel.setText(title);
    }

    private void centerImage() {
        if (originalImage == null) return;

        int imgWidth = originalImage.getWidth(null);
        int imgHeight = originalImage.getHeight(null);
        int areaWidth = imageArea.getWidth();
        int areaHeight = imageArea.getHeight();

        if (imgWidth <= 0 || imgHeight <= 0 || areaWidth <= 0 || areaHeight <= 0) return;

        fitZoom = Math.min((double) areaWidth / imgWidth, (double) areaHeight / imgHeight);
        if (fitZoom > 1) fitZoom = 1;

        int newWidth = (int) (imgWidth * zoom * fitZoom);
        int newHeight = (int) (imgHeight * zoom * fitZoom);

        if (newWidth <= 0 || newHeight <= 0) return;

        Image scaledImg = originalImage.getScaledInstance(newWidth, newHeight,
            fastRendering ? Image.SCALE_FAST : Image.SCALE_SMOOTH);
        imageLabel.setIcon(new ImageIcon(scaledImg));

        int x = (areaWidth - newWidth) / 2 + imageOffset.x;
        int y = (areaHeight - newHeight) / 2 + imageOffset.y;
        imageLabel.setBounds(x, y, newWidth, newHeight);
    }

    private void updateImage() {
        if (originalImage == null) return;

        int imgWidth = originalImage.getWidth(null);
        int imgHeight = originalImage.getHeight(null);

        if (imgWidth <= 0 || imgHeight <= 0) return;

        int areaWidth = imageArea.getWidth();
        int areaHeight = imageArea.getHeight();

        if (areaWidth <= 0) areaWidth = 500;
        if (areaHeight <= 0) areaHeight = 500;

        int newWidth = (int) (imgWidth * zoom * fitZoom);
        int newHeight = (int) (imgHeight * zoom * fitZoom);

        if (newWidth <= 0 || newHeight <= 0) return;

        Image scaledImg = originalImage.getScaledInstance(newWidth, newHeight,
            fastRendering ? Image.SCALE_FAST : Image.SCALE_SMOOTH);
        imageLabel.setIcon(new ImageIcon(scaledImg));

        int x = (areaWidth - newWidth) / 2 + imageOffset.x;
        int y = (areaHeight - newHeight) / 2 + imageOffset.y;
        imageLabel.setBounds(x, y, newWidth, newHeight);
    }

    private MouseAdapter createMouseListener() {
        return new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                if (originalImage == null) return;
                isDragging = true;
                fastRendering = true;
                dragStart = e.getPoint();
                imageArea.setCursor(new Cursor(Cursor.MOVE_CURSOR));
            }

            @Override
            public void mouseReleased(MouseEvent e) {
                isDragging = false;
                fastRendering = false;
                imageArea.setCursor(new Cursor(Cursor.HAND_CURSOR));
                // 拖动结束后用高质量重绘一次
                updateImage();
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!isDragging) {
                    imageArea.setCursor(new Cursor(Cursor.HAND_CURSOR));
                }
            }
        };
    }

    private MouseMotionAdapter createMouseMotionListener() {
        return new MouseMotionAdapter() {
            @Override
            public void mouseDragged(MouseEvent e) {
                if (!isDragging || originalImage == null) return;

                Point current = e.getPoint();
                int dx = current.x - dragStart.x;
                int dy = current.y - dragStart.y;

                imageOffset.x += dx;
                imageOffset.y += dy;

                dragStart = current;

                constrainOffset();
                updateImage();
            }
        };
    }

    private MouseWheelListener createWheelListener() {
        return e -> {
            if (originalImage == null) return;

            int notches = e.getWheelRotation();
            double zoomDelta = notches * UIConstants.ZOOM_STEP;
            double newZoom = zoom - zoomDelta;

            if (newZoom < UIConstants.MIN_ZOOM) newZoom = UIConstants.MIN_ZOOM;
            if (newZoom > UIConstants.MAX_ZOOM) newZoom = UIConstants.MAX_ZOOM;

            int areaWidth = imageArea.getWidth();
            int areaHeight = imageArea.getHeight();
            if (areaWidth <= 0 || areaHeight <= 0) return;

            int imgWidth = originalImage.getWidth(null);
            int imgHeight = originalImage.getHeight(null);
            if (imgWidth <= 0 || imgHeight <= 0) return;

            Point mousePos = e.getPoint();

            double oldScaledWidth = imgWidth * zoom * fitZoom;
            double oldScaledHeight = imgHeight * zoom * fitZoom;
            double newScaledWidth = imgWidth * newZoom * fitZoom;
            double newScaledHeight = imgHeight * newZoom * fitZoom;

            double relativeX = (areaWidth == 0) ? 0 : (mousePos.x - areaWidth / 2.0 - imageOffset.x) / oldScaledWidth;
            double relativeY = (areaHeight == 0) ? 0 : (mousePos.y - areaHeight / 2.0 - imageOffset.y) / oldScaledHeight;

            double newOffsetX = mousePos.x - areaWidth / 2.0 - relativeX * newScaledWidth;
            double newOffsetY = mousePos.y - areaHeight / 2.0 - relativeY * newScaledHeight;

            zoom = newZoom;
            imageOffset.x = (int) Math.round(newOffsetX);
            imageOffset.y = (int) Math.round(newOffsetY);

            constrainOffset();
            updateImage();
        };
    }

    private void constrainOffset() {
        if (originalImage == null) return;

        int areaWidth = imageArea.getWidth();
        int areaHeight = imageArea.getHeight();
        if (areaWidth <= 0 || areaHeight <= 0) return;

        int imgWidth = originalImage.getWidth(null);
        int imgHeight = originalImage.getHeight(null);
        if (imgWidth <= 0 || imgHeight <= 0) return;

        double scaledWidth = imgWidth * zoom * fitZoom;
        double scaledHeight = imgHeight * zoom * fitZoom;

        int maxOffsetX = Math.max(0, (int) ((scaledWidth - areaWidth) / 2));
        int maxOffsetY = Math.max(0, (int) ((scaledHeight - areaHeight) / 2));

        imageOffset.x = Math.max(-maxOffsetX, Math.min(maxOffsetX, imageOffset.x));
        imageOffset.y = Math.max(-maxOffsetY, Math.min(maxOffsetY, imageOffset.y));
    }
}