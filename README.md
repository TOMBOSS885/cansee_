# Real-ESRGAN GUI

基于Java Swing开发的Real-ESRGAN超分辨率工具图形化界面，采用 Material Design 3 风格设计。

## 功能

- 左右双图预览（原图/结果）
- **图片/视频模式切换** - 支持图片和视频超分辨率处理
- **迭代超分辨率** - 支持选择 1-3 次迭代处理图片
- **迭代结果查看** - 可切换查看每一次迭代生成的图像
- **批处理模式** - 支持一次选择多张图片，批量处理，每张图片独立记录迭代结果
- **批处理图片切换** - 批处理模式下点击左侧列表可查看对应图片的输出结果
- **处理进度条** - 实时显示迭代进度和批处理进度
- **深色/浅色主题切换** - 点击右上角 🌙/☀️ 切换
- **视频预览** - 20秒以内视频可预览第一帧
- 自定义模型文件夹扫描
- 放大倍数选择（2x/3x/4x）
- 人脸增强（GFPGAN）
- 滚轮缩放 + 鼠标拖拽（放大不越界）
- 图片导入预览
- 结果另存为
- **命令行日志** - 点击"详细信息"查看实时处理输出

## UI 设计

- **Material Design 3 风格** - 现代圆角设计，柔和阴影
- **Indigo 主色调** - 专业舒适的视觉体验
- **深色/浅色主题** - 一键切换，支持跟随系统
- **圆角卡片** - 图片预览区域采用圆角设计
- **悬停效果** - 按钮和控件具有精致的悬停反馈
- **自适应布局** - 窗口缩小时控件自动换行

## 快速开始

```bash
cd cansee_
mvn exec:java
```

## 项目结构

```
cansee_/src/com/cansee/
├── app/
│   ├── MainFrame.java          # 主窗口
│   ├── UIConstants.java        # UI常量
│   ├── ButtonFactory.java      # 组件工厂
│   ├── DraggableImagePanel.java # 可拖拽缩放图片面板
│   ├── ImagePreview.java       # 文件预览（含视频缩略图）
│   └── WrapLayout.java        # 自动换行布局
└── util/
    ├── ModelScanner.java       # 模型扫描
    ├── ImageProcessor.java     # 图片处理Python调用
    └── VideoProcessor.java     # 视频处理Python调用
```

## 环境要求

- Java 11+
- Python 3.7+ (使用conda环境torchs)
- Real-ESRGAN依赖 (basicsr, gfpgan等)

## 使用说明

