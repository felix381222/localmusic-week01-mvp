# LocalMusic 部署指南

## 环境

Android Studio可打开本目录。工程使用AGP9.4.1、Gradle9.6、Kotlin2.4.21、JDK17及以上，本机实测JDK25。安装Android SDK Platform37和Build Tools37.0.0。首次联网同步依赖，已有缓存可离线构建。local.properties为机器路径，不放入交付仓库；Android Studio可自动生成。

## 构建

```powershell
$env:JAVA_HOME='D:\and\Java\jdk-25'
$env:GRADLE_USER_HOME='D:\and\GradleHome'
.\gradlew.bat testDebugUnitTest assembleDebug assembleRelease lintDebug
```

APK分别位于app/build/outputs/apk/debug和release。Release为课程验收包，使用本机Android debug证书签名；生产证书由发布者单独管理，仓库不包含私钥。可用SDK的apksigner verify --verbose验证签名。

## 安装到当前驾驶员用户

先运行adb shell am get-current-user，AAOS常使用用户10而不是用户0。adb install -r app-release.apk后打开应用并在界面授权。命令行授权时加--user 10，避免只给无界面的system用户授予音乐权限。

```powershell
adb shell pm grant --user 10 com.example.automediaplayer android.permission.READ_MEDIA_AUDIO
adb shell pm grant --user 10 com.example.automediaplayer android.permission.POST_NOTIFICATIONS
adb shell am start --user 10 -n com.example.automediaplayer/.ui.MainActivity
```

## 导入测试音乐

test-assets中的音频是本项目原创合成测试音源，其中一首MP3含封面，另有12秒音频用于验证过滤。普通手机可adb push到/sdcard/Music。AAOS root模拟器可将文件推到/data/media/10/Music/LocalMusicTest，再调用当前用户的媒体扫描；这只是开发环境方法，真实车机应使用系统文件管理器或USB导入。

```powershell
adb root
adb shell mkdir -p /data/media/10/Music/LocalMusicTest
adb push test-assets/. /data/media/10/Music/LocalMusicTest/
adb shell content call --user 10 --uri content://media --method scan_file --arg /storage/emulated/10/Music/LocalMusicTest/01_Morning_Drive.mp3
```

对另外三首音频依次调用scan_file。不能只看到磁盘文件就认为MediaStore已完成索引。应用使用公开内容URI，不直接遍历/data/media。

## 设备测试

```powershell
.\gradlew.bat :scenario:assembleDebug :app:assembleDebugAndroidTest
adb install -r scenario/build/outputs/apk/debug/scenario-debug.apk
adb install -r app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument --user 10 -w com.example.automediaplayer.test/com.example.automediaplayer.DeviceIntegrationRunner
python scripts/verify_device.py --adb D:\and\platform-tools\adb.exe --serial emulator-5556
```

verify_device.py专用于本次1080x600 AAOS坐标与root模拟器，其他分辨率需按界面调整坐标，脚本顶部已记录依据。它会切换公开overlay副屏，在结束后可运行adb shell settings delete global overlay_display_devices关闭。scenario模块仅用于验证系统音频焦点，不属于播放器运行依赖。

## 厂商硬按键接入

实际hardkey.aar未在教材附件提供。拿到厂商库后，将其放入app/libs并声明implementation(files("libs/hardkey.aar"))，按SDK真实包名注册SCENE_MEDIA_CENTER_CTRL回调，映射KEYCODE_MODE到MediaController的play/pause，并在onDestroy注销。不得用空壳AAR冒充实际集成。已实现标准KEYCODE_MEDIA_PLAY、PAUSE、NEXT、PREVIOUS、PLAY_PAUSE、MUTE。
