package com.cansee.app;

import com.cansee.app.UIConstants;
import com.cansee.app.UIConstantsFX;
import com.cansee.gui.AdvancedParamsDialogFX;
import com.cansee.gui.AdvancedParamsDialogFX.AdvancedParams;
import com.cansee.gui.AdvancedParamsDialogFX.BatchStrategy;
import com.cansee.util.ImageProcessor;
import com.cansee.util.ModelScanner;
import com.cansee.util.VideoProcessor;

import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Orientation;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.ScrollEvent;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.stage.DirectoryChooser;
import javafx.stage.FileChooser;
import javafx.stage.Modality;
import javafx.stage.Stage;
import javafx.stage.WindowEvent;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.imageio.ImageIO;

/**
 * JavaFX re-implementation of the Real-ESRGAN GUI.
 * All business logic (util package) remains unchanged.
 */
public class MainFrameFX {

    private static final String PROJECT_ROOT = System.getProperty("user.dir")
            .replace("/cansee_", "")
            .replace("\\cansee_", "");
    private static final String DEFAULT_WEIGHTS_DIR = PROJECT_ROOT + "/weights";
    private static final String INPUT_DIR = PROJECT_ROOT + "/inputs";
    private static final int MAX_VIDEO_PREVIEW_SECONDS = 20;
    private static final int MAX_RESOLUTION = 20000;

    // Top panel controls
    private ToggleButton imageVideoToggle;
    private Label modelFolderLabel;
    private Button selectModelFolderButton;
    private ComboBox<String> modelComboBox;
    private ComboBox<Integer> scaleComboBox;
    private ComboBox<Integer> iterationComboBox;
    private CheckBox faceEnhanceCheckBox;
    private ToggleButton themeToggle;
    private Button importButton;
    private Button startButton;
    private Button saveAsButton;
    private Button advancedParamsButton;

    // Center panel
    private DraggableImagePanelFX leftImagePanel;
    private DraggableImagePanelFX rightImagePanel;
    private ListView<File> batchListView;
    private ObservableList<File> batchFilesObservable;
    private SplitPane verticalSplitPane;

    // Bottom panel
    private Label statusLabel;
    private Label resolutionWarningLabel;
    private Label progressLabel;
    private ProgressBar progressBar;
    private Button detailsButton;
    private TextArea outputLogArea;
    private ScrollPane outputScrollPane;
    private boolean logExpanded = false;

    // Iteration navigation
    private Button previousIterationButton;
    private Button nextIterationButton;
    private Label iterationViewLabel;

    private PrintStream logPrinter;
    private AdvancedParams advancedParams;

    private File selectedFile;
    private File processedFile;
    private List<String> availableModels;
    private List<File> iterationFiles;
    private List<File> batchFiles;
    private Map<File, List<File>> batchIterationsMap;
    private Map<File, Set<File>> savedIterations;
    private int currentIterationIndex;
    private int currentBatchIndex;
    private ExecutorService executorService;

    private String currentModelFolder;
    private boolean isVideoMode = false;
    private final Map<File, int[]> resolutionCache = new HashMap<>();

    public MainFrameFX() {
        executorService = Executors.newSingleThreadExecutor();
        currentModelFolder = DEFAULT_WEIGHTS_DIR;
        iterationFiles = new ArrayList<>();
        batchFiles = new ArrayList<>();
        batchIterationsMap = new HashMap<>();
        savedIterations = new HashMap<>();
        currentIterationIndex = -1;
        currentBatchIndex = -1;
        advancedParams = AdvancedParams.defaults();
        batchFilesObservable = FXCollections.observableArrayList();
        MainFrame.cleanupResultsTempFiles();
    }

    public void show(Stage stage) {
        stage.setTitle(UIConstantsFX.APP_TITLE);
        stage.setWidth(1280);
        stage.setHeight(800);
        stage.setMinWidth(900);
        stage.setMinHeight(600);
        stage.setOnCloseRequest(this::handleWindowClosing);

        BorderPane root = new BorderPane();
        root.setTop(createTopPanel());
        root.setCenter(createCenterPanelWithLog());
        root.setBottom(createBottomPanel());

        applyTheme(root);

        boolean dark = UIConstantsFX.isDarkTheme;
        Color bgScene = dark ? UIConstantsFX.BG_COLOR_DARK : UIConstantsFX.BG_COLOR_LIGHT;
        Scene scene = new Scene(root, bgScene);
        stage.setScene(scene);
        stage.show();

        loadModels(currentModelFolder);
    }

    private void handleWindowClosing(WindowEvent event) {
        List<File> unsavedFiles = getUnsavedGeneratedFiles();
        if (unsavedFiles.isEmpty()) {
            cleanupAndDispose();
            return;
        }
        int count = unsavedFiles.size();
        String message = "有 " + count + " 张生成的图片尚未保存，是否放弃保存并关闭程序？";

        boolean dark = UIConstantsFX.isDarkTheme;
        Color alertBg = dark ? UIConstantsFX.BG_COLOR_DARK : UIConstantsFX.BG_COLOR_LIGHT;
        Color alertText = dark ? UIConstantsFX.TEXT_DARK : UIConstantsFX.TEXT_LIGHT;

        Alert alert = new Alert(Alert.AlertType.WARNING, message, ButtonType.YES, ButtonType.NO);
        alert.setTitle("确认关闭");
        alert.setHeaderText(null);
        alert.initModality(Modality.APPLICATION_MODAL);
        alert.getDialogPane().setMinWidth(480);
        alert.getDialogPane().setPrefWidth(520);
        alert.getDialogPane().setMinHeight(160);
        alert.getDialogPane().setPrefHeight(180);
        // Apply theme background and text color to alert
        alert.getDialogPane().setStyle(String.format(
            "-fx-background-color: #%s; -fx-background-radius: 8; -fx-text-fill: #%s;",
            toHex(alertBg), toHex(alertText)
        ));

        Optional<ButtonType> result = alert.showAndWait();
        if (result.isPresent() && result.get() == ButtonType.YES) {
            deleteGeneratedFiles(unsavedFiles);
            cleanupAndDispose();
        } else {
            event.consume();
            File latestUnsaved = unsavedFiles.get(unsavedFiles.size() - 1);
            showUnsavedImage(latestUnsaved);
        }
    }

    private List<File> getUnsavedGeneratedFiles() {
        List<File> unsaved = new ArrayList<>();
        for (Map.Entry<File, List<File>> entry : batchIterationsMap.entrySet()) {
            File sourceFile = entry.getKey();
            List<File> iterations = entry.getValue();
            Set<File> saved = savedIterations.getOrDefault(sourceFile, new HashSet<>());
            for (File iteration : iterations) {
                if (!saved.contains(iteration)) {
                    unsaved.add(iteration);
                }
            }
        }
        return unsaved;
    }

    private void deleteGeneratedFiles(List<File> files) {
        for (File f : files) {
            try {
                Files.deleteIfExists(f.toPath());
            } catch (Exception ignored) {}
        }
        try {
            File inputsDir = new File(INPUT_DIR);
            File[] tempFiles = inputsDir.listFiles((dir, name) -> name.startsWith("temp_"));
            if (tempFiles != null) {
                for (File f : tempFiles) {
                    try {
                        Files.deleteIfExists(f.toPath());
                    } catch (Exception ignored) {}
                }
            }
        } catch (Exception ignored) {}
    }

    private void showUnsavedImage(File imageFile) {
        for (int i = 0; i < batchFiles.size(); i++) {
            File batchFile = batchFiles.get(i);
            List<File> iterations = batchIterationsMap.get(batchFile);
            if (iterations != null && iterations.contains(imageFile)) {
                batchListView.getSelectionModel().select(i);
                int idx = iterations.indexOf(imageFile);
                currentBatchIndex = i;
                selectedFile = batchFile;
                iterationFiles = new ArrayList<>(iterations);
                showIteration(idx);
                return;
            }
        }
    }

    private void cleanupAndDispose() {
        executorService.shutdown();
        MainFrame.cleanupResultsTempFiles();
    }

    // ─────────────────── THEME ───────────────────

