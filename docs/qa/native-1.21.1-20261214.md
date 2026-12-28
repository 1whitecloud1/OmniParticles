# OmniParticles 1.21.1：原生画面与兼容性核验

2026-12-14 · Minecraft 1.21.1 · NeoForge 21.1.268 · JDK 21 · GeForce RTX 4060 Laptop GPU。证据为本机隔离实例，不读取正式存档。截图链接指向项目中的 `run` 目录，清理运行目录后链接不再生效。

> 水洼、侦察、球形弹反及丝带的后续结果见 [1.0.10 修复复测](neo121-fixes-1.0.10.md)。本页保留 1.0.9 的原始记录。

## 如何看结果

- **真实操作**：测试角色在实际客户端通过正式动作入口发出请求，集成服或专服处理。测试脚本可预置地点、材料、目标或伤害来源。不是人工生存通关。
- **画面测试指令**：测试代码直接发送特效包。可以证明资源能加载、能绘制；不能证明技能在游戏里有触发入口。
- **绘制计数**：表示渲染器提交了绘制，不表示该帧没有遮挡、颜色正确，也不等于与基岩版逐帧一致。下表把画面、提交和操作分开记录。
- **截图**：逐项核对可见内容。角色遮挡、相邻特效叠在一起的部分不记成独立确认。没有把成功启动、着色器链接或构建成功当成画面通过。

## 第一组：普通客户端，无外部光影

世界 `omni-native-1797248186954`，日志 [op121-qa-visual-a.log](../../build/op121-qa-visual-a.log)。运行时没有发生测试驱动异常。共 78 帧：5 张反应、20 张外件、43 张形态、10 张基础技能。

```powershell
.\gradlew.bat -PomniQa -PomniPhase=SHADER_P5,SHADER_ORGANS,SHADER_FORMS,SHADER_BASE runClient
```

### 27 项形态效果（模式 31）

首轮 27 项测试指令都有像素变化；19 张可以辨认主体，另外 8 张只看到局部或被角色遮挡。**实际操作触发 26 项，球形弹反没有触发。** 表中原图是单项测试指令，不是实战证明。像素数是画面中部每隔三像素抽样前后颜色差超过门槛的样点数；与角色运动、背景变化有关，不能当作精确效果面积。实际提交是单独操作阶段的增量，不含测试指令。

| 编号 | 名称 | 原图 tick | 变化样点 | 实际提交 | 首轮观察 |
|---:|---|---:|---:|---:|---|
| 0 | `shell_absorb` | [34](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-34.png) | 1175 | 53 | 环绕的白色方菱，腰背清楚 |
| 1 | `shell_burst` | [62](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-62.png) | 1937 | 52 | 橙色外环与白色跃线 |
| 2 | `shell_guard` | [90](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-90.png) | 543 | 32 | 双臂旁灰蓝盾边、肩侧金粒 |
| 3 | `shell_recover` | [118](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-118.png) | 538 | 34 | 紫色环带自下而上 |
| 4 | `swarm_dash` | [146](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-146.png) | 284 | 35 | 金色折线与白金突进尾迹 |
| 5 | `swarm_sting` | [170](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-170.png) | 37 | 38 | 只有头顶左侧几粒，主体遮挡 |
| 6 | `swarm_vortex` | [202](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-202.png) | 3523 | 35 | 白金圆环与蓝青涡线 |
| 7 | `swarm_release` | [230](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-230.png) | 858 | 46 | 紫色笼状弧线与散射金粒 |
| 8 | `swarm_gather` | [258](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-258.png) | 103 | 102 | 仅见头部右侧金粒，主体遮挡 |
| 9 | `swarm_jab` | [286](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-286.png) | 114 | 77 | 只见头顶外沿短刺 |
| 10 | `swarm_part` | [312](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-312.png) | 947 | 50 | 脚边黄白分流带 |
| 11 | `ribbon_hook` | [342](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-342.png) | 99 | 31 | 仅见头两侧粉色钩端 |
| 12 | `ribbon_lunge` | [370](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-370.png) | 205 | 40 | 粉色冲刺带被头部切断 |
| 13 | `ribbon_bind` | [398](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-398.png) | 105 | 46 | 仅见肩膀两侧粉白缠线 |
| 14 | `ribbon_snap` | [424](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-424.png) | 413 | 35 | 断裂粉色丝带与浅色地圈 |
| 15 | `ball_roll` | [450](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-450.png) | 747 | 76 | 贴地橙白滚动弧 |
| 16 | `ball_hit` | [482](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-482.png) | 429 | 32 | 橙色冲撞环与灰白碎粒 |
| 17 | `ball_bounce` | [510](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-510.png) | 102 | 26 | 中心被玩家遮挡，无法独立辨认 |
| 18 | `water_spray` | [538](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-538.png) | 1262 | 51 | 蓝白上扬水束及地面涟漪 |
| 19 | `water_surf` | [566](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-566.png) | 663 | 41 | 白沫与蓝色双侧水浪 |
| 20 | `sand_dive` | [594](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-594.png) | 182 | 40 | 肩部两端沙粒，中心被挡 |
| 21 | `sand_emerge` | [622](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-622.png) | 1913 | 46 | 沙色地环与喷溅沙粒 |
| 22 | `ball_parry` | [648](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-648.png) | 706 | **0，未触发** | 灰白反冲线仅由测试指令触发 |
| 23 | `paper_slip` | [676](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-676.png) | 206 | 23 | 白色碎片沿身侧散开 |
| 24 | `handoff_ambush` | [706](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-706.png) | 416 | 31 | 金色折线与两侧碎粒 |
| 25 | `handoff_shock` | [734](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-734.png) | 1086 | 8 | 土色外圈与浅色震波 |
| 26 | `swarm_worker` | [762](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-762.png) | 1205 | 37 | 绿色工作圈和上方金色粒子 |

