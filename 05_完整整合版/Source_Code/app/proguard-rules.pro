# 当前课程Release关闭混淆。开启混淆后保留平台实例化的媒体服务和Activity入口。
-keep public class com.example.automediaplayer.service.MusicPlayService { public <init>(); }
-keep public class com.example.automediaplayer.ui.MainActivity { public <init>(); }
-keep public class com.example.automediaplayer.ui.PassengerActivity { public <init>(); }
