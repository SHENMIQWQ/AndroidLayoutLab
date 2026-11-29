# 拾光笔记 · NotePad 期中实验

基于 PDF 指定的 https://github.com/fjnu-cse/NotePad 扩展，原始提交：`9279eab943f50012dd299df3417259e3478c8364`。保留 AOSP NotePad 数据契约、ContentProvider 与 SQLite 架构，重写列表和编辑器。旧界面源码与资源保存在 `upstream-reference/`，保留其版权声明。

## 要求完成情况

| 实验要求 | 实现 |
| --- | --- |
| 列表时间戳 | 每条笔记显示本地时区的修改时间；编辑器显示创建和修改时间 |
| 标题或内容查询 | 搜索框同时匹配标题和正文，支持中文、英文大小写不敏感以及 `%`、`_`、引号等普通字符 |
| 扩展：UI 美化 | 卡片列表、空状态、浅色/深色主题、编辑器和字号选择 |
| 扩展：笔记分类 | 生活、学习、工作、灵感四类；分类与查询、待办可组合 |
| 扩展：待办 | 标记为待办、查看待办、勾选完成 |
| 扩展：排序 | 置顶优先；最近修改、最早创建、标题顺序 |
| 扩展：导出恢复 | 单篇 UTF-8 文本导出、全部 JSON 备份、确认后追加恢复 |
| 扩展：偏好设置 | 主题、排序、编辑字号保存到 SharedPreferences |
| 扩展：回收站 | 误删的笔记可恢复，也可以在回收站确认永久删除 |
| 扩展：搜索高亮 | 用荧光绿标出命中的标题或正文，显示命中位置附近的内容 |
| 扩展：待办提醒 | 选择日期和时间，到期收到通知，点击通知打开笔记 |
| 扩展：笔记内清单 | 添加、编辑、勾选和移除清单项，笔记列表显示完成进度 |

## 打开和运行

用 Android Studio **打开本目录 期中实验_NotePad记事本**。配置 JDK 21、Android SDK Platform 37、Build Tools 36.0.0；最低运行版本 Android 7.0（API 24），targetSdk 35。Gradle Wrapper 9.5.0、AGP 9.3.0。首次同步需要网络下载 Gradle/插件。按自己的 SDK 位置设置 `local.properties`，不应提交此文件。

```powershell
.\gradlew.bat :app:assembleDebug :app:lintDebug
```

构建后的安装包：`app/build/outputs/apk/debug/app-debug.apk`。APK 不纳入源码仓库，请按上述命令本地构建。包名 `com.example.android.notepad`。首次安装列表为空；截图中的演示数据仅由测试工具生成，不会自动插入用户数据库。

## 操作

配色采用荧光绿 `#B6FF00`。新建按钮、选中分类、搜索命中和应用图标使用荧光绿搭配深色文字。[运行截图](docs/实验说明.md#五荧光绿版运行截图)

- 点击新建，在标题、正文或清单中填写内容，然后自动或手动保存。编辑页底部的「添加清单项」可添加条目，勾选后列表会显示完成进度。
- 笔记长按菜单或编辑页的「删除」可以移入回收站。回收站入口在列表上方，恢复后的分类、置顶和清单状态保留。
- 在顶部搜索标题或正文，命中的内容会用荧光绿高亮。搜索可以与分类和待办筛选一起使用。
- 在编辑页勾选「待办」，打开「设置提醒」，选择时间或「1 分钟后」。允许系统通知后，点击通知可回到该笔记。Android 12 及以上若未批准「准时提醒」，通知可能延后。
- 设置中切换主题、字号，导出所有笔记备份或从 JSON 文件恢复；编辑器底部可导出单篇文本。
- JSON 备份包含回收站、提醒时间和清单，兼容旧版备份。恢复时追加笔记，可重新安排仍有效的待办提醒。

## 代码结构

- `NotePad.java`：沿用原始 URI/字段契约。
- `NotePadProvider.java` 通过新增字段升级到数据库版本 4，保留旧笔记。批量恢复使用事务。
- `NoteRepository.java` 管理笔记、回收站、清单和备份。
- `NoteReminders.java` 调度提醒、发送通知以及处理重启后的待办提醒。
- `SearchPreview.java` 提取正文命中位置附近的片段并高亮关键词。
- `NotesList.java`：列表/编辑器、自动保存、配置状态恢复、偏好与系统文件选择器。
- `NotePadInstrumentation.java`：无需第三方测试库的 Android 仪器测试。

## 2.1 验证

Android 15（API 35）模拟器上从 2.0 覆盖安装后，四条旧笔记保留。25 项仪器测试通过。已验证正文高亮、清单勾选与保存、回收站恢复，以及一分钟提醒触发和点击通知打开笔记。Android Lint 为 0 错误、2 警告。 [运行截图与记录](docs/实验说明.md#五荧光绿版运行截图)

## 原项目已有验证记录

- APK、测试 APK 构建成功。
- Android Lint：0 errors，2 warnings（目标版本及原版未使用资源），未用 baseline 隐藏错误。
- API 33 x86_64 模拟器：16 项数据测试通过，详见 `docs/instrumentation-results.txt`。
- 界面验证：正文搜索、新建、待办勾选、重启持久化、删除、主题切换。
- 系统文件选择器验证：导出 JSON 文件成功，再恢复由 4 条变为 8 条。
- 截图见 `docs/screenshots/`。测试未覆盖所有 Android 版本和设备尺寸；备份功能是本地文件备份，不包含云服务。

复测（连接模拟器或测试手机后；测试会临时创建并清理带 `__TEST_` 前缀的笔记）：

```powershell
.\gradlew.bat :app:assembleDebug :app:assembleDebugAndroidTest
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w com.example.android.notepad.test/com.example.android.notepad.NotePadInstrumentation
```

实验分析见 `docs/实验说明.md`。
