# LogVar 1.21.3

Android 包中的 app/src/main/assets/logvar.zip 含可直接阅读的 AGPL-3.0 上游源文件、LICENSE、依赖与 CatTV 的 start.cjs。上游 danmu_api 来自 https://github.com/huangxd-/danmu_api/tree/fc1b7ff6add61d8af24c9bf978253273833f5afc 。依赖取自 https://github.com/lilixu3/danmu-api-android/tree/7d7f3136f643acdce878dfdb4c42b1c553a72674 的 app/src/main/assets/nodejs-project/node_modules 目录。未采用 Arcane 的运行包更新程序。

使用 Node 24，在空目录展开 logvar.zip 后，以该目录为工作目录运行 node 加上 smoke.cjs 的绝对路径。测试会访问公开弹幕服务查询《三体》第 1 集，验证管理路径和未授权请求被拒绝，并读取实际弹幕。上游返回条数随时间变化。

Android 端通过 :logvar 进程运行，监听 127.0.0.1 随机端口，只允许文件名匹配、剧集搜索、番剧详情、弹幕读取。应用内开关位于播放器弹幕设置。自定义来源优先，内置接口先用本地聚合，自动匹配未命中或超时再尝试远端。最后一次请求十分钟后释放进程。服务重启后按原查询和唯一同名结果恢复，无法确认时提示重新搜索。自动匹配会将符合条件的媒体文件名交给聚合服务，可能用于联网查询，不包含路径及查询参数。只有聚合服务在本机，查询和下载需要联网。

构建全量 ARM64 版本使用 -PCATTV_FULL=true，精简构建需要安装 CatTV Node 运行组件。
