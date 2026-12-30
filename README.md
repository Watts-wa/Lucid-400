# Lucid 400

开源胶片模拟相机。从手机传感器的 RAW 数据出发，在至少 16-bit 浮点的线性光空间里完成显影，输出 JPEG 成片，并可同时保存原始 DNG。

<img src="docs/screenshots/main.png" width="320" alt="Lucid 400 主界面">

| 项目 | 内容 |
| --- | --- |
| 版本 | 1.2.3（versionCode 6） |
| 平台 | Android 10+（minSdk 29），compile / target SDK 37 |
| 技术栈 | Kotlin、Jetpack Compose、Camera2、MediaStore、ExifInterface |
| 许可 | GPL-3.0-or-later；Inconsolata 字体使用 SIL OFL 1.1 |

## 功能

- **RAW 成片**：支持 `RAW_SENSOR` / `RAW10` / `RAW12`，包含 packed RAW 解包和 HAL 兼容处理。设备没有可用 RAW 时进入 JPG 兼容模式，界面、成片元数据和片边标记都会注明。
- **19 款胶卷**：每款有独立的影调、色彩、颗粒、Halation 与光学参数，以及独立的透明暗盒插画。
- **保存原始 RAW (DNG)**：默认关闭，可随时在设置中开启。开启时 JPEG 与原始 DNG 同时保存；关闭后仍用 RAW 完成显影，只保存 JPEG。DNG 不加水印。
- **固定 ISO**：把传感器灵敏度锁定到当前胶卷的标称 ISO，仅通过快门时间调整曝光。超出镜头 ISO 范围时取最接近的值并提示；镜头不支持手动控制时也会明确提示。
- **点按对焦**：默认关闭。开启后连续自动对焦照常工作；点按取景画面可选择对焦位置并显示短暂的对焦框，约 3 秒后自动恢复连续对焦。关闭时仅使用相机自动对焦。
- **闪光灯**：镜头下方的长条开关循环切换关闭 / 自动 / 开启，默认关闭。支持硬件闪光灯与 AE 闪光模式的镜头会通过 Camera2 的预闪光测光序列控制闪光；固定 ISO 手动曝光开启时不可用，不支持闪光灯的镜头会禁用开关。
- **原生镜头切换**：只列出支持 RAW 且 RAW 分辨率不低于 800 万像素的镜头，按 35 mm 等效焦段显示名称，同焦距的重复条目会合并。右下角镜头朝右，遮光罩仅比镜身略宽；超广角、主摄、长焦使用三种长度，并随当前镜头变化。冷启动默认主摄，同一进程内保留手动选择。
- **方向**：界面始终竖屏，手机横拍、竖拍会按物理朝向保存为正确方向，JPEG 与 DNG 一致。
- **实时预览**：约 1280×960 级 4:3，使用带轻量色彩矩阵的 YUV 画面；最终成片不取自预览位图。
- **异步暗房**：按下快门并完成这一张的捕获后即可继续取景，显影与保存在后台串行进行。最多 4 张：1 张冲洗中，3 张等待；满员时提示「暗房已满 · 等待出片」。
- **相册**：总览页分为「已冲洗」和「冲洗中」，显示最新成片、实时阶段、进度条、百分比与排队张数；冲洗中的缩略图铺满预览框。底片册支持左右滑动、双指缩放、双击放大还原和放大后拖动；单击画面可隐藏或显示全部界面，方便全屏看图。
- **水印**：Lucid 签名、签名 + 日期、纯日期日期戳、胶片边框四种样式；文字可选白色或橙色；签名名字默认 `LUCID 400`，可自行修改。边框的齿孔和片边字只排在长边。
- **首次使用**：第一次进入取景器会提示长按左上角的 `Lucid-400` 进入设置，并附项目性质与设备 RAW 支持的简短说明；确认后不再显示。
- **更新提示**：安装新版本后第一次进入取景器，会显示一次「本次更新」窗口，列出该版本的主要变化。每个版本只显示一次；全新安装会先显示首次使用提示，再显示更新内容。
- **本地存储**：仅申请相机权限，没有网络权限、账号、遥测或云同步。成片、水印与 DNG 保存在 `Pictures/Lucid400/`。

## 胶卷

Portra 400、Gold 200、Ektar 100、UltraMax 400 / 全能 400、Superia X-Tra 400、Pro 400H、Velvia 50、Provia 100F、Ektachrome E100、Tri-X 400、HP5 Plus 400、Acros 100 II、CineStill 800T、Delta 100、LomoChrome Purple、乐凯 C400、C200、SHD 100、SHD 400。

预设定义在 [`FilmCatalog.kt`](app/src/main/java/com/example/lucid400/model/FilmCatalog.kt)，数据驱动并带版本号。每款的参数、模拟目标和参考资料见 [docs/FILM_RESEARCH.md](docs/FILM_RESEARCH.md)。胶卷名称用于描述模拟目标，商标归各自权利人所有。

## 显影流程

