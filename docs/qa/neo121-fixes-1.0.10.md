# OmniParticles 1.0.10：水洼、蜂群侦察与球形弹反复测

2026-12-14 · NeoForge 21.1.268 / Minecraft 1.21.1 · Windows，JDK 21，RTX 4060 Laptop。使用隔离存档和实际游戏客户端，未加载外部光影。下文只覆盖这次复测。[1.0.9 原始对照](native-1.21.1-20261214.md)保留原结果。

## 1. 水洼衔接：6/10 → 10/10

**原因**：切换基础形态时，`SpecialSkills.changed` 无条件抑制主技能。回到人形时，玩家仍能切元素，但发出主操作时不会再走之前选好的解构技能。此前的两轮测试都出现了“双方在湿区，血量却不动”。

**修复**：保留玩家在主技能、本体、外件间作出的选择；切形照常取消已按住的操作，不让光束自行续起。主技能在非人形仍由 `CombatHooks` 停用，离开受支持的基础形态仍清理选择。`HudPrevious` 只读当前真正可用的主技能。未改动伤害、配方、冷却或联机协议。

[合并实机日志](../../build/op121-fix-combined.log)，世界 `omni-native-1797250995605`。两个目标分别为主目标和同一虚拟湿区内的次目标。以服务端数值为准，HP 四舍五入到三位。

| tick | 事件 | 主目标 HP | 次目标 HP | 证据 |
|---:|---|---:|---:|---|
| 159 | 回人形并选择水 | 300 | 300 | 主技能和焦点均为 `deconstruct`，主操作 `ready` |
| 166 | 水击 | 298.635 | 300 | [水光环](../../run/omni-qa/screenshots/omni-native-1797250995605-shader_p5_parity-166.png)：检出水属性环 1 个 |
| 188 | 风暴传导 | 293.590 | 295.649 | [传导](../../run/omni-qa/screenshots/omni-native-1797250995605-shader_p5_parity-188.png)：四段标记、目标间的蓝粒和次目标受击闪红 |
| 194 | 风暴结束前检查 | — | 291.969 | `OMNI_QA_P5_CONDUCT_SECOND wetPath=true`，早于琥珀攻击 |
| 216 | 琥珀 | 286.896 | 290.320 | [泥沼](../../run/omni-qa/screenshots/omni-native-1797250995605-shader_p5_parity-216.png)：模式 27/1 绘制计数由 t207 的 175 变为 197 |

其余项目为[落地踩击](../../run/omni-qa/screenshots/omni-native-1797250995605-shader_p5_parity-44.png)、[回甲](../../run/omni-qa/screenshots/omni-native-1797250995605-shader_p5_parity-95.png)、[琥珀铺展](../../run/omni-qa/screenshots/omni-native-1797250995605-shader_p5_parity-135.png)、主目标湿区判定、[风暴云](../../run/omni-qa/screenshots/omni-native-1797250995605-shader_p5_parity-252.png)和[蒸汽墙](../../run/omni-qa/screenshots/omni-native-1797250995605-shader_p5_parity-282.png)。10/10 是原测试的机制、回执和绘制判断；例如 t166 人物头顶靠近画面上缘，不能凭这张图说整圈都拍全。单独的 P5 双元素矩阵在同次启动中也通过了 **15/15 触发、15/15 行为**，不并入这十项。

## 2. 蜂群侦察：17/18 → 18/18

[侦察日志](../../build/op121-fix-scout.log)，世界 `omni-native-1797250902663`。原先扫描时，模式 9 的启动光环在镜头近处投影为巨大的青色方块。只对该模式的 0–103 号启动粒子限制近镜头时的投影尺寸并在近裁面淡出，未关闭远处标记或专用侦察边框。