**球形弹反为什么缺失：** `forms/FormMotion.java` 中调用 `FormShaderCues.parry` 的地方只传入 `false`，使用的是纸片闪避（23）。Forge 1.20.1 源项目同样没有球形分支的触发调用。22 号效果文件能绘制，不是废弃资源，因此保留。基岩版对照点：`VoxelMorphScripts/server/base_phases.py` 的 475–488、501–508、521–540 和 `tests/test_form_moves.py` 的 332–348。`server/phase_handoffs.py` 的 74–75 行要求先获得 `spikes` 切形标记，当前基岩代码只找到读取与测试预置，没有确认自然授予该标记的入口。现有处理器还包括刺相生效时机、箭与光灵箭、友方排除、反射速度、原箭防重以及敌方箭奖励。仅把参数写成 `true` 会破坏纸片闪避，也不能补齐判定。

**实操帧参考**：[护壳白光](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-805.png)、[球形撞击](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-914.png)、[虫群采集](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-1019.png)、[虫群冲刺](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-1135.png)、[水花](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-1265.png)、[沙环](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-1357.png)。[丝带近身](../../run/omni-qa/screenshots/omni-native-1797248186954-shader_forms-1208.png) 整幅被目标遮挡，不能仅凭日志判为清楚可见。

### 反应、外件、基础技能

另见 [20 张外件分项记录](neo121-native-organ-visual-review.md)。

- **反应**：[真实反应](../../run/omni-qa/screenshots/omni-native-1797248186954-shader-actual-reaction.png) 看到粒子化僵尸与头顶蓝色标记。[闪光前段](../../run/omni-qa/screenshots/omni-native-1797248186954-shader-flash-030.png) / [后段](../../run/omni-qa/screenshots/omni-native-1797248186954-shader-flash-065.png)、[水系前段](../../run/omni-qa/screenshots/omni-native-1797248186954-shader-hydro-030.png) / [后段](../../run/omni-qa/screenshots/omni-native-1797248186954-shader-hydro-060.png) 是直接特效测试，不称为四次实际施法。
- **外件**：44 条逻辑及绘制检查通过，8 条程序路径均有提交，9 种伤害回执。可见 [翼尾迹](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-04-flight-wake.png)、[翼盾](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-05-wing-shield.png)、[脉冲](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-06-pulse-rocket.png)、[羽齐射](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-07-feather-barrage.png)、[棱镜](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-08-orbit-prism.png)、[神环攻击](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-09-ring-attack.png) / [防守](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-10-ring-guard.png)、[风拦](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-11-storm-intercept.png)、[巨爪横扫](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-13-claw-sweep.png)、[钩链](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-14-claw-hook.png)、[跳跃](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-15-claw-leap.png)、[火裂](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-16-lava-fissures.png)、[水波](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-17-water-tsunami.png)、[琥珀地刺](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-18-amber-aftershock.png)、[第一人称共振](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-19-resonance-first.png)、[灯根](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-20-lantern-roots.png)。[羽飞](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-01-feather-flight.png)、[钉入](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-02-feather-planted.png)、[收回](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-03-recall.png) 和 [神环齐射终点](../../run/omni-qa/screenshots/omni-native-1797248186954-organ-12-halo-volley.png) 受视角影响，独立轨迹或终点未完全确认。
- **基础技能**：25 项操作、时序、清理与绘制检查通过。[虫群缠绕](../../run/omni-qa/screenshots/omni-native-1797248186954-base-shader-swarm-wrap.png)、[蒸汽混合](../../run/omni-qa/screenshots/omni-native-1797248186954-base-shader-mixture-steam.png)、[自由混合](../../run/omni-qa/screenshots/omni-native-1797248186954-base-shader-mixture-free.png) 和 [替身破碎](../../run/omni-qa/screenshots/omni-native-1797248186954-base-shader-decoy-shatter.png) 有可辨识特征。[受伤散落](../../run/omni-qa/screenshots/omni-native-1797248186954-base-shader-wound-mound.png) / [缝合回流](../../run/omni-qa/screenshots/omni-native-1797248186954-base-shader-wound-return.png)、[三人称绳索](../../run/omni-qa/screenshots/omni-native-1797248186954-base-shader-rope-third.png) / [一人称绳索](../../run/omni-qa/screenshots/omni-native-1797248186954-base-shader-rope-first.png) / [断裂](../../run/omni-qa/screenshots/omni-native-1797248186954-base-shader-rope-break.png)、[替身回收](../../run/omni-qa/screenshots/omni-native-1797248186954-base-shader-decoy-return.png) 在后视角与粒子身体重叠或十分细小，第二组已调整取景重拍。

