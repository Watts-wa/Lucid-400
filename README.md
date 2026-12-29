# Lucid 400

> 一台开源的胶片模拟相机：不从滤镜出发，而是把传感器最原始的线性光数据，送进一条接近物理成像顺序的胶片显影管线。
>
> **Lucid 400 是独立开源项目，与 Kodak、Fujifilm、Ilford、CineStill、Lomography、乐凯等任何胶卷厂商都没有关联，未获授权、合作、赞助或认可。**

![Lucid 400 主界面](docs/screenshots/main.png)

| 项目 | 内容 |
| --- | --- |
| 版本 | 1.2.2（versionCode 5；预设目录 1.0.0） |
| 作者 | Watts |
| 平台 | Android 10+（minSdk 29），compile/target SDK 37；面向 OPPO Find X9 / Android 16 设计，并做通用 Camera2 能力检测 |
| 语言与框架 | Kotlin 2.2、Jetpack Compose（Material 3）、Camera2、MediaStore、ExifInterface |
| 许可证 | GNU General Public License v3.0 or later（见 [LICENSE](LICENSE)）；字体 Inconsolata 为 SIL OFL 1.1 |
| 胶卷 | 19 款，数据驱动、带版本号的可复现预设，每款有独立手绘胶卷罐 |
| 主路径 | Camera2 RAW_SENSOR / RAW10 / RAW12 → 16-bit float 线性光显影；可选 DngCreator 归档原始 DNG（默认开启） |
| 降级路径 | 明确的「JPG 兼容模式」，主界面横幅、状态标签、成片元数据与片边标记同时标注 |

---

## 1. 1.2.2 的界面与功能

- **异步暗房队列（冲洗不占拍照）**：按下快门后，相机只等待这一张的 RAW/JPG 捕获完成便立刻恢复取景；显影、保存和缩略图生成进入后台串行暗房队列，由「1 张正在冲洗 + 最多 3 张等待」组成（共 4 张）。冲洗期间不再黑屏、不再弹进度遮罩、不再禁用快门；只有队列满 4 张时快门才暂时不可用，取景器底部读数会显示「暗房已满 · 等待出片」。在应用进程存活期间，进入相册、设置或返回取景器都不会中断正在进行的冲洗。
- **主界面布局**：标题固定在左上 `Lucid-400`；右侧是换卷按钮；右上只显示无边框的管线状态文字。底部从左到右是相册、金属快门、侧视镜头图标三个居中的纯图标控件。取景器左下角不再显示「预览近似」标签，底部读数把空间留给胶卷/ISO、画幅与暗房队列。
- **首次进入提示**：安装 1.2.2 后第一次进入取景器（授予相机权限后）会显示一次「第一次使用」提示：长按左上角的 `Lucid-400` 可进入设置，并附独立开源项目、非官方胶片模拟与 RAW/DNG 能力依赖设备的免责声明。点击「知道了，开始拍摄」后写入已读标记，此后不再弹出（清除应用数据后会重新显示）。
- **标题字体**：主界面标志与「关于相机」中的 `Lucid-400` 使用等宽字体。**Consolas 是微软专有字体，不能随 GPL 开源应用再分发**，因此工程内使用开源的、Consolas 风格等宽字体 **Inconsolata（SIL OFL 1.1）**；成片水印与胶片边框文字同样使用它。字体与许可证在 `res/font/` 与 [docs/licenses/Inconsolata-OFL.txt](docs/licenses/Inconsolata-OFL.txt)。
- **固定取景框**：去掉了拍照完成后的「冲洗成功」提示；警告/错误提示与 JPG 降级横幅改为取景区域内的浮层，不参与布局，所以取景框和底部控件不会上下跳动。
- **立体胶卷罐图标**：不再只是一个调色块。19 款胶卷各有独立设计的罐身、金属/塑料上下盖、轴芯、带齿孔的片头、标签色块、文字排版与专属小图案（Portra 的双色线、Ektar 的彩色短线、Superia 的彩环、Pro 400H 的粉绿斜块、Velvia 金边、CineStill 印章框、Lomo 的紫青斜纹、乐凯的菱形印记等）。配色与布局参考了公开零售包装与实拍图，但**全部由本工程用 Canvas 手绘，没有复制官方 Logo、字体或包装图**。
- **简洁金属快门**：重做为简洁的同心金属按键，去掉了宝石中心、夸张高光与滚花圈；保留细腻的车削纹理、同心台阶和阳极氧化金属色（银/红/黄/橙）。**手指按下的瞬间就触发快门与快门声**（不再等抬手）。
- **告别过片与等待**：已删除过片扳手、待过片黑屏和设置项。拍完一张后取景框立刻恢复；显影不再占用相机，而是排进后台暗房队列。
- **告别裂像圆**：已删除取景框中央的裂像辅助图案及设置项。
- **原生镜头切换**：右下角的侧视镜头图标会在图标上方弹出一个小窗，点空白处或返回键即可关闭。只列出满足 **RAW 且 RAW 分辨率不低于 800 万像素** 的原生镜头，不合格的直接不显示；每项只显示名称（超广角 / 主摄 / 长焦）与 35 mm 等效焦段，不再塞入光圈、RAW 规格和 ISO 范围。
  - 镜头名称按 `SENSOR_INFO_PHYSICAL_SIZE` 推算的 35 mm 等效视场角分类，主摄固定为最接近 24 mm 的一颗，不再依赖列表下标。
  - 同一焦距的主摄/逻辑摄像头/物理别名会先去重，并保留能力更强的一份；修复 ColorOS 上报多颗 6.1 mm 镜头时，把重复主摄误标成多个「长焦」的问题。
  - **冷启动默认使用主摄**；同一进程内手动切换后，从后台返回应用时仍保留当前镜头，但不再把上次选择写入磁盘。
