# LocalMusic 架构设计

## 目的与范围

LocalMusic 1.0.0 面向Android智能座舱播放本地音乐。最终工程将六周核心功能整合到一个MediaSession架构中，主驾屏和副驾屏共享播放状态与音频输出。系统最低Android 8.0 API26，compileSdk37，targetSdk34，包名com.example.automediaplayer。

## 运行架构

MainActivity与PassengerActivity各自创建MediaBrowser，连接MusicPlayService，在连接成功后获取sessionToken并构建MediaController。Activity订阅music_root取得歌曲列表；按钮通过transportControls发送play、pause、skipToNext、skipToPrevious、seekTo与playFromMediaId。

MusicPlayService继承平台MediaBrowserService，持有唯一MediaPlayer、MediaSession和三个管理类。MediaSession广播PlaybackState与MediaMetadata，Activity只据此刷新界面。通知和系统媒体键复用同一套服务命令。副屏不创建播放器，因而不会引入第二路音乐或自行争抢焦点。

## 模块与依赖

| 模块 | 责任 | 依赖 |
| --- | --- | --- |
| ui MainActivity PassengerActivity | 权限 主副屏展示 媒体控制 | MediaBrowser MediaController ViewBinding |
| adapter MusicAdapter | 服务媒体列表 高亮 增量选中刷新 | RecyclerView MediaItem |
| util MusicScanner | IO协程查询媒体库 | ContentResolver MediaStore |
| service MusicPlayService | 播放生命周期 状态广播 通知 | 三个manager与USBStorageObserver |
| manager PlaylistManager | 三模式队列和随机历史 | 纯Kotlin模型 |
| manager AudioFocusManager | 焦点申请释放和四态转换 | FocusBackend |
| manager StateManager | 六字段存取和24小时校验 | StateStore |
| ui USBStorageObserver | file scheme存储广播 | 回调到Service |

## 数据流和线程

扫描在Dispatchers.IO执行，结果回到主协程更新队列并notifyChildrenChanged。MediaPlayer使用prepareAsync，回调和MediaSession操作在主线程串行执行。封面提取在IO协程执行，并校验当前歌曲ID后才发布，避免旧封面覆盖新歌曲。

主屏和副屏的MediaController.Callback接收状态和元数据。服务每秒发布播放进度，客户端每500毫秒按elapsedRealtime与speed插值。界面暂停时移除进度刷新任务，销毁时注销回调和断开MediaBrowser。

## 组件生命周期

服务从Activity启动并绑定浏览。首次实际播放时进入mediaPlayback前台服务；即使Activity回到桌面仍维持播放和通知。onStop暂停并归零，移除前台通知并stopSelf。onDestroy先保存，再注销USB广播和ContentObserver，取消协程和Handler，释放焦点、播放器和MediaSession。

## 权限和连接范围

API26至32申请READ_EXTERNAL_STORAGE，API33起申请READ_MEDIA_AUDIO。API33通知权限单独申请，拒绝音乐权限只显示提示，不执行扫描。声明FOREGROUND_SERVICE和FOREGROUND_SERVICE_MEDIA_PLAYBACK。MediaBrowser根目录对同UID、system UID及已知系统媒体客户端开放，其他客户端返回空根目录。发布到特定车型前应替换为明确的包名和签名白名单。

## 兼容性决策

采用平台MediaBrowser及MediaController，与教材核心协议保持一致。教材使用MediaBrowserCompat的部分在本工程以API26起可用的平台接口实现，未增加不必要的兼容依赖。副屏ID动态发现，不假设displayId恒为2。Release使用课程验收用调试证书签名，可安装；公开商用发布需配置独立私钥。

## 硬件边界

USB监听与重扫描已实现，真实U盘热插拔仍需台架验收。AAOS模拟器的仪表屏为private显示器，本次使用公开overlay虚拟副屏进行跨屏演示。厂商hardkey.aar未随附件提供，工程实现标准媒体键及KEYCODE_MUTE映射，不伪造厂商SDK。
