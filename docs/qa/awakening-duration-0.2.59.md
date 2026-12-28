# 六路觉醒 120 秒实测

Minecraft 1.21.1 · NeoForge 21.1.268 · JDK 21 · 模组 1.1.0 · 2026-12-26

原包 0.2.59 的 `growth/paths.py` 让六路共用 3,600 刻（每秒 30 刻）。Java 版每秒 20 刻，按 `N` 发动后持续 2,400 刻。长按 `H` 仍需 0.4 秒，大招间隔 10 秒。开场、命中、收招和五阶回放沿用原有时间轴。

## 实机记录

集成服务器测试通过 29 项。使用单独的创造试用世界，关闭开场，按正常输入流程发动。每次换路线前，测试准备程序清除上一轮试用冷却。表中的剩余刻数在发动请求后约 9 刻读取，客户端和服务器分别采样。退出后的冷却读数已扣除采样前经过的游戏刻。

| 路线 | HUD 起始显示 | 客户端剩余刻数 | 服务端剩余刻数 | 退出方式 | 冷却剩余刻数 |
| --- | ---: | ---: | ---: | --- | ---: |
| 武装 | 120 秒 | 2390 | 2391 | 主动退出 | 1176 |
| 极变 | 120 秒 | 2390 | 2391 | 自然结束 | 1176 |
| 法则 | 120 秒 | 2390 | 2391 | 主动退出 | 1176 |
| 创造 | 120 秒 | 2390 | 2391 | 主动退出 | 1176 |
| 仿生 | 120 秒 | 2390 | 2391 | 主动退出 | 1176 |
| 分体 | 120 秒 | 2390 | 2391 | 主动退出 | 1176 |

极变自然计时，未加速或跳过游戏刻。在第 31.65、61.65、91.65、118.65 秒采样时，服务端计算出的到期刻保持一致，客户端仍为同一次觉醒。第 75 秒的普攻命中 1 个目标。自动退出后的冷却截止刻恰好等于觉醒到期刻加 1200 刻（60 秒），立即再次发动被拒绝。

[发动](../../run/omni-qa/screenshots/omni-native-1798338470593-awake_duration-459.png) · [超过原时限](../../run/omni-qa/screenshots/omni-native-1798338470593-awake_duration-1080.png) · [普攻](../../run/omni-qa/screenshots/omni-native-1798338470593-awake_duration-1957.png) · [临近结束](../../run/omni-qa/screenshots/omni-native-1798338470593-awake_duration-2820.png) · [结束后](../../run/omni-qa/screenshots/omni-native-1798338470593-awake_duration-2870.png)

## 回归与复现

`AwakeningCheck` 通过 215 项，检查原 30 秒截止点、第 2,399 和 2,400 刻、两种前摇在到期前一刻触发后的结算，以及每隔 10 秒释放一次大招共 12 次。安装包内的觉醒时间由 `CastClock` 统一维护，发动提示从服务端获取秒数，HUD 使用剩余刻数。

[构建产物](../../build/libs/omniparticles-neoforge-1.21.1-1.1.0.jar) · [实机日志](../../build/neo-duration-qa.log) · [构建日志](../../build/neo-duration-release.log)

SHA-256 `dacfbc502e8d9e8546cb7bcd5ff13a24a82ebad2952e621c1c1816259396a5f0`

```powershell
.\gradlew.bat omniChecks runClient -PomniQa -PomniPhase=AWAKE_DURATION
.\gradlew.bat build
```

实机截图和日志链接指向本机测试目录。其余五路验证了初始时长和主动退出，未逐路等待自然结束。未验证多人联机。
