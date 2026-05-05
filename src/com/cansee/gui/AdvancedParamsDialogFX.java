package com.cansee.gui;

import com.cansee.app.UIConstantsFX;
import com.cansee.gui.AdvancedParamsDialog.AdvancedParams;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.stage.Modality;
import javafx.stage.Stage;

import java.util.Optional;

/**
 * JavaFX equivalent of AdvancedParamsDialog.
 */
public class AdvancedParamsDialogFX {

    public enum BatchStrategy {
        SAFE("保守", "以最大分辨率为基准，自动降低参数，处理所有图片。小图可能未充分利用放大空间。"),
        PER_FILE("逐图", "每张图独立判断，超限时自动降低迭代次数至可处理的上限，全部图片均正常处理。"),
        MAX_AS_BASIS("以最大图为基准", "以批次中最大图片计算允许的最大参数，优先保证大图可处理，小图同理可用更大参数。");

        public final String label;
        public final String desc;
        BatchStrategy(String label, String desc) {
            this.label = label;
            this.desc = desc;
        }
    }

    public static class AdvancedParams {
        public int tile;
        public int tilePad;
        public int prePad;
        public double denoiseStrength;
        public String alphaUpsampler;
        public String ext;
        public boolean fp32;
        public BatchStrategy batchStrategy;

        public AdvancedParams(int tile, int tilePad, int prePad, double denoiseStrength,
                              String alphaUpsampler, String ext, boolean fp32,
                              BatchStrategy batchStrategy) {
            this.tile = tile;
            this.tilePad = tilePad;
            this.prePad = prePad;
            this.denoiseStrength = denoiseStrength;
            this.alphaUpsampler = alphaUpsampler;
            this.ext = ext;
            this.fp32 = fp32;
            this.batchStrategy = batchStrategy != null ? batchStrategy : BatchStrategy.SAFE;
        }

        public static AdvancedParams defaults() {
            return new AdvancedParams(512, 10, 0, 0.5, "realesrgan", "auto", false, BatchStrategy.SAFE);
        }
    }

    // Dialog controls
    private Spinner<Integer> tileSpinner;
    private Spinner<Integer> tilePadSpinner;
    private Spinner<Integer> prePadSpinner;
    private Slider denoiseSlider;
    private Label denoiseValueLabel;
    private ComboBox<String> alphaUpsamplerCombo;
    private ComboBox<String> extCombo;
    private CheckBox fp32CheckBox;
    private ComboBox<BatchStrategy> strategyCombo;

    private AdvancedParams currentParams;
    private Stage dialogStage;
    private Stage ownerStage;

    public AdvancedParamsDialogFX(AdvancedParams initial, Stage owner) {
        this.currentParams = initial != null ? initial : AdvancedParams.defaults();
        this.ownerStage = owner;
    }

