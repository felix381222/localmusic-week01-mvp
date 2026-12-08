# LocalMusic 需求追踪

来源为202605教材附录二需求清单和六周教学实施方案。平台接口与Compat接口的替代见架构设计。

| ID | 类别 | 需求 | 验收准则 | 代码 | 验证 | 状态 |
| --- | --- | --- | --- | --- | --- | --- |
| REQ-001 | 音乐文件管理 | 扫描设备及已索引USB存储的音乐 | 45秒以下音频被过滤，标题排序 | util/MusicScanner.kt | 设备集成测试 媒体浏览 | 已实现 |
| REQ-002 | 音乐文件管理 | 列表显示歌名 歌手 专辑 | 两个客户端展示服务端相同列表 | adapter/MusicAdapter.kt | 设备集成测试 媒体浏览 | 已实现 |
| REQ-003 | 播放控制 | 点击歌曲播放 | MediaController.playFromMediaId播放目标歌曲 | service/MusicPlayService.kt | 设备集成测试 点歌 | 已实现 |
| REQ-004 | 播放控制 | 播放暂停 上一首 下一首 | 界面与媒体键控制同一服务 | service/MusicPlayService.kt | INT-002至006 | 已实现 |
| REQ-005 | 播放控制 | 拖动播放进度 | seekTo后状态进度更新 | ui/MainActivity.kt | 设备集成测试 seekTo | 已实现 |
| REQ-006 | 播放控制 | 顺序 列表循环 随机三种模式 | 顺序末尾停止 循环绕回 随机可回退 | manager/PlaylistManager.kt | PlaylistManagerTest 19例 | 已实现 |
| REQ-007 | 用户界面 | 车机大字体大按钮 | 主歌名48sp 媒体按钮80dp 深色高对比 | res/layout/activity_main.xml | screenshots/01_main.png | 已实现 |
| REQ-008 | 用户界面 | 显示专辑封面 | MediaMetadataRetriever内嵌封面 无图用默认封面 | service/MusicPlayService.kt | 带封面MP3截图 | 已实现 |
| REQ-009 | 用户界面 | 显示歌名 歌手 专辑 进度 总时长 | Metadata与PlaybackState驱动双方UI | ui/MainActivity.kt | 设备集成测试和截图 | 已实现 |
| REQ-010 | 后台服务 | 后台持续播放 | Home离开后仍保持PLAYING与通知 | service/MusicPlayService.kt | INT-007至008 | 已实现 |
| REQ-011 | 系统集成 | MediaSession系统媒体中心控制 | 支持媒体操作和元数据查询 | service/MusicPlayService.kt | INT-003至006 | 已实现 |
| REQ-012 | 系统集成 | 响应方向盘媒体控制 | 标准媒体键生效 厂商静音键需真实AAR适配 | service/MusicPlayService.kt | INT-003至006 厂商接口待接入 | 厂商接口待验证 |
| REQ-013 | 持久化 | 保存歌曲 进度 模式 | 六字段 1秒防抖 5秒保底 销毁保存 | manager/StateManager.kt | StateManagerTest 10例 | 已实现 |
| REQ-014 | 持久化 | 重启恢复状态 | 列表就绪按ID恢复 校验24小时有效期 | service/MusicPlayService.kt | INT-009 | 已实现 |
| REQ-015 | 音频焦点 | 管理焦点冲突 | 请求失败不播放 短暂暂停 导航降音 永久丢失不自动续播 | manager/AudioFocusManager.kt | AudioFocusManagerTest 10例 焦点场景 | 已实现 |
| REQ-016 | 多屏协同 | MediaBrowserService提供媒体与控制 | 唯一播放器和媒体树根目录 | service/MusicPlayService.kt | 设备集成测试 | 已实现 |
| REQ-017 | 多屏协同 | 独立PassengerActivity | 动态发现可用副屏 无副屏给出本屏演示提示 | ui/PassengerActivity.kt | INT-014 | 已实现 |
| REQ-018 | 多屏协同 | 副屏通过MediaBrowser连接 | 使用平台MediaBrowser API 与教材Compat通道功能等价 | ui/MainActivity.kt | 同UID跨屏连接 | 已实现 |
| REQ-019 | 多屏协同 | 副屏完整播放控制 | 两屏均使用transportControls及同一会话 | ui/PassengerActivity.kt | 双屏演示视频 | 已实现 |
| REQ-020 | 多屏协同 | 同步播放队列与状态 | 订阅根目录 更新时notifyChildrenChanged | service/MusicPlayService.kt | MediaBrowser订阅 双屏演示 | 已实现 |