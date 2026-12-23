# 短信备份（安卓）

把手机里的全部短信一键导出为 **CSV（Excel / WPS 直接打开）** 和 **HTML（浏览器打开、可搜索筛选）**。

纯原生 Java 编写，不依赖任何第三方库，APK 只有 29 KB；不申请联网权限，读取和生成都在本机完成。

## 功能

- 读取系统短信库 `content://sms`：收件、已发送、草稿、发件箱、发送失败、待发送
- 首页显示短信总数、收件 / 已发送条数、时间跨度
- 导出范围可选：全部短信 / 仅收件 / 仅已发送
- **CSV**：UTF-8 带 BOM，Excel 双击不乱码；列：序号、类型、对方号码、短信内容、时间、发送时间、已读、SIM卡ID；`+` 开头号码自动保护为文本
- **HTML**：单文件网页，含统计卡片、关键字搜索、类型筛选
- 保存到手机存储 `Download/短信备份/`，导完可直接「分享 / 发送到电脑或微信」
- 只读不改，不删短信；Manifest 无 INTERNET 权限

## 安装

- 系统要求：Android 7.0（API 24）及以上
- 成品安装包：`短信备份_v1.0.apk`（签名版本 v2 + v3）
- 把 APK 传到手机 → 文件管理里点开 → 允许「安装未知来源应用」→ 安装 → 打开后允许「读取短信」

## 使用

1. 打开「短信备份」，弹窗点「允许」读取短信
2. 选导出范围
3. 点「导出 CSV + HTML」
4. 文件在 `Download/短信备份/短信备份_YYYYMMDD_HHMMSS.csv` 和 `.html`
5. 点「分享 / 发送到电脑或微信」把文件发出去

## 权限

| 权限 | 用途 |
| --- | --- |
| `READ_SMS` | 只读短信，用于导出 |
| `WRITE_EXTERNAL_STORAGE`（仅 Android 9 及以下） | 写 Download 目录；Android 10+ 走 MediaStore，不需要 |

## 自行编译

不需要 Android Studio / Gradle，Windows 下命令行直接出 APK：

1. 安装 JDK 17（如 `C:\Android\jdk\jdk-17.0.21.1+2`）与 Android SDK 命令行工具，用 sdkmanager 装 `platforms;android-35`、`build-tools;35.0.0`
2. 按本机路径改 `build.ps1` 顶部的 `JAVA_HOME` / `sdk`，或者保持默认 `C:\Android\...` 目录结构
3. 运行 `powershell -ExecutionPolicy Bypass -File build.ps1`

流程：`aapt2 compile` → `aapt2 link` → `javac` → `d8` → 打包 classes.dex → `zipalign` → `apksigner` 签名。
首次运行会生成自签名密钥 `release.jks`（别名 `smsbackup`，口令 `smsbackup2026`），**不要把这个密钥提交到公开仓库**；升级版本要沿用同一个密钥，否则手机会要求先卸载旧版。

> 注意：aapt2 不认中文路径，脚本会把源码拷到 `C:\Android\build\smsbackup` 再编译，成品拷回脚本目录。

## 项目结构

```
app/src/main/
  AndroidManifest.xml
  java/com/local/smsbackup/
    MainActivity.java   # 界面、权限、导出与保存（MediaStore / 直接写文件）
    SmsReader.java      # 读 content://sms
    Exporter.java       # 生成 CSV / HTML（含转义与防注入）
    SmsItem.java        # 数据模型
  res/                  # 主题与矢量图标
build.ps1               # 一键编译签名脚本
使用说明.md              # 给手机端用户的安装使用说明
```

## 已知限制

- 只导出普通短信库，不含彩信（MMS）
- 双卡机型的「SIM卡ID」为系统订阅 ID，各品牌编号习惯略有差异
- Android 10+ 通过 MediaStore 写 Download，无需存储权限；个别定制系统若拦截，到「应用 → 权限」里放行
- 本项目仅供本机备份个人短信使用
