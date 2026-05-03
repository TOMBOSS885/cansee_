package com.cansee.util;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

public class ModelScanner {

    private static final List<String> SUPPORTED_EXTENSIONS = Arrays.asList(".pth");

    private static final List<String> MODEL_NAME_MAPPING = Arrays.asList(
            "RealESRGAN_x4plus",
            "RealESRNet_x4plus",
            "RealESRGAN_x4plus_anime_6B",
            "RealESRGAN_x2plus",
            "realesr-animevideov3",
            "realesr-general-x4v3"
    );

    public static List<String> scanModels(String weightsDir) {
        List<String> models = new ArrayList<>();
        File dir = new File(weightsDir);

        if (!dir.exists() || !dir.isDirectory()) {
            return models;
        }

        File[] files = dir.listFiles((d, name) -> {
            for (String ext : SUPPORTED_EXTENSIONS) {
                if (name.toLowerCase().endsWith(ext)) {
                    return true;
                }
            }
            return false;
        });

        if (files != null) {
            for (File file : files) {
                String modelName = getModelNameFromFile(file);
                if (modelName != null && !models.contains(modelName)) {
                    models.add(modelName);
                }
            }
        }

        return models;
    }

    private static String getModelNameFromFile(File file) {
        String fileName = file.getName();
        String baseName = fileName.substring(0, fileName.lastIndexOf('.'));

        for (String mappedName : MODEL_NAME_MAPPING) {
            if (baseName.equalsIgnoreCase(mappedName)) {
                return mappedName;
            }
        }

        for (String mappedName : MODEL_NAME_MAPPING) {
            if (baseName.toLowerCase().contains(mappedName.toLowerCase())) {
                return mappedName;
            }
        }

        if (baseName.startsWith("RealESRGAN") ||
            baseName.startsWith("RealESRNet") ||
            baseName.startsWith("realesr-")) {
            return baseName;
        }

        return baseName;
    }

    public static String getModelDisplayName(String modelName) {
        switch (modelName) {
            case "RealESRGAN_x4plus":
                return "RealESRGAN x4 (通用图像)";
            case "RealESRNet_x4plus":
                return "RealESRNet x4 (MSE损失)";
            case "RealESRGAN_x4plus_anime_6B":
                return "RealESRGAN x4 (动漫图像)";
            case "RealESRGAN_x2plus":
                return "RealESRGAN x2 (通用图像)";
            case "realesr-animevideov3":
                return "realesr-animevideo (动漫视频)";
            case "realesr-general-x4v3":
                return "realesr-general (轻量通用)";
            default:
                return modelName;
        }
    }
}