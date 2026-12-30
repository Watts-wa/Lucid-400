# Lucid 400

开源胶片模拟相机。从手机传感器的 RAW 数据出发，在至少 16-bit 浮点的线性光空间里完成显影，输出 JPEG 成片，并可同时保存原始 DNG。

<img src="docs/screenshots/main.png" width="320" alt="Lucid 400 主界面">

| 项目 | 内容 |
| --- | --- |
| 版本 | 1.2.4（versionCode 7） |
| 平台 | Android 10+（minSdk 29），compile / target SDK 37 |
| 技术栈 | Kotlin、Jetpack Compose、Camera2、MediaStore、ExifInterface |
| 许可 | GPL-3.0-or-later；Inconsolata 字体使用 SIL OFL 1.1 |

## 功能

- **RAW 成片**：支持 `RAW_SENSOR` / `RAW10` / `RAW12`，包含 packed RAW 解包和 HAL 兼容处理。设备没有可用 RAW 时进入 JPG 兼容模式，界面、成片元数据和片边标记都会注明。
- **19 款胶卷**：每款有独立的影调、色彩、颗粒、Halation 与光学参数，以及独立的透明暗盒插画。
- **保存原始 RAW (DNG)**：默认关闭，可随时在设置中开启。开启时 JPEG 与原始 DNG 同时保存；关闭后仍用 RAW 完成显影，只保存 JPEG。DNG 不加水印。
- **专业模式**：在设置页最顶部开启。取景器下方显示曝光补偿、快门与 ISO 三个半透明按钮，其中曝光补偿是圆形按钮，自动时显示小太阳、右下角光线换成小 `A`；调节后按钮中间只显示数值（如 `+3`、`-3`）。点按按钮后上方弹出滑轨或刻度拨盘；打开一个面板时点另一个参数按钮会直接切换。曝光补偿用灰色滑轨和白色滑块调整；快门与 ISO 使用横向刻度拨盘，刻度跟随手指滑动，左侧 `Auto` 可回到自动，档位到头后不能继续拉。`Auto` 按钮已缩小并靠左，滑块与拨盘在面板内居中。EV 范围、ISO 与快门档位均来自当前镜头的 Camera2 能力；快门和 ISO 手动控制需要 `MANUAL_SENSOR`。固定 ISO 开启时 ISO 锁定，不能手动调节。
- **固定 ISO**：把传感器灵敏度锁定到当前胶卷的标称 ISO。未开启专业模式时仅通过快门时间调整曝光；专业模式中可手动选择快门。超出镜头 ISO 范围时取最接近的值并提示；镜头不支持手动控制时也会明确提示。
- **点按对焦**：默认关闭。开启后连续自动对焦照常工作；点按取景画面可选择对焦位置并显示短暂的对焦框，约 3 秒后自动恢复连续对焦。关闭时仅使用相机自动对焦。
- **前置镜头镜像**：设置 → 拍摄中的独立开关，仅在设备有可用前置镜头时显示。开启后，前置镜头的实时取景与成片 JPEG 左右镜像，点按对焦的位置也按镜像画面映射；保存 DNG 时通过方向标记保持一致，不重写原始 RAW 像素。后置镜头不受影响，水印仍保持正常可读，不会跟着镜像。
- **闪光灯**：镜头下方的小型开关循环切换关闭 / 自动 / 开启，默认关闭。关闭时不显示边框，选择自动或开启后才出现淡淡的框。支持硬件闪光灯与 AE 闪光模式的镜头会通过 Camera2 的预闪光测光序列控制闪光；固定 ISO 或手动曝光开启时不可用，不支持闪光灯的镜头会禁用开关。
- **焦段与裁切**：右下角直接显示当前 35 mm 等效焦段，不再使用镜头图标；弹窗按焦段列出原生镜头。原生镜头仍只列出支持 RAW 且 RAW 分辨率不低于 800 万像素的镜头，同焦距的重复条目会合并，冷启动默认主摄。设置中开启「允许降低画质换取更多焦段」后，以主摄加入 35mm、50mm 裁切；存在 70–90mm 长焦且没有原生 100mm 时加入 100mm。原生已有相同焦段时不重复显示。裁切同时作用于取景画面与成片 JPEG，分辨率相应降低；保存的 DNG 仍是未经裁切的完整传感器画面。
- **方向**：界面始终竖屏，手机横拍、竖拍会按物理朝向保存为正确方向，JPEG 与 DNG 一致。
- **实时预览**：约 1280×960 级 4:3，使用带轻量色彩矩阵的 YUV 画面；最终成片不取自预览位图。
- **异步暗房**：按下快门并完成这一张的捕获后即可继续取景，显影与保存在后台串行进行。最多 4 张：1 张冲洗中，3 张等待；满员时提示「暗房已满 · 等待出片」。
- **相册**：总览页「已冲洗」不再使用包围整块照片的卡片外框。照片统一以 260 dp 高、原始宽高比铺开，直接描边并加小圆角，不添加黑色 letterbox 底；第一张与下方信息卡片的左边界完全对齐（两者统一使用 16 dp 页面边距），左侧在该边界裁切，右侧不设卡片限制、可一直排到屏幕外。横向滑动会吸附归位，下方信息卡片上边为直角、底部保留圆角，并显示当前照片的胶卷信息；点击照片进入底片册，右侧「胶片集」进入全部照片列表。底片册参数改为无背景显示，右侧不再重复显示实际拍摄 ISO 与快门，只保留暗盒、胶片名、片型/标称 ISO、RAW/DNG 行和底部按钮；收藏与删除按钮仍为半透明圆形，删除前会确认。胶片集保持两列卡片版式，只把缩略图放大裁切到填满原照片框；可进入选择模式多选删除。总览、底片册和胶片集显示期间会定时重新读取 MediaStore，在系统相册中删除的照片会自动消失。底片册仍支持缩放、双击还原、放大后拖动和单击隐藏全部界面。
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
 ├─ 可选：DngCreator 归档原始 DNG（使用最终物理方向与前置镜像方向标记）
 ├─ 线性化：黑/白电平、镜头阴影、Bayer 域白平衡、坏点校正
 ├─ Malvar-He-Cutler 5×5 去马赛克
 ├─ CCM 与曝光归一化（保留大于 1 的浮点高光）
 ├─ 光学：色差、暗角、四角柔化、Halation、曝光闪烁（可选）
 ├─ 胶片 H&D 曲线（趾部、斜率、肩部、扫描密度范围、曝光偏置）
 ├─ 密度域颗粒
 ├─ 扫描/显示映射（去 Dmin、scanGamma、blackLift、sRGB）
 ├─ 色彩响应，或黑白 B&W Mix 与分区色调
 ├─ 物理缺陷：灰尘、划痕（可选）
 └─ 数字焦段裁切（可选）、画幅裁切、物理方向旋转、片门抖动（可选）、前置镜像（可选）、水印、JPEG