```
Camera2 RAW（RAW_SENSOR / RAW10 / RAW12）
 ├─ 可选：DngCreator 归档原始 DNG（使用最终物理方向）
 ├─ 线性化：黑/白电平、镜头阴影、Bayer 域白平衡、坏点校正
 ├─ Malvar-He-Cutler 5×5 去马赛克
 ├─ CCM 与曝光归一化（保留大于 1 的浮点高光）
 ├─ 光学：色差、暗角、四角柔化、Halation、曝光闪烁（可选）
 ├─ 胶片 H&D 曲线（趾部、斜率、肩部、扫描密度范围、曝光偏置）
 ├─ 密度域颗粒
 ├─ 扫描/显示映射（去 Dmin、scanGamma、blackLift、sRGB）
 ├─ 色彩响应，或黑白 B&W Mix 与分区色调
 ├─ 物理缺陷：灰尘、划痕（可选）
 └─ 裁切、物理方向旋转、片门抖动（可选）、水印、JPEG
```

**RAW 校正**：优先使用逐帧动态黑电平，静态 pattern 与传感器白电平作为兜底；在 Bayer 域应用白平衡增益；按 `COLOR_CORRECTION_TRANSFORM` 做 3×3 色彩矩阵。镜头阴影、热像素图、噪声模型、曝光时间与 ISO 都从 `CaptureResult` 读取，缺失的项目使用估计值并在成片元数据中注明。

**胶片模型**：每款胶卷单独定义 H&D 曲线；颗粒在光密度域生成，使用可平铺值噪声晶格、多倍频与随密度变化的强度，彩色卷混合 RGB 相关场与独立场；Halation 只取高光并经过亮度梯度与边缘加权，以暖色额外曝光叠加，再做 H&D 映射；黑白卷通过 B&W Mix 重建近似全色响应。灰尘、划痕和曝光闪烁可独立关闭。

**兼容模式**：没有可用 RAW 时使用 JPG 兼容模式，主界面会持续显示横幅，成片元数据记录 `JPG_FALLBACK`，片边也会标明。它不会生成 DNG。

## 界面

| 胶卷库 | 镜头切换 |
| --- | --- |
| ![胶卷库](docs/screenshots/film-picker.png) | ![镜头切换](docs/screenshots/lens-picker.png) |

| 相册总览 | 底片册 |
| --- | --- |
| ![相册总览](docs/screenshots/album.png) | ![底片册](docs/screenshots/gallery.png) |

| 物理效果 | 首次进入提示 |
| --- | --- |
| ![物理效果](docs/screenshots/effects.png) | ![首次进入提示](docs/screenshots/first-run.png) |

| 底片册全屏（单击隐藏界面） | 本次更新 |
| --- | --- |
| ![底片册全屏](docs/screenshots/gallery-fullscreen.png) | ![本次更新](docs/screenshots/whats-new.png) |

成片样张（Portra 400）：[纯日期日期戳](docs/samples/portra400-date-stamp.jpg) · [胶片边框 · 竖幅](docs/samples/portra400-film-border-portrait.jpg) · [胶片边框 · 横幅](docs/samples/portra400-film-border-landscape.jpg)。

## 构建

需要 JDK 21+、Android SDK 37、Build-Tools 36。也可直接用 Android Studio 打开工程根目录。

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
.\gradlew.bat :app:assembleRelease
```

Debug APK 输出到 `app\build\outputs\apk\debug\app-debug.apk`。未配置签名时，Release 输出为 `app-release-unsigned.apk`；在根目录配置 `keystore.properties` 后会生成已签名的 `app-release.apk`。签名与发布步骤见 [docs/SIGNING.md](docs/SIGNING.md) 和 [docs/GITHUB_RELEASE.md](docs/GITHUB_RELEASE.md)。

## 限制

- 当前为单帧 RAW 显影，没有多帧 RAW 包围、对齐或 HDR 融合。
- RAW 与 DNG 的可用性取决于设备；没有 RAW 时只能使用 JPG 兼容模式。DNG 仅在使用 RAW 输入时生成。
- 固定 ISO 依赖 `MANUAL_SENSOR`，通过预览亮度闭环控制快门，最长曝光 100 ms，以保持取景可用。
- 点按对焦依赖 Camera2 的 AF 区域能力；不支持时仍可使用连续自动对焦。
- 闪光灯依赖设备的硬件 LED、自动 / 强制闪光 AE 模式与预闪光测光序列；固定 ISO 开启时闪光灯会自动关闭。闪光不可用或预闪光测光超时的照片会退回无闪光曝光。
- 镜头切换要求 Camera2 上报原生镜头且支持 RAW、分辨率不低于 800 万像素；不同厂商的镜头命名与上报方式可能不同。
- 预览是 YUV 近似画面；暗房队列保存在内存中，强行结束进程会丢失尚未冲洗的照片。
- 胶卷效果为风格化模拟，不是任何厂商的官方 LUT，也不是物理级光谱还原。
- 水印只写入 JPEG；原始 DNG 不带水印。

## 开源与文档

- 许可证：[GPL-3.0-or-later](LICENSE)。Inconsolata 字体为 SIL OFL 1.1，见 [docs/licenses/Inconsolata-OFL.txt](docs/licenses/Inconsolata-OFL.txt)。
- 胶卷参数与研究资料：[docs/FILM_RESEARCH.md](docs/FILM_RESEARCH.md)
- 版本说明：[docs/RELEASE_NOTES_1.2.3.md](docs/RELEASE_NOTES_1.2.3.md)
- 更新记录：[CHANGELOG.md](CHANGELOG.md)

Lucid 400 是独立开源项目，与任何胶卷厂商无关联，未获授权、合作或赞助。