- **固定 ISO**：设置 → 拍摄 → 「固定 ISO」开关。开启后相机会关闭自动 ISO，把 `SENSOR_SENSITIVITY` 锁定到当前胶卷的标称 ISO，并根据预览亮度**仅通过 `SENSOR_EXPOSURE_TIME`（快门时间）**自动调整曝光。切换胶卷时会重新对齐。
  - 若胶卷 ISO 超出当前镜头传感器范围（例如 Velvia 50 在最低 ISO 100 的镜头），会取最接近的可比值并在界面提示。
  - 固定 ISO 依赖 Camera2 `MANUAL_SENSOR` 能力。镜头不支持时会明确提示「固定 ISO 未生效，保持自动曝光」，底部读数也不会再显示「固定」。
  - 固定 ISO 下预览与成片使用同一个手动曝光时间（最长 100 ms，以保持取景可用）；成片 EXIF 的 ISO 与快门时间来自实际 CaptureResult。
- **可选保存原始 RAW (DNG)**：设置 → 拍摄 → 「保存原始 RAW (DNG)」，**默认开启**。开启时，每张 RAW 成片都会同时在 `Pictures/Lucid400/DNG/` 留下原始 DNG；关闭后仍用 RAW 完成胶片显影，但只保存 JPEG 成片，不写 DNG。JPG 兼容模式本来就没有 RAW，因此不会生成 DNG。
- **按手机物理方向记录横竖**：软件界面**始终锁定竖屏，不随传感器旋转**（Manifest 固定 `portrait`）。加速度计以去抖方式识别手机是竖持、横持（左/右）还是倒置，成片（以及开启保存时的 DNG）使用 `sensorOrientation ± deviceRotation` 的 Camera2 标准变换保存为正确方向；不会触发 Activity 重建或界面旋转。
- **相册缩放**：内置相册支持**双指捏合缩放**（1×–4×）、**双击放大 / 双击还原**（2.25×，以点击位置为中心），放大后可单指拖动查看；未放大时单指左右滑动仍然切换照片，底部信息面板不随图片缩放。
- **只在长边的胶片边框**：齿孔和全部片边文字统一排在两条**长边**上——横幅成片在上、下长边，竖幅成片沿左、右长边旋转排字；短边只保留细黑边。片边仍包含 `LUCID 400`、胶卷名与 ISO、日期、帧号和管线标记，文字使用 Inconsolata。
- **可选的水印文字颜色**：设置 → 拍摄 → 「水印文字颜色」提供**白色**与**橙色**二选一。该颜色作用于 Lucid 签名、签名 + 日期和胶片边框的片边文字；DNG 原始文件不加水印。「纯日期」是独立的胶片日期戳样式，固定使用橙红发光色。
- **签名名字输入**：选择「Lucid 签名」或「签名 + 日期」后，设置页出现「签名名字」输入项。默认是 `LUCID 400`，最多 24 个字符，留空会回退到 `LUCID 400`；只有用户自己改动后，成片才会出现相应的名字。**开发者姓名不会自动写进照片。**
- **纯日期水印**：新增「纯日期」样式，右下角显示 `'26 12 29` 这类 2 位年 + 月 + 日的胶片日期戳；字芯为暖橙色，外沿有两级橙红发光，模拟旧胶片相机的石英日期背。
- **相册总览页**：底部相册按钮先打开标题为「相册」的页面，分为「已冲洗」和「冲洗中」两个板块。「已冲洗」显示最新一张成片的缩略图，点击后进入原来的底片册；「冲洗中」显示正在冲洗照片的缩略图、胶卷名、实时阶段、进度条和百分比，卡片不响应点击；有等待任务时，卡片下方会显示排队张数。完成冲洗的照片会自动出现在「已冲洗」。
- **设置页对齐**：所有设置值/箭头与开关统一进入固定 96 dp 的右侧槽位；分区标题与卡片内图标左边缘对齐；设备信息的标签、值与说明列采用固定起始位置。行内不再混用带缩放的开关布局。
- **更清晰的预览**：预览分辨率为 1280×960 级 4:3（按设备可用尺寸取最接近的 4:3 大小），便于取景时判断是否对上焦；YUV 解码仍使用整数 BT.601、一次 `setPixels`、复用像素数组，**预览帧的收集下沉到取景图子组件**。取景器只负责显示，成片仍走 RAW 管线。
- **底片册**：相册总览中点击最新成片后进入的原有查看界面。纯黑底、左右滑动，底部半透明窗左侧为对应胶卷罐与名称，右侧为曝光/管线/画幅/分辨率/预设版本，按钮跳转系统相册；仍支持双指捏合、双击放大/还原和放大后拖动。
- **设置项**：画幅比例、固定 ISO、保存原始 RAW (DNG)、快门声音、快门颜色、水印选择、水印文字颜色、签名名字（仅签名样式）、物理效果（独立子页）、设备与成像管线、关于相机。过片扳手与裂像圆的设置项已移除。
- **关于相机**：说明、显影流程、19 款胶卷、固定 ISO/原生镜头/方向/相册缩放、异步冲洗与相册总览、可选 DNG 归档、白/橙文字与纯日期戳、长边片边、Watts 开发者署名、边界声明与开源许可；标题字体同步为 Inconsolata。

