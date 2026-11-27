# Android 课程实验

四个实验分别存放在独立文件夹中。用 Android Studio 打开对应实验目录，等待 Gradle 同步后运行 `app`。

| 实验 | 项目目录 | 内容 |
| --- | --- | --- |
| 实验1：Android 开发基础 | [lab01-android-basics](lab01-android-basics/) | 第一个 Android 工程、界面与按钮交互、GitHub 同步 |
| 实验2：Android 界面布局 | [lab02-layouts](lab02-layouts/) | LinearLayout、TableLayout、ConstraintLayout、Compose |
| 实验3：Android 界面组件 | [lab03-ui-components](lab03-ui-components/) | SimpleAdapter、通知、AlertDialog、XML 菜单、ActionMode、RecyclerView |
| 期中实验：NotePad 记事本 | [lab04-notepad](lab04-notepad/) | 时间戳、搜索、分类、待办、排序和备份恢复 |

## 构建

构建运行 Gradle 使用 **JDK 21**；项目 Java 源码兼容级别为 17。安装 Android SDK Platform 37 和 Build Tools 36.0.0。每个项目使用 Gradle Wrapper 9.5.0、Android Gradle Plugin 9.3.0，首次同步需要联网。

例如构建实验3（其余实验替换目录名）：

```powershell
cd lab03-ui-components
.\gradlew.bat :app:assembleDebug :app:lintDebug
```

APK 位于所选实验的 `app/build/outputs/apk/debug/app-debug.apk`。各项目的详细操作、代码对应关系及验证记录见目录内 README。

本机 SDK 路径 `local.properties`、IDE 配置、构建缓存和签名文件不提交。实验2的源码从原仓库根目录迁入，Git 历史保留。

## 本次整理验证（2026-11-27）

四个项目均执行了 `:app:assembleDebug :app:lintDebug`，APK 构建成功，Lint 错误数均为 0；仍有非阻断警告（版本提示、文本资源和旧资源等）。本轮没有连接模拟器或手机，实验1和实验3的操作验收步骤见各自 README；NotePad 原有设备测试记录保存在其 `docs/` 目录。
