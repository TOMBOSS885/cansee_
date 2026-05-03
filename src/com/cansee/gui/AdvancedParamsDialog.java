package com.cansee.gui;

import com.cansee.app.UIConstants;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.awt.event.*;

public class AdvancedParamsDialog extends JDialog {

    /** 多图导入时的分辨率超限处理策略 */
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

    private JSpinner tileSpinner;
    private JSpinner tilePadSpinner;
    private JSpinner prePadSpinner;
    private JSlider denoiseSlider;
    private JLabel denoiseValueLabel;
    private JComboBox<String> alphaUpsamplerCombo;
    private JComboBox<String> extCombo;
    private JCheckBox fp32CheckBox;
    private JComboBox<BatchStrategy> strategyCombo;

    public AdvancedParamsDialog(Frame owner) {
        super(owner, "高级参数设置", true);
        initComponents();
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setResizable(true);
        pack();
        setSize(getPreferredSize());
        Dimension screen = Toolkit.getDefaultToolkit().getScreenSize();
        Dimension win = getSize();
        int x = Math.max(0, (screen.width - win.width) / 2);
        int y = Math.max(0, (screen.height - win.height) / 2);
        setLocation(x, y);
    }

    public int getTile() { return ((Number) tileSpinner.getValue()).intValue(); }
    public int getTilePad() { return ((Number) tilePadSpinner.getValue()).intValue(); }
    public int getPrePad() { return ((Number) prePadSpinner.getValue()).intValue(); }
    public double getDenoiseStrength() { return denoiseSlider.getValue() / 100.0; }
    public String getAlphaUpsampler() { return (String) alphaUpsamplerCombo.getSelectedItem(); }
    public String getExt() { return (String) extCombo.getSelectedItem(); }
    public boolean isFp32() { return fp32CheckBox.isSelected(); }
    public BatchStrategy getBatchStrategy() { return (BatchStrategy) strategyCombo.getSelectedItem(); }