## 独立专服，不含登录验证

[专服日志](../../build/op121-qa-dedicated.log) 显示真实 `DedicatedServer` 在 `127.0.0.1:25949` 创建隔离测试世界。检查主世界、手册和风弹物品、拟态中继方块、两张配方及三种伤害类型的注册。60 tick 后 `OMNI_DEDICATED_QA_RESULT pass=true ticks=60 failures=[]`，三个维度保存完毕并正常退出。没有让两个玩家加入此专服，也没验证公网连接或长期负载。

```powershell
# 仅在用户已自行同意 Minecraft EULA 的独立 QA 目录运行
.\gradlew.bat -I gradle/omni-server-qa.gradle -PomniDedicatedQa runServer
```

## 双客户端：同机回环，非独立专服

[联机日志](../../build/op121-qa-dual-2.log)；主机 `OmniHost`、来宾 `OmniWitness`，隔离目录 `run/omni-observe-host` 和 `run/omni-observe-guest`。临时集成服仅监听 `127.0.0.1:25947`。两端均发出 `OMNI_OBSERVE_RESULT ... pass=true`，回环验收结束。

- 进服后可以看见[对方的原版外观](../../run/omni-observe-guest/screenshots/omni-loopback-tracked-restore.png)与[重新形变的粒子身体](../../run/omni-observe-guest/screenshots/omni-loopback-tracked-grains.png)。
- 来宾实际操作[剪红羊前](../../run/omni-observe-guest/screenshots/omni-loopback-red-sheep-remote-before.png)和[剪毛后](../../run/omni-observe-guest/screenshots/omni-loopback-red-sheep-remote-after.png)，服务端与客户端状态一致，获得 1 个红色羊毛。
- 首次晚加入、越出跟踪范围并返回、往返下界、断开再重连均记录了目标实体与渲染状态变化。首次截图中 `late-tracker-grains`、`dimension-return-grains`、`rejoined-grains` 仍处于加载页，`retraced-grains` 是天空。这 4 张**不作为画面通过证据**。
- 额外检查同队、无队、敌对队、关闭 PvP，以及拒绝、隔墙、仅请求、同意托举、取消。它们来自真实服务端的关系判断和交互处理器，不宣称真人走完所有 UI。

```powershell
.\gradlew.bat --offline -I src/qa/multiplayer/omni-loopback.gradle -PomniQa -PomniObserve=host -PomniObserveRedSheep -PomniObserveRelations -PomniObserveRescue runClient
```

## Iris 和 Sodium：受控程序覆盖与墙体遮挡

固定 Iris 1.8.8、Sodium 0.6.13，具体校验值和入口见 [Iris 独立测试配置](iris-1.21.1-fixtures.md)。

- [光影关闭](../../build/op121-qa-iris-off.log)：`omni-native-1797249228161`，[无遮挡](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249228161-oculus-depth-exposed.png) / [挡墙](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249228161-oculus-depth-opaque-wall.png) / [拆墙](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249228161-oculus-depth-uncovered.png)。52/52 个程序观测到直接颜色写入。深度测试样本中位数：技能 115546 → 0 → 118635，重复帧 0；粒子身体 15639 → 0 → 15639，重复帧 0。
- [Photon v1.3b 开启](../../build/op121-qa-iris-gecko-on.log)：`omni-native-1797249379510`，[无遮挡](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-oculus-depth-exposed.png) / [挡墙](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-oculus-depth-opaque-wall.png) / [拆墙](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-oculus-depth-uncovered.png)。52/52 个程序观测到直接颜色写入。深度测试样本中位数：技能 112220 → 0 → 31905，重复帧 0；粒子身体 15639 → 0 → 15639，重复帧 0。

**下表不是 52 个技能通关表。** 每个程序取一组受控特效参数，读取该次绘制前后的主帧缓冲区，统计发生 RGB 变化的像素，列出本轮该程序已采样的最大值。达到非零后会提前停止该项探测，不比较两组数值的大小，也不代表画面与基岩版完全一致。墙体遮挡只实测一组粉色方块技能和蓝色粒子身体。

