# 六周检查点对照

本归档保存本次实现的最终版本，不将最终APK冒充历史每周提交。各检查点能力可在同一最终工程中验收。

| 检查点 | 对应能力与材料 | 位置 |
| --- | --- | --- |
| CP1 | MVP需求 架构图 扫描 单曲播放 | MVP_Requirements.txt project_structure.png 最终APK |
| CP2 | 后台服务 队列 三种模式 | 架构设计 Playback_Sequence.md 单元测试 |
| CP3 | MediaSession及四条ADB媒体键记录 | service代码 device_results.json |
| CP4 | HMI草图 状态持久化清单 | UI_Design_Sketch.png StateManagerTest INT-009 |
| CP5 | 焦点 副驾屏 USB实现 | 焦点测试 录屏 USBStorageObserver 台架项见Known_Issues |
| CP6 | 测试报告 最终APK | reports docs/Test_Report.md Build_Outputs |
| 收尾 | 设计 用户手册 视频 交付清单 总结 | docs demo Project_Inventory.xlsx |

持久化清单：六字段已实现；1秒防抖已实现；5秒保底已实现；销毁保存已实现；有效期及无效模式有单元测试；列表就绪后恢复有设备验证。