    private void initComponents() {
        JPanel content = new JPanel();
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));
        content.setBorder(new EmptyBorder(15, 20, 15, 20));
        content.setBackground(UIConstants.bg());

        JLabel titleLabel = new JLabel("高级参数");
        titleLabel.setFont(UIConstants.TITLE_FONT);
        titleLabel.setForeground(UIConstants.text());
        titleLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        content.add(titleLabel);
        content.add(Box.createVerticalStrut(12));

        // 创建控件
        tileSpinner = makeSpinner(0, 0, 2048, 512);
        tilePadSpinner = makeSpinner(0, 0, 100, 10);
        prePadSpinner = makeSpinner(0, 0, 64, 0);
        JPanel denoisePanel = makeDenoiseSlider();
        alphaUpsamplerCombo = makeCombo("realesrgan", "bicubic");
        extCombo = makeCombo("auto", "jpg", "png");
        fp32CheckBox = makeCheckBox();
        strategyCombo = makeStrategyCombo();

        // 批处理策略行（位于最上方）
        content.add(makeParamRow("batch_strategy", "批处理策略",
            "多图导入时，超限图片的处理方式。",
            strategyCombo));
        content.add(Box.createVerticalStrut(8));

        content.add(makeParamRow("tile", "分块大小",
            "将图像分割为小块处理，降低显存占用。0=不分割。建议值: 512。",
            tileSpinner));
        content.add(makeParamRow("tile_pad", "分块边距",
            "分块周围的像素边距，用于减少块间接缝。默认10。",
            tilePadSpinner));
        content.add(makeParamRow("pre_pad", "预填充",
            "处理前在图像边缘填充的像素数。默认0。",
            prePadSpinner));
        content.add(makeParamRow("denoise_strength", "降噪强度",
            "降噪强度，0最弱(保留噪点)，1最强。仅用于realesr-general-x4v3模型。",
            denoisePanel));
        content.add(makeParamRow("alpha_upsampler", "Alpha通道上采样",
            "对PNG透明通道使用的上采样器。realesrgan效果更好，bicubic更快。",
            alphaUpsamplerCombo));
        content.add(makeParamRow("ext", "输出格式",
            "输出图像格式。auto表示与输入格式一致。",
            extCombo));
        content.add(makeParamRow("fp32", "高精度模式",
            "启用fp32单精度计算（默认fp16半精度）。精度更高但速度更慢、显存占用更大。",
            fp32CheckBox));

        content.add(Box.createVerticalStrut(15));
        JPanel btnPanel = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0));
        btnPanel.setBackground(UIConstants.bg());
        btnPanel.setAlignmentX(Component.LEFT_ALIGNMENT);

        JButton resetBtn = new JButton("恢复默认");
        resetBtn.setFont(UIConstants.LABEL_FONT);
        resetBtn.setForeground(UIConstants.label());
        resetBtn.setFocusPainted(false);
        resetBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        resetBtn.addActionListener(e -> resetToDefaults());
        btnPanel.add(resetBtn);

        JButton okBtn = new JButton("确定");
        okBtn.setFont(UIConstants.LABEL_FONT);
        okBtn.setBackground(UIConstants.BUTTON_BLUE);
        okBtn.setForeground(Color.WHITE);
        okBtn.setFocusPainted(false);
        okBtn.setCursor(new Cursor(Cursor.HAND_CURSOR));
        okBtn.addActionListener(e -> {
            setVisible(false);
            dispose();
        });
        btnPanel.add(okBtn);

        getRootPane().setDefaultButton(okBtn);
        content.add(btnPanel);

        setContentPane(content);
    }

    private JPanel makeParamRow(String name, String label, String desc, JComponent control) {
        JPanel row = new JPanel(new BorderLayout(10, 0));
        row.setBackground(UIConstants.bg());
        row.setAlignmentX(Component.LEFT_ALIGNMENT);

        JPanel left = new JPanel();
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));
        left.setBackground(UIConstants.bg());

        JLabel nameLabel = new JLabel(label + " (" + name + ")");
        nameLabel.setFont(UIConstants.LABEL_FONT);
        nameLabel.setForeground(UIConstants.text());
        nameLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(nameLabel);

        JLabel descLabel = new JLabel("<html><body style='width:420px;color:#888888;font-size:12px;margin-top:3px;'>" + desc + "</body></html>");
        descLabel.setFont(new Font(null, Font.PLAIN, 12));
        descLabel.setForeground(UIConstants.textSecondary());
        descLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
        left.add(descLabel);

        row.add(left, BorderLayout.CENTER);
        row.add(control, BorderLayout.EAST);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 65));

        return row;
    }

    private JSpinner makeSpinner(int value, int min, int max, int step) {
        SpinnerModel model = new SpinnerNumberModel(value, min, max, step);
        JSpinner spinner = new JSpinner(model);
        spinner.setFont(UIConstants.LABEL_FONT);
        spinner.setBackground(UIConstants.inputBg());
        spinner.setForeground(UIConstants.text());
        spinner.setPreferredSize(new Dimension(80, 30));
        return spinner;
    }

    private JPanel makeDenoiseSlider() {
        JPanel panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        panel.setBackground(UIConstants.bg());

        denoiseSlider = new JSlider(0, 100, 50);
        denoiseSlider.setBackground(UIConstants.bg());
        denoiseSlider.setPreferredSize(new Dimension(120, 30));

        denoiseValueLabel = new JLabel("0.50");
        denoiseValueLabel.setFont(UIConstants.LABEL_FONT);
        denoiseValueLabel.setForeground(UIConstants.text());
        denoiseValueLabel.setPreferredSize(new Dimension(40, 30));

        denoiseSlider.addChangeListener(e -> {
            denoiseValueLabel.setText(String.format("%.2f", denoiseSlider.getValue() / 100.0));
        });

        panel.add(denoiseSlider);
        panel.add(denoiseValueLabel);
        return panel;
    }

    private JComboBox<String> makeCombo(String... values) {
        JComboBox<String> combo = new JComboBox<>(values);
        combo.setFont(UIConstants.LABEL_FONT);
        combo.setBackground(UIConstants.inputBg());
        combo.setForeground(UIConstants.text());
        combo.setPreferredSize(new Dimension(120, 30));
        return combo;
    }

    private JComboBox<BatchStrategy> makeStrategyCombo() {
        JComboBox<BatchStrategy> combo = new JComboBox<>(BatchStrategy.values());
        combo.setFont(UIConstants.LABEL_FONT);
        combo.setBackground(UIConstants.inputBg());
        combo.setForeground(UIConstants.text());
        combo.setPreferredSize(new Dimension(180, 30));
        combo.setRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                BatchStrategy s = (BatchStrategy) value;
                JLabel label = (JLabel) super.getListCellRendererComponent(list, s.label, index, isSelected, cellHasFocus);
                label.setToolTipText(s.desc);
                return label;
            }
        });
        return combo;
    }

    private JCheckBox makeCheckBox() {
        fp32CheckBox = new JCheckBox();
        fp32CheckBox.setBackground(UIConstants.bg());
        fp32CheckBox.setPreferredSize(new Dimension(30, 30));
        fp32CheckBox.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return fp32CheckBox;
    }

    private void resetToDefaults() {
        tileSpinner.setValue(512);
        tilePadSpinner.setValue(10);
        prePadSpinner.setValue(0);
        denoiseSlider.setValue(50);
        alphaUpsamplerCombo.setSelectedItem("realesrgan");
        extCombo.setSelectedItem("auto");
        fp32CheckBox.setSelected(false);
        strategyCombo.setSelectedItem(BatchStrategy.SAFE);
    }

    public void applyParams(AdvancedParams p) {
        tileSpinner.setValue(p.tile);
        tilePadSpinner.setValue(p.tilePad);
        prePadSpinner.setValue(p.prePad);
        denoiseSlider.setValue((int)(p.denoiseStrength * 100));
        alphaUpsamplerCombo.setSelectedItem(p.alphaUpsampler);
        extCombo.setSelectedItem(p.ext);
        fp32CheckBox.setSelected(p.fp32);
        if (p.batchStrategy != null) {
            strategyCombo.setSelectedItem(p.batchStrategy);
        } else {
            strategyCombo.setSelectedItem(BatchStrategy.SAFE);
        }
    }

    public AdvancedParams collectParams() {
        return new AdvancedParams(
            getTile(),
            getTilePad(),
            getPrePad(),
            getDenoiseStrength(),
            getAlphaUpsampler(),
            getExt(),
            isFp32(),
            getBatchStrategy()
        );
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
}
