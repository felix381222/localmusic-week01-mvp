# LocalMusic 详细设计

## 媒体模型

MusicData包含id、title、artist、album、duration、uri、albumId、volume。URI使用MediaStore内容URI，适配分区存储。扫描条件is_music != 0 AND duration >= 45000；关闭游标并在IO线程执行。音频需要先被系统媒体索引，应用不申请MANAGE_EXTERNAL_STORAGE。

## PlaylistManager

setPlaylist保存防御性副本并按歌曲ID去重。不带ID时定位第一首；有效ID定位目标；无效ID保留-1，下一首可以从头开始。ORDER末尾moveToNext返回false并保留当前位置。LOOP按模运算回首、从首回末。SHUFFLE每轮优先未访问歌曲，轮次结束后重新选择，单曲队列安全循环。

随机模式history记录真实播放路径，上一首弹栈。visited控制本轮不重复，与history分离，避免回退破坏候选集合。切换模式先保存当前歌曲ID，重排后按ID定位，保证当前歌曲不变。空列表在所有模式都安全返回false或null。

## MediaPlayer准备与竞争处理

切歌释放旧播放器，在独立串行线程构造MediaPlayer并设置数据源，避免AudioFlinger同步IPC阻塞主线程。generation票据淘汰晚到初始化结果。新实例回到主线程注册prepared、completion、error、seekComplete回调，再prepareAsync。所有回调先比较player对象身份；旧实例的晚到回调不覆盖当前状态。wantsPlay表示用户意图，prepared表示能否启动，playing表示实际播放。准备期间收到暂停只修改意图，因此onPrepared不会错误自动播放。

play在获得焦点前不启动音频。完成时由队列选择下一首，ORDER末尾暂停并释放焦点。读取失败与解码错误发布友好状态与Logcat，避免未初始化或已释放状态下调用播放器。

## 状态持久化

六字段为current_music_id、current_position、playback_progress、play_mode、is_playing、timestamp。PreferencesStateStore用一次Editor事务写入并apply。StateManager容忍损坏类型，未知模式兜底ORDER，负进度裁零。timestamp为0、未来时间或达到24小时均无效。

每次状态操作触发1秒防抖，持续播放时5秒保底，onTaskRemoved和onDestroy保存。强杀无法调用onDestroy，依靠已落盘状态恢复，理论最坏丢失约5秒进度。恢复在媒体库查询完成后执行，不用固定延迟猜测列表就绪；按ID找到歌曲后prepareAsync并seekTo，缺失歌曲不盲目按旧索引恢复。

## AudioFocusManager

FocusBackend隔离Android系统调用与业务状态机。request返回false时禁止播放。GAIN还原音量，只有丢失前存在播放意图时才恢复；TRANSIENT暂停并保留resumeAfterFocus；CAN_DUCK保持播放，将播放器音量设为0.3；LOSS暂停、释放请求且不自动续播。

requested与focus分开记录，临时失焦后仍能正确abandon。释放后的旧GAIN回调被忽略。setWillPauseWhenDucked(false)允许导航降音；测试导航音源使用USAGE_ASSISTANCE_NAVIGATION_GUIDANCE，避免把另一个媒体音源错误当成导航。本次AAOS采用并行焦点，导航和媒体同时持有焦点，CarDucking在HAL媒体总线降音，不向应用发送CAN_DUCK。该总线状态已由dumpsys记录，应用30%音量分支通过单元测试，未把硬件总线降音比例写成30%。

## USB与媒体索引变更

USBStorageObserver监听MOUNTED、UNMOUNTED、REMOVED、BAD_REMOVAL、EJECT并添加file scheme。拔出时暂停并清空当前列表和状态，随后重扫描可用媒体。挂载先延迟扫描，并由ContentObserver接收后续媒体索引完成事件，避免广播早于媒体索引导致歌曲永远缺失。

## 双屏与媒体协议

onGetRoot返回music_root，onLoadChildren保证调用sendResult，列表尚未就绪时返回空列表，扫描完成再通知订阅者重载。自定义localmusic.mode命令切换或指定模式，模式写入PlaybackState.extras。标题、歌手、专辑、时长、歌曲ID、封面写入MediaMetadata。

副屏启动使用DisplayManager筛选非当前且公开的ON显示器，再用ActivityOptions.setLaunchDisplayId；无公开副屏时在本屏打开PassengerActivity并提示。系统按键通过MediaSession.Callback.onMediaButtonEvent路由。厂商KEYCODE_MODE非标准Android值，需要真实AAR后适配，不用猜测整数键码。

## 错误和资源回收

协程取消继续抛出CancellationException，不将取消当作扫描失败。封面读取失败返回默认图，不影响播放。所有监听注册与注销配对，取消定时器后再release，避免服务销毁后继续访问MediaPlayer。Activity不保存Service强引用，减少屏幕生命周期与音频生命周期耦合。
