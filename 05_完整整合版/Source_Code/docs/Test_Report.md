# LocalMusic 测试报告

## 测试结论

验证日期2026年11月10日。单元测试39例，设备端Instrumentation集成测试2例。端到端场景记录13/13通过，逐项结果见下表。结论以保存的原始结果为准，不引用教材模板中预填的PASS或覆盖率。

## 测试环境

Windows主机，Android Automotive API35 x86_64模拟器，主屏1080x600，当前驾驶员用户10，公开overlay副屏1280x720。测试音源为75秒带封面MP3、80秒与90秒WAV及12秒过滤音频。实际USB硬件和厂商方向盘SDK未提供，本轮不计入已实测场景。

## 单元测试

| 测试类 | 用例 | 失败 | 错误 |
| --- | --- | --- | --- |
| AudioFocusManagerTest | 10 | 0 | 0 |
| PlaylistManagerTest | 19 | 0 | 0 |
| StateManagerTest | 10 | 0 | 0 |

PlaylistManager覆盖初始化、有效无效ID、模式切换、顺序边界、循环边界、随机一轮无重复、可回退、单曲与空列表、防御性副本。AudioFocusManager使用可控FocusBackend验证申请成功失败、四类事件、失焦后的释放、陈旧回调和重复请求。StateManager使用内存StateStore验证六字段、单次事务、过期边界、损坏模式与类型、清除。未生成覆盖率数据，不能声称覆盖率大于90%。

## Android进程集成测试

PreferencesIntegrationTest在真实SharedPreferences适配层完成六字段写入、加载、有效性校验和清理。MediaBrowserIntegrationTest从媒体树加载三首歌曲，确认短音频过滤，执行播放、暂停、23秒拖动、循环首尾、随机切歌与历史回退。原始记录reports/integration/instrumentation_results.txt。

## 端到端场景

| 编号 | 场景 | 实际状态 |
| --- | --- | --- |
| INT-001 | 音乐扫描与短音频过滤 | PASS |
| INT-002 | 点击歌曲播放 | PASS |
| INT-003 | 系统暂停媒体键 | PASS |
| INT-004 | 系统播放媒体键 | PASS |
| INT-005 | 系统下一首媒体键 | PASS |
| INT-006 | 系统上一首媒体键 | PASS |
| INT-007 | 退后台持续播放 | PASS |
| INT-008 | 前台媒体通知 | PASS |
| INT-009 | 强杀后恢复歌曲进度模式 | PASS |
| INT-012 | 短暂焦点丢失及释放恢复 | PASS |
| INT-013 | 导航式降音及释放恢复 | PASS |
| INT-011 | 永久焦点丢失及释放恢复 | PASS |
| INT-014 | 副驾屏跨显示器启动 | PASS |

每个场景的实际状态、歌曲名、进度及对应dumpsys片段保存在reports/integration/device_results.json。系统焦点回调保存在system_logcat.txt。强杀恢复比较前后同一曲目、进度误差及LOOP模式，允许5秒保存周期产生的合理误差。

## 发现与修复

1. 默认Kotlin插件及部分传递依赖未缓存，显式使用已验证的Kotlin2.4.21与依赖版本后离线构建。
2. 低分辨率车机上原纵向封面挤占按钮区域，将封面与歌曲信息并排，模式按钮放入控制行。
3. AAOS当前用户为10，给用户0授权或导入音乐不会出现在驾驶员音乐库，部署脚本增加用户检查。
4. 旧android.test框架的runner在测试进程未正确加载，替换为原生Instrumentation协议的独立runner，最终两项设备测试通过。
5. 导航降音必须用导航AudioAttributes测试。本AAOS由CarDucking对bus0_media_out降音，导航与媒体并行持有焦点。证据见navigation_car_ducking.txt，没有声称测得实际扬声器音量为30%。
6. 强杀恢复压力联调时发现MediaPlayer构造等待AudioFlinger导致输入ANR，将构造与setDataSource移至串行后台线程，增加generation票据淘汰旧任务；修复后重新通过设备集成测试与全部13项端到端场景。

## 待台架验证

真实USB挂载拔出、文件系统兼容、厂商hardkey.aar的KEYCODE_MODE以及车型音频路由。多屏录制来自同一AAOS主机的公开虚拟副屏，不代表两台独立Android设备经Wi-Fi互联。Release使用课程验收证书，商用签名另配。
