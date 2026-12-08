# LocalMusic 智能座舱本地音乐播放器

Kotlin课程项目的最终整合版本。主驾屏和副驾屏通过MediaBrowser连接同一个MediaBrowserService，MediaSession统一处理界面、通知和媒体键控制。

主要能力：MediaStore音乐扫描与45秒过滤、后台播放、顺序/循环/随机队列、随机历史回退、封面、拖动进度、六字段状态恢复、音频焦点、USB监听和公开副屏控制器。代码有中文职责注释。

## 构建和验证

安装Android SDK Platform37与Build Tools37.0.0，使用JDK17及以上，配置本机local.properties或ANDROID_HOME后运行：

```powershell
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease lintDebug
```

已验证的工具链为AGP9.4.1、Gradle9.6、Kotlin2.4.21、JDK25。构建产物在app/build/outputs/apk，Release使用课程验收用Android debug证书签名，私钥不包含在归档中。

单元测试39项。设备集成测试和端到端结果见reports及docs/Test_Report.md。scenario模块是独立UID的焦点测试工具，不是播放器运行依赖。test-assets是原创合成测试音乐，其中12秒文件应被音乐库过滤。

## 文档

- docs/Requirements_Traceability.md：REQ-001至REQ-020与实现和验证映射
- docs/LocalMusic_Architecture.md：系统架构与资源生命周期
- docs/LocalMusic_Detailed_Design.md：队列、异步初始化、持久化、焦点、USB与双屏
- docs/User_Manual.md：用户操作和问题排查
- docs/Deployment_Guide.md：构建、安装、AAOS用户与测试音源导入
- docs/Checkpoint_Checklist.md：六周检查点在最终工程中的对照
- docs/Known_Issues.md：厂商接口、USB台架、发布签名与量化验证范围
- demo/：4分30秒真实操作演示、双屏片段及脚本

AAOS模拟器主屏1080×600，公开虚拟副屏1280×720。模拟器的私有仪表屏不作为可用副驾屏；工程动态发现公开副屏。真实USB热插拔和厂商hardkey.aar尚需对应台架，未用教材模板预填结果冒充实测。

## 版本归档

本次仅归档实际完成的最终版本，并标记final，不伪造六周历史提交。最小需求、结构图和六周检查点能力均可在本工程中对照验收。
