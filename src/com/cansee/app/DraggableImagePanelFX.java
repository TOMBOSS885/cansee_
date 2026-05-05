package com.cansee.app;

import com.cansee.app.UIConstants;
import com.cansee.app.UIConstantsFX;
import javafx.application.Platform;
import javafx.embed.swing.SwingFXUtils;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

/**
 * JavaFX equivalent of DraggableImagePanel.
 * Displays an image with zoom (scroll wheel) and pan (mouse drag) support.
 */
public class DraggableImagePanelFX extends BorderPane {

    private Label titleLabel;
    private ImageView imageView;
    private StackPane imageContainer;
    private double zoom = 1.0;
    private double fitZoom = 1.0;
    private double dragStartX;
    private double dragStartY;
    private double imageOffsetX = 0;
    private double imageOffsetY = 0;
    private Image originalImage;

    private boolean isDragging = false;
    private String currentTitle;

    public DraggableImagePanelFX(String title) {
        this.currentTitle = title;
        setMinSize(200, 200);

        boolean dark = UIConstantsFX.isDarkTheme;
        Color bgCard = dark ? UIConstantsFX.CARD_DARK : UIConstantsFX.CARD_LIGHT;
        Color textColor = dark ? UIConstantsFX.TEXT_DARK : UIConstantsFX.TEXT_LIGHT;
        Color surfaceContainer = dark ? UIConstantsFX.SURFACE_CONTAINER_DARK : UIConstantsFX.SURFACE_CONTAINER_LIGHT;
        Color borderColor = dark ? UIConstantsFX.BORDER_DARK : UIConstantsFX.BORDER_LIGHT;
        Color imageAreaBg = dark ? Color.rgb(15, 15, 18) : Color.rgb(230, 228, 235);

        setStyle(String.format(
            "-fx-background-color: #%s; -fx-border-color: #%s; -fx-border-width: 1; -fx-background-radius: 0;",
            toHex(bgCard), toHex(borderColor)
        ));

        // Title bar
        titleLabel = new Label(title);
        titleLabel.setFont(new javafx.scene.text.Font(UIConstantsFX.FONT_NAME, 16));
        titleLabel.setTextFill(textColor);
        titleLabel.setAlignment(Pos.CENTER);
        titleLabel.setPadding(new javafx.geometry.Insets(12, 0, 12, 0));
        titleLabel.setMaxWidth(Double.MAX_VALUE);
        titleLabel.setStyle(String.format("-fx-background-color: #%s;", toHex(surfaceContainer)));
        setTop(titleLabel);

        // Image area with scroll
        ScrollPane scrollPane = new ScrollPane();
        scrollPane.setPannable(false);
        scrollPane.setFitToWidth(false);
        scrollPane.setFitToHeight(false);
        scrollPane.setStyle(String.format(
            "-fx-background: #%s; -fx-border-width: 0; -fx-background-radius: 0;",
            toHex(imageAreaBg)
        ));

        imageContainer = new StackPane();
        imageContainer.setStyle(String.format("-fx-background-color: #%s;", toHex(imageAreaBg)));
        imageContainer.setOnMousePressed(this::onMousePressed);
        imageContainer.setOnMouseDragged(this::onMouseDragged);
        imageContainer.setOnMouseReleased(this::onMouseReleased);

        imageView = new ImageView();
        imageView.setPreserveRatio(true);
        imageView.setSmooth(true);
        imageView.setPickOnBounds(true);

        // Scroll wheel for zoom
        scrollPane.addEventFilter(ScrollEvent.ANY, event -> {
            if (originalImage == null) return;
            if (event.getEventType() == ScrollEvent.SCROLL) {
                int notches = (int) event.getDeltaY();
                if (notches == 0) return;

                double zoomDelta = notches > 0 ? UIConstants.ZOOM_STEP : -UIConstants.ZOOM_STEP;
                double newZoom = zoom + zoomDelta;
                if (newZoom < UIConstants.MIN_ZOOM) newZoom = UIConstants.MIN_ZOOM;
                if (newZoom > UIConstants.MAX_ZOOM) newZoom = UIConstants.MAX_ZOOM;

                // Zoom toward mouse position
                double mouseX = event.getX();
                double mouseY = event.getY();

                double oldScaledWidth = originalImage.getWidth() * zoom * fitZoom;
                double oldScaledHeight = originalImage.getHeight() * zoom * fitZoom;

                double containerW = scrollPane.getViewportBounds().getWidth();
                double containerH = scrollPane.getViewportBounds().getHeight();
                if (containerW <= 0) containerW = scrollPane.getWidth();
                if (containerH <= 0) containerH = scrollPane.getHeight();
                if (containerW <= 0 || containerH <= 0) { containerW = 500; containerH = 500; }

                double relativeX = (mouseX - containerW / 2.0 - imageOffsetX) / oldScaledWidth;
                double relativeY = (mouseY - containerH / 2.0 - imageOffsetY) / oldScaledHeight;

                double newScaledWidth = originalImage.getWidth() * newZoom * fitZoom;
                double newScaledHeight = originalImage.getHeight() * newZoom * fitZoom;

                imageOffsetX = mouseX - containerW / 2.0 - relativeX * newScaledWidth;
                imageOffsetY = mouseY - containerH / 2.0 - relativeY * newScaledHeight;

                zoom = newZoom;
                constrainOffset();
                updateImage();
                event.consume();
            }
        });

        imageContainer.getChildren().add(imageView);
        scrollPane.setContent(imageContainer);

        // Make scroll pane fill center
        setCenter(scrollPane);

        // Listen for resize to re-center
        widthProperty().addListener((obs, old, val) -> {
            if (originalImage != null) {
                computeFitZoom();
                centerImage();
            }
        });
        heightProperty().addListener((obs, old, val) -> {
            if (originalImage != null) {
                computeFitZoom();
                centerImage();
            }
        });
    }

