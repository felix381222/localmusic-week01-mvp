# LocalMusic 参考资料

## 课程材料

Android智能座舱本地音乐播放器开发 202605版 原PDF350页，已转换为带原页码的DOCX阅读版。

智能座舱本地音乐播放器 每周项目代码包 六周注释版。

智能座舱本地音乐播放器 教学实施方案 学生版。

## Android官方接口说明

- [MediaBrowserService接口](https://developer.android.com/reference/android/service/media/MediaBrowserService)
- [音频焦点管理](https://developer.android.com/media/optimize/audio-focus)
- [Android14前台服务类型要求](https://developer.android.com/about/versions/14/changes/fgs-types-required)
- [AAOS音频焦点与并行交互](https://source.android.com/docs/automotive/audio/audio-focus)

AAOS支持导航和媒体并行持有焦点，硬件音频总线可以由CarDucking负责降音。实际验证记录位于reports/integration/navigation_car_ducking.txt。