| 程序 | 样例参数 | 关闭 | Photon |
|---|---|---:|---:|
| `bedrock_fx_00` | `shard_mound` | 2969 | 3005 |
| `bedrock_fx_01` | `homecoming_0.10` | 6775 | 1859 |
| `bedrock_fx_04` | `rope_slack` | 4812 | 4947 |
| `bedrock_fx_05` | `rope_break_0.08` | 4876 | 4752 |
| `bedrock_fx_06` | `eye` | 8631 | 6929 |
| `bedrock_fx_07` | `disc_burst_0.08` | 2457 | 2484 |
| `bedrock_fx_09` | `scout_marks_0.2` | 4757 | 4799 |
| `bedrock_fx_11` | `scout_view_idle` | 21398 | 21351 |
| `bedrock_fx_12` | `wrap` | 8043 | 8578 |
| `bedrock_fx_13` | `storm_link` | 10666 | 10789 |
| `bedrock_fx_14` | `seal` | 4965 | 13506 |
| `bedrock_fx_15` | `dandelion` | 8962 | 8980 |
| `bedrock_fx_16` | `puddle_tint` | 22995 | 20911 |
| `bedrock_fx_17` | `storm_stage_2` | 195 | 169 |
| `bedrock_fx_18` | `decon_beam_0` | 6281 | 6006 |
| `bedrock_fx_19` | `brittle_1` | 3016 | 3426 |
| `bedrock_fx_20` | `orbit_stone` | 5799 | 5730 |
| `bedrock_fx_21` | `shot_stone` | 8837 | 8843 |
| `bedrock_fx_22` | `core_flight` | 16755 | 16324 |
| `bedrock_fx_24` | `react_flash_boil_0.20` | 839 | 1701 |
| `bedrock_fx_25` | `ternary_0.07` | 3964 | 4328 |
| `bedrock_fx_26` | `halo_steam` | 70 | 537 |
| `bedrock_fx_27` | `alchemy_bloom_fruit` | 26068 | 28364 |
| `bedrock_fx_28` | `entry_human_0.11` | 5321 | 5350 |
| `bedrock_fx_23_p00` | `shatter_0.08` | 1707 | 1532 |
| `bedrock_fx_23_p01` | `impact_stone` | 1052 | 504 |
| `bedrock_fx_23_p02` | `nova_0.10` | 12414 | 12494 |
| `bedrock_fx_23_p03` | `absorb_0.30` | 9866 | 9851 |
| `bedrock_fx_23_p04` | `antigrav_0.20` | 2092 | 1480 |
| `bedrock_fx_23_p05` | `swell_grow_0.25` | 15 | 23 |
| `bedrock_fx_23_p06` | `swell_shed_0.12` | 115 | 135 |
| `bedrock_fx_23_p07` | `purge_0.14` | 3400 | 3096 |
| `bedrock_fx_23_p08` | `lift_0.08` | 3870 | 4383 |
| `bedrock_fx_23_p09` | `devour_0.12` | 5112 | 5054 |
| `bedrock_fx_23_p10` | `muzzle` | 4484 | 5995 |
| `bedrock_fx_30` | `potion_circle` | 1465 | 3191 |
| `bedrock_fx_31_p00_03` | `form_absorb_0.20` | 2021 | 2297 |
| `bedrock_fx_31_p04_10` | `form_dash_0.09` | 2056 | 1753 |
| `bedrock_fx_31_p11_14` | `form_hook_0.08` | 74 | 167 |
| `bedrock_fx_31_p15_17` | `form_roll_0.60` | 4994 | 7661 |
| `bedrock_fx_31_p18_21` | `form_spray_0.20` | 973 | 1336 |
| `bedrock_fx_31_p22_23` | `form_parry_0.06` | 6722 | 7297 |
| `bedrock_fx_31_p24_25` | `form_ambush_0.08` | 11313 | 11416 |
| `bedrock_fx_31_p26` | `form_worker_pure_0.07` | 2342 | 2605 |
| `bedrock_fx_32_p00` | `organ_steam_feather` | 1633 | 1645 |
| `bedrock_fx_32_p01` | `organ_steam_wing_gust` | 1338 | 1354 |
| `bedrock_fx_32_p02` | `organ_steam_prism` | 1129 | 1122 |
| `bedrock_fx_32_p03` | `organ_steam_halo_ring` | 585 | 600 |
| `bedrock_fx_32_p04` | `organ_steam_halo_beam` | 1221 | 1260 |
| `bedrock_fx_32_p05` | `organ_steam_claw_slash` | 25 | 24 |
| `bedrock_fx_32_p06` | `organ_steam_claw_slam` | 732 | 771 |
| `bedrock_fx_32_p07` | `organ_steam_claw_spikes` | 1774 | 1898 |

## GeckoLib：Photon 开启时的第三方模型

