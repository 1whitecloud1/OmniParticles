# 基础粒块、侦察和屏幕效果核查（FX 0–12）

源：`resource_pack_2c9bd536/shaders/glsl/voxel_morph_fx.vertex` 中 `VM_FX_BASE`；生产参数来自 `VoxelMorphScripts/client/grains/{fx,kinds,objects,marks,screen}.py`。目标：Forge 1.20.1 已打包 JAR，不把源代码已经抄到共享文件当成接入。客户端与 Gradle 都只加载 FX 7、13–16、18–19、24–25；FX 7 加载多种计算，但 Java 生产仅用 param=4，不能因此给 param 0–3 通过。

| 编号/效果 | 基岩触发与应有画面 | Java 实际替代/状态 |
|---|---|---|
| 0 伤粒堆 | `wounds.py` 生成 shard；飞散速度、30–80 粒、粒号 2 段、主角配色、到期散去 | **近似**：`WoundRecovery` 有可回收粒号、伤粒定期发 4 个原版粒子；立体着色粒块堆及所有阶段未接 |
| 1 回归旋收 | 伤粒回伤口/补缝，圆轮回肩，替身回胸，眼回头；追随身体和可选补缝尾 | **近似/缺**：`WoundRecovery`、`Decoy` 以原版粒子直线回收；替身/伤粒没有旋收和补缝，圆轮与眼回收未见可达生产入口；不同于已做的死亡重组 |
| 2 飞圆轮 | `kinds.Disc` 飞出、悬停、返回、接住/材质与蓄力相位 | **源生产未确认/Java 未接**：当前基岩客户端有分支，未在现行 BP 查到直接的 disc 生产者；不是 Java 羽投射体或唱片 |
| 3 掷粉云 | `kinds.Cloud` 从掷出方向扩散，寿命同步 | **源生产未确认/Java 未接**：基岩客户端与历史 throw/dust 对应，现行 BP 未找到明确生产者；普通烟雾或迷彩亮点不算 |
| 4 飞索与脉冲缎带的持续绳 | `kinds.Rope/Rail`，手点/墙面或实体、长度松弛产生下垂、张力、粒号/着色；缎带固定两端 | **近似**：`Tether` 是金色直线粒子；`RibbonSnare` 线段是 END_ROD。变体 Mode 13 电链/藤不能作为这两种 Mode 4 的证据 |
| 5 飞索断裂 | `Rope.leave` 用最后绳形保留 0.4 秒断裂；包含起/落手位置与原受力 | **未接**：Java 回收和解除机制存在，但没有此余效；不把 Mode 13 清场当作断裂动画 |
| 6 侦察眼 | `scout.py` + `kinds.Eye`，飞行速度、能否落地、回收，侦察者自己的镜头内隐藏实体 | **未接**：Java 有粒号常量 `SCOUT`，未发现实际侦察技能、投射眼与有效落地点发送；不是 Java 缺官方实体所致 |
| 7/0 圆轮爆裂 | `objects.py` 接 disc_burst，粒子追肩，0.8 秒 | **源生产未确认/Java 未接**：没有现行 BP 直接 cue，不能借 Mode 7 已加载算通过 |
| 7/1 粉尘点燃 | `objects.py` 接 dust_ignite，0.7 秒 | **源生产未确认/Java 未接**：现行 BP 未找到此消息发送，不能用反应过热蒸爆替代 |
| 7/2 替身破裂 | `decoy.py` 发 decoy_break，以本体皮肤及粒号追胸，1 秒 | **近似**：Java `Decoy` 实体回收、REVERSE_PORTAL/POOF/直线存在，原着色器和受伤到回收整段未接 |
| 7/3 壳核爆发 | `mixtures.py` 发送真实配方、半径，1.2 秒、两种材质色、第一人称调节 | **近似**：Java `InfusionActions.burst` 有真实伤害/判定；原版粒子视觉，不发 shader mode 7 param3。既有独立生存证据证明玩法不等于原画面 |
| 7/4 形态元素变体 | `variant_fx`，12 种轮廓与多配方 | **另册**：见反应/变体总表，不能把这一项推广到前四项 |
| 8 粉印/脚印 | `marks.py` 取 throw/beacon.dust，最多 8 个标记，褪去、第一人称压低 | **源生产未确认/Java 未接**：鞋下粒子、粉雪、水洼脚印都不是此效果 |
| 9 侦察发现地图/标记 | `marks.py` 从私有 scout_marks 与 variant_pings 取真实方块/生物，深度常过；基岩 `service.py` 明确发送两种标记 | **未接**：Java 没有该标记的 GPU 入口；目标扫描/反光侦测不等同于寻找矿物和动体的私人图层 |
| 10 面前粉尘 | `screen.py` 读取 private.powder.face_until；屏幕宽高比、摇头衰减 | **源生产未确认/Java 未接**：基岩客户端已有着色、BP 此状态生成未确认；Java 有通用 overlay 分支但未注册模式、没有生产发送 |
| 11 侦察镜框 | `scout.py`/screen.py 私有速度线、可落地色、预警、转移阶段 | **未接**：Java 无对应侦察状态 -> 屏幕 shader；不是普通受伤叠层或手持显示 |
| 12 蜂团缠绕 | `phase_swarm.py`/kinds.Wrap 的目标包络、夹带，被借粒号随移动 | **近似**：Java `SwarmMotion` 有缠绕机制及 POOF/CLOUD 等效果，但无包络染色、跟随粒块的 FX 12 |

“源生产未确认”不是确认废弃。客户端接收器、测试发包或闲置资源不是用户可用性的证明；暂不把这些项目混入确认缺失的活动特效总数。上述非特定实体的玩法/着色器不因 Java 缺少 1.21 生物而排除。
