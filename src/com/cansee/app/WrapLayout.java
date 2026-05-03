package com.cansee.app;

import javax.swing.*;
import java.awt.*;

public class WrapLayout extends FlowLayout {
    private Dimension preferredLayoutSize;

    public WrapLayout(int align, int hgap, int vgap) {
        super(align, hgap, vgap);
    }

    public WrapLayout(int align) {
        super(align);
    }

    public WrapLayout() {
        super();
    }

    @Override
    public Dimension preferredLayoutSize(Container target) {
        Dimension dim = calculateLayoutSize(target, true);
        preferredLayoutSize = dim;
        return dim;
    }

    @Override
    public Dimension minimumLayoutSize(Container target) {
        return calculateLayoutSize(target, false);
    }

    private Dimension calculateLayoutSize(Container target, boolean preferred) {
        synchronized (target.getTreeLock()) {
            int width = target.getWidth();
            if (width == 0) {
                width = target.getPreferredSize().width;
            }

            int height = 0;
            int rowWidth = 0;
            int rowHeight = 0;
            int maxWidth = width == 0 ? Integer.MAX_VALUE : width;

            int componentCount = target.getComponentCount();
            for (int i = 0; i < componentCount; i++) {
                Component comp = target.getComponent(i);
                if (!comp.isVisible()) {
                    continue;
                }

                Dimension d = preferred ? comp.getPreferredSize() : comp.getMinimumSize();

                if (rowWidth + d.width > maxWidth) {
                    height += rowHeight + getVgap();
                    rowWidth = 0;
                    rowHeight = 0;
                }

                rowWidth += d.width + getHgap();
                rowHeight = Math.max(rowHeight, d.height);
            }

            height += rowHeight;

            Insets insets = target.getInsets();
            return new Dimension(
                    width == 0 ? rowWidth + insets.left + insets.right : width,
                    height + insets.top + insets.bottom
            );
        }
    }

    @Override
    public void layoutContainer(Container target) {
        synchronized (target.getTreeLock()) {
            Insets insets = target.getInsets();
            int maxWidth = target.getWidth() - insets.left - insets.right;
            if (maxWidth <= 0) {
                maxWidth = Integer.MAX_VALUE;
            }

            int x = insets.left;
            int y = insets.top;
            int rowHeight = 0;
            int i = 0;

            while (i < target.getComponentCount()) {
                Component comp = target.getComponent(i);
                if (!comp.isVisible()) {
                    i++;
                    continue;
                }

                Dimension d = comp.getPreferredSize();
                int compWidth = d.width;

                if (x + compWidth > insets.left + maxWidth && x > insets.left) {
                    x = insets.left;
                    y += rowHeight + getVgap();
                    rowHeight = 0;
                }

                comp.setBounds(x, y, compWidth, d.height);
                x += compWidth + getHgap();
                rowHeight = Math.max(rowHeight, d.height);
                i++;
            }
        }
    }
}