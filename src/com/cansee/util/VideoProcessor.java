package com.cansee.util;

import java.io.*;
import java.nio.file.*;
import java.util.concurrent.*;

public class VideoProcessor {
    private static final int MAX_PREVIEW_SECONDS = 20;

    public static boolean isVideoFile(String fileName) {
        if (fileName == null) return false;
        String lower = fileName.toLowerCase();
        return lower.endsWith(".mp4") || lower.endsWith(".avi") ||
               lower.endsWith(".mov") || lower.endsWith(".mkv") ||
               lower.endsWith(".flv") || lower.endsWith(".wmv") ||
               lower.endsWith(".webm");
    }

    public static double getVideoDuration(String videoPath) {
        try {
            ProcessBuilder pb = new ProcessBuilder(
                "ffprobe", "-v", "error", "-show_entries",
                "format=duration", "-of",
                "default=noprint_wrappers=1:nokey=1",
                videoPath
            );
            pb.redirectErrorStream(true);
            Process p = pb.start();

            BufferedReader reader = new BufferedReader(new InputStreamReader(p.getInputStream()));
            String line = reader.readLine();
            p.waitFor();

            if (line != null) {
                return Double.parseDouble(line.trim());
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return -1;
    }

    public static boolean canPreview(String videoPath) {
        double duration = getVideoDuration(videoPath);
        return duration > 0 && duration <= MAX_PREVIEW_SECONDS;
    }

    public static String getVideoDurationFormatted(String videoPath) {
        double duration = getVideoDuration(videoPath);
        if (duration < 0) return "未知";

        int minutes = (int) (duration / 60);
        double seconds = duration % 60;
        return String.format("%d:%06.3f", minutes, seconds);
    }

    public static File extractPreviewFrame(String videoPath, String outputPath) {
        try {
            File outputFile = new File(outputPath);
            ProcessBuilder pb = new ProcessBuilder(
                "ffmpeg", "-y", "-i", videoPath,
                "-ss", "00:00:01", "-vframes", "1",
                "-q:v", "2", outputPath
            );
            pb.redirectErrorStream(true);
            Process p = pb.start();
            p.waitFor();

            if (outputFile.exists() && outputFile.length() > 0) {
                return outputFile;
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
        return null;
    }

    public static boolean processVideo(File inputVideo, String modelName, Integer scale,
                                      boolean faceEnhance, String modelFolder, String projectRoot,
                                      PrintStream logStream) {
        try {
            String timestamp = String.valueOf(System.currentTimeMillis());
            String outputDir = Paths.get(projectRoot, "results").toString();

            Files.createDirectories(Paths.get(outputDir));

            ProcessBuilder pb = new ProcessBuilder();
            pb.directory(new File(projectRoot));

            String python = detectPython();

            StringBuilder command = new StringBuilder();
            command.append(python).append(" inference_realesrgan_video.py");
            command.append(" -i ").append(inputVideo.getAbsolutePath());
            command.append(" -o ").append(outputDir);
            command.append(" -n ").append(modelName);
            command.append(" -s ").append(scale);
            if (faceEnhance) {
                command.append(" --face_enhance");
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
                stdoutReader.join(5000);
                stderrReader.join(5000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                return false;
            }

            if (logStream != null) {
                logStream.println("处理完成，退出码: " + exitCode);
            }
            return exitCode == 0;

        } catch (Exception e) {
            if (logStream != null) {
                logStream.println("处理失败: " + e.getMessage());
            }
            e.printStackTrace();
            return false;
        }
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