## 2. 界面一览

| 主界面 | 胶卷库（新立体胶卷罐） |
| --- | --- |
| ![主界面](docs/screenshots/main.png) | ![胶卷库](docs/screenshots/film-picker.png) |

| 镜头小窗（图标上方，点空白关闭） | 相册总览（已冲洗 / 冲洗中） |
| --- | --- |
| ![镜头切换](docs/screenshots/lens-picker.png) | ![相册总览](docs/screenshots/album.png) |

| 底片册（支持双指/双击缩放） | 设置 |
| --- | --- |
| ![底片册](docs/screenshots/gallery.png) | ![设置](docs/screenshots/settings.png) |

| 物理效果 | 关于相机 |
| --- | --- |
| ![物理效果](docs/screenshots/effects.png) | ![关于](docs/screenshots/about.png) |

首次进入时的提示（只显示一次）：

![首次进入提示](docs/screenshots/first-run.png)

> 截图来自 Android 16 / API 37 模拟器（虚拟场景相机）；OPPO Find X9 真机上的固定 ISO、镜头切换与横竖拍表现仍需按第 7 节在实机确认。

> 成片样张（Portra 400）：[纯日期戳](docs/samples/portra400-date-stamp.jpg) · [橙色片边字竖幅 960×1280](docs/samples/portra400-film-border-portrait.jpg) · [橙色片边字横幅 1280×960](docs/samples/portra400-film-border-landscape.jpg)。纯日期样张没有写入任何个人名字；横幅样张中的虚拟场景横倒是模拟器测试转屏时没有同步旋转虚拟场景所致，成片像素方向与界面方向记录均已验证。

---

## 3. 显影管线

```
Camera2 原生后置/切换后的镜头
 ├─ RAW_SENSOR（16-bit 容器）/ RAW10 / RAW12（含 HAL 将 packed RAW10 塞入 RAW_SENSOR 的兼容处理）
 ├─ 可选：DngCreator 原始 DNG 归档（设置默认开启；方向标签使用含物理朝向的最终旋转）
 ├─ 线性化（float）：逐帧动态黑电平/静态黑电平、白电平（含 16-bit 容器放大补偿）、镜头阴影双线性增益、Bayer 域白平衡
 ├─ 坏点校正（STATISTICS_HOT_PIXEL_MAP，active array → RAW 流映射）
 ├─ Malvar-He-Cutler 5×5 去马赛克（RGGB/GRBG/GBRG/BGGR）
 ├─ CCM（COLOR_CORRECTION_TRANSFORM）、曝光归一化（对数平均亮度归 18% 中灰，保留 >1 浮点高光）
 ├─ 光学：色差 → 暗角 → 四角柔化 → 边缘加权暖色额外曝光的 Halation → 可选曝光闪烁
 ├─ 胶片 H&D 曲线（趾部 / 斜率 / 肩部 / 扫描密度范围 / 曝光偏置）
 ├─ 密度域颗粒（多倍频值噪声晶格、信号依赖、RGB 相关/独立场、曝光区权重）
 ├─ 扫描/打印/显示映射（去 Dmin、scanGamma、blackLift、sRGB）
 ├─ 色彩响应（饱和度层级/分色 + 阴影/中间调/高光色偏）或黑白 B&W Mix + 分区色调
 ├─ 可选缺陷：灰尘、划痕
 ├─ 裁切 → 物理方向旋转 → 过扫描片门抖动（可选）→ 水印（片边仅在长边）→ JPEG 94
```

### 3.1 原始信息读取范围

