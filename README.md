# FLUX 回单助手（Android）

面向 FLUX TMS「调度执行 → 订单回单」的 Android 原生辅助应用。应用把现场扫码、订单匹配、拍照和回单上传放在一个手机界面中，不依赖网页里的 Flash 上传控件。

## 已实现功能

- 原生账号密码登录，密码不落盘。
- 可选的嵌入式网页登录，用于直接登录遇到验证码、提示或特殊账号流程时完成认证。
- 登录后分为「回单上传」「设置」两个标签。
- 设置页按当前登录会话的用户 ID，从 TMS「系统管理 → 用户管理」读取并显示用户名、物流机构及用户 ID。
- 订单查询自动使用当前用户在用户管理中的权限机构编码，不再固定某个机构。
- 使用 ML Kit 离线识别二维码和常见一维/二维条形码，扫码得到的原始值仅去除首尾空白。
- 手动输入和扫码共用同一查询流程，保留前导零。
- 按「货主原单号」查询，并把每条匹配订单的 **货主名称** 作为主要选择信息。
- 只匹配一个订单时展示摘要；匹配多个订单时不默认选择，必须由用户点击对应货主。
- 选择订单后支持拍照或从相册选图、图片预览和上传进度提示。
- 单据类型支持「签收正常」「已发运」「已回单」，默认「签收正常」。
- 上传后重新查询订单，以网页同款「图片上传 = 已上传」状态作为成功依据。

## 调试时确认的 TMS 交互

以下路径均相对于 `http://106.15.124.67:8080/fluxTms/`：

| 功能 | 路径 | 说明 |
| --- | --- | --- |
| 登录 | `Login` | 表单登录，之后使用 `JSESSIONID` 会话 Cookie |
| 查询订单 | `basCommonAction.jspTagQueryGridResultSet.action` | `commonObject.UDF42` 是货主原单号 |
| 查询当前用户 | `basCommonAction.jspTagQueryGridResultSet.action` | `NT_SYS102_Q` / `NT_SYS102_L`；`commonObject.UDF01` 是用户 ID |
| 上传图片 | `imageAction.uploadImageForId.action` | `multipart/form-data`，文件字段名 `attachment` |

查询返回的列位置和字段映射集中在 `OrderParser`。上传参数使用订单的 `KEYID`（本次实测等于订单号 `SO...`），查询字符串中的 `gridFunctionId` 传单据类型编码：`95` 签收正常、`70` 已发运、`97` 已回单。

网页原上传按钮使用已淘汰的 Flash/SWFUpload。应用直接发送等价的 multipart POST，并在上传后重新查询核验状态。实测上传后服务器会把订单图片状态更新为「已上传」。

## 工程结构

- `LoginActivity`：原生登录与网页登录回退入口。
- `WebLoginActivity`：可选网页认证，检测到已进入系统后把 Cookie 交给原生客户端。
- `OrderActivity`：单号输入、订单候选、货主选择、拍照/选图和上传。
- `ScanActivity`：CameraX 取景与 ML Kit 条码/二维码识别。
- `TmsClient`：登录、查询、上传和会话 Cookie。
- `OrderParser`：TMS 表格协议解析与纯 Java 单元测试。

## 构建

要求 JDK 17 和 Android SDK Platform 35 / Build Tools 35.0.0。

```powershell
$env:JAVA_HOME = "C:\path\to\jdk-17"
$env:ANDROID_HOME = "C:\path\to\android-sdk"
.\gradlew.bat testDebugUnitTest assembleDebug
```

调试包输出在 `app/build/outputs/apk/debug/app-debug.apk`，内部测试包输出在 `app/build/outputs/apk/release/app-release.apk`。当前 release 构建使用本机调试签名，便于直接安装测试；正式上架前必须替换为受保护的发布签名。项目包含 Gradle Wrapper，可直接用 Android Studio 打开根目录。

## 使用注意

- 设置页读取用户管理返回的用户名与物流机构；订单查询使用同一行记录的权限机构编码，读取失败时才回退到调试环境的 `002`。
- 查询默认覆盖最近 366 天，避免网页较窄的默认日期范围漏掉历史回单。
- 目标系统目前是局域网/公网 HTTP 地址，因此仅对该地址放行明文流量。
- 建议仅在受信任的内部网络和设备上安装调试包；正式发布前应配置 HTTPS、正式签名和发布渠道。
