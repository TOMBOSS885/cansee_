package com.cansee.app;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Image;
import java.awt.Insets;
import java.awt.RenderingHints;
import java.awt.event.ActionEvent;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import java.awt.geom.RoundRectangle2D;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PipedInputStream;
import java.io.PipedOutputStream;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import javax.swing.Box;
import javax.swing.DefaultListCellRenderer;
import javax.swing.ImageIcon;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.JScrollPane;
import javax.swing.JSplitPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.JToggleButton;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.UIManager;
import javax.swing.border.EmptyBorder;
import javax.swing.border.LineBorder;
import javax.swing.filechooser.FileNameExtensionFilter;

import com.cansee.gui.AdvancedParamsDialog;
import com.cansee.gui.AdvancedParamsDialog.AdvancedParams;
import com.cansee.gui.AdvancedParamsDialog.BatchStrategy;
import com.cansee.util.ImageProcessor;
import com.cansee.util.ModelScanner;
import com.cansee.util.VideoProcessor;

public class MainFrame extends JFrame {
    private static final String PROJECT_ROOT = System.getProperty("user.dir")
            .replace("/cansee_", "")
            .replace("\\cansee_", "");
    private static final String DEFAULT_WEIGHTS_DIR = PROJECT_ROOT + "/weights";
    private static final String INPUT_DIR = PROJECT_ROOT + "/inputs";
    private static final int MAX_VIDEO_PREVIEW_SECONDS = 20;
    private static final int MAX_RESOLUTION = 20000;

    private JComboBox<String> modelComboBox;
    private JButton importButton;
    private JButton startButton;
    private JButton saveAsButton;
    private JButton selectModelFolderButton;
    private JComboBox<Integer> scaleComboBox;
    private JComboBox<Integer> iterationComboBox;
    private JCheckBox faceEnhanceCheckBox;
    private JLabel statusLabel;
    private JLabel resolutionWarningLabel;
    private JLabel modelFolderLabel;
    private JToggleButton imageVideoToggle;
    private JToggleButton themeToggle;
    private JLabel inputTypeLabel;
    private JTextArea outputLogArea;
    private JScrollPane outputScrollPane;
    private JButton detailsButton;
    private JPanel outputPanel;
    private JButton previousIterationButton;
    private JButton nextIterationButton;
    private JLabel iterationViewLabel;
    private JProgressBar progressBar;
    private JLabel progressLabel;
    private PrintStream logPrinter;
    private AdvancedParams advancedParams;

    private File selectedFile;
    private File processedFile;
    private List<String> availableModels;
    private List<File> iterationFiles;
    private List<File> batchFiles;
    private Map<File, List<File>> batchIterationsMap;
    // Track which iteration files have been saved by the user
    private Map<File, Set<File>> savedIterations;
    private int currentIterationIndex;
    private int currentBatchIndex;
    private ExecutorService executorService;

    private String currentModelFolder;
    private DraggableImagePanel leftImagePanel;
    private DraggableImagePanel rightImagePanel;
    private boolean isVideoMode = false;
    private JPanel batchListPanel;
    private JList<File> batchJList;
    private final Map<File, int[]> resolutionCache = new HashMap<>();

    public MainFrame() {
        executorService = Executors.newSingleThreadExecutor();
        currentModelFolder = DEFAULT_WEIGHTS_DIR;
        iterationFiles = new ArrayList<>();
        batchFiles = new ArrayList<>();
        batchIterationsMap = new HashMap<>();
        savedIterations = new HashMap<>();
        currentIterationIndex = -1;
        currentBatchIndex = -1;
        advancedParams = AdvancedParams.defaults();
        cleanupResultsTempFiles();
        initComponents();
        loadModels(currentModelFolder);
        setupWindowCloseHandler();
    }