```

**RAW 校正**：优先使用逐帧动态黑电平，静态 pattern 与传感器白电平作为兜底；在 Bayer 域应用白平衡增益；按 `COLOR_CORRECTION_TRANSFORM` 做 3×3 色彩矩阵。镜头阴影、热像素图、噪声模型、曝光时间与 ISO 都从 `CaptureResult` 读取，缺失的项目使用估计值并在成片元数据中注明。

**胶片模型**：每款胶卷单独定义 H&D 曲线；颗粒在光密度域生成，使用可平铺值噪声晶格、多倍频与随密度变化的强度，彩色卷混合 RGB 相关场与独立场；Halation 只取高光并经过亮度梯度与边缘加权，以暖色额外曝光叠加，再做 H&D 映射；黑白卷通过 B&W Mix 重建近似全色响应。灰尘、划痕和曝光闪烁可独立关闭。

**兼容模式**：没有可用 RAW 时使用 JPG 兼容模式，主界面会持续显示横幅，成片元数据记录 `JPG_FALLBACK`，片边也会标明。它不会生成 DNG。

## 界面

| 胶卷库 | 焦段切换 |
| --- | --- |
| ![胶卷库](docs/screenshots/film-picker.png) | ![焦段切换](docs/screenshots/lens-picker.png) |

| 相册总览 | 胶片集 |
| --- | --- |
| ![相册总览](docs/screenshots/album.png) | ![胶片集](docs/screenshots/film-collection.png) |

| 底片册 | 底片册全屏（单击隐藏界面） |
| --- | --- |
| ![底片册](docs/screenshots/gallery.png) | ![底片册全屏](docs/screenshots/gallery-fullscreen.png) |

| 专业模式 | 曝光补偿滑轨 |
| --- | --- |
| ![专业模式](docs/screenshots/pro-mode.png) | ![曝光补偿滑轨](docs/screenshots/pro-ev.png) |

| 快门 / ISO 刻度拨盘 | 本次更新 |
| --- | --- |
| ![快门刻度拨盘](docs/screenshots/pro-dial.png) | ![本次更新](docs/screenshots/whats-new.png) |

| 胶片集多选 | 设置 |
| --- | --- |
| ![胶片集多选](docs/screenshots/film-collection-select.png) | ![设置](docs/screenshots/settings.png) |

| 物理效果 | 首次进入提示 |
| --- | --- |
| ![物理效果](docs/screenshots/effects.png) | ![首次进入提示](docs/screenshots/first-run.png) |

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
- 固定 ISO 与专业模式的手动 ISO / 快门依赖 `MANUAL_SENSOR`。普通固定 ISO 通过预览亮度闭环控制快门，最长曝光 100 ms；专业模式中手动项按设备曝光范围调节，另一项自动时由预览亮度闭环控制。
- 专业模式最多只能使用当前镜头支持的范围：ISO、曝光时间、AE 补偿范围来自 Camera2 能力；不支持的镜头只保留曝光补偿。
- 点按对焦依赖 Camera2 的 AF 区域能力；不支持时仍可使用连续自动对焦。
- 前置镜头镜像仅在应用列出可用前置镜头时提供开关，只影响前置镜头；前置镜头不可用时设置项会自动隐藏。DNG 的镜像只写入方向标记，像素数据保持原始传感器内容。
- 闪光灯依赖设备的硬件 LED、自动 / 强制闪光 AE 模式与预闪光测光序列；固定 ISO 或手动曝光开启时闪光灯不可用。闪光不可用或预闪光测光超时的照片会退回无闪光曝光。
- 原生镜头切换要求 Camera2 上报原生镜头且支持 RAW、分辨率不低于 800 万像素；不同厂商的镜头命名与上报方式可能不同。裁切焦段不增加真实光学信息，只会降低成片分辨率；DNG 不会被裁切。
- 预览是 YUV 近似画面；暗房队列保存在内存中，强行结束进程会丢失尚未冲洗的照片。
- 胶卷效果为风格化模拟，不是任何厂商的官方 LUT，也不是物理级光谱还原。
- 水印只写入 JPEG；原始 DNG 不带水印。

## 开源与文档

- 许可证：[GPL-3.0-or-later](LICENSE)。Inconsolata 字体为 SIL OFL 1.1，见 [docs/licenses/Inconsolata-OFL.txt](docs/licenses/Inconsolata-OFL.txt)。
- 胶卷参数与研究资料：[docs/FILM_RESEARCH.md](docs/FILM_RESEARCH.md)
- 版本说明：[docs/RELEASE_NOTES_1.2.4.md](docs/RELEASE_NOTES_1.2.4.md)
- 更新记录：[CHANGELOG.md](CHANGELOG.md)

Lucid 400 是独立开源项目，与任何胶卷厂商无关联，未获授权、合作或赞助。