| 要求 | v1.2.2 的做法 |
| --- | --- |
| RAW_SENSOR / RAW10 / RAW12 / DNG | Camera2 RAW 流；解包 packed RAW10/12 与 RAW_SENSOR 内 packed 负载；「保存原始 RAW (DNG)」开启时用 DngCreator 归档原始 DNG |
| 曝光时间、ISO、传感器增益 | CaptureResult 读取并写入报告与 EXIF 曝光行；模拟增益给 ISO/100 估算；固定 ISO 时实际 ISO 等于锁定值（或提示后的夹取值） |
| 黑电平、白电平 | 逐帧动态黑电平优先，静态 pattern 兜底；白电平来自 SENSOR_INFO_WHITE_LEVEL，并处理 HAL 16-bit 放大 |
| 白平衡增益 | Bayer 域应用；保存 DNG 时也写入其元数据；缺失时灰世界估计并注明 |
| CCM | 行主序 3×3；缺失时恒等并注明 |
| 镜头阴影 | 复制镜头阴影增益网格（RGGB，G_even/G_odd 按行）并在线性化阶段应用 |
| 坏点 | 热像素图映射、同色 ±2 邻域插值修正、报告修正数量 |
| 噪声模型 | 读取 SENSOR_NOISE_PROFILE 并写入报告；胶片颗粒按预设建模，不直接套用传感器噪声 |
| 动态范围与高光余量 | 报告高光余量 stops、RAW 饱和比例，保留线性浮点高光，由 H&D 肩部压缩 |
| 多帧 RAW 包围 / 融合 | **v1.2.2 未实现**（仍是单帧 RAW 显影，没有多帧包围、对齐或融合）；见第 8 节 |
| 设备能力检测 | 原生摄像头列表、RAW 能力、RAW 格式/分辨率、传感器位深、CFA、硬件级别、ISO 范围、手动传感器能力、MANDATORY 预览/捕获尺寸 |

### 3.2 为什么不是「滤镜 + 高斯噪声」

- **影调**：每款胶卷有独立 H&D 曲线参数，不是统一对比度或单个 LUT。
- **颗粒**：在光密度域合成，512×512 可平铺值噪声晶格 + 双线性插值 + 粗粒/团簇倍频；强度随局部密度与胶卷 ISO 变化；彩色卷是共同场 + 各层独立场的相关混合，黑白卷只用共同场。没有对最终像素叠独立高斯白噪声。
- **Halation**：只取高光，经亮度梯度/边缘加权，宽域散射后作为暖色（R≫G>B）额外曝光进入胶片曝光阶段，再经 H&D 曲线；不是对成片做 Bloom 或高光模糊。CineStill 800T 最强。
- **黑白卷**：用 B&W Mix 加权 R/G/B 重建近似全色响应，不用简单去饱和。
- **JPG 兼容模式**：只有 Camera2 无可用 RAW 时进入；主界面浮层横幅、顶部无框状态文字、EXIF pipeline 字段与边框 `JPG COMPAT` 同时标注。
- **预览**：1280×960 级高分辨率 4:3 YUV 预览，并移除了「预览近似」常驻标签；成片仍然从不从预览位图生成。

---

## 4. 19 款胶卷预设

全部在 [`FilmCatalog.kt`](app/src/main/java/com/example/lucid400/model/FilmCatalog.kt)，数据驱动、带版本号 `1.0.0`。每款包含影调、色彩矩阵/饱和度/分区色调、B&W Mix、颗粒、Halation、镜头/光学与缺陷倾向、风格描述、颜色敏感性、来源与模拟目标。逐款数值与出处见 [docs/FILM_RESEARCH.md](docs/FILM_RESEARCH.md)。

Portra 400、Gold 200、Ektar 100、UltraMax 400 / 全能 400、Superia X-Tra 400、Pro 400H、Velvia 50、Provia 100F、Ektachrome E100、Tri-X 400、HP5 Plus 400、Acros 100 II、CineStill 800T、Delta 100、LomoChrome Purple、乐凯 C400、乐凯 C200、乐凯 SHD 100、乐凯 SHD 400。

---

## 5. 权限、存储与元数据

- 仅申请 `android.permission.CAMERA`。没有网络权限、没有遥测/账号/云同步。
- 成片写入 `Pictures/Lucid400/`；「保存原始 RAW (DNG)」开启时，DNG 写入 `Pictures/Lucid400/DNG/`（MediaStore，无需存储权限）。关闭后只新增 JPEG，不新增 DNG。
- 底部相册按钮先进入「相册」总览页，再点击「已冲洗」中的最新成片进入底片册；底片册只展示本软件命名的 JPEG，左右滑动切换。DNG 在记录元数据中保留 URI。
- 元数据写入 SharedPreferences 与 JPEG EXIF `ImageDescription`（非 ASCII 字符转义），包含版本、胶卷、管线、镜头、曝光、处理时长、颗粒/Halation/缺陷开关、亮度统计、噪声模型、警告与备注。
- 新版本更新应用时保留既有照片与设置；删除的「过片扳手 / 裂像圆」旧偏好键会被忽略。

---

## 6. 工程结构

