# SC Chat Android 内测

Kotlin 外壳使用 Android 系统 WebView。右上角菜单提供「开启通知」「发送本机测试通知」「推送注册状态」和「重新加载」。最低支持 Android 8。

## WebView 配置

修改 `app/src/main/res/values/webview.xml` 后在下一版 APK 生效。

| 配置 | 填写内容 |
| --- | --- |
| `site_origin` | 已部署站点的 HTTPS 来源，例如 `https://chat.example.com`。可以带端口。留空时可直接做本机通知测试。 |
| `home_path` | 首页路径，默认 `/`。 |
| `conversation_path` | 搭话通知目标，默认 `/conversation/{characterId}`。保留占位符。 |
| `moments_path` | 动态通知目标，默认 `/moments`。 |
| `web_login_origins` | 允许在 WebView 内导航的额外 HTTPS 来源。按实际启用的登录服务填写完整来源。 |
| `web_open_external_links` | 用户点击其他 HTTP(S) 站点链接时是否交给外部浏览器。 |
| `web_javascript`、`web_dom_storage` | 现有 Web 应用默认开启脚本和 DOM 存储。 |

设备登记始终发送到 `site_origin` 的同站接口。网页沿用 WebView 自己的登录会话。需要系统浏览器完成的登录方式还需要专门的 App 登录回跳，首轮选用能在 WebView 内完成的测试账号登录方式。

## 生成测试包与下载

1. 使用 Android Studio 打开项目，安装 Android SDK Platform 35。工程自带 Gradle Wrapper。默认包名为 `app.scchat.shell`，可以用 Gradle 属性 `scChatApplicationId` 指定自己的包名。
2. 测本机通知时可直接使用默认配置。测华为远程通知时，先按下一节配置下载的客户端文件，再生成测试包。
3. 在 Android Studio 使用 **Generate Signed App Bundle or APK → APK**，选择并保存用于后续更新的签名密钥，签出 release APK。每次发布更新沿用同一包名和签名，递增 `app/build.gradle.kts` 的 `versionCode`。
4. 在 **sc-chat 服务端**使用本次修改后的后端、`docker-compose.prod.yml` 和 `deploy/Caddyfile`。将签名 APK 放到 `deploy/downloads/sc-chat.apk`。首次部署须应用新增的 Caddy 只读挂载和配置。后续替换此文件即可更新下载内容。测试链接为 `https://<站点域名>/downloads/sc-chat.apk`。
5. 用手机浏览器打开链接，按系统提示允许该安装来源。安装后从菜单发本机测试通知。Android 13 及以上会在需要时请求通知权限。拒绝后仍可使用网页。

## 华为远程通知

使用能安装 Android APK、具备 HMS Core 的华为手机。在 AppGallery Connect 创建 Android 应用，开通 Push Kit，登记包名和测试 APK 签名证书的 SHA-256 指纹，按控制台要求提交草稿。将对应客户端配置放入 `app/agconnect-services.json`，Gradle 随即启用华为 SDK 和 token 更新服务。客户端配置以本机文件管理。服务端密钥只放在后端环境变量里。[华为 Push Kit 接入说明](https://developer.huawei.com/consumer/en/codelab/HMSPushKit/index.html)

| sc-chat 后端环境变量 | 用途 |
| --- | --- |
| `HUAWEI_PUSH_APP_ID` | 当前 Android 应用的华为 App ID |
| `HUAWEI_PUSH_APP_SECRET` | 对应的应用密钥 |
| `ANDROID_PUSH_PACKAGE` | 应用包名，默认 `app.scchat.shell`。覆盖 Android 包名时同步修改。 |

后端进程在启动时读取配置。生产 Compose 从 sc-chat 根目录的 `.env` 注入环境变量。部署含此改动的后端并应用环境变量后，App 取得 token 且用户完成网页登录和隐私授权时，「推送注册状态」会显示「已绑定当前账号」。首次绑定和更新通过 `PUT /api/android-push/device` 完成。

## 真机验收

| 操作 | 观察结果 |
| --- | --- |
| 通过下载链接全新安装，点击「发送本机测试通知」并授权 | 通知栏出现 SC Chat 测试通知，点击返回 App。单独关闭「搭话」渠道后可从菜单进入系统设置。 |
| 在「推送注册状态」复制测试设备 token，在华为控制台定向发一条通知栏消息 | 在后台、锁屏、系统回收进程后分别记录是否显示及延迟。系统设置的「强行停止」另记，手动重新打开后再测试。 |
| 测试账号生成一次主动搭话、发布一次朋友圈 | 各显示一条通知，点击进入角色对话或朋友圈。手机锁屏只显示通用提醒。 |
| 退出账号 A 并登录 B，再分别触发新事件 | B 只收到自己的新事件。退出会话会清理旧设备绑定及待发通知。 |

本机通知版可单独完成第一项。远程到达和点击跳转需使用华为版 APK 和已启用推送的后端验证。
