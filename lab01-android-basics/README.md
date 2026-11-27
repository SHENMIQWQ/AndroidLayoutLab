# 实验1：Android 开发基础

独立的第一个 Android 工程。对应开发环境配置、创建 Android 应用和同步 GitHub 的基础实验。

## 打开与运行

Android Studio 打开本目录 `lab01-android-basics`，Gradle 使用 JDK 21，安装 SDK 37 与 Build Tools 36.0.0。同步后运行 `app`（最低 Android 7.0）。

```powershell
.\gradlew.bat :app:assembleDebug :app:lintDebug
```

应用显示 Hello, Android!，点击按钮更新点击次数并弹出 Toast；旋转屏幕后保留计数。包名 `com.example.androidbasics`，可与其他实验同时安装。

## 代码

- `app/src/main/AndroidManifest.xml`：声明应用与启动 Activity。
- `app/src/main/java/com/example/androidbasics/MainActivity.java`：生命周期、点击事件、状态保存。
- `app/src/main/res/layout/activity_main.xml`：XML 界面。
- `app/src/main/res/values/strings.xml`：文本资源。

## GitHub 同步

本实验属于父仓库 `SHENMIQWQ/AndroidLayoutLab`，在仓库根目录统一提交，不在实验目录重复初始化 Git：

```powershell
git add lab01-android-basics
git commit -m "Update Android basics lab"
git push origin main
```

验收：启动界面正确；点击按钮后次数递增且显示 Toast；旋转后计数保持；GitHub 上可查看本目录源码。
