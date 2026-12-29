# Lucid 400 发布签名指南

这份说明适用于把 **1.2.2** 及后续版本上传到 GitHub Releases 或应用商店。  
正式发布前，请使用**你自己的发布私钥**签名；仓库里不会包含、也不应该提交任何私钥或密码。

1.2.2 是 Lucid 400 的首个公开版本，不需要兼容此前内部版本使用的任何测试签名；请把本次使用的发布密钥妥善保存，后续更新必须继续使用同一把密钥。

## 1. 先准备 JDK 和 Android SDK

Windows 上 Android Studio 自带 JBR，可以把它的 `bin` 加入当前 PowerShell：

```powershell
$env:JAVA_HOME = 'D:\Android Studio\jbr'
$env:Path = "$env:JAVA_HOME\bin;$env:Path"
```

确认工具可用：

```powershell
keytool -version
.\gradlew.bat --version
```

`apksigner` 位于 Android SDK 的 `build-tools\<版本>\apksigner.bat`，本文以 `36.0.0` 为例。

## 2. 只创建一次发布密钥

建议把密钥放在**工程目录之外**，例如 `C:\Users\Watts\keys\`，并单独备份。  
下面的命令会生成一个 RSA 4096 位、有效期约 27 年的发布密钥：

```powershell
keytool -genkeypair -v `
  -keystore "C:\Users\Watts\keys\lucid400-release.jks" `
  -alias lucid400 `
  -keyalg RSA -keysize 4096 -validity 10000
```

执行时 `keytool` 会要求输入密钥库口令、密钥口令和证书信息。  
口令务必使用密码管理器保存；如果遗失私钥，已安装该签名的应用将无法直接覆盖升级，只能换包名重新发布。

检查别名和证书：

```powershell
keytool -list -v `
  -keystore "C:\Users\Watts\keys\lucid400-release.jks" `
  -alias lucid400
```

> 不要把 `.jks` 文件、口令、`keystore.properties` 放进 Git 仓库或 GitHub Releases。

## 3. 配置工程自动签名

工程已经支持读取根目录的 `keystore.properties`（该文件已被 `.gitignore` 排除）。  
复制模板：

```powershell
Copy-Item .\keystore.properties.example .\keystore.properties
notepad .\keystore.properties
```

填写为：

```properties
storeFile=C:/Users/Watts/keys/lucid400-release.jks
storePassword=你的密钥库口令
keyAlias=lucid400
keyPassword=你的密钥口令
```

说明：

- `storeFile` 可以写绝对路径，也可以写相对于工程根目录的路径。
- 工具有 `Properties` 读取限制；口令里如果包含 `\`、`=`、`:` 等特殊字符，建议先在密码管理器里生成一个只包含字母数字的强口令，或按 Java properties 规则转义。
- 没有 `keystore.properties` 时，release 仍可构建，但产物是 `app-release-unsigned.apk`，不能用于正式发布。
- Android Studio 的 Run 按钮通常使用 debug 签名；正式包请用下面命令构建。

## 4. 构建已签名的 Release APK

```powershell
.\gradlew.bat clean :app:testDebugUnitTest :app:assembleRelease
```

成功后会得到：

```text
app\build\outputs\apk\release\app-release.apk
```

只要 `keystore.properties` 有效，这个文件就是**已签名**的发布包。  
如果没有该文件，产物会变成：

```text
app\build\outputs\apk\release\app-release-unsigned.apk
```

验证签名：

```powershell
$apksigner = "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat"
& $apksigner verify --verbose --print-certs `
  .\app\build\outputs\apk\release\app-release.apk
```

预期能看到：

```text
Verifies
Verified using v2 scheme (APK Signature Scheme v2): true
Signer #1 certificate DN: ...
Number of signers: 1
```

不同 Android SDK 版本与密钥参数下，v3 / v3.1 是否启用可能不同；以 `apksigner` 实际输出的
`Verified using v2 scheme` 与证书 DN 为准。本工程已用临时 RSA 密钥实际跑通过这条签名路径。

## 5. 可选：手动给未签名包签名

如果你不想在工程里放 `keystore.properties`，也可以先构建未签名包，再用 Android SDK 的
`apksigner` 手动签名：

```powershell
$apksigner = "$env:ANDROID_HOME\build-tools\36.0.0\apksigner.bat"

& $apksigner sign `
  --ks "C:\Users\Watts\keys\lucid400-release.jks" `
  --ks-key-alias lucid400 `
  --out ".\release\lucid400-1.2.2.apk" `
  ".\app\build\outputs\apk\release\app-release-unsigned.apk"
```

`apksigner` 会提示输入密钥库口令和密钥口令。`release\` 已加入 `.gitignore`，适合放本地待上传的成品。

## 6. 应用商店说明

- **GitHub Releases**：可以直接上传已签名的 `app-release.apk`。
- **Google Play**：需要上传 App Bundle。现有工程可用：

  ```powershell
  .\gradlew.bat :app:bundleRelease
  ```

  生成路径为 `app\build\outputs\bundle\release\app-release.aab`。Play Console 首次上传时会生成/绑定上传密钥；请按 Play Console 的说明保存上传密钥。
- 同一个 `applicationId` 的每次升级必须继续使用同一把签名密钥；`versionCode` 每次发布都要递增。

## 7. 发布前检查清单

```powershell
git status --short
git check-ignore -v keystore.properties "*.jks" local.properties
```

确认密钥、口令、`local.properties` 和构建输出均未进入版本控制。  
签名完成后再执行 [GitHub 发布步骤](GITHUB_RELEASE.md)，避免把未签名包误传到正式 Release。