同一个 Photon ON 世界，测试依赖为 [GeckoLib 4.7.6](https://modrinth.com/mod/geckolib/version/DTo3uxPN) 与 [Critters & Companions 2.3.3](https://modrinth.com/mod/critters-and-companions/version/hLqwCsH1)。使用现场注册的 `OtterRenderer` 与 `FerretRenderer`，不是模拟模型。共 22 项检查，失败 0；核对 14 个画面。OFF 组没有装这两个模组，不能宣称相同条件下的 Gecko 两组对比。

- 水獭：64 个面，768 粒，14 色。两只同时转化后各自保留姿态与纹理，转向后姿态摘要不同；没有伤害的免疫命中及未形变玩家的普通攻击没有触发转化。[水獭原模型](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-native-before.png) · [第一只受击](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-actor-0-full.png) · [第二只受击](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-actor-1-full.png) · [两只同时](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-same-model-two-live-poses.png) · [转头与位移](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-animated-native-shape.png)。
- 发光标记启用后，左侧水獭显示原始网格与发光外沿；状态解除后同一实体恢复粒子模型，到期后回到原本外观。[发光回退](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-gecko-glowing-native-fallback.png) · [取消发光](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-gecko-recovered-from-fallback.png) · [恢复原模型](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-first-native-restored.png)。
- 雪貂：72 个面，634 粒，9 色。模型贴图与水獭不同。活体、倒地测得缩放皆 1.0，移除后仍有残粒，实际触发虫群回收。投影阶段跳过 171 次，主画面有 116 次提交；不能据此外推所有自定义缩放或所有 GeckoLib 生物。[雪貂原模型](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-second-native-before.png) · [雪貂受击](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-actor-2-full.png) · [雪貂粒子体](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-second-whole.png) · [倒地](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-second-pile-first-visible.png) · [移除后留存](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-retained-body-debris-after-entity-removal.png) · [回收](../../run/omni-oculus/omni-qa/screenshots/omni-native-1797249379510-external-mob-retained-body-gather.png)。
- 离线预置的两个模组文件现由测试入口每次做大小与 SHA-512 校验，避免 Gradle 首次执行把它们当成陈旧输出删除。两个依赖均只在测试启用时加载，不加入发行包。

```powershell
# 先按 Iris 文档准备本地测试文件。若 Gecko 测试缓存尚未命中，第一次不要加 --offline。
.\gradlew.bat -I gradle/omni-iris-fixtures.gradle -I gradle/omni-gecko-fixtures.gradle -PomniQa -PomniIrisQa -PomniGeckoQa -PomniPack=photon_v1.3b.zip -PomniPhase=SHADER_EXTERNAL_MOB,SHADER_OCULUS_LANES,SHADER_OCULUS_SKILL_DEPTH runClient
```

## 第二组：实操与补拍

世界 `omni-native-1797249536941`，[第二组日志](../../build/op121-qa-visual-b1.log)。与首轮使用不同的独立新存档。没有加载 Photon、Iris 或 GeckoLib。以下记录的服务器为同一台游戏客户端启动的集成服。

```powershell
.\gradlew.bat -PomniQa -PomniPhase=P4,P5,PURGE,SHADER_P4,SHADER_COMBAT_PORT,SHADER_P5_PARITY,SHADER_CLOUD,SHADER_SCOUT,SHADER_COMBO,SHADER_ORGANS,SHADER_FORMS,SHADER_BASE,SHADER_EYES runClient
```

### 15 个双元素反应

15 项各有一次正确反应回执，15 项玩法检验和 15 项绘制增量检查都通过。实机生存模式下，给测试角色预置材料，放置 300 点生命值的僵尸，使用与轮盘相同的选择、攻击入口。第一次攻击施加首元素，第二次攻击触发反应。测试每组在相同相对时刻拍一帧。**每组都能看到反应粒子，但 225、309、645、813 和 981 五个画面中头顶标记不全或不清楚。** 这是单次取景的限制，不能据此断言着色器本身有裁切问题。

| 元素 | 反应 | 触发 / 玩法判据 | 绘制增量 | 原图 tick 与观察 |
|---|---|---|---:|---|
| 蒸汽 + 水 | `FLASH_BOIL` | 已触发 / 失明✓ | 22 | [141](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-141.png) 蓝白上升光点及头顶水汽状图标 |
| 蒸汽 + 风暴 | `OVERLOAD_ARC` | 已触发 / 点燃或推离✓ | 23 | [225](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-225.png) 目标燃烧离地，橙紫粒子向外散开，头顶超出画面 |
| 蒸汽 + 脉冲 | `PISTON_BURST` | 已触发 / 击退✓ | 22 | [309](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-309.png) 红绿竖排粒子和推离目标，图标上沿在画外 |
| 蒸汽 + 灯 | `PYRO_SPORE` | 已触发 / 追加伤害✓ | 23 | [393](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-393.png) 目标起火，黄绿孢子、绿色顶标 |
| 蒸汽 + 琥珀 | `THERMAL_SHATTER` | 已触发 / 立即伤害✓ | 23 | [477](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-477.png) 紫金菱形顶标与碎片扩散 |
| 水 + 风暴 | `ELECTRO_CONDUCT` | 已触发 / 追加伤害✓ | 23 | [561](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-561.png) 蓝紫色头顶标和竖向水蓝链束 |
| 水 + 脉冲 | `HYDRO_HAMMER` | 已触发 / 立即伤害✓ | 22 | [645](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-645.png) 抬升、蓝色水滴与脚下彩粒，顶部标记不清 |
| 水 + 灯 | `VERDANT_BLOOM` | 已触发 / 累计伤害✓ | 18 | [729](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-729.png) 绿黄顶标和浅绿色粒带，目标同时有火焰 |
| 水 + 琥珀 | `QUICKSAND_FREEZE` | 已触发 / 减速✓ | 22 | [813](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-813.png) 橙蓝颗粒交错环绕，顶标上沿超出画面 |
| 风暴 + 脉冲 | `RAILGUN_BOOST` | 已触发 / 加速与击退✓ | 18 | [897](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-897.png) 目标远离，粉紫同心粒圈和白色中心 |
| 风暴 + 灯 | `CATALYZE_SURGE` | 已触发 / 再次攻击增伤✓ | 22 | [981](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-981.png) 绿紫图标、两侧紫色短弧，顶标上沿超出画面 |
| 风暴 + 琥珀 | `PIEZOELECTRIC` | 已触发 / 追加伤害✓ | 19 | [1065](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-1065.png) 紫色散射碎粒与悬浮金紫晶体 |
| 脉冲 + 灯 | `SPORE_SCATTER` | 已触发 / 立即伤害✓ | 23 | [1149](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-1149.png) 脚边绿黄孢子扩散及绿色顶标 |
| 脉冲 + 琥珀 | `CRYSTAL_SHATTER` | 已触发 / 立即伤害✓ | 23 | [1233](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-1233.png) 紫金菱形标与白色断裂线 |
| 灯 + 琥珀 | `GILDED_COCOON` | 已触发 / 追加伤害✓ | 22 | [1317](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-1317.png) 浮空目标包在黄白环形粒子中 |

[三元素连锁](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-1729.png) 实际收到感电、过载、闪沸三条回执，顺序与预期相同，能看到蓝绿颗粒和大面积白紫粒子。护盾和净化使用预置盈余。两轮净化分别消耗 4405、4385，结余均为 0，伤害检查通过；[第一轮](../../run/omni-qa/screenshots/omni-native-1797249536941-p5-1659.png) 和 [第二轮](../../run/omni-qa/screenshots/omni-native-1797249536941-purge-287.png) 只拍到燃烧目标与零散尾迹，不能证明整个净化过程的画面完整。

### 形态：逐项实际操作与同帧遮挡

第二组共 190 张原图，位于 `run/omni-qa/screenshots/`。其中 66 张形态图：27 张单独送包的对照、39 张动作阶段截图。动作阶段未直接发送特效包；对首次有效提交补拍，因此不同路径可能指向同一帧。**26 项实际绘制，不能写成 26 项完整视觉验收。**

| 编号 | 路径 | 实操绘制增量 | 原图 tick | 所见与限制 |
|---:|---|---:|---|---|
| 0 | `shell_absorb` | 46 | [805](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-805.png) | 白粒聚到躯干，正在转壳 |
| 1 | `shell_burst` | 41 | [882](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-882.png) | 白色外圈和向外散射的放射线 |
| 2 | `shell_guard` | 25 | [817](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-817.png) | 腰肩有白色折线护弧 |
| 3 | `shell_recover` | 27 | [868](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-868.png) | 甲壳复原，头侧有短白弧，未拍全回收轨迹 |
| 4 | `swarm_dash` | 34 | [1133](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1133.png) | 黄黑突进线与两侧金粒 |
| 5 | `swarm_sting` | 38 | [994](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-994.png) | 目标身旁少量黄点，单根刺不清 |
| 6 | `swarm_vortex` | 41 | [1053](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1053.png) | 黑金上卷的旋涡线清楚 |
| 7 | `swarm_release` | 46 | [1067](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1067.png) | 黑金贴地扩散环可辨 |
| 8 | `swarm_gather` | 136 | [1017](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1017.png) | 蜂群与作物同框，聚拢起始不清，1019 有明显飞散线 |
| 9 | `swarm_jab` | 74 | [1105](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1105.png) | 目标被金棕色细粒包围，尖刺本体不清 |
| 10 | `swarm_part` | 48 | [1144](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1144.png) | 黑金贴地分流，顶部有相邻方块粒子 |
| 11 | `ribbon_hook` | 32 | [1176](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1176.png) | 远墙底部短粉钩，纵深轨迹不完整 |
| 12 | `ribbon_lunge` | 41 | [1199](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1199.png) | 与缠绕同帧，目标占满第一人称视野，无法单独确认 |
| 13 | `ribbon_bind` | 47 | [1199](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1199.png) | 同上一帧。1208 能看见粉带一段，但无完整缠绕 |
| 14 | `ribbon_snap` | 34 | [1227](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1227.png) | 近景目标两侧有粉红散粒，断裂起止未拍全 |
| 15 | `ball_roll` | 75 | [927](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-927.png) | 橙白弧与碰撞、弹起同一瞬间，滚动模型另见 914 |
| 16 | `ball_hit` | 31 | [926](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-926.png) | 目标前有交叉白线、橙色炸开弧 |
| 17 | `ball_bounce` | 25 | [927](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-927.png) | 与滚动同帧，回弹贡献不能单独区分 |
| 18 | `water_spray` | 52 | [1264](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1264.png) | 蓝白水束和水面圈 |
| 19 | `water_surf` | 39 | [1309](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1309.png) | 水花、白沫与蓝色贴地浪 |
| 20 | `sand_dive` | 39 | [1336](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1336.png) | 沙色和青色同心环，处在前一水效果之后 |
| 21 | `sand_emerge` | 47 | [1351](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1351.png) | 黄沙从地面向上扬起，1357 可复核 |
| 22 | `ball_parry` | 0 | 无该项实操帧 | 两个 Java 版本均未找到球形弹反的正式调用，不删资源 |
| 23 | `paper_slip` | 22 | [968](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-968.png) | 白色纸片与身形切换同帧 |
| 24 | `handoff_ambush` | 31 | [1443](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1443.png) | 球体两侧黄绿色锯齿和金粒 |
| 25 | `handoff_shock` | 8 | [1498](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1498.png) | 远景白色圆环和中间土色多边圈 |
| 26 | `swarm_worker` | 38 | [1021](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1021.png) | 作物破碎与黑金轨迹同框，不能分离每一根工蜂线 |

补看固定时点：[914](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-914.png) 的滚动球位于怪物脚下，[1019](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1019.png) 见作物和黑黄粒子，[1208](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1208.png) 的丝带仍被近身目标遮挡，[1357](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-1357.png) 可见出沙环与向上抛出的浅色沙粒。技术对照改镜头后，[342](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-342.png) 的钩头、[398](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-398.png) 的束带、[594](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-594.png) 的沙圈主体能看清；[170](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-170.png) 和 [286](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-286.png) 仍很弱，[370](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-370.png) 冲刺带在屏外，[510](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_forms-510.png) 的少量变化不够确认回弹。不能用技术对照补算实际操作。

### 基础技能、实战与外件

- 基础 25/25。[wound-mound](../../run/omni-qa/screenshots/omni-native-1797249536941-base-shader-wound-mound.png) 在玩家左后落地，[wound-return](../../run/omni-qa/screenshots/omni-native-1797249536941-base-shader-wound-return.png) 有明显回流。第三人称 [rope-third](../../run/omni-qa/screenshots/omni-native-1797249536941-base-shader-rope-third.png) 可见到石块的细索，[rope-first](../../run/omni-qa/screenshots/omni-native-1797249536941-base-shader-rope-first.png) 近乎与视线重合，[rope-break](../../run/omni-qa/screenshots/omni-native-1797249536941-base-shader-rope-break.png) 有断开线头。替身 [decoy-return](../../run/omni-qa/screenshots/omni-native-1797249536941-base-shader-decoy-return.png) 和 [decoy-shatter](../../run/omni-qa/screenshots/omni-native-1797249536941-base-shader-decoy-shatter.png) 分别见浅色回流、彩色爆粒；[swarm-wrap](../../run/omni-qa/screenshots/omni-native-1797249536941-base-shader-swarm-wrap.png) 包住远处目标；[mixture-steam](../../run/omni-qa/screenshots/omni-native-1797249536941-base-shader-mixture-steam.png) 青白橙及 [mixture-free](../../run/omni-qa/screenshots/omni-native-1797249536941-base-shader-mixture-free.png) 红灰粒圈可区分。
- 战斗基础 10/10、外件实操 22/22、六元素与光束 13/13；中性第三人称束线被角色挡住，脆化的独立颜色不清。额外战斗分支 25/27，[脉冲侧射](../../run/omni-qa/screenshots/omni-native-1797249536941-combat-port-shader-pulse-branch.png) 和 [脉冲碎爆](../../run/omni-qa/screenshots/omni-native-1797249536941-combat-port-shader-pulse-shatter.png) 都未得到目标受伤或特效，目标仍是 300 HP。
- 外件 44/44；8 个专用程序绘制增量为 208、171、317、43、114、67、320、480。第一人称补拍：[飞羽](../../run/omni-qa/screenshots/omni-native-1797249536941-organ-01b-feather-flight-first.png) 已进入命中段，[钉入](../../run/omni-qa/screenshots/omni-native-1797249536941-organ-02b-feather-planted-first.png) 白色命中簇，[召还](../../run/omni-qa/screenshots/omni-native-1797249536941-organ-03b-recall-first.png) 三条白弧，[神环齐射](../../run/omni-qa/screenshots/omni-native-1797249536941-organ-12b-halo-volley-first.png) 远端光圈与晶体。未独立确认羽毛完整飞行和整束光路。详见 [分项记录](neo121-native-organ-visual-review.md)。

### 眼缘与视角

眼缘 10/11。[30](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_eyes-30.png) 人形静止探针无色差，[44](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_eyes-44.png) 形态切换、[62](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_eyes-62.png) 转向分别改变 12,782、109,446 个采样像素；[91](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_eyes-91.png) 实际接触灵魂沙有青色下沿（22,874），穿灵魂疾行鞋无第二次适应；[126](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_eyes-126.png) 第三人称不绘边，[132](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_eyes-132.png) 预设成长状态有浅色星点（585），[141](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_eyes-141.png) 已回原视角。中心区域 5 次测量均无变化。t13 的空手检查没有记录到手臂回调，后续截图里手持细雪桶；原版持物不保证调用空手臂渲染事件。

### P5 的额外衔接，不等同 15 种双元素反应

本轮 6/10：[44](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_p5_parity-44.png) 踩击伤害与绘制通过，第一人称未拍到完整冲击；[95](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_p5_parity-95.png) 回甲有紫白碎粒；[135](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_p5_parity-135.png) 琥珀铺展清楚；两名测试目标均在湿区，主目标湿区检查通过。[166](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_p5_parity-166.png) 未检出所需光环，[188](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_p5_parity-188.png) 未检出四段湿传导且次目标仍为 300 HP，[216](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_p5_parity-216.png) 未检出泥沼。[252](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_p5_parity-252.png) 紫白云迹与 [282](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_p5_parity-282.png) 青白蒸汽墙均有绘制。测试没有人为发送这些特效包。

### 侦察、龙息云与连招

- 侦察 17/18。[28](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_scout-28.png) 的视野内有半透明近景模型，[70](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_scout-70.png) **视野中下部被大片青色平面挡住**；[93](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_scout-93.png) 阻挡红框、[314](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_scout-314.png) 可用绿框、[344](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_scout-344.png) 传送收拢线可见。阻挡期间测得 98，断言写死 100，未取得本阶段开始时的基准值；前一场消耗和被动恢复都可能影响读数。不能由此直接断言误扣 2。后续预扣后剩 76、遇墙退款回到 100、合法合体剩 76。
- 龙息云：真实拟态施放，模式 30/2 计数 84，[55](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_cloud-55.png)、[69](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_cloud-69.png) 见粉白双地圈与紫色粒子。连招 10/10 有绘制，使用真实形态输入、预置伤害和补发的命中回执，仅 9 张固定截图；[343](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_combo-343.png) 的琥珀与冰色双带明显，其余 8 帧不足以单项确认。见 [战斗、侦察与外件分项记录](neo121-native-b1-combat-visual-review.md)。

## 第三组：三个场景的独立新存档复测

世界 `omni-native-1797250257362`，见 [重测日志](../../build/op121-qa-visual-retest-2.log)。只选择了三个场景，按战斗→眼缘→P5 衔接顺序运行；共 40 张原图（24 + 8 + 8）。与前两组合计 308 张普通客户端截图。前一条复测命令在测试类编译时遇到重复 case 207，合并检测分支后才运行本组。没有改正式玩法、放宽断言或用渲染指令补结果。

```powershell
.\gradlew.bat -PomniQa -PomniPhase=SHADER_COMBAT_PORT,SHADER_EYES,SHADER_P5_PARITY runClient
```

- **战斗 27/27**。两次跟踪都见石面碰撞，反射线与目标包围盒相交。[侧射](../../run/omni-qa/screenshots/omni-native-1797250257362-combat-port-shader-pulse-branch.png)可见反射点附近的红绿弧粒，生命值 300 → 295.5；[碎爆](../../run/omni-qa/screenshots/omni-native-1797250257362-combat-port-shader-pulse-shatter.png)有红绿方标与扩散线，生命值降为 289.5。首轮失败没有在此新存档复现，**不能说生产问题已修复**。
- **眼缘 11/11**。增加空手条件和第 13 tick 的原图，槽位本来即为空，日志同时满足 `mainEmpty=true drawn=true`，[粒子手臂](../../run/omni-qa/screenshots/omni-native-1797250257362-shader_eyes-13.png)可见。[转向](../../run/omni-qa/screenshots/omni-native-1797250257362-shader_eyes-62.png)、[灵魂沙](../../run/omni-qa/screenshots/omni-native-1797250257362-shader_eyes-91.png)和[星芒](../../run/omni-qa/screenshots/omni-native-1797250257362-shader_eyes-132.png)均有颜色变化且中心保持不变。不等于已测全部持物和动作。
- **水洼衔接仍 6/10**。双方均处于湿区，形态为人，切换水、风暴、琥珀均成功。在 159、166、181、188、207、216 六个时点，主次目标均为 300 HP。[水光环](../../run/omni-qa/screenshots/omni-native-1797250257362-shader_p5_parity-166.png)、[四段传导与次目标受伤](../../run/omni-qa/screenshots/omni-native-1797250257362-shader_p5_parity-188.png)、[泥沼](../../run/omni-qa/screenshots/omni-native-1797250257362-shader_p5_parity-216.png) 4 项均未通过，图中只有先前铺开的琥珀地面和零散粒子。需要先区分测试输入、命中与反应触发，不宜直接归因于着色器。

## 本轮移除范围

- 从项目工作树中移除 4 个未接入的 NeoForge MDK 示例文件，清掉构建脚本中相应的老示例排除项、空依赖示例及无关说明。
- 旧版 Forge 专用的 `omni-gecko.gradle`、`omni-oculus.gradle`、`omni-userpacks.gradle` 不适用于 1.21.1，已由 NeoForge 专用的独立测试入口替代。未移除画面、几何采集、兼容 Mixin 或回环测试代码。
- 移除原界面已不再引用的 `GrainHud`、`WheelArt`、`WheelPinScreen`。用于旧轮盘槽位迁移的读取逻辑仍在。移除 137 行无引用导入和两处未使用的 `SILVER` 常量。
- **保留**事件注册、动态类加载、网络分发、反射/兼容路径、第三方模型回退及缺少已知触发入口的特效。没有以“某一轮未出现”为由直接删资源。

## 清理后的发布构建

- 不带 QA 参数的 [正式构建](../../build/op121-qa-clean-release.log) 在 52 秒内完成，13 组独立回归通过。产物 [omniparticles-neoforge-1.21.1-1.0.9.jar](../../build/libs/omniparticles-neoforge-1.21.1-1.0.9.jar)，19,009,132 字节，SHA-256 `fa9ea53628a527913b6aeeb880fd59e83cb60cd6b957d1cf0606f60f4fc6cab8`。
- ZIP 校验通过，1,152 项互不重复；643 个类，52 个专用技能着色器、199 张界面 PNG。未打入开发测试类、已移除的三份旧界面类或第三方测试模组。旧模板的 `assets/omniparticles1_21_1/` 仅为空目录，未包含文件。327 份主代码和 Mixin 逐个匹配到编译后的类文件。