    public void loadImage(File file) {
        if (file == null || !file.exists()) return;

        BufferedImage buf = null;
        try {
            buf = ImageIO.read(file);
        } catch (IOException ignored) {}

        if (buf == null) {
            try (ImageInputStream iis = ImageIO.createImageInputStream(file)) {
                if (iis != null) {
                    java.util.Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
                    if (readers.hasNext()) {
                        ImageReader reader = readers.next();
                        reader.setInput(iis);
                        buf = reader.read(0);
                        reader.dispose();
                    }
                }
            } catch (IOException ignored) {}
        }

        if (buf != null && buf.getWidth() > 0 && buf.getHeight() > 0) {
            originalImage = SwingFXUtils.toFXImage(buf, null);
        } else {
            try {
                Image fxImage = new Image(new FileInputStream(file));
                if (fxImage.getWidth() > 0 && fxImage.getHeight() > 0) {
                    originalImage = fxImage;
                }
            } catch (IOException ignored) {
                return;
            }
        }

        if (originalImage == null) return;

        zoom = 1.0;
        imageOffsetX = 0;
        imageOffsetY = 0;
        computeFitZoom();
        updateImage();
    }

    private void computeFitZoom() {
        double w = getWidth();
        double h = getHeight();
        double titleH = titleLabel == null ? 0 : 44; // approximate title height

        if (w <= 0 || h <= 0 || originalImage == null) {
            fitZoom = 1.0;
            return;
        }

        double viewW = w;
        double viewH = h - titleH;
        if (viewW <= 0 || viewH <= 0) {
            fitZoom = 1.0;
            return;
        }

        fitZoom = Math.min(viewW / originalImage.getWidth(), viewH / originalImage.getHeight());
        if (fitZoom > 1) fitZoom = 1;
    }