    private void applyTheme(BorderPane root) {
        boolean dark = UIConstantsFX.isDarkTheme;
        Color bgColor = dark ? UIConstantsFX.BG_COLOR_DARK : UIConstantsFX.BG_COLOR_LIGHT;
        Color panelColor = dark ? UIConstantsFX.PANEL_DARK : UIConstantsFX.PANEL_LIGHT;
        Color surfaceContainer = dark ? UIConstantsFX.SURFACE_CONTAINER_DARK : UIConstantsFX.SURFACE_CONTAINER_LIGHT;
        Color textColor = dark ? UIConstantsFX.TEXT_DARK : UIConstantsFX.TEXT_LIGHT;
        Color textSec = dark ? UIConstantsFX.TEXT_SECONDARY_DARK : UIConstantsFX.TEXT_SECONDARY_LIGHT;
        Color borderColor = dark ? UIConstantsFX.BORDER_DARK : UIConstantsFX.BORDER_LIGHT;
        Color inputBg = dark ? UIConstantsFX.INPUT_BG_DARK : UIConstantsFX.INPUT_BG_LIGHT;

        String css = String.join("\n",
            ".root {",
            "    -fx-background-color: #" + toHex(bgColor) + ";",
            "}",
            ".panel {",
            "    -fx-background-color: #" + toHex(panelColor) + ";",
            "    -fx-border-color: #" + toHex(borderColor) + ";",
            "    -fx-border-width: 1;",
            "}",
            ".panel-dark {",
            "    -fx-background-color: #" + toHex(surfaceContainer) + ";",
            "}",
            ".text-primary {",
            "    -fx-fill: #" + toHex(textColor) + ";",
            "}",
            ".text-secondary {",
            "    -fx-fill: #" + toHex(textSec) + ";",
            "}",
            ".button {",
            "    -fx-background-color: #" + toHex(UIConstantsFX.PRIMARY) + ";",
            "    -fx-text-fill: white;",
            "    -fx-background-radius: 6;",
            "    -fx-cursor: hand;",
            "}",
            ".button-secondary {",
            "    -fx-background-color: #" + toHex(inputBg) + ";",
            "    -fx-text-fill: #" + toHex(textSec) + ";",
            "    -fx-background-radius: 6;",
            "    -fx-border-color: #" + toHex(borderColor) + ";",
            "    -fx-border-width: 1;",
            "    -fx-border-radius: 6;",
            "    -fx-cursor: hand;",
            "}",
            ".combo-box {",
            "    -fx-background-radius: 6;",
            "    -fx-background-color: #" + toHex(inputBg) + ";",
            "    -fx-border-color: #" + toHex(borderColor) + ";",
            "    -fx-border-radius: 6;",
            "    -fx-border-width: 1;",
            "}",
            ".text-area {",
            "    -fx-background-color: #" + toHex(inputBg) + ";",
            "    -fx-text-fill: #" + toHex(textColor) + ";",
            "    -fx-background-radius: 4;",
            "}",
            ".progress-bar {",
            "    -fx-accent: #" + toHex(UIConstantsFX.PRIMARY) + ";",
            "}"
        );
        try {
            root.getStylesheets().clear();
            root.getStylesheets().add("data:text/css," + css.replace("#", "%23").replace("\n", "%0A").replace(" ", "%20"));
        } catch (Exception e) {
            // CSS injection via stylesheet URL may not work in all environments
        }
        root.setStyle(String.format("-fx-background-color: #%s;", toHex(bgColor)));
    }

    private String toHex(Color c) {
        return String.format("%02x%02x%02x", (int)(c.getRed()*255), (int)(c.getGreen()*255), (int)(c.getBlue()*255));
    }

    private void toggleTheme(BorderPane root) {
        UIConstantsFX.isDarkTheme = !UIConstantsFX.isDarkTheme;
        applyTheme(root);
        themeToggle.setText(UIConstantsFX.isDarkTheme ? "🌙" : "☀️");
    }

    // ─────────────────── TOP PANEL ───────────────────

