# 单次性能观测

本次只记录AAOS模拟器中的一个样本，不作为真实车机性能承诺。

- Release冷启动：`am start -W`报告TotalTime为3655毫秒，原始记录为cold_start.txt。
- 启动后内存样本：TOTAL PSS为24638 KB，TOTAL RSS为120472 KB，详见meminfo.txt。
- 录制和文档导出期间主机仍有其他负载，未进行多轮平均、分位数或长期内存稳定性测试。
- 没有生成代码覆盖率百分比，不能把单元测试通过率等同于覆盖率。