```
app/src/main/
├─ java/com/example/lucid400/
│  ├─ MainActivity.kt / LucidApp.kt / LucidViewModel.kt   路由、生命周期、异步暗房队列、固定 ISO、镜头切换、方向
│  ├─ model/FilmStock.kt, FilmCatalog.kt, Settings.kt
│  ├─ camera/
│  │  ├─ CameraDetector.kt           原生镜头枚举、RAW 能力、手动传感器、1280×960 预览目标、8MP 切换门槛
│  │  ├─ LensCatalog.kt              纯 Kotlin：同焦距别名去重、35mm 等效焦段分类、主摄选择
│  │  ├─ CameraController.kt         Camera2 预览/RAW 捕获、固定 ISO 手动快门、请求头
│  │  ├─ DeviceOrientationTracker.kt 加速度计物理方向（0/90/180/270，去抖）
│  │  ├─ PreviewDecoder.kt           高分辨率 YUV→Bitmap、平均亮度、复用数组
│  │  ├─ RawFrameDecoder.kt          RAW_SENSOR / packed RAW10 / RAW12
│  │  └─ CameraModels.kt             能力、镜头选项、捕获载荷
│  ├─ film/FilmMath.kt, FilmEffects.kt, FilmDevelopPipeline.kt, PipelineModels.kt, SrgbLut.kt
│  ├─ data/MediaRepository.kt, PhotoRecord.kt
│  ├─ audio/ShutterSound.kt          本地合成的快门机械声（按下即播）
│  └─ ui/
│     ├─ theme/                      配色、版式、Inconsolata 字体族、OFL
│     ├─ components/
│     │  ├─ FilmCanister.kt + FilmPackDesign.kt   19 款手绘立体胶卷罐
│     │  ├─ CameraControls.kt                     金属快门（按下触发）、侧视镜头、相册按钮
│     │  ├─ FilmPickerDialog.kt                   两行滑动胶卷库与详情
│     │  └─ LensQuickPicker.kt                    图标上方的小镜头窗（只显示名称与等效焦段）
│     └─ screens/CameraScreen.kt, AlbumOverviewScreen.kt, GalleryScreen.kt, SettingsScreen.kt（设置/物理效果/关于）
└─ res/font/inconsolata_regular.ttf, inconsolata_bold.ttf
```

单元测试（纯 JVM）：`app/src/test/java/com/example/lucid400/`，共 17 个测试，覆盖预设完整性/物理区间/黑白 Mix/颗粒与 Halation/去马赛克平场/扫描映射/物理方向旋转/胶卷罐设计唯一性/白橙水印颜色写入显影选项/镜头同焦距别名去重与等效焦段命名。

---

## 7. 构建、安装与验收