    private Node createTopPanel() {
        boolean dark = UIConstantsFX.isDarkTheme;
        Color panelColor = dark ? UIConstantsFX.PANEL_DARK : UIConstantsFX.PANEL_LIGHT;
        Color textColor = dark ? UIConstantsFX.TEXT_DARK : UIConstantsFX.TEXT_LIGHT;
        Color textSec = dark ? UIConstantsFX.TEXT_SECONDARY_DARK : UIConstantsFX.TEXT_SECONDARY_LIGHT;
        Color inputBg = dark ? UIConstantsFX.INPUT_BG_DARK : UIConstantsFX.INPUT_BG_LIGHT;
        Color borderColor = dark ? UIConstantsFX.BORDER_DARK : UIConstantsFX.BORDER_LIGHT;

        FlowPane panel = new FlowPane(Orientation.HORIZONTAL, 8, 8);
        panel.setPadding(new Insets(8, 10, 8, 10));
        panel.setPrefWrapLength(1200);
        panel.setStyle(String.format("-fx-background-color: #%s;", toHex(panelColor)));

        // Image/Video toggle
        imageVideoToggle = new ToggleButton("图片模式");
        imageVideoToggle.setStyle(String.format(
            "-fx-background-radius: 6; -fx-background-color: #%s; -fx-text-fill: #%s; -fx-font-size: 14px; -fx-cursor: hand; -fx-min-width: 90; -fx-min-height: 34;",
            toHex(inputBg), toHex(textSec)
        ));
        imageVideoToggle.setOnAction(e -> {
            isVideoMode = !isVideoMode;
            imageVideoToggle.setText(isVideoMode ? "视频模式" : "图片模式");
            updateImportButtonText();
        });
        panel.getChildren().add(imageVideoToggle);

        panel.getChildren().add(makeSeparator());

        // Model folder row
        Label modelDirLbl = new Label("模型目录");
        modelDirLbl.setFont(new Font(UIConstantsFX.FONT_NAME, 14));
        modelDirLbl.setTextFill(textSec);
        panel.getChildren().add(modelDirLbl);

        modelFolderLabel = new Label(truncatePath(currentModelFolder));
        modelFolderLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 12));
        modelFolderLabel.setTextFill(textSec);
        modelFolderLabel.setStyle(String.format(
            "-fx-background-color: #%s; -fx-background-radius: 6; -fx-padding: 4 8 4 8; -fx-border-color: #%s; -fx-border-radius: 6; -fx-border-width: 1;",
            toHex(inputBg), toHex(borderColor)
        ));
        modelFolderLabel.setPrefWidth(200);
        panel.getChildren().add(modelFolderLabel);

        selectModelFolderButton = makeButton("选择", () -> onSelectModelFolder());
        panel.getChildren().add(selectModelFolderButton);

        panel.getChildren().add(makeSeparator());

        // Model selector
        Label modelLbl = new Label("模型");
        modelLbl.setFont(new Font(UIConstantsFX.FONT_NAME, 14));
        modelLbl.setTextFill(textColor);
        panel.getChildren().add(modelLbl);

        modelComboBox = new ComboBox<>();
        modelComboBox.setPrefWidth(220);
        modelComboBox.setStyle(String.format(
            "-fx-background-radius: 6; -fx-background-color: #%s; -fx-border-color: #%s; -fx-border-radius: 6; -fx-border-width: 1; -fx-font-size: 14px; -fx-text-fill: #%s; -fx-padding: 4 10 4 10;",
            toHex(inputBg), toHex(borderColor), toHex(textColor)
        ));
        panel.getChildren().add(modelComboBox);

        panel.getChildren().add(makeSeparator());

        // Scale selector
        Label scaleLbl = new Label("放大");
        scaleLbl.setFont(new Font(UIConstantsFX.FONT_NAME, 14));
        scaleLbl.setTextFill(textColor);
        panel.getChildren().add(scaleLbl);

        scaleComboBox = new ComboBox<>(FXCollections.observableArrayList(2, 3, 4));
        scaleComboBox.getSelectionModel().select(0);
        scaleComboBox.setPrefWidth(100);
        scaleComboBox.setStyle(String.format(
            "-fx-background-radius: 6; -fx-background-color: #%s; -fx-border-color: #%s; -fx-border-radius: 6; -fx-border-width: 1; -fx-font-size: 14px; -fx-text-fill: #%s;",
            toHex(inputBg), toHex(borderColor), toHex(textColor)
        ));
        scaleComboBox.getSelectionModel().selectedItemProperty().addListener((obs, old, val) -> {
            if (!batchFiles.isEmpty()) checkBatchResolutions();
            else if (selectedFile != null) checkResolutionLimit();
        });
        panel.getChildren().add(scaleComboBox);

        panel.getChildren().add(makeSeparator());

        // Face enhance checkbox
        faceEnhanceCheckBox = new CheckBox("人脸增强");
        faceEnhanceCheckBox.setFont(new Font(UIConstantsFX.FONT_NAME, 14));
        faceEnhanceCheckBox.setTextFill(textSec);
        faceEnhanceCheckBox.setStyle("-fx-cursor: hand;");
        panel.getChildren().add(faceEnhanceCheckBox);

        panel.getChildren().add(makeSeparator());

        // Iteration selector
        Label iterLbl = new Label("迭代");
        iterLbl.setFont(new Font(UIConstantsFX.FONT_NAME, 14));
        iterLbl.setTextFill(textColor);
        panel.getChildren().add(iterLbl);

        iterationComboBox = new ComboBox<>(FXCollections.observableArrayList(1, 2, 3, 4, 5));
        iterationComboBox.getSelectionModel().select(0);
        iterationComboBox.setPrefWidth(100);
        iterationComboBox.setStyle(String.format(
            "-fx-background-radius: 6; -fx-background-color: #%s; -fx-border-color: #%s; -fx-border-radius: 6; -fx-border-width: 1; -fx-font-size: 14px; -fx-text-fill: #%s;",
            toHex(inputBg), toHex(borderColor), toHex(textColor)
        ));
        iterationComboBox.getSelectionModel().selectedItemProperty().addListener((obs, old, val) -> {
            if (!batchFiles.isEmpty()) checkBatchResolutions();
            else if (selectedFile != null) checkResolutionLimit();
        });
        panel.getChildren().add(iterationComboBox);

        // Spacer
        Region spacer = new Region();
        spacer.setPrefWidth(10);
        panel.getChildren().add(spacer);

        // Theme toggle
        themeToggle = new ToggleButton(UIConstantsFX.isDarkTheme ? "🌙" : "☀️");
        themeToggle.setStyle(String.format(
            "-fx-background-radius: 6; -fx-background-color: #%s; -fx-font-size: 18px; -fx-cursor: hand; -fx-min-width: 50; -fx-min-height: 34;",
            toHex(inputBg)
        ));
        themeToggle.setOnAction(e -> {
            // Need reference to root, but we don't have it here
            // We'll handle this via a callback or just recreate
            UIConstantsFX.isDarkTheme = !UIConstantsFX.isDarkTheme;
            applyDarkTheme(panel);
            themeToggle.setText(UIConstantsFX.isDarkTheme ? "🌙" : "☀️");
        });
        panel.getChildren().add(themeToggle);

        Region spacer2 = new Region();
        spacer2.setPrefWidth(10);
        panel.getChildren().add(spacer2);

        // Action buttons
        importButton = makeActionButton("导入图片", "5C6BC0");
        importButton.setOnAction(this::onImportFile);
        panel.getChildren().add(importButton);

        startButton = makeActionButton("开始处理", "4CAF50");
        startButton.setDisable(true);
        startButton.setOnAction(e -> onStartProcessing());
        panel.getChildren().add(startButton);

        saveAsButton = makeActionButton("另存为", "828282");
        saveAsButton.setDisable(true);
        saveAsButton.setOnAction(e -> onSaveAs());
        panel.getChildren().add(saveAsButton);

        advancedParamsButton = makeActionButton("参数设置", "5C6BC0");
        advancedParamsButton.setOnAction(e -> onAdvancedParams());
        panel.getChildren().add(advancedParamsButton);

        return panel;
    }

    private void applyDarkTheme(Node node) {
        boolean dark = UIConstantsFX.isDarkTheme;
        Color panelColor = dark ? UIConstantsFX.PANEL_DARK : UIConstantsFX.PANEL_LIGHT;
        Color bgColor = dark ? UIConstantsFX.BG_COLOR_DARK : UIConstantsFX.BG_COLOR_LIGHT;
        Color textColor = dark ? UIConstantsFX.TEXT_DARK : UIConstantsFX.TEXT_LIGHT;
        Color textSec = dark ? UIConstantsFX.TEXT_SECONDARY_DARK : UIConstantsFX.TEXT_SECONDARY_LIGHT;
        Color inputBg = dark ? UIConstantsFX.INPUT_BG_DARK : UIConstantsFX.INPUT_BG_LIGHT;
        Color borderColor = dark ? UIConstantsFX.BORDER_DARK : UIConstantsFX.BORDER_LIGHT;

        if (node instanceof FlowPane) {
            FlowPane fp = (FlowPane) node;
            fp.setStyle(String.format("-fx-background-color: #%s;", toHex(panelColor)));
        } else if (node instanceof BorderPane) {
            BorderPane bp = (BorderPane) node;
            bp.setStyle(String.format("-fx-background-color: #%s;", toHex(bgColor)));
        }

        // Update button styles
        if (node instanceof Button) {
            Button btn = (Button) node;
            // Only secondary buttons
        }
    }

    private Node makeSeparator() {
        Separator sep = new Separator(Orientation.VERTICAL);
        sep.setPrefWidth(1);
        sep.setMaxHeight(24);
        sep.setStyle("-fx-background-color: #" + toHex(UIConstantsFX.isDarkTheme ? UIConstantsFX.BORDER_DARK : UIConstantsFX.BORDER_LIGHT) + ";");
        return sep;
    }

    private Button makeButton(String text, Runnable action) {
        Button btn = new Button(text);
        boolean dark = UIConstantsFX.isDarkTheme;
        Color inputBg = dark ? UIConstantsFX.INPUT_BG_DARK : UIConstantsFX.INPUT_BG_LIGHT;
        Color textSec = dark ? UIConstantsFX.TEXT_SECONDARY_DARK : UIConstantsFX.TEXT_SECONDARY_LIGHT;
        Color borderColor = dark ? UIConstantsFX.BORDER_DARK : UIConstantsFX.BORDER_LIGHT;
        btn.setStyle(String.format(
            "-fx-background-radius: 6; -fx-background-color: #%s; -fx-text-fill: #%s; -fx-font-size: 13px; -fx-cursor: hand; -fx-padding: 4 12 4 12; -fx-border-color: #%s; -fx-border-radius: 6; -fx-border-width: 1;",
            toHex(inputBg), toHex(textSec), toHex(borderColor)
        ));
        btn.setOnAction(e -> action.run());
        return btn;
    }

    private Button makeActionButton(String text, String bgHex) {
        Button btn = new Button(text);
        btn.setStyle(String.format(
            "-fx-background-radius: 10; -fx-background-color: #%s; -fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold; -fx-cursor: hand; -fx-min-width: 110; -fx-min-height: 40; -fx-padding: 0 16 0 16;",
            bgHex
        ));
        return btn;
    }

    private void updateImportButtonText() {
        importButton.setText(isVideoMode ? "导入视频" : "导入图片");
        leftImagePanel.setTitle(isVideoMode ? "原始视频" : "原始图片");
        rightImagePanel.setTitle(isVideoMode ? "处理结果" : "处理结果");
        if (iterationComboBox != null) {
            iterationComboBox.setDisable(isVideoMode);
        }
        if (iterationViewLabel != null) {
            iterationViewLabel.setText(isVideoMode ? "视频模式不支持迭代查看" : "当前显示: 最终结果");
        }
        if (previousIterationButton != null) previousIterationButton.setDisable(true);
        if (nextIterationButton != null) nextIterationButton.setDisable(true);
    }

    // ─────────────────── CENTER PANEL ───────────────────

    private Node createCenterPanelWithLog() {
        boolean dark = UIConstantsFX.isDarkTheme;
        Color panelColor = dark ? UIConstantsFX.PANEL_DARK : UIConstantsFX.PANEL_LIGHT;
        Color bgColor = dark ? UIConstantsFX.BG_COLOR_DARK : UIConstantsFX.BG_COLOR_LIGHT;

        // Left: batch list + right: image area, with vertical split for log
        verticalSplitPane = new SplitPane();
        verticalSplitPane.setOrientation(Orientation.VERTICAL);
        verticalSplitPane.setDividerPosition(0, 0.85);
        verticalSplitPane.setCache(true);
        // verticalSplitPane.setDividerSize removed (not available in JavaFX 21)

        SplitPane horizontalSplit = new SplitPane();
        horizontalSplit.setOrientation(Orientation.HORIZONTAL);
        horizontalSplit.setDividerPosition(0, 0.15);
        horizontalSplit.setCache(true);
        // horizontalSplit.setDividerSize removed (not available in JavaFX 21)
        horizontalSplit.getItems().add(createBatchListPanel());
        horizontalSplit.getItems().add(createImageAreaPanel());

        // Bottom log container
        VBox logContainer = new VBox(0);
        logContainer.setStyle(String.format("-fx-background-color: #%s;", toHex(panelColor)));

        outputScrollPane = new ScrollPane();
        outputScrollPane.setVisible(false);
        outputScrollPane.setPrefHeight(150);
        outputScrollPane.setFitToWidth(true);
        outputScrollPane.setFitToHeight(true);
        outputScrollPane.setStyle(String.format("-fx-background-color: #%s;", toHex(panelColor)));

        outputLogArea = new TextArea();
        outputLogArea.setEditable(false);
        outputLogArea.setFont(new Font("Monospaced", 12));
        outputLogArea.setWrapText(true);
        outputLogArea.setStyle(String.format(
            "-fx-background-color: #%s; -fx-text-fill: #%s; -fx-control-inner-background: #%s;",
            toHex(bgColor), toHex(UIConstantsFX.TEXT_SECONDARY_DARK), toHex(bgColor)
        ));
        outputLogArea.setMaxWidth(Double.MAX_VALUE);
        outputScrollPane.setContent(outputLogArea);
        VBox.setVgrow(outputScrollPane, Priority.ALWAYS);
        logContainer.getChildren().add(outputScrollPane);

        verticalSplitPane.getItems().add(horizontalSplit);
        verticalSplitPane.getItems().add(logContainer);

        return verticalSplitPane;
    }

    private Node createBatchListPanel() {
        boolean dark = UIConstantsFX.isDarkTheme;
        Color panelColor = dark ? UIConstantsFX.PANEL_DARK : UIConstantsFX.PANEL_LIGHT;
        Color borderColor = dark ? UIConstantsFX.BORDER_DARK : UIConstantsFX.BORDER_LIGHT;
        Color inputBg = dark ? UIConstantsFX.INPUT_BG_DARK : UIConstantsFX.INPUT_BG_LIGHT;
        Color textColor = dark ? UIConstantsFX.TEXT_DARK : UIConstantsFX.TEXT_LIGHT;

        VBox panel = new VBox(0);
        panel.setPrefWidth(150);
        panel.setCache(true);
        panel.setStyle(String.format("-fx-background-color: #%s; -fx-border-color: #%s; -fx-border-width: 1;", toHex(panelColor), toHex(borderColor)));

        Label title = new Label("批次列表");
        title.setFont(new Font(UIConstantsFX.FONT_NAME, 13));
        title.setTextFill(dark ? UIConstantsFX.TEXT_SECONDARY_DARK : UIConstantsFX.TEXT_SECONDARY_LIGHT);
        title.setAlignment(Pos.CENTER);
        title.setPadding(new Insets(5, 0, 5, 0));
        title.setMaxWidth(Double.MAX_VALUE);
        panel.getChildren().add(title);

        batchListView = new ListView<>(batchFilesObservable);
        Color defaultCellBg = dark ? UIConstantsFX.INPUT_BG_DARK : UIConstantsFX.INPUT_BG_LIGHT;
        Color defaultCellText = dark ? UIConstantsFX.TEXT_DARK : UIConstantsFX.TEXT_LIGHT;
        Color selectedCellBg = dark ? Color.rgb(70, 70, 90) : Color.rgb(180, 180, 210);
        Color selectedCellText = dark ? Color.rgb(230, 230, 245) : Color.rgb(30, 30, 40);
        Color hoverCellBg = dark ? Color.rgb(70, 70, 80) : Color.rgb(210, 210, 220);

        final Font cellFont = new Font(UIConstantsFX.FONT_NAME, 11);
        batchListView.setCellFactory(lv -> new ListCell<File>() {
            @Override
            protected void updateItem(File f, boolean empty) {
                super.updateItem(f, empty);
                if (empty || f == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    int scale = scaleComboBox != null && scaleComboBox.getValue() != null ? scaleComboBox.getValue() : 2;
                    int iterations = iterationComboBox != null && iterationComboBox.getValue() != null ? iterationComboBox.getValue() : 1;
                    int[] res = getCachedResolution(f);
                    String name = f.getName();
                    if (res != null) {
                        int finalW = (int) (res[0] * Math.pow(scale, iterations));
                        int finalH = (int) (res[1] * Math.pow(scale, iterations));
                        boolean safe = finalW <= MAX_RESOLUTION && finalH <= MAX_RESOLUTION;
                        String text = safe
                            ? name + "  " + res[0] + "×" + res[1] + " → " + finalW + "×" + finalH
                            : "⚠ " + name + "  " + res[0] + "×" + res[1] + " → " + finalW + "×" + finalH + " 超限";
                        setText(text);
                        setTextFill(safe ? defaultCellText : Color.RED);
                    } else {
                        setText(name);
                        setTextFill(defaultCellText);
                    }
                    setFont(cellFont);
                }
            }
        });
        String listCellCss = String.format(
            ".list-cell { -fx-background-color: #%s; -fx-text-fill: #%s; }" +
            ".list-cell:selected { -fx-background-color: #%s; -fx-text-fill: #%s; }" +
            ".list-cell:hover { -fx-background-color: #%s; }" +
            ".list-cell:empty { -fx-background-color: #%s; }",
            toHex(defaultCellBg), toHex(defaultCellText),
            toHex(selectedCellBg), toHex(selectedCellText),
            toHex(hoverCellBg),
            toHex(defaultCellBg)
        );
        batchListView.setStyle(String.format(
            "-fx-background-color: #%s; -fx-control-inner-background: #%s; -fx-control-inner-background-alt: #%s;",
            toHex(defaultCellBg), toHex(defaultCellBg), toHex(defaultCellBg)
        ));
        batchListView.setCache(true);
        batchListView.getStylesheets().clear();
        try {
            batchListView.getStylesheets().add("data:text/css," + listCellCss.replace("#", "%23").replace("\n", "%0A").replace(" ", "%20"));
        } catch (Exception ignored) {}
        batchListView.getSelectionModel().selectedItemProperty().addListener((obs, old, selected) -> {
            if (selected != null && selected.exists()) {
                currentBatchIndex = batchListView.getSelectionModel().getSelectedIndex();
                leftImagePanel.loadImage(selected);
                selectedFile = selected;
                iterationFiles = batchIterationsMap.getOrDefault(selected, new ArrayList<>());
                if (!iterationFiles.isEmpty()) {
                    currentIterationIndex = iterationFiles.size() - 1;
                    showIteration(currentIterationIndex);
                    processedFile = iterationFiles.get(currentIterationIndex);
                    saveAsButton.setDisable(false);
                } else {
                    rightImagePanel.clearImage();
                    saveAsButton.setDisable(true);
                }
                previousIterationButton.setDisable(iterationFiles.size() <= 1);
                nextIterationButton.setDisable(true);
                startButton.setDisable(false);
            }
        });
        VBox.setVgrow(batchListView, Priority.ALWAYS);
        panel.getChildren().add(batchListView);

        return panel;
    }

    private Node createImageAreaPanel() {
        boolean dark = UIConstantsFX.isDarkTheme;
        Color bgColor = dark ? UIConstantsFX.BG_COLOR_DARK : UIConstantsFX.BG_COLOR_LIGHT;

        VBox container = new VBox(0);
        container.setStyle(String.format("-fx-background-color: #%s;", toHex(bgColor)));

        // Image split pane
        SplitPane imageSplit = new SplitPane();
        imageSplit.setOrientation(Orientation.HORIZONTAL);
        imageSplit.setDividerPosition(0, 0.5);
        // imageSplit.setDividerSize removed (not available in JavaFX 21)

        leftImagePanel = new DraggableImagePanelFX("原始图片");
        rightImagePanel = new DraggableImagePanelFX("处理结果");

        imageSplit.getItems().add(leftImagePanel);
        imageSplit.getItems().add(rightImagePanel);

        // Iteration navigation panel
        HBox iterationPanel = new HBox(10);
        iterationPanel.setAlignment(Pos.CENTER);
        iterationPanel.setPadding(new Insets(5, 0, 5, 0));
        iterationPanel.setStyle(String.format("-fx-background-color: #%s;", toHex(dark ? UIConstantsFX.PANEL_DARK : UIConstantsFX.PANEL_LIGHT)));

        previousIterationButton = new Button("上一代");
        previousIterationButton.setDisable(true);
        previousIterationButton.setStyle("-fx-background-radius: 6; -fx-font-size: 13px;");
        previousIterationButton.setOnAction(e -> showIteration(currentIterationIndex - 1));

        iterationViewLabel = new Label("当前显示: 最终结果");
        iterationViewLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 13));
        iterationViewLabel.setTextFill(dark ? UIConstantsFX.TEXT_DARK : UIConstantsFX.TEXT_LIGHT);

        nextIterationButton = new Button("下一代");
        nextIterationButton.setDisable(true);
        nextIterationButton.setStyle("-fx-background-radius: 6; -fx-font-size: 13px;");
        nextIterationButton.setOnAction(e -> showIteration(currentIterationIndex + 1));

        iterationPanel.getChildren().addAll(previousIterationButton, iterationViewLabel, nextIterationButton);

        container.getChildren().addAll(imageSplit, iterationPanel);
        VBox.setVgrow(imageSplit, Priority.ALWAYS);

        return container;
    }

    // ─────────────────── BOTTOM PANEL ───────────────────

    private Node createBottomPanel() {
        boolean dark = UIConstantsFX.isDarkTheme;
        Color panelColor = dark ? UIConstantsFX.PANEL_DARK : UIConstantsFX.PANEL_LIGHT;
        Color textSec = dark ? UIConstantsFX.TEXT_SECONDARY_DARK : UIConstantsFX.TEXT_SECONDARY_LIGHT;
        Color textColor = dark ? UIConstantsFX.TEXT_DARK : UIConstantsFX.TEXT_LIGHT;

        HBox topRow = new HBox(20);
        topRow.setPadding(new Insets(5, 10, 5, 10));
        topRow.setAlignment(Pos.CENTER_LEFT);
        topRow.setStyle(String.format("-fx-background-color: #%s; -fx-min-height: 45;", toHex(panelColor)));

        Label inputTypeLabel = new Label("图片");
        inputTypeLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 13));
        inputTypeLabel.setTextFill(textSec);

        statusLabel = new Label(UIConstantsFX.STATUS_READY);
        statusLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 13));
        statusLabel.setTextFill(textSec);

        resolutionWarningLabel = new Label();
        resolutionWarningLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 13));
        resolutionWarningLabel.setTextFill(UIConstantsFX.ACCENT_ORANGE);
        resolutionWarningLabel.setVisible(false);

        progressLabel = new Label("");
        progressLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 13));
        progressLabel.setTextFill(textSec);

        progressBar = new ProgressBar(0);
        progressBar.setPrefWidth(150);
        progressBar.setVisible(false);
        progressBar.setStyle("-fx-accent: #" + toHex(UIConstantsFX.PRIMARY) + ";");

        detailsButton = new Button("详细信息");
        detailsButton.setFont(new Font(UIConstantsFX.FONT_NAME, 13));
        detailsButton.setTextFill(textSec);
        detailsButton.setStyle("-fx-background-radius: 6; -fx-background-color: transparent; -fx-cursor: hand;");
        detailsButton.setOnAction(e -> {
            logExpanded = !logExpanded;
            outputScrollPane.setVisible(logExpanded);
            detailsButton.setText(logExpanded ? "收起详情" : "详细信息");
            if (verticalSplitPane != null) {
                if (logExpanded) {
                    verticalSplitPane.setDividerPosition(0, 0.65);
                } else {
                    verticalSplitPane.setDividerPosition(0, 0.85);
                }
            }
        });

        topRow.getChildren().addAll(inputTypeLabel, statusLabel, resolutionWarningLabel, progressLabel, progressBar, detailsButton);
        return topRow;
    }

    // ─────────────────── LOGGING ───────────────────

    private PrintStream createLogPrinter() {
        try {
            PipedOutputStream pos = new PipedOutputStream();
            PipedInputStream pis = new PipedInputStream(pos);
            new Thread(() -> {
                try {
                    BufferedReader reader = new BufferedReader(new InputStreamReader(pis));
                    String line;
                    while ((line = reader.readLine()) != null) {
                        final String currentLine = line;
                        Platform.runLater(() -> {
                            outputLogArea.appendText(currentLine + "\n");
                            outputLogArea.positionCaret(outputLogArea.getLength());
                        });
                    }
                } catch (Exception ignored) {}
            }).start();
            return new PrintStream(pos, true, java.nio.charset.StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    // ─────────────────── ITERATION NAVIGATION ───────────────────

    private void showIteration(int index) {
        if (iterationFiles == null || iterationFiles.isEmpty()) return;
        if (index < 0 || index >= iterationFiles.size()) return;

        currentIterationIndex = index;
        File iterationFile = iterationFiles.get(index);
        if (iterationFile.exists()) {
            rightImagePanel.loadImage(iterationFile);
        }

        iterationViewLabel.setText("当前显示: 第 " + (index + 1) + " 次迭代 / 共 " + iterationFiles.size() + " 次");
        previousIterationButton.setDisable(index > 0);
        nextIterationButton.setDisable(index < iterationFiles.size() - 1);
    }

    private void resetIterationState() {
        iterationFiles = new ArrayList<>();
        currentIterationIndex = -1;
        if (iterationViewLabel != null) {
            iterationViewLabel.setText(isVideoMode ? "视频模式不支持迭代查看" : "当前显示: 最终结果");
        }
        if (previousIterationButton != null) previousIterationButton.setDisable(true);
        if (nextIterationButton != null) nextIterationButton.setDisable(true);
    }

    // ─────────────────── FILE HANDLING ───────────────────

    private void onSelectModelFolder() {
        FileChooser fileChooser = new FileChooser();
        fileChooser.setTitle("选择模型文件夹");
        fileChooser.setInitialDirectory(new File(currentModelFolder));
        fileChooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("目录", "*"));

        // JavaFX FileChooser doesn't support DIRECTORIES_ONLY directly, use workaround
        // We'll use a simple approach: get the parent of a dummy file
        Stage stage = (Stage) modelFolderLabel.getScene().getWindow();
        DirectoryChooser chooser = new DirectoryChooser();
        chooser.setTitle("选择模型文件夹");
        chooser.setInitialDirectory(new File(currentModelFolder));
        File selectedFolder = chooser.showDialog(stage);

        if (selectedFolder != null) {
            currentModelFolder = selectedFolder.getAbsolutePath();
            modelFolderLabel.setText(truncatePath(currentModelFolder));
            loadModels(currentModelFolder);
            statusLabel.setText("已切换模型目录: " + selectedFolder.getName());
        }
    }

    private void loadModels(String modelFolder) {
        executorService.execute(() -> {
            availableModels = ModelScanner.scanModels(modelFolder);
            Platform.runLater(() -> {
                modelComboBox.getItems().clear();
                if (availableModels != null && !availableModels.isEmpty()) {
                    modelComboBox.getItems().addAll(availableModels);
                    modelComboBox.getSelectionModel().select(0);
                    statusLabel.setText(String.format(UIConstantsFX.STATUS_LOADED, availableModels.size()));
                } else {
                    modelComboBox.getItems().add("未找到模型");
                    statusLabel.setText("警告: 文件夹中未找到 .pth 模型文件");
                    statusLabel.setTextFill(Color.RED);
                }
            });
        });
    }

    private void onImportFile(javafx.event.ActionEvent e) {
        Stage stage = (Stage) importButton.getScene().getWindow();
        FileChooser fileChooser = new FileChooser();
        fileChooser.setInitialDirectory(new File(INPUT_DIR));

        List<File> files;
        if (isVideoMode) {
            fileChooser.setTitle("选择视频文件");
            fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("视频文件", "*.mp4", "*.avi", "*.mov", "*.mkv", "*.flv")
            );
            File selected = fileChooser.showOpenDialog(stage);
            files = selected != null ? List.of(selected) : Collections.emptyList();
        } else {
            fileChooser.setTitle("选择图片文件");
            fileChooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("图片文件", "*.jpg", "*.jpeg", "*.png", "*.webp")
            );
            files = fileChooser.showOpenMultipleDialog(stage);
            if (files == null) files = Collections.emptyList();
        }

        if (files.isEmpty()) return;

        batchFiles.clear();
        batchIterationsMap.clear();
        savedIterations.clear();

        for (File f : files) {
            if (f.exists() && UIConstants.isImageFile(f.getName())) {
                batchFiles.add(f);
            }
        }

        if (batchFiles.isEmpty()) return;

        batchFilesObservable.setAll(batchFiles);
        batchListView.getSelectionModel().select(0);
        selectedFile = batchFiles.get(0);
        leftImagePanel.loadImage(selectedFile);
        statusLabel.setText("已导入 " + batchFiles.size() + " 张图片");
        startButton.setDisable(false);
        resetIterationState();
        rightImagePanel.clearImage();
        saveAsButton.setDisable(true);
        warmResolutionCache(batchFiles);
        if (!batchFiles.isEmpty()) checkBatchResolutions();
        else checkResolutionLimit();
    }

    private void handleVideoFile(File videoFile) {
        double duration = VideoProcessor.getVideoDuration(videoFile.getAbsolutePath());
        String durationStr = VideoProcessor.getVideoDurationFormatted(videoFile.getAbsolutePath());

        if (duration > MAX_VIDEO_PREVIEW_SECONDS) {
            statusLabel.setText("视频时长: " + durationStr + " (超过" + MAX_VIDEO_PREVIEW_SECONDS + "秒，无法预览)");
            statusLabel.setTextFill(UIConstantsFX.ACCENT_ORANGE);
            leftImagePanel.clearImage();
        } else {
            try {
                File tempFrame = File.createTempFile("video_preview_", ".jpg");
                tempFrame.deleteOnExit();
                File frame = VideoProcessor.extractPreviewFrame(videoFile.getAbsolutePath(), tempFrame.getAbsolutePath());
                if (frame != null && frame.exists()) {
                    leftImagePanel.loadImage(frame);
                }
            } catch (Exception ex) { ex.printStackTrace(); }
            statusLabel.setText("已导入: " + videoFile.getName() + " (时长: " + durationStr + ")");
            statusLabel.setTextFill(UIConstantsFX.isDarkTheme ? UIConstantsFX.TEXT_SECONDARY_DARK : UIConstantsFX.TEXT_SECONDARY_LIGHT);
        }
    }

    // ─────────────────── PROCESSING ───────────────────

    private void onStartProcessing() {
        String selectedModel = modelComboBox.getValue();
        if (selectedModel == null || selectedModel.equals("未找到模型")) {
            showError("请选择有效的模型");
            return;
        }

        Integer scale = scaleComboBox.getValue();
        Integer iterations = iterationComboBox.getValue();
        boolean faceEnhance = faceEnhanceCheckBox.isSelected();
        boolean isBatch = !isVideoMode && !batchFiles.isEmpty();

        if (!isBatch && selectedFile == null) {
            showInfo("请先导入" + (isVideoMode ? "视频" : "图片"));
            return;
        }

        resetIterationState();
        startButton.setDisable(true);
        importButton.setDisable(true);
        selectModelFolderButton.setDisable(true);
        progressBar.setVisible(true);
        progressBar.setProgress(0);
        progressLabel.setText("准备中...");
        logPrinter = createLogPrinter();

        executorService.execute(() -> {
            try {
                if (isVideoMode) {
                    processSingleFile(selectedFile, selectedModel, scale, iterations, faceEnhance, "视频处理");
                } else if (isBatch) {
                    processBatch(selectedModel, scale, iterations, faceEnhance);
                }
            } catch (Exception ex) {
                Platform.runLater(() -> {
                    statusLabel.setText(UIConstantsFX.STATUS_ERROR_PREFIX + formatErrorMessage(ex));
                    statusLabel.setTextFill(Color.RED);
                    showError("处理失败: " + formatErrorMessage(ex));
                });
            } finally {
                Platform.runLater(() -> {
                    startButton.setDisable(false);
                    importButton.setDisable(false);
                    selectModelFolderButton.setDisable(false);
                    progressBar.setVisible(false);
                    progressLabel.setText("");
                });
            }
        });
    }

    private void processBatch(String selectedModel, Integer scale, Integer iterations, boolean faceEnhance) throws Exception {
        BatchStrategy strategy = advancedParams.batchStrategy;
        List<File> processFiles = new ArrayList<>();
        int skippedCount = 0;

        int effectiveScale = scale;
        int effectiveIterations = iterations;
        boolean paramsAutoAdjusted = false;
        String adjustReason = "";

        Map<File, int[]> perFileParams = null;

        if (strategy == BatchStrategy.PER_FILE) {
            perFileParams = new HashMap<>();
            for (File f : batchFiles) {
                int[] res = getCachedResolution(f);
                if (res == null) {
                    perFileParams.put(f, new int[]{scale, iterations});
                    processFiles.add(f);
                    continue;
                }
                int finalW = (int) (res[0] * Math.pow(scale, iterations));
                int finalH = (int) (res[1] * Math.pow(scale, iterations));
                if (finalW <= MAX_RESOLUTION && finalH <= MAX_RESOLUTION) {
                    perFileParams.put(f, new int[]{scale, iterations});
                    processFiles.add(f);
                } else {
                    int bestS = scale, bestI = iterations;
                    boolean found = false;
                    outer:
                    for (int iter = iterations; iter >= 1; iter--) {
                        for (int s = scale; s >= 2; s--) {
                            int fw = (int) (res[0] * Math.pow(s, iter));
                            int fh = (int) (res[1] * Math.pow(s, iter));
                            if (fw <= MAX_RESOLUTION && fh <= MAX_RESOLUTION) {
                                bestS = s; bestI = iter;
                                found = true;
                                break outer;
                            }
                        }
                    }
                    if (found) {
                        perFileParams.put(f, new int[]{bestS, bestI});
                        processFiles.add(f);
                    } else {
                        for (int iter = iterations - 1; iter >= 1; iter--) {
                            int fw = (int) (res[0] * Math.pow(scale, iter));
                            int fh = (int) (res[1] * Math.pow(scale, iter));
                            if (fw <= MAX_RESOLUTION && fh <= MAX_RESOLUTION) {
                                bestS = scale; bestI = iter;
                                found = true;
                                break;
                            }
                        }
                        if (found) {
                            perFileParams.put(f, new int[]{bestS, bestI});
                            processFiles.add(f);
                        } else {
                            skippedCount++;
                        }
                    }
                }
            }
            if (processFiles.isEmpty()) {
                Platform.runLater(() -> {
                    Alert alert = new Alert(Alert.AlertType.WARNING, "所有图片的最终分辨率均超过上限，无法处理", ButtonType.OK);
                    alert.setTitle("无法处理");
                    alert.show();
                    startButton.setDisable(false);
                });
                return;
            }
        } else if (strategy == BatchStrategy.SAFE) {
            File maxFile = null;
            int maxArea = 0;
            for (File f : batchFiles) {
                int[] res = getCachedResolution(f);
                if (res != null) {
                    int area = res[0] * res[1];
                    if (area > maxArea) { maxArea = area; maxFile = f; }
                }
            }
            if (maxFile != null) {
                int[] maxRes = getCachedResolution(maxFile);
                for (int iter = iterations; iter >= 1; iter--) {
                    int finalW = (int) (maxRes[0] * Math.pow(scale, iter));
                    int finalH = (int) (maxRes[1] * Math.pow(scale, iter));
                    if (finalW <= MAX_RESOLUTION && finalH <= MAX_RESOLUTION) {
                        effectiveIterations = iter;
                        break;
                    }
                }
                if (effectiveIterations == iterations) {
                    for (int s = scale - 1; s >= 2; s--) {
                        for (int iter = 5; iter >= 1; iter--) {
                            int finalW = (int) (maxRes[0] * Math.pow(s, iter));
                            int finalH = (int) (maxRes[1] * Math.pow(s, iter));
                            if (finalW <= MAX_RESOLUTION && finalH <= MAX_RESOLUTION) {
                                effectiveScale = s;
                                effectiveIterations = iter;
                                break;
                            }
                        }
                        if (effectiveIterations != iterations) break;
                    }
                }
            }
            for (File f : batchFiles) processFiles.add(f);
            if (effectiveScale != scale || effectiveIterations != iterations) {
                paramsAutoAdjusted = true;
                adjustReason = "自动调整: 放大=" + effectiveScale + " 迭代=" + effectiveIterations + "（保守策略，以最大图片为基准）";
            }
        } else {
            // MAX_AS_BASIS
            perFileParams = new HashMap<>();
            for (File f : batchFiles) {
                int[] res = getCachedResolution(f);
                if (res == null) {
                    perFileParams.put(f, new int[]{scale, iterations});
                    processFiles.add(f);
                    continue;
                }
                int finalW = (int) (res[0] * Math.pow(scale, iterations));
                int finalH = (int) (res[1] * Math.pow(scale, iterations));
                if (finalW <= MAX_RESOLUTION && finalH <= MAX_RESOLUTION) {
                    perFileParams.put(f, new int[]{scale, iterations});
                    processFiles.add(f);
                } else {
                    int bestS = scale, bestI = iterations;
                    boolean found = false;
                    outer:
                    for (int iter = iterations - 1; iter >= 1; iter--) {
                        for (int s = scale - 1; s >= 2; s--) {
                            int fw = (int) (res[0] * Math.pow(s, iter));
                            int fh = (int) (res[1] * Math.pow(s, iter));
                            if (fw <= MAX_RESOLUTION && fh <= MAX_RESOLUTION) {
                                bestS = s; bestI = iter;
                                found = true;
                                break outer;
                            }
                        }
                    }
                    if (found) {
                        perFileParams.put(f, new int[]{bestS, bestI});
                        processFiles.add(f);
                    } else {
                        skippedCount++;
                    }
                }
            }
            if (processFiles.isEmpty()) {
                Platform.runLater(() -> {
                    Alert alert = new Alert(Alert.AlertType.WARNING, "所有图片的最终分辨率均超过上限，无法处理", ButtonType.OK);
                    alert.show();
                    startButton.setDisable(false);
                });
                return;
            }
        }

        if (skippedCount > 0) {
            final int sk = skippedCount;
            Platform.runLater(() -> {
                statusLabel.setText("⚠ " + sk + " 张图片超限已跳过");
                statusLabel.setTextFill(UIConstantsFX.ACCENT_ORANGE);
            });
        }
        if (paramsAutoAdjusted) {
            final String reason = adjustReason;
            Platform.runLater(() -> {
                statusLabel.setText(reason);
                statusLabel.setTextFill(UIConstantsFX.ACCENT_ORANGE);
            });
        }

        final int finalEffectiveScale = effectiveScale;
        final int finalEffectiveIterations = effectiveIterations;
        final int totalFiles = processFiles.size();
        final Map<File, int[]> finalPerFileParams = perFileParams;
        StringBuilder batchSummary = new StringBuilder();

        for (int i = 0; i < totalFiles; i++) {
            File batchFile = processFiles.get(i);
            currentBatchIndex = i;
            final int fileNum = i + 1;
            resetIterationState();
            batchIterationsMap.put(batchFile, new ArrayList<>());
            int fileScale = (finalPerFileParams != null && finalPerFileParams.containsKey(batchFile))
                ? finalPerFileParams.get(batchFile)[0] : finalEffectiveScale;
            int fileIter = (finalPerFileParams != null && finalPerFileParams.containsKey(batchFile))
                ? finalPerFileParams.get(batchFile)[1] : finalEffectiveIterations;
            final int fScale = fileScale;
            final int fIter = fileIter;
            final File fBatchFile = batchFile;

            Platform.runLater(() -> {
                progressLabel.setText("处理第 " + fileNum + " / " + totalFiles + " 张");
                statusLabel.setText("正在处理: " + fBatchFile.getName() + " (放大" + fScale + "x " + fIter + "次迭代)");
            });

            processSingleFile(batchFile, selectedModel, fScale, fIter, faceEnhance, "第" + fileNum + "张");
            batchIterationsMap.put(batchFile, new ArrayList<>(iterationFiles));
            int fileIterations = iterationFiles.size();
            batchSummary.append(batchFile.getName()).append("(").append(fileIterations).append("次) ");

            final int completedFiles = i + 1;
            final String summary = batchSummary.toString();
            Platform.runLater(() -> {
                progressBar.setProgress((double) completedFiles / totalFiles);
                statusLabel.setText("已完成: " + summary.trim());
            });
        }

        Platform.runLater(() -> {
            progressLabel.setText("批处理完成!");
            progressBar.setProgress(1.0);
            statusLabel.setText("批处理完成! " + batchSummary.toString().trim());
            statusLabel.setTextFill(UIConstantsFX.ACCENT_GREEN);
            if (!batchFiles.isEmpty()) {
                File firstFile = batchFiles.get(0);
                iterationFiles = batchIterationsMap.getOrDefault(firstFile, new ArrayList<>());
                if (!iterationFiles.isEmpty()) {
                    showIteration(iterationFiles.size() - 1);
                }
            }
        });
    }

    private void processSingleFile(File inputFile, String modelName, Integer scale, Integer iterations,
                                   boolean faceEnhance, String taskName) throws Exception {
        File currentInput = inputFile;
        int currentStep = 0;

        for (int i = 0; i < iterations; i++) {
            currentStep = i + 1;
            final int iterNum = i + 1;
            final int progress = (int) ((currentStep * 100.0) / iterations);

            Platform.runLater(() -> {
                progressBar.setProgress(progress / 100.0);
                statusLabel.setText(taskName + " - 迭代 " + iterNum + " / " + iterations);
            });

            if (logPrinter != null) {
                logPrinter.println("=== " + taskName + ": 第 " + iterNum + " 次迭代 ===");
            }

            File iterationResult = ImageProcessor.process(currentInput, modelName, scale, faceEnhance,
                currentModelFolder, logPrinter, com.cansee.gui.AdvancedParamsDialogFX.toSwingParams(advancedParams));
            iterationFiles.add(iterationResult);
            currentInput = iterationResult;
        }

        processedFile = iterationFiles.get(iterationFiles.size() - 1);

        Platform.runLater(() -> {
            showIteration(iterationFiles.size() - 1);
            statusLabel.setText(UIConstantsFX.STATUS_COMPLETE + " | 共迭代 " + iterationFiles.size() + " 次");
            statusLabel.setTextFill(UIConstantsFX.ACCENT_GREEN);
            saveAsButton.setDisable(false);
        });
    }

    private void onSaveAs() {
        File fileToSave = processedFile;
        if (!isVideoMode && iterationFiles != null && !iterationFiles.isEmpty() && currentIterationIndex >= 0) {
            fileToSave = iterationFiles.get(currentIterationIndex);
        }

        if (fileToSave == null || !fileToSave.exists()) {
            showInfo("没有可保存的文件");
            return;
        }

        FileChooser fileChooser = new FileChooser();
        fileChooser.setInitialDirectory(fileToSave.getParentFile());

        String defaultName;
        String filterExt;
        FileChooser.ExtensionFilter filter;
        if (isVideoMode) {
            defaultName = fileToSave.getName();
            filterExt = "mp4";
            filter = new FileChooser.ExtensionFilter("MP4 视频 (*.mp4)", "*.mp4");
        } else {
            int iterationNumber = currentIterationIndex >= 0 ? currentIterationIndex + 1 : 1;
            defaultName = "super_resolution_iter_" + iterationNumber + "_" + System.currentTimeMillis() + ".png";
            filterExt = "png";
            filter = new FileChooser.ExtensionFilter("PNG 图片 (*.png)", "*.png");
        }

        fileChooser.setInitialFileName(defaultName);
        fileChooser.getExtensionFilters().add(filter);
        fileChooser.setTitle("另存为");

        Stage stage = (Stage) saveAsButton.getScene().getWindow();
        File destFile = fileChooser.showSaveDialog(stage);
        if (destFile == null) return;

        if (!destFile.getName().toLowerCase().endsWith("." + filterExt)) {
            destFile = new File(destFile.getParent(), destFile.getName() + "." + filterExt);
        }

        try {
            Files.copy(fileToSave.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
            markAsSaved(fileToSave);
            showSuccess("保存成功: " + destFile.getName());
        } catch (Exception ex) {
            showError("保存失败: " + formatErrorMessage(ex));
        }
    }

    private void markAsSaved(File iterationFile) {
        if (selectedFile != null) {
            savedIterations.computeIfAbsent(selectedFile, k -> new HashSet<>()).add(iterationFile);
        }
    }

    // ─────────────────── DIALOGS ───────────────────

    private void onAdvancedParams() {
        Stage owner = (Stage) advancedParamsButton.getScene().getWindow();
        AdvancedParamsDialogFX dialog = new AdvancedParamsDialogFX(advancedParams, owner);
        Optional<AdvancedParams> result = dialog.showAndWait();
        result.ifPresent(params -> advancedParams = params);
    }

    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setTitle("错误");
        alert.setHeaderText(null);
        alert.initModality(Modality.APPLICATION_MODAL);
        alert.show();
    }

    private void showInfo(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.setHeaderText(null);
        alert.initModality(Modality.APPLICATION_MODAL);
        alert.show();
    }

    private void showSuccess(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, message, ButtonType.OK);
        alert.setTitle("成功");
        alert.setHeaderText(null);
        alert.initModality(Modality.APPLICATION_MODAL);
        alert.show();
    }

    // ─────────────────── RESOLUTION HELPERS ───────────────────

    private int[] getImageResolution(File file) {
        try (InputStream is = Files.newInputStream(file.toPath())) {
            BufferedImage img = ImageIO.read(is);
            if (img != null && img.getWidth() > 0 && img.getHeight() > 0) {
                return new int[]{img.getWidth(), img.getHeight()};
            }
        } catch (Exception ignored) {}
        try {
            Image image = new Image("file:" + file.getAbsolutePath());
            if (image.getWidth() > 0 && image.getHeight() > 0) {
                return new int[]{(int) image.getWidth(), (int) image.getHeight()};
            }
        } catch (Exception ignored) {}
        return null;
    }

    private int[] getCachedResolution(File file) {
        int[] cached = resolutionCache.get(file);
        if (cached != null) return cached;
        int[] res = getImageResolution(file);
        if (res != null) resolutionCache.put(file, res);
        return res;
    }

    private boolean isResolutionSafe(File file, int scale, int iterations) {
        int[] res = getCachedResolution(file);
        if (res == null) return true;
        int finalW = (int) (res[0] * Math.pow(scale, iterations));
        int finalH = (int) (res[1] * Math.pow(scale, iterations));
        return finalW <= MAX_RESOLUTION && finalH <= MAX_RESOLUTION;
    }

    private int[] getFinalResolution(File file, int scale, int iterations) {
        int[] res = getCachedResolution(file);
        if (res == null) return null;
        return new int[]{
            (int) (res[0] * Math.pow(scale, iterations)),
            (int) (res[1] * Math.pow(scale, iterations))
        };
    }

    private void warmResolutionCache(List<File> files) {
        resolutionCache.clear();
        for (File f : files) {
            getCachedResolution(f);
        }
    }

    private void checkBatchResolutions() {
        if (scaleComboBox == null || iterationComboBox == null) return;
        int scale = scaleComboBox.getValue();
        int iterations = iterationComboBox.getValue();
        int safeCount = 0;
        int overCount = 0;
        for (File f : batchFiles) {
            if (isResolutionSafe(f, scale, iterations)) safeCount++;
            else overCount++;
        }
        if (overCount == 0) {
            resolutionWarningLabel.setText("所有图片均在安全范围内 (" + safeCount + "张)");
            resolutionWarningLabel.setTextFill(Color.rgb(100, 200, 100));
            resolutionWarningLabel.setVisible(true);
            startButton.setDisable(batchFiles.isEmpty());
        } else {
            resolutionWarningLabel.setText("⚠ " + overCount + "张图片超限，" + safeCount + "张安全");
            resolutionWarningLabel.setVisible(true);
            startButton.setDisable(safeCount == 0);
        }
        if (batchListView != null) batchListView.refresh();
    }

    private void checkResolutionLimit() {
        if (scaleComboBox == null || iterationComboBox == null) return;
        int scale = scaleComboBox.getValue();
        int iterations = iterationComboBox.getValue();
        if (selectedFile == null) {
            resolutionWarningLabel.setVisible(false);
            // When no file is selected, enable start only if batchFiles has items
            startButton.setDisable(batchFiles.isEmpty());
            return;
        }
        if (!batchFiles.isEmpty()) {
            int[] res = getFinalResolution(selectedFile, scale, iterations);
            if (res == null) {
                resolutionWarningLabel.setVisible(false);
                // If resolution check fails, allow start if file exists
                startButton.setDisable(false);
                return;
            }
            boolean safe = isResolutionSafe(selectedFile, scale, iterations);
            if (safe) {
                resolutionWarningLabel.setText(selectedFile.getName() + " 最终输出: " + res[0] + "×" + res[1] + " (安全)");
                resolutionWarningLabel.setTextFill(Color.rgb(100, 200, 100));
            } else {
                resolutionWarningLabel.setText("⚠ " + selectedFile.getName() + " 最终输出: " + res[0] + "×" + res[1] + " 超限");
                resolutionWarningLabel.setTextFill(UIConstantsFX.ACCENT_ORANGE);
            }
            resolutionWarningLabel.setVisible(true);
            startButton.setDisable(!safe);
        } else {
            int[] res = getFinalResolution(selectedFile, scale, iterations);
            if (res == null) {
                resolutionWarningLabel.setVisible(false);
                // If resolution cannot be determined, enable start button
                startButton.setDisable(false);
                return;
            }
            if (isResolutionSafe(selectedFile, scale, iterations)) {
                resolutionWarningLabel.setText("最终输出分辨率: " + res[0] + "×" + res[1] + " (在安全范围内)");
                resolutionWarningLabel.setTextFill(Color.rgb(100, 200, 100));
                resolutionWarningLabel.setVisible(true);
                startButton.setDisable(false);
            } else {
                resolutionWarningLabel.setText("⚠ 当前分辨率 " + res[0] + "×" + res[1] + " 超过上限 " + MAX_RESOLUTION + "，无法正常输出");
                resolutionWarningLabel.setVisible(true);
                startButton.setDisable(true);
            }
        }
    }

    // ─────────────────── UTILITIES ───────────────────

    private String truncatePath(String path) {
        if (path.length() > 35) {
            return "..." + path.substring(path.length() - 32);
        }
        return path;
    }

    private String formatErrorMessage(Throwable ex) {
        String msg = ex.getMessage();
        if (msg == null || msg.isBlank()) return "发生未知错误";
        if (msg.length() > 200) return msg.substring(0, 200) + "...";
        return msg.replaceAll("[\r\n]+", " ");
    }
}
