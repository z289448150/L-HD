# L-HD

<p align="center"><strong>简洁易用的 Android 视频播放器，支持自主配置点播与直播源</strong></p>

L-HD 基于 [CatTV](https://github.com/cx342662/CatTV) 1.4.4（其底座为 [AVBox](https://github.com/XiaochangXu/AVBox)）二次开发，包名 `com.lhd.mobile`，使用自有的发布签名与更新源。

## 特性

- 点播与直播：自主配置订阅源，支持多站点解析、线路切换、选集与直播换台
- 播放能力：MPV / Exo 内核，倍速、字幕与音轨、手势控制、弹幕、画中画、智能跳过片头片尾
- 影视信息：TMDB / 豆瓣海报与元数据、评分与分级角标
- 界面：平板横屏适配、首页 Hero 轮播预取优化、全屏清晰背景详情页、透明玻璃播放按钮
- L-HD 自有改动：动漫筛选按源白名单显示、导航栏隐藏厂牌、设置页精简
- 数据：本地备份 / WebDAV 同步（`.lhdbackup`），本地 ZIP 与 Python 脚本导入

## 下载与更新

- 发布页：<https://github.com/z289448150/L-HD/releases>
- 最新 APK：<https://github.com/z289448150/L-HD/releases/latest>
- 应用内「检查更新」会从本仓库 Releases 获取版本，并校验 SHA-256、包名、签名证书与 versionCode 后才调起系统安装器

## 构建

需要 JDK 21、Android SDK 与 Python 3.10。

```bash
./gradlew :app:assembleRelease -PbuildPython=<path-to-python>
```

发布签名通过项目根目录的 `keystore.properties` 读取（文件不入库）。`app/build.gradle.kts` 中内置了默认的 TMDB 密钥，可用 `-PCATTV_TMDB_DEFAULT_KEY=` 或环境变量覆盖。

## 开源许可与致谢

1. 本软件代码以 **GNU Affero General Public License v3.0（AGPL-3.0）** 开源，许可证见根目录 `LICENSE`。
2. 本项目基于以下上游项目开发，相关权利归原作者所有：
   - [CatTV（cx342662）](https://github.com/cx342662/CatTV)
   - [AVBox（XiaochangXu）](https://github.com/XiaochangXu/AVBox)
   - [TVBoxOS](https://github.com/q215613905/TVBoxOS)
   - [FongMi/TV](https://github.com/FongMi/TV)
3. 基于本软件进行二次开发或分发时，须遵守 AGPL-3.0 条款，保留原始版权声明、出处链接，并以相同许可证公开衍生作品源代码。

## 隐私与数据

本软件不收集个人身份信息，播放历史、源配置、观看记录等数据默认保存在本地；用户主动启用 WebDAV 同步后，所选数据会发送到用户自行配置的服务器。本软件不包含用户统计、埋点或广告追踪 SDK。

## 免责声明

本软件不内置任何影视资源或第三方接口，仅提供媒体解析与播放的技术能力。用户自行添加的第三方接口及媒体资源应具有合法来源与授权，使用行为及相关责任由用户自行承担。应用内包含豆瓣、TMDB 等影视信息服务及弹幕服务，使用相关功能时可能连接第三方网站。
