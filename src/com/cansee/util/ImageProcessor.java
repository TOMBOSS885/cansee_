package com.cansee.util;

import java.io.*;
import java.nio.file.*;
import java.util.UUID;

import com.cansee.gui.AdvancedParamsDialog.AdvancedParams;

public class ImageProcessor {

    private static final String PYTHON_SCRIPT = "inference_realesrgan.py";


    public static File process(File inputImage, String modelName, Integer scale,
                               boolean faceEnhance, String modelFolder, PrintStream logStream,
                               AdvancedParams advancedParams) throws Exception {
        String uniqueId = UUID.randomUUID().toString().substring(0, 8);
        String suffix = "out_" + uniqueId;

        Path projectRoot = Paths.get(modelFolder).getParent();
        if (projectRoot == null) {
            projectRoot = Paths.get(".");
        }

        Path inputDir = projectRoot.resolve("inputs");
        Path outputDir = projectRoot.resolve("results");

        Files.createDirectories(inputDir);
        Files.createDirectories(outputDir);

        String inputExt = "png";
        int inputDotIndex = inputImage.getName().lastIndexOf('.');
        if (inputDotIndex > 0 && inputDotIndex < inputImage.getName().length() - 1) {
            inputExt = inputImage.getName().substring(inputDotIndex + 1).toLowerCase();
        }

        Path tempInput = inputDir.resolve("temp_" + uniqueId + "." + inputExt);

        // Python 端 ext=auto 时输出与输入同格式；否则使用指定的 ext
        String outputExt = advancedParams.ext.equals("auto") ? inputExt : advancedParams.ext;
        Files.copy(inputImage.toPath(), tempInput, StandardCopyOption.REPLACE_EXISTING);

        Path expectedResult = outputDir.resolve("temp_" + uniqueId + "_" + suffix + "." + outputExt);

        ProcessBuilder pb = new ProcessBuilder();
        pb.directory(projectRoot.toFile());

        String python = detectPython();

        String modelPath = Paths.get(modelFolder, modelName + ".pth").toString();

        StringBuilder command = new StringBuilder();
        command.append(python).append(" ").append(PYTHON_SCRIPT);
        command.append(" -i ").append(tempInput.toString());
        command.append(" -o ").append(outputDir.toString());
        command.append(" -n ").append(modelName);
        command.append(" -s ").append(scale);
        command.append(" --suffix ").append(suffix);
        command.append(" --ext ").append(advancedParams.ext);
        command.append(" --model_path ").append(modelPath);
        command.append(" --tile ").append(advancedParams.tile);
        command.append(" --tile_pad ").append(advancedParams.tilePad);
        command.append(" --pre_pad ").append(advancedParams.prePad);
        command.append(" --alpha_upsampler ").append(advancedParams.alphaUpsampler);
        command.append(" -dn ").append(String.format("%.2f", advancedParams.denoiseStrength));

        if (faceEnhance) {
            command.append(" --face_enhance");
        }

        if (advancedParams.fp32) {
            command.append(" --fp32");
        }

        if (logStream != null) {
            logStream.println("执行命令: " + command);
            logStream.println("处理中...");
        }

        pb.command("bash", "-c", command.toString());
        pb.redirectErrorStream(false);

        Process process = pb.start();

        // 使用两个独立线程分别读取 stdout 和 stderr，避免阻塞
        StringBuilder stdoutOutput = new StringBuilder();
        StringBuilder stderrOutput = new StringBuilder();

        Thread stdoutReader = new Thread(() -> {
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(process.getInputStream()))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    stdoutOutput.append(line).append("\n");
                    if (logStream != null) {
                        logStream.println("[Python] " + line);
                    }
                }
            } catch (Exception e) {
                // 输入流读取异常，忽略
            }
        });

        Thread stderrReader = new Thread(() -> {
            try (BufferedReader errorReader = new BufferedReader(
                    new InputStreamReader(process.getErrorStream()))) {
                String line;
                while ((line = errorReader.readLine()) != null) {
                    stderrOutput.append(line).append("\n");
                    if (logStream != null) {
                        logStream.println("[Python ERR] " + line);
                    }
                }
            } catch (Exception e) {
                // 错误流读取异常，忽略
            }
        });

        stdoutReader.start();
        stderrReader.start();

        int exitCode;
        try {
            exitCode = process.waitFor();
            // 等待两个读取线程完成
            stdoutReader.join(5000);
            stderrReader.join(5000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            Files.deleteIfExists(tempInput);
            throw new RuntimeException("处理被中断", e);
        }

        Files.deleteIfExists(tempInput);

        if (exitCode != 0) {
            Files.deleteIfExists(expectedResult);
            String errorMsg = stderrOutput.toString();
            if (errorMsg.isEmpty()) {
                errorMsg = "Python script exited with code " + exitCode;
            }
            if (logStream != null) {
                logStream.println("处理失败: " + errorMsg);
            }
            throw new RuntimeException("处理失败: " + errorMsg);
        }

        if (logStream != null) {
            logStream.println("处理完成!");
        }

        // 精确路径匹配：Python 脚本按预期路径输出
        if (Files.exists(expectedResult)) {
            return expectedResult.toFile();
        }

        // 输出文件不存在，列出 results/ 目录内容供调试
        File[] existingFiles = outputDir.toFile().listFiles();
        StringBuilder debugInfo = new StringBuilder();
        debugInfo.append("期望输出文件不存在: ").append(expectedResult).append("\n");
        if (existingFiles != null && existingFiles.length > 0) {
            debugInfo.append("results/ 目录现有文件:\n");
            for (File f : existingFiles) {
                debugInfo.append("  - ").append(f.getName()).append("\n");
            }
        } else {
            debugInfo.append("results/ 目录为空\n");
        }

        if (logStream != null) {
            logStream.println("警告: " + debugInfo.toString());
        }

        throw new RuntimeException("未找到输出文件: " + expectedResult + "\n" + debugInfo.toString());
    }

    private static String detectPython() {
        // 1. 优先使用环境变量 CANSEE_PYTHON 指定的值
        String customPython = System.getenv("CANSEE_PYTHON");
        if (customPython != null && !customPython.isEmpty()) {
            if (new File(customPython).exists()) {
                return customPython;
            }
        }

        // 2. 检测 conda 环境，自动构建路径
        String condaEnv = System.getenv("CONDA_DEFAULT_ENV");
        if (condaEnv != null && !condaEnv.isEmpty()) {
            String condaPath = System.getenv("CONDA_PREFIX");
            if (condaPath != null && !condaPath.isEmpty()) {
                String condaBinPython = condaPath + "/bin/python";
                if (new File(condaBinPython).exists()) {
                    return condaBinPython;
                }
            }
        }

        // 3. 常见 conda 环境路径
        String[] condaPythonPaths = {
            "/home/q/anaconda3/envs/torchs/bin/python",
            "/home/q/anaconda3/envs/torch/bin/python",
            "/home/q/anaconda3/envs/base/bin/python",
            "/home/q/miniconda3/envs/torchs/bin/python",
            "/home/q/miniconda3/envs/base/bin/python",
            System.getProperty("user.home") + "/anaconda3/envs/torchs/bin/python",
            System.getProperty("user.home") + "/miniconda3/envs/torchs/bin/python",
        };

        for (String cmd : condaPythonPaths) {
            if (new File(cmd).exists()) {
                return cmd;
            }
        }

        // 4. 系统默认 python3 / python
        String[] systemPython = {"python3", "python"};
        for (String cmd : systemPython) {
            try {
                ProcessBuilder pb = new ProcessBuilder(cmd, "--version");
                pb.redirectErrorStream(true);
                Process p = pb.start();
                int exitCode = p.waitFor();
                if (exitCode == 0) {
                    return cmd;
                }
            } catch (Exception ignored) {
            }
        }

        return "python3";
    }
}
