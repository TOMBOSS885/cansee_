package com.cansee.app;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import java.awt.*;
import java.awt.event.*;
import java.awt.geom.RoundRectangle2D;

public class ButtonFactory {

    public static JButton createActionButton(String text, Color bgColor, ActionListener listener) {
        JButton button = new JButton(text) {
            private boolean isHover = false;
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                Color baseColor = isHover ? brighten(bgColor, 0.15f) : bgColor;
                int shadow = isHover ? UIConstants.SHADOW_MEDIUM : UIConstants.SHADOW_SMALL;

                g2.setColor(new Color(0, 0, 0, isHover ? 60 : 40));
                g2.fill(new RoundRectangle2D.Double(2, shadow, getWidth() - 2, getHeight() - shadow, UIConstants.ROUND_MEDIUM, UIConstants.ROUND_MEDIUM));

                g2.setColor(baseColor);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 2, getHeight() - shadow, UIConstants.ROUND_MEDIUM, UIConstants.ROUND_MEDIUM));

                g2.setColor(new Color(255, 255, 255, 30));
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth() - 2, (getHeight() - shadow) / 2, UIConstants.ROUND_MEDIUM, UIConstants.ROUND_MEDIUM));

                g2.setColor(Color.WHITE);
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                String text = getText();
                int x = (getWidth() - 2 - fm.stringWidth(text)) / 2;
                int y = (getHeight() - shadow - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(text, x, y);
                g2.dispose();
            }
        };

        button.setFont(UIConstants.BUTTON_FONT);
        button.setForeground(Color.WHITE);
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setPreferredSize(new Dimension(UIConstants.BUTTON_WIDTH, UIConstants.BUTTON_HEIGHT));
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        button.setOpaque(false);

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                ((JButton)e.getSource()).putClientProperty("hover", true);
                button.repaint();
            }
            @Override
            public void mouseExited(MouseEvent e) {
                ((JButton)e.getSource()).putClientProperty("hover", false);
                button.repaint();
            }
        });

        if (listener != null) {
            button.addActionListener(listener);
        }
        return button;
    }

    public static JButton createSecondaryButton(String text, ActionListener listener) {
        JButton button = new JButton(text) {
            private boolean isHover = false;
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                Color baseColor = isHover ? UIConstants.hover() : UIConstants.inputBg();
                int arc = UIConstants.ROUND_SMALL;

                g2.setColor(baseColor);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), arc, arc));

                g2.setColor(UIConstants.border());
                g2.setStroke(new BasicStroke(1));
                g2.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, arc, arc));

                g2.setColor(isHover ? UIConstants.text() : UIConstants.textSecondary());
                g2.setFont(getFont());
                FontMetrics fm = g2.getFontMetrics();
                String text = getText();
                int x = (getWidth() - fm.stringWidth(text)) / 2;
                int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(text, x, y);
                g2.dispose();
            }
        };

        button.setFont(new Font(UIConstants.FONT_NAME, Font.PLAIN, 13));
        button.setForeground(UIConstants.textSecondary());
        button.setFocusPainted(false);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setPreferredSize(new Dimension(80, 32));
        button.setCursor(new Cursor(Cursor.HAND_CURSOR));
        button.setOpaque(false);

        button.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                button.repaint();
            }
            @Override
            public void mouseExited(MouseEvent e) {
                button.repaint();
            }
        });

        if (listener != null) {
            button.addActionListener(listener);
        }
        return button;
    }

    public static JComboBox<String> createModelComboBox() {
        JComboBox<String> combo = new JComboBox<>() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                g2.setColor(UIConstants.inputBg());
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), UIConstants.ROUND_SMALL, UIConstants.ROUND_SMALL));

                g2.setColor(UIConstants.border());
                g2.setStroke(new BasicStroke(1));
                g2.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, UIConstants.ROUND_SMALL, UIConstants.ROUND_SMALL));

                super.paintComponent(g);
            }
        };
        combo.setFont(UIConstants.LABEL_FONT);
        combo.setPreferredSize(new Dimension(UIConstants.COMBO_WIDTH, UIConstants.COMBO_HEIGHT));
        combo.setBackground(UIConstants.inputBg());
        combo.setForeground(UIConstants.text());
        combo.setBorder(new EmptyBorder(5, 10, 5, 10));
        combo.setOpaque(false);
        return combo;
    }

    public static JComboBox<Integer> createScaleComboBox() {
        JComboBox<Integer> combo = new JComboBox<>(new Integer[]{2, 3, 4}) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                g2.setColor(UIConstants.inputBg());
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), UIConstants.ROUND_SMALL, UIConstants.ROUND_SMALL));

                g2.setColor(UIConstants.border());
                g2.setStroke(new BasicStroke(1));
                g2.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, UIConstants.ROUND_SMALL, UIConstants.ROUND_SMALL));

                super.paintComponent(g);
            }
        };
        combo.setFont(UIConstants.LABEL_FONT);
        combo.setPreferredSize(new Dimension(100, UIConstants.COMBO_HEIGHT));
        combo.setMinimumSize(new Dimension(80, UIConstants.COMBO_HEIGHT));
        combo.setMaximumSize(new Dimension(150, UIConstants.COMBO_HEIGHT));
        combo.setBackground(UIConstants.inputBg());
        combo.setForeground(UIConstants.text());
        combo.setBorder(new EmptyBorder(5, 10, 5, 10));
        combo.setOpaque(false);
        return combo;
    }

    public static JCheckBox createFaceEnhanceCheckBox() {
        JCheckBox checkBox = new JCheckBox("人脸增强") {
            private boolean isHover = false;
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                int boxSize = 18;
                int gap = 8;
                FontMetrics fm = g2.getFontMetrics();
                int textWidth = fm.stringWidth(getText());
                int totalWidth = boxSize + gap + textWidth;
                int startX = 0;

                Color boxBg = isSelected() ? UIConstants.PRIMARY : UIConstants.inputBg();
                Color boxBorder = isSelected() ? UIConstants.PRIMARY : UIConstants.border();

                g2.setColor(boxBg);
                g2.fill(new RoundRectangle2D.Double(startX, (getHeight() - boxSize) / 2, boxSize, boxSize, 4, 4));

                g2.setColor(boxBorder);
                g2.setStroke(new BasicStroke(1.5f));
                g2.draw(new RoundRectangle2D.Double(startX, (getHeight() - boxSize) / 2, boxSize, boxSize, 4, 4));

                if (isSelected()) {
                    g2.setColor(Color.WHITE);
                    g2.setStroke(new BasicStroke(2));
                    int cx = startX + boxSize / 2;
                    int cy = getHeight() / 2;
                    g2.drawLine(cx - 4, cy, cx - 1, cy + 3);
                    g2.drawLine(cx - 1, cy + 3, cx + 5, cy - 4);
                }

                g2.setColor(isHover ? UIConstants.text() : UIConstants.textSecondary());
                g2.setFont(getFont());
                int textY = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(getText(), startX + boxSize + gap, textY);
                g2.dispose();
            }
        };
        checkBox.setFont(UIConstants.LABEL_FONT);
        checkBox.setForeground(UIConstants.textSecondary());
        checkBox.setBackground(UIConstants.panel());
        checkBox.setFocusPainted(false);
        checkBox.setContentAreaFilled(false);
        checkBox.setAlignmentY(Component.CENTER_ALIGNMENT);
        checkBox.setPreferredSize(new Dimension(110, 32));

        checkBox.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                ((JCheckBox) e.getSource()).putClientProperty("hover", true);
                checkBox.repaint();
            }
            @Override
            public void mouseExited(MouseEvent e) {
                ((JCheckBox) e.getSource()).putClientProperty("hover", false);
                checkBox.repaint();
            }
        });

        return checkBox;
    }

    public static JCheckBox createBatchModeCheckBox() {
        JCheckBox checkBox = new JCheckBox("批处理") {
            private boolean isHover = false;
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                int boxSize = 18;
                int gap = 8;
                FontMetrics fm = g2.getFontMetrics();
                int textWidth = fm.stringWidth(getText());
                int totalWidth = boxSize + gap + textWidth;
                int startX = 0;

                Color boxBg = isSelected() ? UIConstants.PRIMARY : UIConstants.inputBg();
                Color boxBorder = isSelected() ? UIConstants.PRIMARY : UIConstants.border();

                g2.setColor(boxBg);
                g2.fill(new RoundRectangle2D.Double(startX, (getHeight() - boxSize) / 2, boxSize, boxSize, 4, 4));

                g2.setColor(boxBorder);
                g2.setStroke(new BasicStroke(1.5f));
                g2.draw(new RoundRectangle2D.Double(startX, (getHeight() - boxSize) / 2, boxSize, boxSize, 4, 4));

                if (isSelected()) {
                    g2.setColor(Color.WHITE);
                    g2.setStroke(new BasicStroke(2));
                    int cx = startX + boxSize / 2;
                    int cy = getHeight() / 2;
                    g2.drawLine(cx - 4, cy, cx - 1, cy + 3);
                    g2.drawLine(cx - 1, cy + 3, cx + 5, cy - 4);
                }

                g2.setColor(isHover ? UIConstants.text() : UIConstants.textSecondary());
                g2.setFont(getFont());
                int textY = (getHeight() + fm.getAscent() - fm.getDescent()) / 2;
                g2.drawString(getText(), startX + boxSize + gap, textY);
                g2.dispose();
            }
        };
        checkBox.setFont(UIConstants.LABEL_FONT);
        checkBox.setForeground(UIConstants.textSecondary());
        checkBox.setBackground(UIConstants.panel());
        checkBox.setFocusPainted(false);
        checkBox.setContentAreaFilled(false);
        checkBox.setAlignmentY(Component.CENTER_ALIGNMENT);

        checkBox.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseEntered(MouseEvent e) {
                checkBox.repaint();
            }
            @Override
            public void mouseExited(MouseEvent e) {
                checkBox.repaint();
            }
        });

        return checkBox;
    }

    public static JLabel createFolderLabel(String path) {
        JLabel label = new JLabel(UIConstants.getShortPath(path)) {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(UIConstants.inputBg());
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), UIConstants.ROUND_SMALL, UIConstants.ROUND_SMALL));
                g2.setColor(UIConstants.border());
                g2.setStroke(new BasicStroke(1));
                g2.draw(new RoundRectangle2D.Double(0.5, 0.5, getWidth() - 1, getHeight() - 1, UIConstants.ROUND_SMALL, UIConstants.ROUND_SMALL));
                super.paintComponent(g);
            }
        };
        label.setFont(UIConstants.TINY_FONT);
        label.setForeground(UIConstants.textSecondary());
        label.setAlignmentY(Component.CENTER_ALIGNMENT);
        label.setBorder(null);
        label.setOpaque(false);
        label.setPreferredSize(new Dimension(UIConstants.FOLDER_LABEL_WIDTH, UIConstants.FOLDER_LABEL_HEIGHT));
        return label;
    }

    public static JLabel createStatusLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UIConstants.SMALL_FONT);
        label.setForeground(UIConstants.textSecondary());
        return label;
    }

    public static JLabel createControlLabel(String text) {
        JLabel label = new JLabel(text);
        label.setFont(UIConstants.LABEL_FONT);
        label.setForeground(UIConstants.text());
        label.setAlignmentY(Component.CENTER_ALIGNMENT);
        return label;
    }

    public static JToggleButton createThemeToggle() {
        JToggleButton toggle = new JToggleButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                Color bgColor = isSelected() ? new Color(60, 60, 70) : UIConstants.inputBg();
                g2.setColor(bgColor);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), UIConstants.ROUND_SMALL, UIConstants.ROUND_SMALL));

                g2.setColor(isSelected() ? UIConstants.ACCENT_ORANGE : UIConstants.TEXT_SECONDARY_DARK);
                g2.setFont(new Font(UIConstants.FONT_NAME, Font.PLAIN, 16));
                g2.drawString(getText(), (getWidth() - g2.getFontMetrics().stringWidth(getText())) / 2, 17);
                g2.dispose();
            }
        };
        toggle.setFont(new Font(UIConstants.FONT_NAME, Font.PLAIN, 14));
        toggle.setForeground(UIConstants.text());
        toggle.setFocusPainted(false);
        toggle.setBorderPainted(false);
        toggle.setContentAreaFilled(false);
        toggle.setPreferredSize(new Dimension(50, 32));
        toggle.setCursor(new Cursor(Cursor.HAND_CURSOR));
        toggle.setOpaque(false);
        return toggle;
    }

    public static JToggleButton createImageVideoToggle(boolean isVideo) {
        JToggleButton toggle = new JToggleButton() {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                ButtonGroup group = (ButtonGroup) getClientProperty("group");
                boolean isSelected = isSelected();

                Color bgColor = isSelected ? UIConstants.PRIMARY : UIConstants.inputBg();
                g2.setColor(bgColor);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), UIConstants.ROUND_SMALL, UIConstants.ROUND_SMALL));

                if (isSelected) {
                    g2.setColor(new Color(255, 255, 255, 30));
                    g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight() / 2, UIConstants.ROUND_SMALL, UIConstants.ROUND_SMALL));
                }

                g2.setColor(isSelected ? Color.WHITE : UIConstants.textSecondary());
                g2.setFont(UIConstants.LABEL_FONT);
                FontMetrics fm = g2.getFontMetrics();
                String text = getText();
                int x = (getWidth() - fm.stringWidth(text)) / 2;
                int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(text, x, y);
                g2.dispose();
            }
        };
        toggle.setFont(UIConstants.LABEL_FONT);
        toggle.setForeground(UIConstants.text());
        toggle.setFocusPainted(false);
        toggle.setBorderPainted(false);
        toggle.setContentAreaFilled(false);
        toggle.setPreferredSize(new Dimension(90, 34));
        toggle.setCursor(new Cursor(Cursor.HAND_CURSOR));
        toggle.setOpaque(false);
        return toggle;
    }

    private static Color brighten(Color color, float fraction) {
        int red = Math.min(255, (int) (color.getRed() + (255 - color.getRed()) * fraction));
        int green = Math.min(255, (int) (color.getGreen() + (255 - color.getGreen()) * fraction));
        int blue = Math.min(255, (int) (color.getBlue() + (255 - color.getBlue()) * fraction));
        return new Color(red, green, blue);
    }
}