- [修复前 t70](../../run/omni-qa/screenshots/omni-native-1797249536941-shader_scout-70.png) → [修复后 t70](../../run/omni-qa/screenshots/omni-native-1797250902663-shader_scout-70.png)：相同 1100 × 660 分辨率下，RGB (102,255,235) 的像素从 467,955（64.46%）变为 0。人工看图确认中心道路和准星恢复，外围分段色框及标记保留。颜色统计只比较这一对图，不代表没有其他青色元素。
- 另看[离体近景](../../run/omni-qa/screenshots/omni-native-1797250902663-shader_scout-28.png)、[受阻红框](../../run/omni-qa/screenshots/omni-native-1797250902663-shader_scout-93.png)、[可用框](../../run/omni-qa/screenshots/omni-native-1797250902663-shader_scout-314.png)与[合体收束](../../run/omni-qa/screenshots/omni-native-1797250902663-shader_scout-344.png)。离体初期仍能看到出发处半透明模型，与 t70 大块挡屏是两件事。
- 阻挡检查改为比较同次操作的服务端数值，计入每 40 tick 的正常恢复并排除已开始合体的情况。按下前、长按中、释放后（服务端 tick 190、198、202），阻挡都成立，资源 **100 → 100 → 100**。原先的 98 缺少操作前基准，不能反推曾经误扣。实际预扣后遇到新墙退回 100，合法合体后余 76。生产扣费规则未改。

## 3. 切形后，主操作不会丢失或抢回

`HANDOFF_FOCUS` **12/12**，同一合并实机日志，按服务器同步回来的形态、已装备主技能、焦点与按键阶段判断。测试仅发送正常客户端意图。不靠修改角色存档或直接赋值焦点。

1. [主操作已按下](../../run/omni-qa/screenshots/omni-native-1797250995605-handoff_focus-25.png)时从人形切压块，松开再回人形。[回到主技能](../../run/omni-qa/screenshots/omni-native-1797250995605-handoff_focus-45.png)后状态是 `ready` 而非仍在发射。压块时看不到不可用的主技能。
2. 主动选择本体，再切水洼、回人形。[回到本体](../../run/omni-qa/screenshots/omni-native-1797250995605-handoff_focus-78.png)时主技能仍装备，但没有抢走本体操作。
3. 选神环、切压块、回人形。[神环仍有焦点](../../run/omni-qa/screenshots/omni-native-1797250995605-handoff_focus-110.png)；主动切回解构后正常可用。还原原版身体后，相关焦点清空。

## 4. 丝带：改取景，不改技能或正式相机

用两个真实动作场景替代上次被近身目标挡满的取证角度。固定侧位只用于 QA，未关闭深度测试、未强制发送技能特效包。

- 单独突刺：[390](../../run/omni-qa/screenshots/omni-native-1797250995605-ribbon-lunge-only-390.png)、[392](../../run/omni-qa/screenshots/omni-native-1797250995605-ribbon-lunge-only-392.png)。无近身敌人，粉白的带状弧线成对展开，身体向前拉长。12 号绘制增量 11、17；两帧缠绕绘制增量都为 0。
- 双目标缠绕：[428](../../run/omni-qa/screenshots/omni-native-1797250995605-ribbon-bind-side-428.png)、[430](../../run/omni-qa/screenshots/omni-native-1797250995605-ribbon-bind-side-430.png)。目标身体侧面可见多层粉白色环带，后帧上层环收拢。13 号绘制增量 11、17。此处说明能看清两个动作，不是逐帧验证每个目标的全部粒子。

## 5. 球形弹反：使用方法和边界

默认键位：在有支撑的地面按 **C** 变为「压块」，按 **L** 锁格，再按 **R** 打开「万象轮盘」，选择「基础形态 → 陀螺球」。成功切形后有 **80 个游戏 tick（正常速度下 4 秒）** 的弹反时间。直接选择普通陀螺球不触发，友方箭不反弹。

基岩版 `phase_handoffs.py` 读取 `spikes` 标记，`base_phases.py` 处理反弹，但在对照的源码中未查到正常游戏授予该标记的入口。因此用已有的压块锁格切球动作来授予窗口，这是 Java 的补接方案，并非声称基岩版已经使用同一快捷键。独立的 `forms/BallParry.java` 只负责服务端判定和反向；保留原箭和发射者，把速度改成 `(-vx, abs(vy)+0.25, -vz)`，同一支箭 10 tick 内不重复发效果、不给重复收益。处理范围为普通箭类和光灵箭；本次实机用普通箭。切走即失效，普通滚动不会续期。