要求：JDK 21+（Android Studio 自带 JBR 即可）、Android SDK 37、Build-Tools 36；Gradle 9.6 由 wrapper 提供。

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell am start -n com.example.lucid400/.MainActivity
```

也可用 Android Studio 打开工程根目录直接运行。

正式签名与 GitHub 发布见 [docs/SIGNING.md](docs/SIGNING.md)、[docs/GITHUB_RELEASE.md](docs/GITHUB_RELEASE.md)；`keystore.properties` 缺失时 release 产物为未签名的 `app-release-unsigned.apk`，配置后为已签名的 `app-release.apk`。

### Debug 验收开关（release 构建忽略）

```powershell
# 强制 JPG 兼容路径（验证横幅、无 DNG、pipeline=JPG_FALLBACK）
adb shell settings put global lucid_force_jpeg 1
# 放宽镜头切换的 RAW 像素门槛到 1MP：仅用于让低分辨率模拟器摄像头也能测试成功切换与固定 ISO
adb shell settings put global lucid_relax_lens 1
# 验收后全部复位并重启应用
adb shell settings put global lucid_force_jpeg 0
adb shell settings put global lucid_relax_lens 0
adb shell am force-stop com.example.lucid400
```

### OPPO Find X9 真机验收清单

1. 允许相机权限，确认首次弹出「第一次使用」提示，长按 `Lucid-400` 设置说明与免责声明完整显示；点击「知道了，开始拍摄」后，冷启动不应再次弹出。随后确认顶部出现无边框的 `RAW · 16F` 状态；旧版截图（OPPO PLJ110）已显示真机报告 `RAW_SENSOR 4096×3072`、LEVEL_3、ISO 100–19200、DNG 可用。
2. 设置 → 设备与成像管线：确认预览约 1280×960（或设备最接近的 4:3 尺寸）、当前镜头为后置主摄、DNG 可用。
3. 保持「保存原始 RAW (DNG)」开启拍一张高光丰富样张：确认 `Pictures/Lucid400/` 下 JPEG 与 `Pictures/Lucid400/DNG/` 下 DNG 同时生成；用相册或 EXIF 读取 `pipeline=RAW_DNG`、镜头阴影/白平衡/CCM 是否 applied、`dngSaved=true`。随后关闭该开关再拍一张：应只新增 JPEG，不新增 DNG，元数据中 `dngSaved=false`。
4. 打开设置 → 固定 ISO：确认无「不支持手动曝光」提示；回到取景器底部读数出现「固定」；拍一张后检查相册面板或 EXIF 的 ISO 是否与当前胶卷标称值一致（Velvia 50 在 ISO 100 起跳的镜头上应提示并取 100），同时快门时间随光线变化。
5. 打开右下角侧视镜头图标：确认小窗出现在图标上方，只列出达标的原生镜头（主摄/超广角/长焦/前置），每项只有名称与 35 mm 等效焦段；同规格的主摄不得重复出现。点空白处应关闭。切到超广角或长焦后拍照，再完全关闭并重启，应默认回到主摄；同一次运行中从后台返回则保留当前镜头。
6. 固定竖屏界面下，把手机横过来拍一张、竖回来拍一张：成片/相册中横竖方向应正确，应用本身不得旋转或重建。
7. 相册总览与底片册：点底部相册，确认「已冲洗 / 冲洗中」两个板块；点击最新成片能进入底片册并返回总览；在底片册中测试双指捏合、双击放大/还原、放大后拖动和左右滑动切换。
8. 异步暗房：连续快速按下快门拍 3 张，确认每次拍完取景框立刻恢复、相机仍可继续拍；打开相册总览应能看到 1 张正在冲洗、其余排队，进度与阶段实时更新；正在冲洗的卡片点击无反应，完成一张后「已冲洗」和排队张数自动更新。队列满 4 张时快门应暂时禁用，底部读数提示「暗房已满 · 等待出片」。
9. 换卷 → 确认 19 款立体胶卷罐、描述与确定换卷；拍照后不再出现任何「冲洗成功」提示，取景框位置全程固定；快门在按下的瞬间发声并拍摄。
10. 水印：设置中先选「胶片边框」，再分别在「水印文字颜色」选白色和橙色；手机竖持与横持各拍一张，确认横幅只有上/下两条长边有片边字和齿孔，竖幅只有左/右两条长边有片边字和齿孔，短边只有细黑边；切换 Inconsolata 字体和字号观感是否正常。
11. 水印：切到「Lucid 签名」或「签名 + 日期」，确认出现「签名名字」输入项；默认 `LUCID 400` 时成片不得包含 Watts，手动输入一个测试名字后成片只显示该名字，留空则回退 `LUCID 400`。
12. 水印：切到「纯日期」拍一张，右下角应为类似 `'26 12 29` 的橙红发光日期戳；它不显示签名名字，也不受白色/橙色文字选项影响。

---

## 8. 验证记录与已知限制

本机环境：Windows 11、Android Studio JBR 25、Android SDK 37、AVD `Medium_Phone_API_37.0`（Android 16，1080×2400，420 dpi，虚拟场景相机）。

