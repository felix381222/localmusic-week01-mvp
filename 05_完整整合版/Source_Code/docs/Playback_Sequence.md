# LocalMusic 播放时序

```mermaid
sequenceDiagram
    participant UI as 主驾或副驾Activity
    participant Browser as MediaBrowser
    participant Service as MusicPlayService
    participant Session as MediaSession
    participant Player as MediaPlayer
    UI->>Browser: connect并subscribe music_root
    Browser->>Service: onGetRoot与onLoadChildren
    Service-->>UI: MediaItem列表
    UI->>Session: transportControls.playFromMediaId
    Session->>Service: onPlayFromMediaId
    Service->>Service: 请求焦点并选择歌曲
    Service->>Player: setDataSource与prepareAsync
    Player-->>Service: onPrepared
    Service->>Player: start
    Service->>Session: 更新Metadata与PlaybackState
    Session-->>UI: MediaController.Callback
```