第一轮合并测试：[亮白弹反](../../run/omni-qa/screenshots/omni-native-1797250995605-shader_forms-1445.png)、[弹反后回血和 +30](../../run/omni-qa/screenshots/omni-native-1797250995605-shader_forms-1447.png)。正例已观测到原箭反向且取消了原碰撞，命中前后生命值并不相等；图中生命上升，不能据此认定受到伤害。此外，新增测试提前结束拟态隐藏，24 号伏击缺少 40 tick 的真实准备时间。因此这一轮不作为 27 项全通过的结论。

复测采用完整时间段：拟态在动作 tick 606 锁格，650 切球；接着独立检查放大压块的落地冲击，712 还原原版身体，再在普通尺寸下独立测试三支箭。除了真碰撞、速度、原箭和发射者校验，测试按箭及玩家 UUID 记录 `LivingIncomingDamageEvent`、`LivingDamageEvent.Post` 和前后生命值，要求正例没有该箭的受伤或扣血事件且生命不下降。测试未向生产注入弹反标记，也不直接触发 22 号特效。

**独立复测：27/27 个效果通过正式动作触发，三种弹反条件全部通过。** [单轮形态日志](../../build/op121-fix-forms-retest.log)，世界 `omni-native-1797251579393`。测试先独立执行渲染探针，再用正式玩家输入和真实服务器碰撞测动作。下表和证据索引仅使用后者（`directPacketsDuringGame=false`）；箭和目标由测试场景布置。

| 入射情形 | 服务器碰撞 | 受伤请求 / 实扣事件数 | 玩家生命变化 | 22 号绘制 |
|---|---|---|---|---:|
| 普通球形，敌方普通箭 | 未取消、不反弹 | 1 / 1 | 20 → 19 | 0 |
| 锁格切球，绑定己方宠物的普通箭 | 未取消、不反弹 | 1 / 1 | 19.833 → 18.833 | 0 |
| 锁格切球，敌方普通箭 | 原碰撞取消，原箭反向，发射者保持不变 | 0 / 0 | 18.833 → 19.457，吸收从 0 到 4 | 观察点 13，全程 22 |

正例在[触发帧](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1545.png)至[后续帧](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1547.png)可见球体四周的白色放射短线及 +30 提示。生命和吸收记录用于区分其他恢复与箭伤，不能据此推导每次弹反都会恢复固定数值。两项负例只要求不弹反，并不意味着友方伤害免疫。本轮也复查了[空地突刺](../../run/omni-qa/screenshots/omni-native-1797251579393-ribbon-lunge-only-390.png)和[侧面缠绕](../../run/omni-qa/screenshots/omni-native-1797251579393-ribbon-bind-side-430.png)，与合并轮的两个动作一致。

### 形态动作证据索引

下列为实际操作阶段新增的绘制次数，以及首次观测到绘制后延迟两 tick 存下的对应画面。同一帧可能包含多个效果，故行数不是独立图片数量。