    private void buildDialog() {
        Stage stage = new Stage();
        stage.setTitle("高级参数设置");
        stage.initModality(Modality.APPLICATION_MODAL);
        if (ownerStage != null) {
            stage.initOwner(ownerStage);
        }

        boolean dark = UIConstantsFX.isDarkTheme;
        Color bgColor = dark ? UIConstantsFX.BG_COLOR_DARK : UIConstantsFX.BG_COLOR_LIGHT;
        Color textColor = dark ? UIConstantsFX.TEXT_DARK : UIConstantsFX.TEXT_LIGHT;
        Color textSec = dark ? UIConstantsFX.TEXT_SECONDARY_DARK : UIConstantsFX.TEXT_SECONDARY_LIGHT;
        Color inputBg = dark ? UIConstantsFX.INPUT_BG_DARK : UIConstantsFX.INPUT_BG_LIGHT;
        Color borderColor = dark ? UIConstantsFX.BORDER_DARK : UIConstantsFX.BORDER_LIGHT;

        String bgHex = toHex(bgColor);

        VBox content = new VBox(12);
        content.setPadding(new Insets(20, 25, 15, 20));
        content.setPrefSize(700, 600);
        content.setMinSize(700, 600);
        content.setMaxSize(700, 600);
        content.setStyle(String.format("-fx-background-color: #%s;", bgHex));

        Label titleLabel = new Label("高级参数");
        titleLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 20));
        titleLabel.setTextFill(textColor);
        titleLabel.setAlignment(Pos.CENTER_LEFT);
        content.getChildren().add(titleLabel);

        strategyCombo = makeStrategyCombo();
        content.getChildren().add(makeRow("batch_strategy", "批处理策略",
            "多图导入时，超限图片的处理方式。", strategyCombo, textColor, textSec, inputBg, borderColor));

        tileSpinner = makeSpinner(0, 0, 2048, 512);
        content.getChildren().add(makeRow("tile", "分块大小",
            "将图像分割为小块处理，降低显存占用。0=不分割。建议值: 512。",
            tileSpinner, textColor, textSec, inputBg, borderColor));

        tilePadSpinner = makeSpinner(0, 0, 100, 10);
        content.getChildren().add(makeRow("tile_pad", "分块边距",
            "分块周围的像素边距，用于减少块间接缝。默认10。",
            tilePadSpinner, textColor, textSec, inputBg, borderColor));

        prePadSpinner = makeSpinner(0, 0, 64, 0);
        content.getChildren().add(makeRow("pre_pad", "预填充",
            "处理前在图像边缘填充的像素数。默认0。",
            prePadSpinner, textColor, textSec, inputBg, borderColor));

        content.getChildren().add(makeDenoiseRow(textColor, textSec, inputBg, borderColor));

        alphaUpsamplerCombo = makeCombo("realesrgan", "bicubic");
        content.getChildren().add(makeRow("alpha_upsampler", "Alpha通道上采样",
            "对PNG透明通道使用的上采样器。realesrgan效果更好，bicubic更快。",
            alphaUpsamplerCombo, textColor, textSec, inputBg, borderColor));

        extCombo = makeCombo("auto", "jpg", "png");
        content.getChildren().add(makeRow("ext", "输出格式",
            "输出图像格式。auto表示与输入格式一致。",
            extCombo, textColor, textSec, inputBg, borderColor));

        HBox fp32Row = new HBox(10);
        fp32Row.setAlignment(Pos.CENTER_LEFT);
        fp32CheckBox = new CheckBox("启用fp32单精度计算（默认fp16半精度）。精度更高但速度更慢、显存占用更大。");
        fp32CheckBox.setTextFill(textSec);
        fp32CheckBox.setFont(new Font(UIConstantsFX.FONT_NAME, 13));
        fp32CheckBox.setStyle("-fx-cursor: hand;");
        fp32Row.getChildren().add(fp32CheckBox);
        content.getChildren().add(fp32Row);

        HBox btnPanel = new HBox(10);
        btnPanel.setAlignment(Pos.CENTER_RIGHT);
        btnPanel.setPadding(new Insets(10, 0, 0, 0));

        Button resetBtn = new Button("恢复默认");
        resetBtn.setStyle(String.format(
            "-fx-background-radius: 6; -fx-background-color: #%s; -fx-text-fill: #%s; -fx-font-size: 14px; -fx-cursor: hand; -fx-padding: 6 16 6 16;",
            toHex(inputBg), toHex(textSec)
        ));
        resetBtn.setOnAction(e -> {
            resetToDefaults();
        });

        Button okBtn = new Button("确定");
        okBtn.setStyle(String.format(
            "-fx-background-radius: 6; -fx-background-color: #%s; -fx-text-fill: white; -fx-font-size: 14px; -fx-font-weight: bold; -fx-cursor: hand; -fx-padding: 6 20 6 20;",
            toHex(UIConstantsFX.PRIMARY)
        ));
        okBtn.setOnAction(e -> {
            collectParams();
            stage.close();
        });

        Button cancelBtn = new Button("取消");
        cancelBtn.setStyle(String.format(
            "-fx-background-radius: 6; -fx-background-color: #%s; -fx-text-fill: #%s; -fx-font-size: 14px; -fx-cursor: hand; -fx-padding: 6 16 6 16;",
            toHex(inputBg), toHex(textSec)
        ));
        cancelBtn.setOnAction(e -> stage.close());

        btnPanel.getChildren().addAll(resetBtn, cancelBtn, okBtn);
        content.getChildren().add(btnPanel);

        Scene scene = new Scene(content, 700, 600);
        scene.setFill(javafx.scene.paint.Color.web(bgHex));

        stage.setScene(scene);
        stage.setOnCloseRequest(e -> stage.close());
        stage.setMinWidth(700);
        stage.setMinHeight(600);

        applyParams(currentParams);

        dialogStage = stage;
    }

    private HBox makeRow(String name, String label, String desc, Node control,
                         Color textColor, Color textSec, Color inputBg, Color borderColor) {
        HBox row = new HBox(15);
        row.setAlignment(Pos.CENTER_LEFT);

        VBox left = new VBox(3);
        left.setAlignment(Pos.CENTER_LEFT);

        Label nameLabel = new Label(label + " (" + name + ")");
        nameLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 14));
        nameLabel.setTextFill(textColor);

        Label descLabel = new Label(desc);
        descLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 12));
        descLabel.setTextFill(textSec);
        descLabel.setWrapText(true);
        descLabel.setMaxWidth(400);

        left.getChildren().addAll(nameLabel, descLabel);
        row.getChildren().add(left);

        if (control instanceof Spinner) {
            Spinner<?> sp = (Spinner<?>) control;
            sp.setStyle(String.format(
                "-fx-background-radius: 6; -fx-background-color: #%s; -fx-border-color: #%s; -fx-border-radius: 6; -fx-border-width: 1; -fx-font-size: 14px;",
                toHex(inputBg), toHex(borderColor)
            ));
        } else if (control instanceof ComboBox) {
            ComboBox<?> cb = (ComboBox<?>) control;
            cb.setStyle(String.format(
                "-fx-background-radius: 6; -fx-background-color: #%s; -fx-border-color: #%s; -fx-border-radius: 6; -fx-border-width: 1; -fx-font-size: 14px; -fx-text-fill: #%s;",
                toHex(inputBg), toHex(borderColor), toHex(textColor)
            ));
        }
        row.getChildren().add(control);

        HBox.setHgrow(left, javafx.scene.layout.Priority.ALWAYS);
        return row;
    }

    private HBox makeDenoiseRow(Color textColor, Color textSec, Color inputBg, Color borderColor) {
        HBox row = new HBox(15);
        row.setAlignment(Pos.CENTER_LEFT);

        VBox left = new VBox(3);
        left.setAlignment(Pos.CENTER_LEFT);

        Label nameLabel = new Label("denoise_strength (降噪强度)");
        nameLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 14));
        nameLabel.setTextFill(textColor);

        Label descLabel = new Label("降噪强度，0最弱(保留噪点)，1最强。仅用于realesr-general-x4v3模型。");
        descLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 12));
        descLabel.setTextFill(textSec);
        descLabel.setWrapText(true);
        descLabel.setMaxWidth(400);

        left.getChildren().addAll(nameLabel, descLabel);

        HBox controls = new HBox(8);
        controls.setAlignment(Pos.CENTER_LEFT);

        denoiseSlider = new Slider(0, 100, 50);
        denoiseSlider.setPrefWidth(120);
        denoiseSlider.setStyle("-fx-accent: #" + toHex(UIConstantsFX.PRIMARY) + ";");

        denoiseValueLabel = new Label("0.50");
        denoiseValueLabel.setFont(new Font(UIConstantsFX.FONT_NAME, 14));
        denoiseValueLabel.setTextFill(textColor);
        denoiseValueLabel.setPrefWidth(40);

        denoiseSlider.valueProperty().addListener((obs, old, val) -> {
            denoiseValueLabel.setText(String.format("%.2f", val.doubleValue() / 100.0));
        });

        controls.getChildren().addAll(denoiseSlider, denoiseValueLabel);

        row.getChildren().add(left);
        HBox.setHgrow(left, javafx.scene.layout.Priority.ALWAYS);
        row.getChildren().add(controls);

        return row;
    }

    private Spinner<Integer> makeSpinner(int value, int min, int max, int step) {
        SpinnerValueFactory<Integer> factory = new SpinnerValueFactory.IntegerSpinnerValueFactory(min, max, value, step);
        Spinner<Integer> spinner = new Spinner<>(factory);
        spinner.setEditable(true);
        spinner.setPrefWidth(90);
        return spinner;
    }

    private ComboBox<String> makeCombo(String... values) {
        ComboBox<String> combo = new ComboBox<>();
        combo.getItems().addAll(values);
        combo.getSelectionModel().select(0);
        combo.setPrefWidth(130);
        return combo;
    }

    private ComboBox<BatchStrategy> makeStrategyCombo() {
        ComboBox<BatchStrategy> combo = new ComboBox<>();
        for (BatchStrategy s : BatchStrategy.values()) {
            combo.getItems().add(s);
        }
        combo.setCellFactory(lv -> new ListCell<BatchStrategy>() {
            @Override
            protected void updateItem(BatchStrategy s, boolean empty) {
                super.updateItem(s, empty);
                if (empty || s == null) {
                    setText(null);
                    setGraphic(null);
                } else {
                    setText(s.label);
                    setTooltip(new Tooltip(s.desc));
                }
            }
        });
        combo.setPrefWidth(180);
        return combo;
    }

    private void applyParams(AdvancedParams p) {
        if (tileSpinner != null) tileSpinner.getValueFactory().setValue(p.tile);
        if (tilePadSpinner != null) tilePadSpinner.getValueFactory().setValue(p.tilePad);
        if (prePadSpinner != null) prePadSpinner.getValueFactory().setValue(p.prePad);
        if (denoiseSlider != null) denoiseSlider.setValue(p.denoiseStrength * 100);
        if (alphaUpsamplerCombo != null) alphaUpsamplerCombo.getSelectionModel().select(p.alphaUpsampler);
        if (extCombo != null) extCombo.getSelectionModel().select(p.ext);
        if (fp32CheckBox != null) fp32CheckBox.setSelected(p.fp32);
        if (strategyCombo != null) strategyCombo.getSelectionModel().select(p.batchStrategy);
    }

    private void collectParams() {
        currentParams = new AdvancedParams(
            tileSpinner != null ? tileSpinner.getValue() : 512,
            tilePadSpinner != null ? tilePadSpinner.getValue() : 10,
            prePadSpinner != null ? prePadSpinner.getValue() : 0,
            denoiseSlider != null ? denoiseSlider.getValue() / 100.0 : 0.5,
            alphaUpsamplerCombo != null ? alphaUpsamplerCombo.getValue() : "realesrgan",
            extCombo != null ? extCombo.getValue() : "auto",
            fp32CheckBox != null && fp32CheckBox.isSelected(),
            strategyCombo != null ? strategyCombo.getValue() : BatchStrategy.SAFE
        );
    }

    private void resetToDefaults() {
        AdvancedParams defaults = AdvancedParams.defaults();
        applyParams(defaults);
    }

    public Optional<AdvancedParams> showAndWait() {
        buildDialog();
        dialogStage.showAndWait();
        return Optional.of(currentParams);
    }

    // ─── Adapter: Convert to the util package's AdvancedParams ───
    public static com.cansee.gui.AdvancedParamsDialog.AdvancedParams toSwingParams(AdvancedParams fxParams) {
        if (fxParams == null) return com.cansee.gui.AdvancedParamsDialog.AdvancedParams.defaults();
        return new com.cansee.gui.AdvancedParamsDialog.AdvancedParams(
            fxParams.tile,
            fxParams.tilePad,
            fxParams.prePad,
            fxParams.denoiseStrength,
            fxParams.alphaUpsampler,
            fxParams.ext,
            fxParams.fp32,
            fxParams.batchStrategy != null
                ? com.cansee.gui.AdvancedParamsDialog.BatchStrategy.valueOf(fxParams.batchStrategy.name())
                : com.cansee.gui.AdvancedParamsDialog.BatchStrategy.SAFE
        );
    }

    private String toHex(Color c) {
        return String.format("%02x%02x%02x", (int)(c.getRed()*255), (int)(c.getGreen()*255), (int)(c.getBlue()*255));
    }
}
