# 把 Lucid 400 发布到 GitHub

目标：把干净的工程推到 GitHub，并用已签名的 1.2.4 Release APK 创建 `v1.2.4`。

**1.2.2 是首个公开版本**。从 1.2.2 开始，后续每个版本（包括当前 1.2.4）都必须继续使用同一把发布签名密钥。

## 1. 上传前检查

在工程根目录执行：

```powershell
git status --short
git check-ignore -v keystore.properties "*.jks" local.properties app/build
```

以下内容绝不能提交：

- `keystore.properties`
- `*.jks` / `*.keystore`
- `local.properties`
- `app/build/`、`app/release/`、根目录 `build/`、`release/`
- 本地测试截图等临时文件

根目录的 `.gitignore` 与 `app/.gitignore` 已经覆盖这些规则。

## 2. 创建统一的 GitHub 发布包

先按 [SIGNING.md](SIGNING.md) 生成发布密钥并构建：

```powershell
.\gradlew.bat clean :app:testDebugUnitTest :app:assembleRelease
```

确认产物是已签名的：

```text
app\build\outputs\apk\release\app-release.apk
```

建议复制一份到 `release\lucid400-1.2.4.apk`，这个目录也被 Git 忽略：

```powershell
New-Item -ItemType Directory -Force .\release | Out-Null
Copy-Item .\app\build\outputs\apk\release\app-release.apk `
  .\release\lucid400-1.2.4.apk
```

`app-debug.apk` 只是调试/自用包，不建议挂到正式 Release。  
Debug 与 Release 使用相同的 `applicationId`，但 debug 使用调试签名；它不能覆盖安装到已签名的正式版上，也不适合发给用户升级。

## 3. 初始化或更新 Git 仓库

如果还没有 Git 仓库：

```powershell
git init -b main
git add .
git commit -m "Release Lucid 400 1.2.4"
```

如果已经关联 GitHub：

```powershell
git add .
git commit -m "Release Lucid 400 1.2.4"
git push
```

首次关联远端：

```powershell
git remote add origin https://github.com/<你的账号>/<仓库名>.git
git branch -M main
git push -u origin main
```

也可以按 GitHub 创建仓库后的提示使用 SSH 地址。

## 4. 打 tag

```powershell
git tag -a v1.2.4 -m "Lucid 400 1.2.4"
git push origin v1.2.4
```

## 5. 创建 GitHub Release

### 方式 A：网页

1. 打开仓库首页，进入 **Releases → Draft a new release**。
2. Tag 选择或新建 `v1.2.4`。
3. Release title 填 `Lucid 400 1.2.4`。
4. 正文复制 [RELEASE_NOTES_1.2.4.md](RELEASE_NOTES_1.2.4.md)。
5. 上传 `release\lucid400-1.2.4.apk`。
6. 确认不是把 `keystore.properties`、`.jks` 或 debug 包误挂上去，然后发布。

### 方式 B：GitHub CLI

如果安装了 `gh` 并已登录：

```powershell
gh release create v1.2.4 `
  ".\release\lucid400-1.2.4.apk" `
  --title "Lucid 400 1.2.4" `
  --notes-file ".\docs\RELEASE_NOTES_1.2.4.md"
```

## 6. Release 正文与更新日志

- GitHub Release 正文：[RELEASE_NOTES_1.2.4.md](RELEASE_NOTES_1.2.4.md)
- 更新记录：[CHANGELOG.md](../CHANGELOG.md)
- 签名步骤：[SIGNING.md](SIGNING.md)
- 项目主页与功能说明：[README.md](../README.md)

## 7. 发布后自检

- Release 里的 APK 能安装，版本显示 `1.2.4`，应用名为 `Lucid 400`。
- 记录本次 APK 的签名证书指纹（`apksigner verify --print-certs`）；后续版本的证书指纹必须与本次保持一致。
- 关于页显示 `v1.2.4` 与 GitHub 项目入口。
- 设置页顶部的专业模式开关可用：曝光补偿为圆形按钮，自动时显示小太阳 + 小 A，调节后只显示数值；快门与 ISO 刻度跟随手指滑动；打开一个面板后点另一个参数按钮可直接切换；`Auto` 靠左，滑块或拨盘居中；固定 ISO 开启时 ISO 锁定。
- 相册总览「已冲洗」没有卡片外框，照片统一高度、原始比例、描边圆角；第一张与下方信息卡片左边界完全对齐，并在该边界裁切，右侧可排到屏幕外，滑动后归位并联动下方胶卷信息；下方信息卡片上边为直角、底部保留圆角。胶片集保持两列、缩略图填满照片框；底片册不显示实际拍摄 ISO 与快门；在系统相册删除照片后应用内会自动刷新。
- 若设备有可用前置镜头，设置 → 拍摄会显示「前置镜头镜像」：开启后仅前置取景与成片镜像；若没有可用前置镜头，该开关自动隐藏。可在前置镜头上分别关闭/开启保存两张 JPEG 对比，后置镜头应保持原样。
- 首次冷启动默认使用识别出的主摄。
- 全新安装后首次进入取景器（授予相机权限后）会弹出「第一次使用」提示，点击「知道了，开始拍摄」后冷启动不再出现。
- 安装或升级到 1.2.4 后首次进入会弹出「本次更新」窗口；关闭后冷启动不再出现。全新安装应先看到「第一次使用」，关闭后再看到「本次更新」。
