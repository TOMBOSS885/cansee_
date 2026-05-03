# Real-ESRGAN图像超分辨率界面化设计

本项目通过java编写，通过与原项目的参数对接实现便于操作的GUI界面

## 使用方式

1. 将本项目文件夹直接放置在原项目的根目录即可使用
2. 通过util包中的ModelScanner扫描原项目中weights文件夹中的模型实现模型调用
3. 拥有两种模式：图像模式和视频模式，对应原项目的图像超分和视频超分
4. 参数设置在顶部状态栏，各个参数具体作用可阅读原项目
5. 注意：本项目不检测原项目的环境，需要根据说明先前为原项目配置可运行的环境。
6. 开发环境：JDK17+，底版本会出现函数弃用等兼容问题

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

## 快速上手：

可以直接通过主函数编译运行，也可以用maven管理工具编译打包运行
maven安装方法不作讲解，编译运行命令：` mvn compile exec:java`