    private void setupWindowCloseHandler() {
        setDefaultCloseOperation(JFrame.DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override
            public void windowClosing(WindowEvent e) {
                handleWindowClosing();
            }
        });
    }

    private void handleWindowClosing() {
        List<File> unsavedFiles = getUnsavedGeneratedFiles();
        if (unsavedFiles.isEmpty()) {
            cleanupAndDispose();
            return;
        }
        int count = unsavedFiles.size();
        String message = count == 1
            ? "有 " + count + " 张生成的图片尚未保存，是否放弃保存并关闭程序？"
            : "有 " + count + " 张生成的图片尚未保存，是否放弃保存并关闭程序？";
        int choice = JOptionPane.showConfirmDialog(this, message, "确认关闭",
                JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
        if (choice == JOptionPane.YES_OPTION) {
            deleteGeneratedFiles(unsavedFiles);
            cleanupAndDispose();
        } else {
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
            } catch (Exception e) {
                // ignore
            }
        }
        // Also clean up any temp files in inputs/
        try {
            File inputsDir = new File(INPUT_DIR);
            File[] tempFiles = inputsDir.listFiles((dir, name) -> name.startsWith("temp_"));
            if (tempFiles != null) {
                for (File f : tempFiles) {
                    try {
                        Files.deleteIfExists(f.toPath());
                    } catch (Exception e) {
                        // ignore
                    }
                }
            }
        } catch (Exception e) {
            // ignore
        }
    }

    private void showUnsavedImage(File imageFile) {
        for (int i = 0; i < batchFiles.size(); i++) {
            File batchFile = batchFiles.get(i);
            List<File> iterations = batchIterationsMap.get(batchFile);
            if (iterations != null && iterations.contains(imageFile)) {
                batchJList.setSelectedIndex(i);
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
        cleanupResultsTempFiles();
        dispose();
    }

    public static void cleanupResultsTempFiles() {
        cleanupResultsTempFiles(PROJECT_ROOT + "/results");
    }

    public static void cleanupResultsTempFiles(String resultsPath) {
        File dir = new File(resultsPath);
        File[] files = dir.listFiles((d, name) -> name.startsWith("temp_") || name.contains("_out_"));
        if (files != null) {
            for (File f : files) {
                try {
                    Files.deleteIfExists(f.toPath());
                } catch (Exception ignored) {}
            }
        }
    }

    private static String formatErrorMessage(Throwable ex) {
        String msg = ex.getMessage();
        if (msg == null || msg.isBlank()) {
            return "发生未知错误";
        }
        if (msg.length() > 200) {
            return msg.substring(0, 200) + "...";
        }
        return msg.replaceAll("[\r\n]+", " ");
    }

    private void initComponents() {
        applyTheme();
        setTitle(UIConstants.APP_TITLE);
        setSize(1280, 800);
        setMinimumSize(new Dimension(900, 600));
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLocationRelativeTo(null);
        getContentPane().setBackground(UIConstants.bg());

        JPanel mainPanel = new JPanel(new BorderLayout());
        mainPanel.setBackground(UIConstants.bg());

        mainPanel.add(createTopPanel(), BorderLayout.NORTH);
        mainPanel.add(createCenterPanelWithLog(), BorderLayout.CENTER);

        add(mainPanel);
    }

    private void applyTheme() {
        UIManager.put("Panel.background", UIConstants.panel());
        UIManager.put("Label.foreground", UIConstants.label());
        UIManager.put("Button.background", UIConstants.inputDarkBg());
        UIManager.put("TextField.background", UIConstants.inputBg());
        UIManager.put("CheckBox.background", UIConstants.panel());
        UIManager.put("CheckBox.foreground", UIConstants.text());
        UIManager.put("ComboBox.background", UIConstants.inputDarkBg());
        UIManager.put("ComboBox.foreground", UIConstants.text());
    }

    private void toggleTheme() {
        UIConstants.isDarkTheme = !UIConstants.isDarkTheme;
        applyTheme();

        // 强制重绘所有组件：先设置背景色，再触发布局和重绘
        applyThemeToContainer(this);

        // 顶层窗口强制刷新
        revalidate();
        repaint();
    }

    private void applyThemeToContainer(Container container) {
        for (Component c : container.getComponents()) {
            Container parent = c.getParent();
            boolean isWrapLayout = (parent != null && parent.getLayout() instanceof WrapLayout);

            // 1. 强制设置背景色
            if (c instanceof JPanel || c instanceof JScrollPane || c instanceof JList
                    || c instanceof JTextArea || c instanceof JTextField) {
                c.setBackground(UIConstants.bg());
            } else if (c instanceof JLabel && isWrapLayout) {
                c.setBackground(UIConstants.panel());
            }

            // 2. 对有自定义 paintComponent 的组件调用 repaint
            if (c instanceof DraggableImagePanel) {
                ((DraggableImagePanel) c).applyTheme();
            } else if (c instanceof JPanel || c instanceof JToggleButton || c instanceof JCheckBox
                    || c instanceof JComboBox || c instanceof JButton || c instanceof JScrollPane
                    || c instanceof JList || c instanceof JTextArea || c instanceof JLabel
                    || c instanceof JTextField) {
                c.repaint();
            }

            // 3. 递归处理子容器
            if (c instanceof Container) {
                applyThemeToContainer((Container) c);
            }
        }
    }

    private JPanel createTopPanel() {
        JPanel panel = new JPanel(new WrapLayout(FlowLayout.LEFT, 8, 8));
        panel.setBackground(UIConstants.panel());
        panel.setBorder(new EmptyBorder(8, 10, 8, 10));

        imageVideoToggle = new JToggleButton("图片模式") {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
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
        imageVideoToggle.setFont(UIConstants.LABEL_FONT);
        imageVideoToggle.setForeground(UIConstants.text());
        imageVideoToggle.setFocusPainted(false);
        imageVideoToggle.setBorderPainted(false);
        imageVideoToggle.setContentAreaFilled(false);
        imageVideoToggle.setCursor(new Cursor(Cursor.HAND_CURSOR));
        imageVideoToggle.setPreferredSize(new Dimension(90, 34));
        imageVideoToggle.addActionListener(e -> {
            isVideoMode = !isVideoMode;
            imageVideoToggle.setText(isVideoMode ? "视频模式" : "图片模式");
            inputTypeLabel.setText(isVideoMode ? "视频" : "图片");
            updateImportButtonText();
        });
        panel.add(imageVideoToggle);

        panel.add(createSeparator());



        panel.add(createSeparator());

        JLabel modelDirLbl = ButtonFactory.createControlLabel("模型目录");
        modelDirLbl.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(modelDirLbl);
        panel.add(Box.createHorizontalStrut(4));
        modelFolderLabel = ButtonFactory.createFolderLabel(currentModelFolder);
        modelFolderLabel.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(modelFolderLabel);
        panel.add(Box.createHorizontalStrut(4));
        selectModelFolderButton = ButtonFactory.createSecondaryButton("选择", this::onSelectModelFolder);
        selectModelFolderButton.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(selectModelFolderButton);

        panel.add(createSeparator());

        JLabel modelLbl = ButtonFactory.createControlLabel("模型");
        modelLbl.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(modelLbl);
        panel.add(Box.createHorizontalStrut(4));
        modelComboBox = ButtonFactory.createModelComboBox();
        modelComboBox.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(modelComboBox);

        panel.add(createSeparator());

        JLabel scaleLbl = ButtonFactory.createControlLabel("放大");
        scaleLbl.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(scaleLbl);
        panel.add(Box.createHorizontalStrut(4));
        scaleComboBox = ButtonFactory.createScaleComboBox();
        scaleComboBox.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(scaleComboBox);
        scaleComboBox.addItemListener(e -> {
            if (!batchFiles.isEmpty()) {
                checkBatchResolutions();
            } else if (selectedFile != null) {
                checkResolutionLimit();
            }
        });

        panel.add(createSeparator());

        faceEnhanceCheckBox = ButtonFactory.createFaceEnhanceCheckBox();
        faceEnhanceCheckBox.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(faceEnhanceCheckBox);

        panel.add(createSeparator());

        JLabel iterLbl = ButtonFactory.createControlLabel("迭代");
        iterLbl.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(iterLbl);
        panel.add(Box.createHorizontalStrut(4));
        iterationComboBox = new JComboBox<>(new Integer[]{1, 2, 3, 4, 5}) {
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
        iterationComboBox.setFont(UIConstants.LABEL_FONT);
        iterationComboBox.setBackground(UIConstants.inputBg());
        iterationComboBox.setForeground(UIConstants.text());
        iterationComboBox.setPreferredSize(new Dimension(100, 34));
        iterationComboBox.setAlignmentY(Component.CENTER_ALIGNMENT);
        iterationComboBox.setBorder(new EmptyBorder(0, 10, 0, 10));
        iterationComboBox.setOpaque(false);
        panel.add(iterationComboBox);
        iterationComboBox.addItemListener(e -> {
            if (!batchFiles.isEmpty()) {
                checkBatchResolutions();
            } else if (selectedFile != null) {
                checkResolutionLimit();
            }
        });

        panel.add(Box.createHorizontalStrut(10));

        themeToggle = new JToggleButton(UIConstants.isDarkTheme ? "🌙" : "☀️") {
            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);

                // 根据当前主题状态而非选中状态来决定颜色
                Color bgColor = UIConstants.isDarkTheme
                    ? new Color(60, 60, 70)
                    : UIConstants.inputBg();
                g2.setColor(bgColor);
                g2.fill(new RoundRectangle2D.Double(0, 0, getWidth(), getHeight(), UIConstants.ROUND_SMALL, UIConstants.ROUND_SMALL));

                // 根据当前主题决定图标和文字颜色
                Color fgColor = UIConstants.isDarkTheme
                    ? UIConstants.ACCENT_ORANGE
                    : UIConstants.ACCENT_ORANGE;
                g2.setColor(fgColor);
                // emoji 需要更大字号才能正常显示
                g2.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 18));
                FontMetrics fm = g2.getFontMetrics();
                String text = getText();
                int x = (getWidth() - fm.stringWidth(text)) / 2;
                int y = (getHeight() - fm.getHeight()) / 2 + fm.getAscent();
                g2.drawString(text, x, y);
                g2.dispose();
            }
        };
        themeToggle.setFont(new Font("Segoe UI Emoji", Font.PLAIN, 18));
        themeToggle.setForeground(UIConstants.text());
        themeToggle.setFocusPainted(false);
        themeToggle.setBorderPainted(false);
        themeToggle.setContentAreaFilled(false);
        themeToggle.setPreferredSize(new Dimension(50, 34));
        themeToggle.setAlignmentY(Component.CENTER_ALIGNMENT);
        themeToggle.setCursor(new Cursor(Cursor.HAND_CURSOR));
        themeToggle.setOpaque(false);
        themeToggle.setToolTipText("切换主题");
        themeToggle.addActionListener(e -> {
            toggleTheme();
            themeToggle.setText(UIConstants.isDarkTheme ? "🌙" : "☀️");
            themeToggle.repaint();
        });
        panel.add(themeToggle);

        panel.add(Box.createHorizontalStrut(10));

        importButton = ButtonFactory.createActionButton("导入图片", UIConstants.BUTTON_BLUE, this::onImportFile);
        importButton.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(importButton);
        panel.add(Box.createHorizontalStrut(8));

        startButton = ButtonFactory.createActionButton("开始处理", UIConstants.BUTTON_GREEN, this::onStartProcessing);
        startButton.setEnabled(false);
        startButton.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(startButton);
        panel.add(Box.createHorizontalStrut(8));

        saveAsButton = ButtonFactory.createActionButton("另存为", UIConstants.BUTTON_GRAY, this::onSaveAs);
        saveAsButton.setEnabled(false);
        saveAsButton.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(saveAsButton);
        panel.add(Box.createHorizontalStrut(8));

        JButton advancedParamsButton = ButtonFactory.createActionButton("参数设置", UIConstants.BUTTON_BLUE, this::onAdvancedParams);
        advancedParamsButton.setAlignmentY(Component.CENTER_ALIGNMENT);
        panel.add(advancedParamsButton);

        return panel;
    }

    private Component createSeparator() {
        JPanel sep = new JPanel();
        sep.setPreferredSize(new Dimension(1, 24));
        sep.setMaximumSize(new Dimension(1, 30));
        sep.setBackground(UIConstants.border());
        sep.setAlignmentY(Component.CENTER_ALIGNMENT);
        return sep;
    }

    private void updateImportButtonText() {
        importButton.setText(isVideoMode ? "导入视频" : "导入图片");
        leftImagePanel.setTitle(isVideoMode ? "原始视频" : "原始图片");
        rightImagePanel.setTitle(isVideoMode ? "处理结果" : "处理结果");
        if (iterationComboBox != null) {
            iterationComboBox.setEnabled(!isVideoMode);
        }
        if (iterationViewLabel != null) {
            iterationViewLabel.setText(isVideoMode ? "视频模式不支持迭代查看" : "当前显示: 最终结果");
        }
        if (previousIterationButton != null) {
            previousIterationButton.setEnabled(false);
        }
        if (nextIterationButton != null) {
            nextIterationButton.setEnabled(false);
        }
    }

    private JPanel createCenterPanel() {
        JPanel centerPanel = new JPanel(new BorderLayout(10, 0));
        centerPanel.setBackground(UIConstants.bg());

        JPanel imageArea = createImageAreaPanel();

        JSplitPane imageSplitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, createBatchListPanel(), imageArea);
        imageSplitPane.setDividerLocation(150);
        imageSplitPane.setDividerSize(6);
        imageSplitPane.setContinuousLayout(false);
        imageSplitPane.setBackground(UIConstants.bg());

        centerPanel.add(imageSplitPane, BorderLayout.CENTER);

        return centerPanel;
    }

    private JPanel createBatchListPanel() {
        batchListPanel = new JPanel(new BorderLayout());
        batchListPanel.setBackground(UIConstants.panel());
        batchListPanel.setPreferredSize(new Dimension(150, 0));
        batchListPanel.setVisible(true);
        batchListPanel.setBorder(new LineBorder(UIConstants.border()));

        JLabel batchTitle = new JLabel("批次列表");
        batchTitle.setFont(UIConstants.SMALL_FONT);
        batchTitle.setForeground(UIConstants.label());
        batchTitle.setHorizontalAlignment(SwingConstants.CENTER);
        batchTitle.setBorder(new EmptyBorder(5, 0, 5, 0));
        batchListPanel.add(batchTitle, BorderLayout.NORTH);

        batchJList = new JList<>();
        batchJList.setCellRenderer(new DefaultListCellRenderer() {
            @Override
            public Component getListCellRendererComponent(JList<?> list, Object value, int index, boolean isSelected, boolean cellHasFocus) {
                JLabel label = (JLabel) super.getListCellRendererComponent(list, value, index, isSelected, cellHasFocus);
                if (value instanceof File) {
                    File f = (File) value;
                    int scale = scaleComboBox != null ? (Integer) scaleComboBox.getSelectedItem() : 2;
                    int iterations = iterationComboBox != null ? (Integer) iterationComboBox.getSelectedItem() : 1;
                    int[] res = getCachedResolution(f);
                    String name = f.getName();
                    if (res != null) {
                        int finalW = (int) (res[0] * Math.pow(scale, iterations));
                        int finalH = (int) (res[1] * Math.pow(scale, iterations));
                        boolean safe = finalW <= MAX_RESOLUTION && finalH <= MAX_RESOLUTION;
                        if (safe) {
                            label.setText(name + "  " + res[0] + "×" + res[1] + " → " + finalW + "×" + finalH);
                        } else {
                            label.setText("\u26a0\ufe0f " + name + "  " + res[0] + "×" + res[1] + " → " + finalW + "×" + finalH + " \u8d85\u9650");
                        }
                        label.setForeground(safe ? (isSelected ? list.getSelectionForeground() : UIConstants.text())
                                                : (isSelected ? list.getSelectionForeground() : Color.RED));
                    } else {
                        label.setText(name);
                    }
                    label.setFont(UIConstants.TINY_FONT);
                }
                return label;
            }
        });
        batchJList.setBackground(UIConstants.inputBg());
        batchJList.setForeground(UIConstants.text());
        batchJList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && batchJList.getSelectedIndex() >= 0) {
                File selected = batchJList.getSelectedValue();
                if (selected != null && selected.exists()) {
                    currentBatchIndex = batchJList.getSelectedIndex();
                    leftImagePanel.loadImage(selected);
                    selectedFile = selected;
                    iterationFiles = batchIterationsMap.getOrDefault(selected, new ArrayList<>());
                    if (!iterationFiles.isEmpty()) {
                        currentIterationIndex = iterationFiles.size() - 1;
                        showIteration(currentIterationIndex);
                        processedFile = iterationFiles.get(currentIterationIndex);
                        saveAsButton.setEnabled(true);
                    } else {
                        rightImagePanel.clearImage();
                        saveAsButton.setEnabled(false);
                    }
                    previousIterationButton.setEnabled(iterationFiles.size() > 1);
                    nextIterationButton.setEnabled(false);
                    startButton.setEnabled(true);
                }
            }
        });

        JScrollPane batchScroll = new JScrollPane(batchJList);
        batchScroll.setBackground(UIConstants.inputBg());
        batchListPanel.add(batchScroll, BorderLayout.CENTER);

        return batchListPanel;
    }

    private JPanel createImageAreaPanel() {
        JPanel imagePanel = new JPanel(new GridBagLayout());
        imagePanel.setBackground(UIConstants.bg());

        GridBagConstraints gbc = new GridBagConstraints();
        gbc.fill = GridBagConstraints.BOTH;
        gbc.weightx = 1.0;
        gbc.weighty = 1.0;
        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.insets = new Insets(5, 5, 5, 5);

        leftImagePanel = new DraggableImagePanel("原始图片");
        leftImagePanel.setMinimumSize(new Dimension(200, 0));
        rightImagePanel = new DraggableImagePanel("处理结果");
        rightImagePanel.setMinimumSize(new Dimension(200, 0));

        JSplitPane imageSplitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, leftImagePanel, rightImagePanel);
        imageSplitPane.setDividerLocation(400);
        imageSplitPane.setDividerSize(6);
        imageSplitPane.setContinuousLayout(false);
        imageSplitPane.setBackground(UIConstants.bg());

        imagePanel.add(imageSplitPane, gbc);

        JPanel iterationPanel = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 5));
        iterationPanel.setBackground(UIConstants.panel());

        previousIterationButton = new JButton("上一代");
        previousIterationButton.setEnabled(false);
        previousIterationButton.setFont(UIConstants.SMALL_FONT);
        previousIterationButton.setFocusPainted(false);
        previousIterationButton.addActionListener(e -> showIteration(currentIterationIndex - 1));
        iterationPanel.add(previousIterationButton);

        iterationViewLabel = new JLabel("当前显示: 最终结果");
        iterationViewLabel.setFont(UIConstants.SMALL_FONT);
        iterationViewLabel.setForeground(UIConstants.text());
        iterationPanel.add(iterationViewLabel);

        nextIterationButton = new JButton("下一代");
        nextIterationButton.setEnabled(false);
        nextIterationButton.setFont(UIConstants.SMALL_FONT);
        nextIterationButton.setFocusPainted(false);
        nextIterationButton.addActionListener(e -> showIteration(currentIterationIndex + 1));
        iterationPanel.add(nextIterationButton);

        JPanel container = new JPanel(new BorderLayout(0, 0));
        container.setBackground(UIConstants.bg());
        container.add(imagePanel, BorderLayout.CENTER);
        container.add(iterationPanel, BorderLayout.SOUTH);

        return container;
    }

    private JSplitPane createCenterPanelWithLog() {
        JSplitPane verticalSplit = new JSplitPane(JSplitPane.VERTICAL_SPLIT);
        verticalSplit.setDividerLocation(0.85);
        verticalSplit.setDividerSize(6);
        verticalSplit.setContinuousLayout(false);
        verticalSplit.setBackground(UIConstants.bg());

        JSplitPane imageSplitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT, createBatchListPanel(), createImageAreaPanel());
        imageSplitPane.setDividerLocation(150);
        imageSplitPane.setDividerSize(6);
        imageSplitPane.setContinuousLayout(false);
        imageSplitPane.setBackground(UIConstants.bg());

        outputLogArea = new JTextArea(6, 0);
        outputLogArea.setEditable(false);
        outputLogArea.setFont(new Font("Monospaced", Font.PLAIN, 12));
        outputLogArea.setBackground(new Color(25, 25, 25));
        outputLogArea.setForeground(UIConstants.label());
        outputLogArea.setMargin(new Insets(5, 5, 5, 5));

        outputScrollPane = new JScrollPane(outputLogArea);
        outputScrollPane.setBorder(new LineBorder(UIConstants.border()));
        outputScrollPane.setVisible(false);

        // 日志容器: 状态栏固定 + 日志区可折叠
        JPanel logContainer = new JPanel(new BorderLayout(0, 0));
        logContainer.setBackground(UIConstants.panel());

        JPanel statusStrip = createBottomPanel();
        statusStrip.setMinimumSize(new Dimension(0, 45));
        statusStrip.setPreferredSize(new Dimension(0, 45));

        logContainer.add(statusStrip, BorderLayout.NORTH);
        logContainer.add(outputScrollPane, BorderLayout.CENTER);

        detailsButton.addActionListener(e -> {
            boolean willShow = !outputScrollPane.isVisible();
            outputScrollPane.setVisible(willShow);
            detailsButton.setText(willShow ? "收起详情" : "详细信息");
            logContainer.revalidate();
            logContainer.repaint();
            // 动态调整 verticalSplit 分隔位置: 展开给日志留约35%空间，收起时保留状态栏高度(45px)
            if (willShow) {
                verticalSplit.setDividerLocation(0.65);
            } else {
                // 用绝对像素值收起，保证状态栏始终可见
                int totalHeight = verticalSplit.getHeight();
                verticalSplit.setDividerLocation(totalHeight - 45);
            }
            revalidate();
            repaint();
        });

        verticalSplit.add(imageSplitPane);
        verticalSplit.add(logContainer);

        return verticalSplit;
    }

    private void showIteration(int index) {
        if (iterationFiles == null || iterationFiles.isEmpty()) return;
        if (index < 0 || index >= iterationFiles.size()) return;

        currentIterationIndex = index;
        File iterationFile = iterationFiles.get(index);
        if (iterationFile.exists()) {
            rightImagePanel.loadImage(iterationFile);
        }

        iterationViewLabel.setText("当前显示: 第 " + (index + 1) + " 次迭代 / 共 " + iterationFiles.size() + " 次");
        previousIterationButton.setEnabled(index > 0);
        nextIterationButton.setEnabled(index < iterationFiles.size() - 1);
    }

    private void resetIterationState() {
        iterationFiles = new ArrayList<>();
        currentIterationIndex = -1;
        if (iterationViewLabel != null) {
            iterationViewLabel.setText(isVideoMode ? "视频模式不支持迭代查看" : "当前显示: 最终结果");
        }
        if (previousIterationButton != null) previousIterationButton.setEnabled(false);
        if (nextIterationButton != null) nextIterationButton.setEnabled(false);
    }

    private JPanel createBottomPanel() {
        JPanel topRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 20, 5));
        topRow.setBackground(UIConstants.panel());

        inputTypeLabel = new JLabel("图片");
        inputTypeLabel.setFont(UIConstants.SMALL_FONT);
        inputTypeLabel.setForeground(UIConstants.label());
        topRow.add(inputTypeLabel);

        topRow.add(Box.createHorizontalStrut(10));

        statusLabel = ButtonFactory.createStatusLabel(UIConstants.STATUS_READY);
        topRow.add(statusLabel);

        topRow.add(Box.createHorizontalStrut(10));

        resolutionWarningLabel = new JLabel();
        resolutionWarningLabel.setFont(UIConstants.SMALL_FONT);
        resolutionWarningLabel.setForeground(UIConstants.ACCENT_ORANGE);
        resolutionWarningLabel.setVisible(false);
        topRow.add(resolutionWarningLabel);

        topRow.add(Box.createHorizontalStrut(10));

        progressLabel = new JLabel("");
        progressLabel.setFont(UIConstants.SMALL_FONT);
        progressLabel.setForeground(UIConstants.label());
        topRow.add(progressLabel);

        progressBar = new JProgressBar(0, 100);
        progressBar.setPreferredSize(new Dimension(150, 16));
        progressBar.setStringPainted(true);
        progressBar.setForeground(UIConstants.BUTTON_BLUE);
        progressBar.setBackground(UIConstants.inputBg());
        progressBar.setVisible(false);
        topRow.add(progressBar);

        topRow.add(Box.createHorizontalStrut(10));

        detailsButton = new JButton("详细信息");
        detailsButton.setFont(UIConstants.SMALL_FONT);
        detailsButton.setFocusPainted(false);
        detailsButton.setCursor(new Cursor(Cursor.HAND_CURSOR));
        topRow.add(detailsButton);

        return topRow;
    }



    private void toggleOutputPanel() {
        boolean isVisible = outputScrollPane.isVisible();
        outputScrollPane.setVisible(!isVisible);
        detailsButton.setText(isVisible ? "详细信息" : "收起详情");
        revalidate();
        repaint();
    }

    private class TextAreaOutputStream extends OutputStream {
        private StringBuilder buffer = new StringBuilder();
        @Override
        public void write(int b) {
            buffer.append((char) b);
            if (b == '\n') {
                flushLine();
            }
        }
        @Override
        public void flush() {
            flushLine();
        }
        private void flushLine() {
            final String line = buffer.toString();
            buffer.setLength(0);
            if (!line.isEmpty()) {
                SwingUtilities.invokeLater(() -> {
                    outputLogArea.append(line);
                    outputLogArea.setCaretPosition(outputLogArea.getDocument().getLength());
                });
            }
        }
    }

    private PrintStream createLogPrinter() {
        try {
            PipedOutputStream pos = new PipedOutputStream();
            PipedInputStream pis = new PipedInputStream(pos);
            new SwingRunner(pis).start();
            return new PrintStream(pos, true, java.nio.charset.StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private class SwingRunner extends Thread {
        private BufferedReader reader;
        public SwingRunner(InputStream in) { reader = new BufferedReader(new InputStreamReader(in)); }
        @Override
        public void run() {
            try {
                String line;
                while ((line = reader.readLine()) != null) {
                    final String logLine = line;
                    SwingUtilities.invokeLater(() -> {
                        outputLogArea.append(logLine + "\n");
                        outputLogArea.setCaretPosition(outputLogArea.getDocument().getLength());
                    });
                }
            } catch (Exception e) {}
        }
    }

    private void onSelectModelFolder(ActionEvent e) {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fileChooser.setDialogTitle("选择模型文件夹");
        fileChooser.setCurrentDirectory(new File(currentModelFolder));

        if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File selectedFolder = fileChooser.getSelectedFile();
            currentModelFolder = selectedFolder.getAbsolutePath();
            modelFolderLabel.setText(UIConstants.getShortPath(currentModelFolder));
            loadModels(currentModelFolder);
            statusLabel.setText("已切换模型目录: " + selectedFolder.getName());
            statusLabel.setForeground(UIConstants.label());
        }
    }

    private void loadModels(String modelFolder) {
        new SwingWorker<Void, Void>() {
            @Override
            protected Void doInBackground() {
                availableModels = ModelScanner.scanModels(modelFolder);
                return null;
            }
            @Override
            protected void done() {
                modelComboBox.removeAllItems();
                if (availableModels != null && !availableModels.isEmpty()) {
                    for (String model : availableModels) modelComboBox.addItem(model);
                    statusLabel.setText(String.format(UIConstants.STATUS_LOADED, availableModels.size()));
                    statusLabel.setForeground(UIConstants.label());
                }
                if (modelComboBox.getItemCount() == 0) {
                    modelComboBox.addItem("未找到模型");
                    statusLabel.setText("警告: 文件夹中未找到 .pth 模型文件");
                    statusLabel.setForeground(Color.RED);
                }
            }
        }.execute();
    }

    private void onImportFile(ActionEvent e) {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setCurrentDirectory(new File(INPUT_DIR));

        if (isVideoMode) {
            FileNameExtensionFilter filter = new FileNameExtensionFilter(
                    "视频文件 (*.mp4;*.avi;*.mov;*.mkv;*.flv)", "mp4", "avi", "mov", "mkv", "flv");
            fileChooser.setFileFilter(filter);
            fileChooser.setDialogTitle("选择视频文件");
        } else {
            FileNameExtensionFilter filter = new FileNameExtensionFilter(
                    "图片文件 (*.jpg;*.jpeg;*.png;*.webp)", "jpg", "jpeg", "png", "webp");
            fileChooser.setFileFilter(filter);
            fileChooser.setDialogTitle("选择图片文件");
            fileChooser.setAccessory(new ImagePreview(fileChooser));

            fileChooser.setMultiSelectionEnabled(true);
        }

        if (fileChooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) {
            File[] files = fileChooser.getSelectedFiles();
            if (files == null || files.length == 0) {
                return;
            }
            batchFiles.clear();
            batchIterationsMap.clear();
            savedIterations.clear();
            for (File f : files) {
                if (f.exists() && UIConstants.isImageFile(f.getName())) {
                    batchFiles.add(f);
                }
            }
            if (batchFiles.isEmpty()) {
                return;
            }
            batchJList.setListData(batchFiles.toArray(new File[0]));
            batchJList.setSelectedIndex(0);
            selectedFile = batchFiles.get(0);
            leftImagePanel.loadImage(selectedFile);
            statusLabel.setText("已导入 " + batchFiles.size() + " 张图片");
            statusLabel.setForeground(UIConstants.label());
            startButton.setEnabled(true);
            resetIterationState();
            rightImagePanel.clearImage();
            saveAsButton.setEnabled(false);
            warmResolutionCache(batchFiles);
            if (!batchFiles.isEmpty()) {
                checkBatchResolutions();
            } else {
                checkResolutionLimit();
            }
        }
    }
    private void handleVideoFile(File videoFile) {
        double duration = VideoProcessor.getVideoDuration(videoFile.getAbsolutePath());
        String durationStr = VideoProcessor.getVideoDurationFormatted(videoFile.getAbsolutePath());

        if (duration > MAX_VIDEO_PREVIEW_SECONDS) {
            statusLabel.setText("视频时长: " + durationStr + " (超过" + MAX_VIDEO_PREVIEW_SECONDS + "秒，无法预览)");
            statusLabel.setForeground(UIConstants.ORANGE_COLOR);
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
            statusLabel.setForeground(UIConstants.label());
        }
    }

    private void onStartProcessing(ActionEvent e) {
        String selectedModel = (String) modelComboBox.getSelectedItem();
        if (selectedModel == null || selectedModel.equals("未找到模型")) {
            JOptionPane.showMessageDialog(this, "请选择有效的模型", "错误", JOptionPane.ERROR_MESSAGE);
            return;
        }

        Integer scale = (Integer) scaleComboBox.getSelectedItem();
        Integer iterations = (Integer) iterationComboBox.getSelectedItem();
        boolean faceEnhance = faceEnhanceCheckBox.isSelected();
        boolean isBatch = !isVideoMode && !batchFiles.isEmpty();

        if (!isBatch && selectedFile == null) {
            JOptionPane.showMessageDialog(this, "请先导入" + (isVideoMode ? "视频" : "图片"), "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        resetIterationState();
        startButton.setEnabled(false);
        importButton.setEnabled(false);
        selectModelFolderButton.setEnabled(false);
        progressBar.setVisible(true);
        progressBar.setValue(0);
        progressLabel.setText("准备中...");
        logPrinter = createLogPrinter();

        executorService.execute(() -> {
            try {
                if (isVideoMode) {
                    processSingleFile(selectedFile, selectedModel, scale, iterations, faceEnhance, "视频处理");
                } else if (isBatch) {
                    BatchStrategy strategy = advancedParams.batchStrategy;
                    List<File> processFiles = new ArrayList<>();
                    int skippedCount = 0;

                    int effectiveScale = scale;
                    int effectiveIterations = iterations;
                    boolean paramsAutoAdjusted = false;
                    String adjustReason = "";

                    java.util.Map<File, int[]> perFileParams = null;

                    if (strategy == BatchStrategy.PER_FILE) {
                        perFileParams = new java.util.HashMap<>();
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
                                // 超限时，先尝试减少迭代次数，再尝试降低放大倍数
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
                                    // 降到最低参数仍超限：只降低迭代次数，放大倍数保持最大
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
                            final int sk = skippedCount;
                            SwingUtilities.invokeLater(() -> {
                                JOptionPane.showMessageDialog(MainFrame.this, "所有图片的最终分辨率均超过上限，无法处理", "无法处理", JOptionPane.WARNING_MESSAGE);
                                startButton.setEnabled(false);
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
                        perFileParams = new java.util.HashMap<>();
                        // MAX_AS_BASIS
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
                            final int sk = skippedCount;
                            SwingUtilities.invokeLater(() -> {
                                JOptionPane.showMessageDialog(MainFrame.this, "所有图片的最终分辨率均超过上限，无法处理", "无法处理", JOptionPane.WARNING_MESSAGE);
                                startButton.setEnabled(false);
                            });
                            return;
                        }
                    }

                    if (skippedCount > 0) {
                        final int sk = skippedCount;
                        SwingUtilities.invokeLater(() -> {
                            statusLabel.setText("\u26a0\ufe0f " + sk + " \u5f20\u56fe\u7247\u8d85\u9650\u5df2\u8df3\u8fc7");
                            statusLabel.setForeground(UIConstants.ACCENT_ORANGE);
                        });
                    }
                    if (paramsAutoAdjusted) {
                        final String reason = adjustReason;
                        SwingUtilities.invokeLater(() -> {
                            statusLabel.setText(reason);
                            statusLabel.setForeground(UIConstants.ACCENT_ORANGE);
                        });
                    }

                    final int finalEffectiveScale = effectiveScale;
                    final int finalEffectiveIterations = effectiveIterations;
                    final int totalFiles = processFiles.size();
                    final java.util.Map<File, int[]> finalPerFileParams = perFileParams;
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
                        SwingUtilities.invokeLater(() -> {
                            progressLabel.setText("处理第 " + fileNum + " / " + totalFiles + " 张");
                            statusLabel.setText("正在处理: " + fBatchFile.getName() + " (放大" + fScale + "x " + fIter + "次迭代)");
                        });
                        processSingleFile(batchFile, selectedModel, fScale, fIter, faceEnhance, "第" + fileNum + "张");
                        batchIterationsMap.put(batchFile, new ArrayList<>(iterationFiles));
                        int fileIterations = iterationFiles.size();
                        batchSummary.append(batchFile.getName()).append("(").append(fileIterations).append("次) ");
                        final int completedFiles = i + 1;
                        final String summary = batchSummary.toString();
                        SwingUtilities.invokeLater(() -> {
                            progressBar.setValue((int)(completedFiles * 100.0 / totalFiles));
                            statusLabel.setText("已完成: " + summary.trim());
                        });
                    }
                    SwingUtilities.invokeLater(() -> {
                        progressLabel.setText("批处理完成!");
                        progressBar.setValue(100);
                        statusLabel.setText("批处理完成! " + batchSummary.toString().trim());
                        statusLabel.setForeground(UIConstants.BUTTON_GREEN);
                        if (!batchFiles.isEmpty()) {
                            File firstFile = batchFiles.get(0);
                            iterationFiles = batchIterationsMap.getOrDefault(firstFile, new ArrayList<>());
                            if (!iterationFiles.isEmpty()) {
                                showIteration(iterationFiles.size() - 1);
                            }
                        }
                    });
                } else {
                    throw new IllegalStateException("非批处理模式，不应到达此处");
                }
            } catch (Exception ex) {
                SwingUtilities.invokeLater(() -> {
                    statusLabel.setText(UIConstants.STATUS_ERROR_PREFIX + formatErrorMessage(ex));
                    statusLabel.setForeground(Color.RED);
                    JOptionPane.showMessageDialog(MainFrame.this, "处理失败: " + formatErrorMessage(ex), "错误", JOptionPane.ERROR_MESSAGE);
                });
            } finally {
                SwingUtilities.invokeLater(() -> {
                    startButton.setEnabled(true);
                    importButton.setEnabled(true);
                    selectModelFolderButton.setEnabled(true);
                    progressBar.setVisible(false);
                    progressLabel.setText("");
                });
            }
        });
    }

    private void processSingleFile(File inputFile, String modelName, Integer scale, Integer iterations, boolean faceEnhance, String taskName) throws Exception {
        File currentInput = inputFile;
        int totalSteps = iterations * (taskName.startsWith("第") ? 1 : 1);
        int currentStep = 0;

        for (int i = 0; i < iterations; i++) {
            currentStep = i + 1;
            final int iterNum = i + 1;
            final int progress = (int) ((currentStep * 100.0) / iterations);

            SwingUtilities.invokeLater(() -> {
                progressBar.setValue(progress);
                statusLabel.setText(taskName + " - 迭代 " + iterNum + " / " + iterations);
            });

            if (logPrinter != null) {
                logPrinter.println("=== " + taskName + ": 第 " + iterNum + " 次迭代 ===");
            }

            File iterationResult = ImageProcessor.process(currentInput, modelName, scale, faceEnhance, currentModelFolder, logPrinter, advancedParams);
            iterationFiles.add(iterationResult);
            currentInput = iterationResult;
        }

        processedFile = iterationFiles.get(iterationFiles.size() - 1);

        SwingUtilities.invokeLater(() -> {
            showIteration(iterationFiles.size() - 1);
            statusLabel.setText(UIConstants.STATUS_COMPLETE + " | 共迭代 " + iterationFiles.size() + " 次");
            statusLabel.setForeground(UIConstants.BUTTON_GREEN);
            saveAsButton.setEnabled(true);
        });
    }

    private void onSaveAs(ActionEvent e) {
        File fileToSave = processedFile;
        if (!isVideoMode && iterationFiles != null && !iterationFiles.isEmpty() && currentIterationIndex >= 0) {
            fileToSave = iterationFiles.get(currentIterationIndex);
        }

        if (fileToSave == null || !fileToSave.exists()) {
            JOptionPane.showMessageDialog(this, "没有可保存的文件", "提示", JOptionPane.INFORMATION_MESSAGE);
            return;
        }

        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setCurrentDirectory(fileToSave.getParentFile());

        String defaultName;
        String filterExt;
        String filterName;
        if (isVideoMode) {
            defaultName = fileToSave.getName();
            filterExt = "mp4";
            filterName = "MP4 视频 (*.mp4)";
        } else {
            int iterationNumber = currentIterationIndex >= 0 ? currentIterationIndex + 1 : 1;
            defaultName = "super_resolution_iter_" + iterationNumber + "_" + System.currentTimeMillis() + ".png";
            filterExt = "png";
            filterName = "PNG 图片 (*.png)";
        }

        fileChooser.setSelectedFile(new File(defaultName));
        FileNameExtensionFilter filter = new FileNameExtensionFilter(filterName, filterExt);
        fileChooser.setFileFilter(filter);

        if (fileChooser.showSaveDialog(this) == JFileChooser.APPROVE_OPTION) {
            File destFile = fileChooser.getSelectedFile();
            if (!destFile.getName().toLowerCase().endsWith("." + filterExt)) {
                destFile = new File(destFile.getParent(), destFile.getName() + "." + filterExt);
            }
            try {
                Files.copy(fileToSave.toPath(), destFile.toPath(), StandardCopyOption.REPLACE_EXISTING);
                markAsSaved(fileToSave);
                JOptionPane.showMessageDialog(this, "保存成功: " + destFile.getName(), "成功", JOptionPane.INFORMATION_MESSAGE);
            } catch (Exception ex) {
                JOptionPane.showMessageDialog(this, "保存失败: " + formatErrorMessage(ex), "错误", JOptionPane.ERROR_MESSAGE);
            }
        }
    }

    private void markAsSaved(File iterationFile) {
        if (selectedFile != null) {
            savedIterations.computeIfAbsent(selectedFile, k -> new HashSet<>()).add(iterationFile);
        }
    }

    private int[] getImageResolution(File file) {
        // 1) Fast path: read only image header (no pixel decode)
        try (ImageInputStream iis = ImageIO.createImageInputStream(file)) {
            Iterator<ImageReader> readers = ImageIO.getImageReaders(iis);
            if (readers.hasNext()) {
                ImageReader reader = readers.next();
                try {
                    reader.setInput(iis, false, true);
                    int w = reader.getWidth(0);
                    int h = reader.getHeight(0);
                    if (w > 0 && h > 0) {
                        return new int[]{w, h};
                    }
                } finally {
                    reader.dispose();
                }
            }
        } catch (Exception ignored) {}

        // 2) Fallback: full decode via ImageIO
        try {
            java.awt.image.BufferedImage img = ImageIO.read(file);
            if (img != null && img.getWidth() > 0 && img.getHeight() > 0) {
                return new int[]{img.getWidth(), img.getHeight()};
            }
        } catch (Exception ignored) {}

        // 3) Last resort: Toolkit-based (won't work for WebP)
        try {
            ImageIcon icon = new ImageIcon(file.getAbsolutePath());
            Image img = icon.getImage();
            int w = img.getWidth(null);
            int h = img.getHeight(null);
            if (w > 0 && h > 0) {
                return new int[]{w, h};
            }
        } catch (Exception ignored) {}
        return null;
    }

    private int[] getCachedResolution(File file) {
        int[] cached = resolutionCache.get(file);
        if (cached != null) return cached;
        int[] res = getImageResolution(file);
        if (res != null) {
            resolutionCache.put(file, res);
        }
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

    /** Pre-compute and cache resolutions for a list of files (background). */
    private void warmResolutionCache(List<File> files) {
        resolutionCache.clear();
        for (File f : files) {
            getCachedResolution(f);
        }
    }

    private void checkBatchResolutions() {
        if (scaleComboBox == null || iterationComboBox == null) return;
        int scale = (Integer) scaleComboBox.getSelectedItem();
        int iterations = (Integer) iterationComboBox.getSelectedItem();
        int safeCount = 0;
        int overCount = 0;
        for (File f : batchFiles) {
            if (isResolutionSafe(f, scale, iterations)) safeCount++;
            else overCount++;
        }
        if (overCount == 0) {
            resolutionWarningLabel.setText("所有图片均在安全范围内 (" + safeCount + "张)");
            resolutionWarningLabel.setForeground(new Color(100, 200, 100));
            resolutionWarningLabel.setVisible(true);
            startButton.setEnabled(!batchFiles.isEmpty());
        } else {
            resolutionWarningLabel.setText("⚠ " + overCount + "张图片超限，" + safeCount + "张安全");
            resolutionWarningLabel.setVisible(true);
            startButton.setEnabled(safeCount > 0);
        }
        if (batchJList != null) batchJList.repaint();
    }

    private void checkResolutionLimit() {
        if (scaleComboBox == null || iterationComboBox == null) return;
        int scale = (Integer) scaleComboBox.getSelectedItem();
        int iterations = (Integer) iterationComboBox.getSelectedItem();
        if (selectedFile == null) {
            resolutionWarningLabel.setVisible(false);
            return;
        }
        if (!batchFiles.isEmpty()) {
            // 批次模式：以选中文件单独预览
            int[] res = getFinalResolution(selectedFile, scale, iterations);
            if (res == null) {
                resolutionWarningLabel.setVisible(false);
                return;
            }
            boolean safe = isResolutionSafe(selectedFile, scale, iterations);
            if (safe) {
                resolutionWarningLabel.setText(selectedFile.getName() + " 最终输出: " + res[0] + "×" + res[1] + " (安全)");
                resolutionWarningLabel.setForeground(new Color(100, 200, 100));
            } else {
                resolutionWarningLabel.setText("⚠ " + selectedFile.getName() + " 最终输出: " + res[0] + "×" + res[1] + " 超限");
                resolutionWarningLabel.setForeground(UIConstants.ACCENT_ORANGE);
            }
            resolutionWarningLabel.setVisible(true);
        } else {
            // 单文件模式
            int[] res = getFinalResolution(selectedFile, scale, iterations);
            if (res == null) {
                resolutionWarningLabel.setVisible(false);
                return;
            }
            if (isResolutionSafe(selectedFile, scale, iterations)) {
                resolutionWarningLabel.setText("最终输出分辨率: " + res[0] + "×" + res[1] + " (在安全范围内)");
                resolutionWarningLabel.setForeground(new Color(100, 200, 100));
                resolutionWarningLabel.setVisible(true);
                startButton.setEnabled(true);
            } else {
                resolutionWarningLabel.setText("⚠ 当前分辨率 " + res[0] + "×" + res[1] + " 超过上限 " + MAX_RESOLUTION + "，无法正常输出");
                resolutionWarningLabel.setVisible(true);
                startButton.setEnabled(false);
            }
        }
    }

    private void onAdvancedParams(ActionEvent e) {
        AdvancedParamsDialog dialog = new AdvancedParamsDialog(this);
        dialog.applyParams(advancedParams);
        dialog.setVisible(true);
        advancedParams = dialog.collectParams();
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception e) {
            e.printStackTrace();
        }

        SwingUtilities.invokeLater(() -> {
            MainFrame frame = new MainFrame();
            frame.setVisible(true);
        });
    }
}