**已通过**
- `:app:testDebugUnitTest`：17/17 通过；`:app:assembleDebug`、`:app:assembleRelease`（R8 + lintVitalRelease）通过；使用临时 RSA 密钥验证了可选的 release 签名路径和 `apksigner verify`（测试密钥随后删除）。
- 模拟器 RAW_SENSOR 1280×960、10-bit、RGGB、LIMITED；JPEG + DNG 实际生成，DNG TIFF 小端头 `49 49 2A 00`；JPG 兼容路径（QA 开关）实际验证 `pipeline=JPG_FALLBACK` 且不产生 DNG。
- 可选 DNG 归档：在模拟器 RAW 路径下从 JPG 4、DNG 4 开始：关闭「保存原始 RAW (DNG)」拍一张 → JPG 5、DNG 仍为 4，成片 EXIF `dngSaved=false`；再开启拍一张 → JPG 6、DNG 5，EXIF `dngSaved=true`；关闭期间没有留下 DNG 临时文件。
- 首次进入提示：`pm clear` 清空应用数据并授予相机权限后启动，取景器上方弹出「第一次使用」提示，包含长按 `Lucid-400` 进入设置的说明、独立项目非官方模拟的免责声明与「知道了，开始拍摄」按钮，排版完整无遮挡；点击后 SharedPreferences 写入 `onboarding_seen=true`。随后 `am force-stop` 再冷启动，提示不再出现，直接进入取景器。截图见 [docs/screenshots/first-run.png](docs/screenshots/first-run.png)。
- 1.2.2 界面：新侧视镜头、图标上方的镜头小窗、去掉「预览近似」浮标的取景器、签名名字输入、纯日期日期戳、关于页 Watts 署名、首次进入提示；主界面、镜头小窗、设置、关于与首次进入提示截图均已更新为 1.2.2。
- 镜头识别：继续使用 `lucid_relax_lens=1` 的 debug 验收时，模拟器可切换主摄/前置；小窗显示「主摄 · 14mm」「前置 · 27mm」（模拟器镜头参数），只显示合格镜头。用 `lucid_relax_lens=0` 验证镜头按钮 `enabled=false`；真机重复主摄场景由纯 JVM 用例 `LensCatalogTest` 覆盖（同一 6.1mm 的三个条目合并成一个主摄，不再标成长焦）。
- 默认主摄：切到前置后完全停止并重启应用，5 秒后取景画面与镜头信息回到后置主摄（旧的 `lens_id` 偏好即使仍在 SharedPreferences 中也不再生效）；同一次运行内从后台返回仍保留手动选择。
- 固定 ISO：在支持 `MANUAL_SENSOR` 的前置镜头上验证通过；成片 EXIF 为 `ISO 400 · 1/3470s`（Portra 400），与自动 ISO 的 `ISO 200 · 1/100s` 明显区别。**模拟器后置镜头本身不支持 MANUAL_SENSOR，因此会如实显示「固定 ISO 未生效」，这不是代码路径失败。**
- 方向：模拟器加速度计切到横持后，成片由 960×1280 变为 1280×960（横构图）；界面截图仍为竖屏，未旋转。
- 相册总览与导航：正常取景状态下能打开总览页；最新已冲洗卡片点击后进入底片册，返回后回到总览，再返回相机。总览页的「冲洗中」卡片节点树中 `clickable=false`，点击不切换页面；有任务时显示缩略图、实时阶段、进度条、百分比与排队张数。
- 异步暗房队列：模拟器连续快速拍摄 3 张，得到「1 张已冲洗 + 1 张冲洗中 + 1 张排队」；相机在后续拍摄期间始终有实时预览，底部读数显示「冲洗中 47%」等进度，没有全屏遮挡或禁用快门。第一张完成、第二张进行中的瞬间抓拍到总览页 `59%` 和「另排队 1 张」，随后 3 张全部自动完成并出现在「已冲洗」。
- 满队列边界：临时用 debug 放宽开关切到前置 1920×1440 摄像头并连续按快门 4 张，底部读数实际显示「暗房已满 · 等待出片」，快门按钮变暗不可用；随后再按一次没有新增成片。冲洗结束后目录中恰好新增 4 张 JPEG，说明满队列时多余的按下被安全忽略。验收后已把 `lucid_relax_lens` 复位为 `0` 并切回后置镜头。
- 相册：双击放大/还原已验证；放大后仍能左右滑动切换（重置缩放后）；未放大时的滑动切换与底部面板正常。
- 预览：设置 → 设备与成像管线实际显示「预览 1280×960」；取景器左下角不再有「预览近似」标签，成片仍为独立的 RAW 显影输出。
- 水印颜色与片边：在设置中把「水印文字颜色」切到橙色并持久化，成片片边文字实际为橙色；竖幅（960×1280）只有左、右长边有旋转排布的片边字和齿孔，横幅（1280×960）只有上、下长边有片边字和齿孔，短边均只保留细黑边。颜色对话框显示白色/橙色两项并默认选中白色。
- 签名名字：干净安装时 `signature_name` 默认是 `LUCID 400`；在「签名 + 日期」下打开「签名名字」输入框临时输入 Watts 后，成片显示 `Watts · PORTRA 400` 和日期，验证输入确实接入显影；验收后已清除测试数据，默认安装不会再出现 Watts。
- 纯日期：选择「纯日期」后实拍 960×1280 成片，右下角为 `'26 12 29`，数字边缘有真实橙红发光晕，不写任何名字；`signature_name` 保持默认 `LUCID 400`，水印偏好为 `DATE_STAMP`。
- 响应亮度/颜色：新版成片与 EXIF 正常；JPG 元数据中文转义正常。