1. 启动后自动扫描默认`weights/`文件夹中的模型
2. 点击"选择"切换任意模型文件夹
3. 点击"图片模式"/"视频模式"切换处理类型
4. 选择模型、放大倍数、迭代次数，导入图片或视频
5. 点击"开始处理"，图片模式下会按选择次数连续迭代生成超分辨率结果
6. 处理完成后，可通过"上一代"和"下一代"查看每一次迭代图像
7. 支持滚轮缩放和鼠标拖拽查看细节
8. 点击"另存为"可保存当前正在查看的PNG结果或MP4视频
9. 窗口可自由缩放，按钮自动换行，图片自适应
   === 第1张: 第 1 次迭代 ===
   执行命令: /home/q/anaconda3/envs/torchs/bin/python inference_realesrgan.py -i /home/q/Desktop/study_for_self/Real-ESRGAN/inputs/temp_bbfb0d13.jpg -o /home/q/Desktop/study_for_self/Real-ESRGAN/results -n RealESRGAN_x4plus_anime_6B -s 2 --suffix out_bbfb0d13 --ext png --model_path /home/q/Desktop/study_for_self/Real-ESRGAN/weights/RealESRGAN_x4plus_anime_6B.pth --tile 512
   处理中...
   [Python ERR] Error processing line 1 of /home/q/anaconda3/envs/torchs/lib/python3.11/site-packages/distutils-precedence.pth:
   [Python ERR]
   [Python ERR]   Traceback (most recent call last):
   [Python ERR]     File "<frozen site>", line 195, in addpackage
   [Python ERR]     File "<string>", line 1, in <module>
   [Python ERR]   ModuleNotFoundError: No module named '_distutils_hack'
   [Python ERR]
   [Python ERR] Remainder of file ignored
   [Python] Testing 0 temp_bbfb0d13
   [Python] 	Tile 1/6
   [Python] 	Tile 2/6
   [Python] 	Tile 3/6
   [Python] 	Tile 4/6
   [Python] 	Tile 5/6
   [Python] 	Tile 6/6
   处理完成!
   === 第1张: 第 2 次迭代 ===
   执行命令: /home/q/anaconda3/envs/torchs/bin/python inference_realesrgan.py -i /home/q/Desktop/study_for_self/Real-ESRGAN/inputs/temp_11900dcf.png -o /home/q/Desktop/study_for_self/Real-ESRGAN/results -n RealESRGAN_x4plus_anime_6B -s 2 --suffix out_11900dcf --ext png --model_path /home/q/Desktop/study_for_self/Real-ESRGAN/weights/RealESRGAN_x4plus_anime_6B.pth --tile 512
   处理中...
   [Python ERR] Error processing line 1 of /home/q/anaconda3/envs/torchs/lib/python3.11/site-packages/distutils-precedence.pth:
   [Python ERR]
   [Python ERR]   Traceback (most recent call last):
   [Python ERR]     File "<frozen site>", line 195, in addpackage
   [Python ERR]     File "<string>", line 1, in <module>
   [Python ERR]   ModuleNotFoundError: No module named '_distutils_hack'
   [Python ERR]
   [Python ERR] Remainder of file ignored
   [Python] Testing 0 temp_11900dcf
   [Python] 	Tile 1/15
   [Python] 	Tile 2/15
   [Python] 	Tile 3/15
   [Python] 	Tile 4/15
   [Python] 	Tile 5/15
   [Python] 	Tile 6/15
   [Python] 	Tile 7/15
   [Python] 	Tile 8/15
   [Python] 	Tile 9/15
   [Python] 	Tile 10/15
   [Python] 	Tile 11/15
   [Python] 	Tile 12/15
   [Python] 	Tile 13/15
   [Python] 	Tile 14/15
   [Python] 	Tile 15/15
   处理完成!
   === 第1张: 第 3 次迭代 ===
   执行命令: /home/q/anaconda3/envs/torchs/bin/python inference_realesrgan.py -i /home/q/Desktop/study_for_self/Real-ESRGAN/inputs/temp_7adeb25a.png -o /home/q/Desktop/study_for_self/Real-ESRGAN/results -n RealESRGAN_x4plus_anime_6B -s 2 --suffix out_7adeb25a --ext png --model_path /home/q/Desktop/study_for_self/Real-ESRGAN/weights/RealESRGAN_x4plus_anime_6B.pth --tile 512
   处理中...
   [Python ERR] Error processing line 1 of /home/q/anaconda3/envs/torchs/lib/python3.11/site-packages/distutils-precedence.pth:
   [Python ERR]
   [Python ERR]   Traceback (most recent call last):
   [Python ERR]     File "<frozen site>", line 195, in addpackage
   [Python ERR]     File "<string>", line 1, in <module>
   [Python ERR]   ModuleNotFoundError: No module named '_distutils_hack'
   [Python ERR]
   [Python ERR] Remainder of file ignored
   [Python] Testing 0 temp_7adeb25a
   [Python] 	Tile 1/60
   [Python] 	Tile 2/60
   [Python] 	Tile 3/60
   [Python] 	Tile 4/60
   [Python] 	Tile 5/60
   [Python] 	Tile 6/60
   [Python] 	Tile 7/60
   [Python] 	Tile 8/60
   [Python] 	Tile 9/60
   [Python] 	Tile 10/60
   [Python] 	Tile 11/60
   [Python] 	Tile 12/60
   [Python] 	Tile 13/60
   [Python] 	Tile 14/60
   [Python] 	Tile 15/60
   [Python] 	Tile 16/60
   [Python] 	Tile 17/60
   [Python] 	Tile 18/60
   [Python] 	Tile 19/60
   [Python] 	Tile 20/60
   [Python] 	Tile 21/60
   [Python] 	Tile 22/60
   [Python] 	Tile 23/60
   [Python] 	Tile 24/60
   [Python] 	Tile 25/60
   [Python] 	Tile 26/60
   [Python] 	Tile 27/60
   [Python] 	Tile 28/60
   [Python] 	Tile 29/60
   [Python] 	Tile 30/60
   [Python] 	Tile 31/60
   [Python] 	Tile 32/60
   [Python] 	Tile 33/60
   [Python] 	Tile 34/60
   [Python] 	Tile 35/60
   [Python] 	Tile 36/60
   [Python] 	Tile 37/60
   [Python] 	Tile 38/60
   [Python] 	Tile 39/60
   [Python] 	Tile 40/60
   [Python] 	Tile 41/60
   [Python] 	Tile 42/60
   [Python] 	Tile 43/60
   [Python] 	Tile 44/60
   [Python] 	Tile 45/60
   [Python] 	Tile 46/60
   [Python] 	Tile 47/60
   [Python] 	Tile 48/60
   [Python] 	Tile 49/60
   [Python] 	Tile 50/60
   [Python] 	Tile 51/60
   [Python] 	Tile 52/60
   [Python] 	Tile 53/60
   [Python] 	Tile 54/60
   [Python] 	Tile 55/60
   [Python] 	Tile 56/60
   [Python] 	Tile 57/60
   [Python] 	Tile 58/60
   [Python] 	Tile 59/60
   [Python] 	Tile 60/60
   处理完成!
   === 第1张: 第 4 次迭代 ===
   执行命令: /home/q/anaconda3/envs/torchs/bin/python inference_realesrgan.py -i /home/q/Desktop/study_for_self/Real-ESRGAN/inputs/temp_ae91a6de.png -o /home/q/Desktop/study_for_self/Real-ESRGAN/results -n RealESRGAN_x4plus_anime_6B -s 2 --suffix out_ae91a6de --ext png --model_path /home/q/Desktop/study_for_self/Real-ESRGAN/weights/RealESRGAN_x4plus_anime_6B.pth --tile 512
   处理中...
   [Python ERR] Error processing line 1 of /home/q/anaconda3/envs/torchs/lib/python3.11/site-packages/distutils-precedence.pth:
   [Python ERR]
   [Python ERR]   Traceback (most recent call last):
   [Python ERR]     File "<frozen site>", line 195, in addpackage
   [Python ERR]     File "<string>", line 1, in <module>
   [Python ERR]   ModuleNotFoundError: No module named '_distutils_hack'
   [Python ERR]
   [Python ERR] Remainder of file ignored
   [Python] Testing 0 temp_ae91a6de
   [Python] ERROR: 超分辨率上限 (20000x20000)，当前 10240x5760 经 2.0x 放大后为 20480.0x11520.0，超过限制。
   处理失败: Error processing line 1 of /home/q/anaconda3/envs/torchs/lib/python3.11/site-packages/distutils-precedence.pth:

Traceback (most recent call last):
File "<frozen site>", line 195, in addpackage
File "<string>", line 1, in <module>
ModuleNotFoundError: No module named '_distutils_hack'

Remainder of file ignored