    private void updateImage() {
        if (originalImage == null || imageView == null) return;

        double newWidth = originalImage.getWidth() * zoom * fitZoom;
        double newHeight = originalImage.getHeight() * zoom * fitZoom;

        if (newWidth <= 0 || newHeight <= 0) return;

        imageView.setImage(originalImage);
        imageView.setFitWidth(newWidth);
        imageView.setFitHeight(newHeight);

        // Center within container
        double containerW = imageContainer.getWidth();
        double containerH = imageContainer.getHeight();
        if (containerW <= 0) containerW = 500;
        if (containerH <= 0) containerH = 500;

        double x = (containerW - newWidth) / 2 + imageOffsetX;
        double y = (containerH - newHeight) / 2 + imageOffsetY;

        imageView.setX(x);
        imageView.setY(y);
    }

    private void centerImage() {
        if (originalImage == null) return;
        imageOffsetX = 0;
        imageOffsetY = 0;
        updateImage();
    }

    public void clearImage() {
        originalImage = null;
        imageView.setImage(null);
        imageOffsetX = 0;
        imageOffsetY = 0;
        zoom = 1.0;
    }

    public void setTitle(String title) {
        if (titleLabel != null) {
            titleLabel.setText(title);
            currentTitle = title;
        }
    }

    public void applyTheme() {
        boolean dark = UIConstantsFX.isDarkTheme;
        Color bgCard = dark ? UIConstantsFX.CARD_DARK : UIConstantsFX.CARD_LIGHT;
        Color textColor = dark ? UIConstantsFX.TEXT_DARK : UIConstantsFX.TEXT_LIGHT;
        Color surfaceContainer = dark ? UIConstantsFX.SURFACE_CONTAINER_DARK : UIConstantsFX.SURFACE_CONTAINER_LIGHT;
        Color borderColor = dark ? UIConstantsFX.BORDER_DARK : UIConstantsFX.BORDER_LIGHT;
        Color imageAreaBg = dark ? Color.rgb(15, 15, 18) : Color.rgb(230, 228, 235);

        setStyle(String.format(
            "-fx-background-color: #%s; -fx-border-color: #%s; -fx-border-width: 1;",
            toHex(bgCard), toHex(borderColor)
        ));
        titleLabel.setTextFill(textColor);
        titleLabel.setStyle(String.format("-fx-background-color: #%s;", toHex(surfaceContainer)));
        imageContainer.setStyle(String.format("-fx-background-color: #%s;", toHex(imageAreaBg)));
    }

    private void onMousePressed(MouseEvent e) {
        if (originalImage == null) return;
        isDragging = true;
        dragStartX = e.getX();
        dragStartY = e.getY();
        e.consume();
    }

    private void onMouseDragged(MouseEvent e) {
        if (!isDragging || originalImage == null) return;

        double dx = e.getX() - dragStartX;
        double dy = e.getY() - dragStartY;

        imageOffsetX += dx;
        imageOffsetY += dy;

        dragStartX = e.getX();
        dragStartY = e.getY();

        constrainOffset();
        updateImage();
        e.consume();
    }

    private void onMouseReleased(MouseEvent e) {
        isDragging = false;
        e.consume();
    }

    private void constrainOffset() {
        if (originalImage == null) return;

        double containerW = imageContainer.getWidth();
        double containerH = imageContainer.getHeight();
        if (containerW <= 0 || containerH <= 0) return;

        double scaledWidth = originalImage.getWidth() * zoom * fitZoom;
        double scaledHeight = originalImage.getHeight() * zoom * fitZoom;

        double maxOffsetX = Math.max(0, (scaledWidth - containerW) / 2);
        double maxOffsetY = Math.max(0, (scaledHeight - containerH) / 2);

        imageOffsetX = Math.max(-maxOffsetX, Math.min(maxOffsetX, imageOffsetX));
        imageOffsetY = Math.max(-maxOffsetY, Math.min(maxOffsetY, imageOffsetY));
    }

    private String toHex(Color c) {
        return String.format("%02x%02x%02x", (int)(c.getRed()*255), (int)(c.getGreen()*255), (int)(c.getBlue()*255));
    }
}