**已知限制**
1. **多帧 RAW 曝光包围 / 融合仍未实现**：当前始终是单帧 RAW 显影。README 与关于页均明确说明，不宣称支持 HDR RAW。
2. **未直接连接 OPPO Find X9 跑真机测试**。用户提供的真机截图确认 OPPO PLJ110 上 Camera2 报告 RAW_SENSOR 4096×3072、LEVEL_3、ISO 100–19200，并出现过 5 个镜头条目（其中 6.1 mm 主摄重复上报）。本轮用这些规格做了去重/命名的纯 JVM 回归；实际 Find X9 上的镜头小窗与固定 ISO 仍需按第 7 节确认。ColorOS 若隐藏某些物理镜头，本软件只能列出 Camera2 实际报告的原生摄像头。
3. **固定 ISO 的范围与设备依赖**：需要 `MANUAL_SENSOR`；不支持时提示并保持自动曝光。胶卷 ISO 超出镜头范围时取最接近可用值并提示。固定 ISO 通过预览平均亮度闭环调整快门（目标 Y≈112，最长 100 ms），不是测光表级精度；极端明暗变化或室内灯光频闪下可能需要等待收敛或手动避开。
4. **镜头切换门槛**：产品逻辑为支持 RAW 且 RAW 分辨率 ≥800 万像素，不达标的镜头不再显示；因此低分辨率模拟器需要 `lucid_relax_lens=1` 才能看到镜头小窗。镜头通过 `SENSOR_INFO_PHYSICAL_SIZE` 计算 35 mm 等效焦段，再按 24 mm 主摄基准命名；不同 OEM 的多摄上报方式可能更古怪，必要时仍应看 `dumpsys media.camera` 的实际条目。
5. **相册双指捏合**手势逻辑已实现并通过编译与核心手势计算，但本机自动化只实际验证了双击缩放、放大后滑动与分页滑动；真实多指触控建议在手机上体验一次。放大范围 1×–4×。
6. **字体**：Consolas 为微软专有字体，未随开源工程分发；使用 Inconsolata 作为开源替代。若你拥有 Consolas 授权并希望换回，只需替换 `res/font` 与 `LucidFonts.kt` / `FilmDevelopPipeline` 中两个字体引用。
7. **胶卷罐插画**基于公开可检索的零售包装颜色与布局重新绘制，是风格化演绎，不是官方素材；不包含官方红色 Kodak 标志、Fujifilm 商标图形等。
8. 实时预览仍只是 YUV + 轻量矩阵近似，恢复 1280×960 级后更清晰，但解码和每帧 Bitmap 分配也更重；在较旧或发热的设备上帧率可能下降，成片不受影响。
9. 仍只有后置/前置原生镜头切换，没有手动对焦框、曝光补偿条、变焦 UI；固定 ISO 下最长曝光 100 ms 以保持取景可用。
10. 手机 RGB 光谱近似、无多帧、DNG 方向与热像素图等都属于平台差异；所有胶卷参数仍为估算模拟，不是官方 LUT 或物理级光谱还原。
11. **暗房队列只在内存中**：最多 4 张（1 张正在冲洗 + 3 张等待）。应用被系统杀进程或强行停止后，尚未完成的待冲洗帧会丢失；已经保存到 `Pictures/Lucid400/` 的成片不受影响。进入相册、底片册或设置不会中断队列，但会释放相机，返回取景器时重新打开。
12. **冲洗中缩略图是近似预览**：取自按下快门时最后一帧取景预览，并按最终方向与画幅裁切；它不包含 RAW 显影、颗粒、色彩响应或水印。成片完成后，「已冲洗」板块和底片册会替换为真实成片缩略图与文件。
13. **水印的范围**：白色/橙色作用于 JPEG 上的 Lucid 签名、签名 + 日期和胶片边框片边文字（以及签名下的细线），不会改变画面色彩；纯日期是固定橙红色发光日期戳，不受签名名字和文字颜色选项影响。DNG 是不带边框和文字的原始归档。方形画幅没有唯一长边，当前按横幅处理，片边排在上、下两边。
14. **开发者署名不进照片**：`Watts` 只出现在关于页、设置页脚、README / CHANGELOG 和发布文档中。签名名字默认 `LUCID 400`；只有在签名样式下由用户主动输入，签名样式的 JPEG 才会写该名字（DNG 始终不含水印）。
15. **关闭 DNG 归档不是降级管线**：「保存原始 RAW (DNG)」关闭后仍然使用 RAW 输入完成 16-bit float 胶片显影；`pipeline` 仍记录为 `RAW_DNG`，但 `dngSaved=false`、`dngUri` 为空，只保存 JPEG。这与 JPG 兼容模式（`JPG_FALLBACK`）是两件不同的事。

---

## 9. 开源许可与第三方资料

- 应用代码与界面插画：GPL-3.0-or-later，见 [LICENSE](LICENSE)。
- 项目作者与维护者：Watts（2026）。联系与贡献请通过项目仓库的 Issue / Pull Request。
- Inconsolata 字体（Regular/Bold）：SIL Open Font License 1.1，见 [docs/licenses/Inconsolata-OFL.txt](docs/licenses/Inconsolata-OFL.txt)。
- 胶卷研究出处、公开评测链接与逐款参数：[docs/FILM_RESEARCH.md](docs/FILM_RESEARCH.md)；美术参考资料与字体说明见该文档「美术与字体资料」一节。
- 胶卷名称与商标归各自权利人所有；Lucid 400 不代表任何胶卷厂商出品或认可。

---

## 10. GitHub 发布与签名

- 变更记录：[CHANGELOG.md](CHANGELOG.md)
- 1.2.2 Release 正文：[docs/RELEASE_NOTES_1.2.2.md](docs/RELEASE_NOTES_1.2.2.md)
- 发布签名步骤（生成密钥、`keystore.properties`、`apksigner` 验证）：[docs/SIGNING.md](docs/SIGNING.md)
- GitHub 建仓、tag、上传 APK 的完整流程：[docs/GITHUB_RELEASE.md](docs/GITHUB_RELEASE.md)
- 仓库不包含任何私钥。未配置 `keystore.properties` 时，`assembleRelease` 生成的是**未签名**的 `app-release-unsigned.apk`；正式 Release 请按签名文档使用自己的密钥构建 `app-release.apk` 后再上传。
