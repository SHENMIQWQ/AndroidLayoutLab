# 实验3：Android 界面组件

独立 Android 工程，使用原生 Activity、XML 资源及 AndroidX RecyclerView。动物图片来自提供的 `实验3图片.zip`。

| 实验内容 | 入口与实现 |
| --- | --- |
| ListView + SimpleAdapter | `AnimalListActivity.java`；`animal_row.xml` 左侧名称、右侧图片；点击 Toast 与系统通知 |
| 自定义 AlertDialog | `DialogActivity.java`；通过 `setView()` 加载 `dialog_sign_in.xml`，校验用户名和密码非空 |
| XML 菜单 | `MenuActivity.java`；`text_options.xml`，字体 10/16/20sp、红/黑色及普通 Toast 菜单项 |
| ActionMode 上下文菜单 | `ActionModeActivity.java`；长按进入多选，显示选中数，删除所选 |
| RecyclerView | `RecyclerActivity.java`；Adapter + ViewHolder，点击显示当前条目，添加后 `notifyItemInserted()` 更新 |

## 运行

Android Studio 打开 `lab03-ui-components`，Gradle 运行 JDK 21，SDK 37、Build Tools 36.0.0，最低 Android 7.0。包名 `com.example.androidcomponents`。

```powershell
.\gradlew.bat :app:assembleDebug :app:lintDebug
```

APK：`app/build/outputs/apk/debug/app-debug.apk`。

## 操作与验收

1. 启动后选择 SimpleAdapter；点击六种动物，核对 Toast 名称。Android 13 及以上按提示授予通知权限，打开通知栏核对标题、正文和应用图标，点击通知返回列表。拒绝权限后列表和 Toast 仍可操作，应用给出提示。
2. 打开对话框，验证 Cancel、空输入提示和非空输入后的反馈。此表单仅为本地界面演示，不连接账号服务、不保存密码。
3. 打开 XML 菜单页，通过右上角菜单分别设置三种字号和两种颜色；普通菜单项弹出 Toast，旋转屏幕后保留字号和颜色。
4. 长按动物进入 ActionMode，多选后核对计数；删除所选并确认剩余项正确；返回键退出多选。
5. 在 RecyclerView 连续新增超过一屏的记录，上下滚动，点击不同位置核对名称和序号；确认图片没有复用错位。旋转后记录数量保持。

列表增删是本次界面示例的内存数据，重新进入页面恢复初始状态。源码位于 `app/src/main/java/com/example/androidcomponents/`，布局和菜单位于 `app/src/main/res/`。