| 编号 | 效果 | 绘制次数 | 实机帧 | 观察与边界 |
|---:|---|---:|---:|---|
| 0 | `shell_absorb` | 53 | [805](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-805.png) | 壳体正侧面可见亮白碎粒，和身体叠加。 |
| 1 | `shell_burst` | 52 | [882](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-882.png) | 外圈白色粒子向地面和两侧扩开。 |
| 2 | `shell_guard` | 32 | [817](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-817.png) | 胸前白弧与两侧电光可见。 |
| 3 | `shell_recover` | 34 | [868](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-868.png) | 该帧回收层很淡，不能单凭这帧确认完整形状。 |
| 4 | `swarm_dash` | 33 | [1134](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1134.png) | 可见黑金色的放射长线。 |
| 5 | `swarm_sting` | 37 | [995](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-995.png) | 命中目标较远，与目标重叠，单帧不能分离刺击。 |
| 6 | `swarm_vortex` | 40 | [1054](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1054.png) | 黄黑漩涡从地面卷向高处。 |
| 7 | `swarm_release` | 46 | [1067](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1067.png) | 水平铺开的黑金粒子带可见。 |
| 8 | `swarm_gather` | 100 | [1021](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1021.png) | 与 26 号同帧，作物碎屑和蜂群可辨，采集线不单列。 |
| 9 | `swarm_jab` | 97 | [1101](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1101.png) | 目标身上出现密集的褐色粒子，刺击细节难以单独分开。 |
| 10 | `swarm_part` | 26 | [1145](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1145.png) | 上下两层粒子散开，前景有大块身体粒子。 |
| 11 | `ribbon_hook` | 31 | [1176](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1176.png) | 粉白丝带钩连至石柱。 |
| 12 | `ribbon_lunge` | 80 | [1179](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1179.png) | 侧视，低位螺旋向前推进，见第 4 节。 |
| 13 | `ribbon_bind` | 46 | [1217](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1217.png) | 侧视，粉白环带包裹目标，见第 4 节。 |
| 14 | `ribbon_snap` | 33 | [1228](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1228.png) | 环带上方散开，有缠绕残留。 |
| 15 | `ball_roll` | 72 | [928](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-928.png) | 与碰撞、回弹效果叠加，不能凭一帧拆分。 |
| 16 | `ball_hit` | 31 | [927](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-927.png) | 目标前交叉白光，与滚动和回弹叠加。 |
| 17 | `ball_bounce` | 24 | [929](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-929.png) | 地面橙线及白光，与撞击相邻。 |
| 18 | `water_spray` | 52 | [1264](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1264.png) | 蓝白立柱及地面水环。 |
| 19 | `water_surf` | 39 | [1309](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1309.png) | 前方水花呈扇形向两边打开。 |
| 20 | `sand_dive` | 39 | [1336](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1336.png) | 脚下浅黄色沙环与残余蓝圈叠加。 |
| 21 | `sand_emerge` | 46 | [1351](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1351.png) | 米黄色沙簇向两侧喷开。 |
| 22 | `ball_parry` | 22 | [1546](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1546.png) | 陀螺球外侧白色放射状短光线，另有当支箭的服务端记录。 |
| 23 | `paper_slip` | 21 | [969](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-969.png) | 纸片躲闪与球形弹反用不同编号。 |
| 24 | `handoff_ambush` | 30 | [1444](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1444.png) | 隐藏后切球，石块前下方可见金色箭头状闪光。 |
| 25 | `handoff_shock` | 34 | [1498](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1498.png) | 落点周围大范围浅色波纹，和旧拟态碎粒同框。 |
| 26 | `swarm_worker` | 37 | [1021](../../run/omni-qa/screenshots/omni-native-1797251579393-shader_forms-1021.png) | 与 8 号同帧，作物碎屑两侧可见黑黄蜂粒。 |

## 复现

在项目根目录用 JDK 21 依次运行，每次等上一实例完全退出；不需要修改常用存档，也不需要手动创建地图。

```powershell
.\gradlew.bat --offline -PomniQa -PomniPhase=SHADER_SCOUT runClient
.\gradlew.bat --offline -PomniQa "-PomniPhase=P5,SHADER_P5_PARITY,SHADER_FORMS,HANDOFF_FOCUS" runClient
.\gradlew.bat --offline -PomniQa -PomniPhase=SHADER_FORMS runClient
.\gradlew.bat --offline build
```

定位证据时，分别查 `OMNI_SCOUT_RESULT`、`OMNI_QA_P5_PARITY`、`OMNI_P5_MATRIX_RESULT`、`OMNI_HANDOFF_RESULT`、`OMNI_RIBBON_SIDE`、`OMNI_FORM_PARRY_CHECK` 和 `OMNI_FORM_SHADER_GAMEPLAY_RESULT`。仅有 `BUILD SUCCESSFUL`、`driverError=false` 或 `OMNI_FORM_SHADER_RASTER_RESULT visible=27/27 directPackets=true` 不能证明实战通过。截图与日志为本机运行结果，清理 `build` 或 `run` 后相对链接可能失效。正式包不需要 `-PomniQa`。

本轮不宣称多人、独立服务器、外部光影或基岩版逐帧复验。两个 Java 版本的弹反由各自版本独立验证，本文只列 NeoForge 1.21.1。
