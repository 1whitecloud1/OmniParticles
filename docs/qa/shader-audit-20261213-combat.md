# 万象微粒：战斗与武装着色器逐项审计（2026-12-13）

范围：`@2d` 网易基岩原资源/服务端 → `@op` Minecraft Java 1.20.1 / Forge 47.4.29。以原 shader dispatch 和生产发送者为准，不按技能名猜模式。仅审查，未更改游戏代码、存档或成品；不把 Java 1.20.1 没有载体的实体当作失败样本。本表各战斗、外器官、飞索、侦察和药水路径本身不依赖补那些缺失原版物种。

## 硬结论与证据等级

这部分没有任何一个完整技能族能标「基岩版全部画面已移植」。正式审计的 13 个源模式（18–23、26–32）里，**只 18、19 两个有生产原着色器连通**，而且各有未覆盖子分支；其余 11 个原模式未接入。不能把普通粒子、功能命中、静态 GLSL 文件或测试直发渲染包当成原版效果完成。

- **同机位**：原材质 dispatch 的对应分支与 Java 生成程序同纹理、相机、时钟和输入在桌面 OpenGL 实际绘制并读回。只证明这些输入，不证明游戏镜头、同步、光照和实时同屏。
- **实机原 shader**：在 Forge 生存隔离存档走用户实际动作对应的客户端意图包，核对着色器真链接、绘制与截图。绘制计数本身不保证在构图内可见。
- **近似**：真实动作可能已实现，但表现用 Java 原版粒子、自己的方块模型或 HUD，不使用对应源 shader。
- **仅源/固定分支**：原函数在 Java 拼接 GLSL 中，可能已有 `OMNI_FIXED_MODE` 调度，但没有逐模式资源和注册/生产发送。因此不能记作编译通过，也不能记作实机可触发。
- **缺失**：机制或该视觉路径在 Java 无生产实现；不是「测试尚未看到」的同义词。未知项单独保留。

核对 `build.gradle:221`、`render/bedrock/BedrockFxRenderer.java:35` 与成品 JAR 实际 ZIP：**只打包并注册 07、13、14、15、16、18、19、24、25**。JAR SHA-256 `db5ed2685edb5b86dad0aaa15851cf2185408f5ecb0d57163c8e753adaf59725`。共享 `bedrock_fx.vsh:11496–11527` 有未开启的 26/27/28/31/32 分支；17、20/21/22/23、29/30 在全量源码 dispatch 存在，但没有专用分支。实际生产 `BedrockFxWire` 发送端只覆盖上述九个模式；对照时排除了 `src/qa` 的直接送包。原单一大程序曾在 RTX 4060 因指令上限**链接失败**，旧 `omni-native-1797155711982` 的 11/11 是假阳性，作废。

## 18–23 / 邻接 17：主战斗模式

基岩坐标和参数来源：`client/grains/combat_fx.py`、`combat_kinds.py` 将服务端对象/事件转成 30 Hz 时间、模式参数和三个向量，以脚点、命中/手/胸等锚点的模型像素计。Java 代码以下均相对 `src/main/java/com/whitecloud233/modid/omniparticles/`。

| 源模式 / 独立分支 | 基岩原 GLSL 和实际触发 | Java 当前表现与判定 |
| --- | --- | --- |
| 17 外卷微粒风暴 | `fx_swell.h:stormRing`；`server/particle_skills/swell.py` 提交两个碎屑圈、压缩档/阶段、最近 4 块取色，圈 0 至多 3 条持续抽丝；第一人称可隐藏碎屑但保留束 | `ElementSurplus` 有盈余、压缩、碰撞数据和护身提示。没有随盈余更新的双圈、碎屑/压缩分支与三束，无 mode17。 |
| 18 中性主束 | `fx_combat.h:deconBeam` 射束、剥离、沿弧回胸；`deconstruct.py:136,169,336` H 按住，`combat_kinds.DeconBeam` 手、胸、命中与连续年龄 | `Deconstruction`→`DeconstructVisual`→槽 18，生存实机真绘制；无目标不发、有效命中、抬手清掉、持续更新不重置年龄已测。固定同机位 0.15/0.45/1 秒三个**中性、观察者**样本全像素一致。未逐验过载、中远距运动、多人相机。 |
| 18 六个元素的主束 | `fx_combat_beams.h:elementBeam`：steam/storm/pulse/lantern/water/amber 的主束是六款不同造型，含自由芯/过载修饰 | 六个实际装备改用原 mode18 的 param 0 和配方 word，均在 Forge 真链接/绘制；有实机截图，不是六个同机位过载/自由芯对照。只共用范围 12 / .24 宽扫线；未移植蒸汽扇形侧接触、潮湿水束延伸或盈余/配方各自射程，故端点/覆盖区域不等价。 |
| 18 侧束 1–4 | `combat_mods.BEAM_SEGMENTS`：1 雷霆跳连、2 脉冲反弹、3 圣光友军回复、4 水流穿透；`beam_paths.reflect/water_tail`、`beam_effects.pulse` 算原端点后下发 | 函数在已打包的 18 程序中，但 `DeconstructVisual` 的生产发送只传 param 0。脉冲墙面只终止主束，未第二腿；P5 元素反应的连锁粒块不算此四种。四条分支均未挂接。 |
| 19 脆化悬片、叠层元素徽标 | `fx_combat.h:brittleShards`/ `fx_combat_beams.h:elementBrittle`，`combat_kinds.Brittle` 脚点与碰撞身高，命中积累后每对象持续刷新，朝向/大小与近景规则不同 | `BrittleVisual` 真送 mode19；H 松开仍有标记、J 确认引爆清标已实机读到。离屏中性 1/3/6 层三案例完全一致，**不等于 Java 生存可叠 6**。基岩琥珀可 6 层/绑定，Java 一律 5；6 个配方徽标、自由芯、两个施法者叠同一实体的显示、目标运动插值未逐验。源超小目标（眼脚差 ≤0.1）默认 1.8，Java 仅 ≤0 走该默认；近景 faint 资格也不等价。 |
| 20 物质炮环绕弹 | `orbitBlock`；`cannon.py` 取样充格，`combat_kinds.OrbitBlock` 按槽插值跟脚点，附连背细丝；原方块 0–511 行六面 atlas/否则纯色、同源强化接缝、六配方饰件 | `MatterCannon.java:68–120` 可装载并以材料碎粒表示环绕；无立方体六面贴图、背线、配方饰件和槽平滑过渡，无 mode20。 |
| 21 炮弹/融合陨星 | `cannonShot`/ `fx_combat_rounds.h`；`cannon_rounds.py` 移动对象接触停，普通/融合两种，石/普通碎片、冰雪花、砂扬尘、熔岩火花、金属锥、弹性液滴；覆盖六元素尾迹/强化接缝和过载陨星环 | 单发和融合实际命中通过（`CombatSteps`），但 `MatterCannon.java:126–196` 全部是原版材料粒子线、部分普通爆炸。无体、独立尾迹、熔线、过载环、mode21。原七类不能用 Java 分类枚举存在代替验收。 |
| 22 奇点本体，全相位 | `singularityCore`/ `fx_combat_wells.h`；`singularity.py` 投出、展开牵引；飞行尾、暗核、事件视界、碎地、径向流、范围圈、六元素各自雕塑/过载修饰 | `Singularity.java:42–86` 飞行少量粒子，牵引期有原版深紫/反传送门/点环。真实牵引与伤害通过；黑核、水平/倾斜层、材质和元素画面非原版，无 mode22。 |
| 23 战斗 one-shot | `fx_combat_bursts.h:391–403` 包含 11 个完全不同的 param；见下表 | 无 mode23 生产发送和客户端程序；已有某步机制不能算该 param 通过。 |

### 23 的 11 个 one-shot（分开验收）

| Param / 原画面 | 原触发与差异 | Java 当前 |
| --- | --- | --- |
| 0 解构碎裂 | `shatter_effects.py` 和 `combat_kinds._shatter`：单/群确认碎裂，随胸点、瞄向、色、半径、元素几何；1.3s | J 已实际触发，mode19 消失；`Deconstruction.java:126` 只有金尘和紫晶声。引爆动画未移植。 |
| 1 物质炮撞击 | `cannon_impacts.py`→`_impact`：方向/材质/融合/配方；单 0.9s、融合 1.4s、原配方 6 分支 | 原版块粒/爆炸提示；两种命中实测不等于视觉。 |
| 2 奇点新星 | 实际 core 爆炸→`_singularity` nova，1.4s；原四色圈、元素版 | `Singularity.finish(false)` 使用普通爆炸与紫尘；已测真扣伤 8.5，原画面未移植。 |
| 3 奇点汲取 | 原 `_singularity` absorb，1s，沿各向胸点的收束流 | `Singularity.finish(true)` 一条原版紫尘线。用户入口未单独验原版对照。 |
| 4 反重力波 | 原 `_antigrav`，宽反向扫地、持久投影、不同配方修饰，1s | `Singularity.wave` 只有点状原版粒子，原环未移植。 |
| 5 盈余增长 | `_swell_step` grow，跟脚与身体高度，等级/颜色/元素，0.9s | 逻辑缩放触发变化，不见原增长粒罩/动画，无独立视觉证据。 |
| 6 盈余脱落 | 同一原 caller 的 shed，按身体朝向/所失微粒/元素，0.8s | `ElementSurplus.defend` 扣盈余及 END_ROD 提示；护身实际承伤验证过，不是脱落粒罩。 |
| 7 终焉净世 | `elemental_purge.py` / `_purge`，1.6s 各配方不同波形与粒迹 | `SurplusPurge` 真实四阶攻击、消耗、END_ROD 同心圆；蒸汽实例实测。即使某配方又触发 mode7 通用变体亮点，也不是 mode23/7。 |
| 8 炮弹升起 | `OrbitBlock.born` 以方块材质 0.35s 上升至环位，未升完不显示环 | 开始取样时块粒，未见升起与延迟换态。 |
| 9 炮弹吞噬 | `OrbitBlock.leave` 最后消失时 0.45s 螺旋回胸，方向取原槽 | 部分主动动作消耗弹药并给块粒提示；原吞噬回胸路径未移植。 |
| 10 炮口/单格离队火花 | `CannonShot.born` 和 `OrbitBlock.leave`，0.25s，合并/材质/元素和近景适配 | 发射声、飞行线及命中粗略反馈；独立入口的原炮口动画未移植。 |

## 26–31：符文、地场、形态交接

| 源模式 | 原分支及发起来源 | Java 生产现状 |
| --- | --- | --- |
| 26 生物头顶光环符文 | `fx_aura.h:auraHalo`；6 单元素标，4 共存标（雷+水、琥珀+水、灯+雷、琥珀+灯）并支持易伤裂纹、浮在实体头顶、寿命闪灭；`reaction_kinds.AuraHalo` 跟 crown | `AuraLedger` 记附着/共存，`ElementCombat` 有普通色粒提示；未生成实体头顶符文对象。已实测 mode25 三元瞬时圈，不等于 mode26 常驻符文。固定分支未注册。 |
| 27 地表炼金 | `fx_alchemy.h:alchemyField` 六款：丰饶果实、凝沼、雷云、蒸汽墙、沙龙卷、附魔轨。 `server/variants/alchemy.py`、反应/战斗事件生成，`reaction_kinds.AlchemyField` 绑定位置、速度/轨中点、寿命、元素与近景 | `ReactionFields` 有果实、沼泽的服务端作用和普通粒子；`SurfaceAlchemy` 有 MIRE/CLOUD/WALL/TORNADO/ENCHANTED_RAIL 的部分规则和普通粒子。未发对应 style 0–5 或原轨/果实/运动效果；mode13/15 的基础烟/轨不能充当进阶炼金。固定分支未注册。 |
| 28 跨态入场与链满 | `fx_combo.h:comboBurst`：human 刃入、cube 砸地、ball 突刺、swarm 翼、puddle 冠、ribbon 鞭、paper 纸、sand 砂、shell 甲 9 个入场 + 满链。 `server/variants/morph_entries.py` / `combos.py`，`reaction_kinds._combo` 需要某些跟身体 | `elements/CrossFormChain` 有链阶/命中/满链提示及 ENCHANT 原版粒子，没有任何 mode28 param。普通各形态动作（含 mode7 某些配方）不能替代。固定分支未注册。 |
| 29 战斗配方地场 | `fx_combat_zones.h:combatZone`：0 蒸汽雾、1 圣光圣域、2 水漩涡、3 琥珀刺、4 琥珀牢；`CombatZones` 从碎裂、炮弹、奇点、净世等实际确认对象出发，`combat_kinds.CombatZone` 读取半径/年龄/余时/配方 | 没有 mode29。Java P5 的反应/粒子类圣域提示或状态、mode27 蒸汽墙概念不等于五个模式 29 的持续战斗对象。五码均无原 shader 入口，原针对技能/配方的场地不能算完整。 |
| 30 滞留药水/龙息地圈 | `fx_potion.h:potionField`：0 boon / 1 bane / 2 dragon，三种圈纹、浮字图形/尖刺/火舌，`server/entity/potion_fields.py` 分辨增益/负面/龙息后续约，`client/grains/potion_field.py` 用稳定对象保年龄和结束淡出 | Java 已有原生滞留药水/区域效果云和龙息载体；`mimic/MimicFlights.java` 还会生成原版 AreaEffectCloud，`MimicAppearance` 可保颜色，但找不到按三式出 shader 的监听、续约或 mode30。缺这三圈不是 Java 缺载体的例外。 |
| 31 基础形态战斗表现 | `form_fx.py` 27 个 param：0–3 甲，4–10 与 26 蜂群，11–14 带，15–17 球，18–21 水/砂，22–23 球反挡/纸闪，24–25 伏击/交接；`form_moves.py` 按对象与事件。 | `formEffect` 固定分支在源，但未注册与发送。已有基础形态机制、自定义 Java 渲染、mode16 水洼、mode7 配方不能当作 27 个原 shader。具体 27 项按形态审查侧拆分；此表只记 mode31 总状态。 |

## 32 与独立的外器官着色器

不能把「装备渲染」「脱离的羽刃/棱晶」「技能线」「跨配方形」合并计。原附着材质 `voxel_morph_attachments.vertex` 使用 packed 粒体网格、`morph_functions` 形状表、原骨骼/时标；原生产调用 `client/grains/attachments.py`、`organ_body.py`，分别传翼关节/羽掩码/数码受击段、神环单/群棱晶和拦截时钟、巨爪动作/阶段/充能与手向。原 mode32 为另一套 **世界相对 256 粒** `grain_fx_organs` 材质，`organ_fx.py`、`organ_kinds.py`、`fx_organs.h:1055–1088`。
  
Java 的 `CombatAppearance.java:96–218` 在 RenderPlayerEvent 直接画羽簇/圆环/四指，使用一个元素色，验证了原生姿态附着与右臂修正，但没有接入独立基岩附件程序/原形状表时轴。三器官各 6 个原元素造型（18 件）都不能标完整，颜色变了不代表造型变了。

| 32 Param | 基岩真实来源和分支 | Java 视觉 |
| --- | --- | --- |
| 0 羽刃 | `organ_feathers`；飞行、嵌住、召回三相，1–4 簇和六元素 | `FeatherFlights` 真实弹道及召回，原版粒子轮廓，3 相原 shader 未接。 |
| 1 翼风 | `organ_wings/feathers` 发 gust、shield、recall_arc、rocket；突进路径随人体延长，火箭有水平/竖梯/滑行分解；六元素各形 | `OrganWing` 有速度、翼盾、回羽、云/金线短提示；未接 4 套原翼风/发射/轨迹。 |
| 2 棱晶 | `organ_prisms` 附着、截击、共振，1–3 叠，跟目标盒；拦截 0.45s 窗 | `OrganHalo` 真标记和拦截；实际是原版粒子/简化金线，无三相原棱晶。 |
| 3 神环地场 | `organ_halo.py` deploy 后守护/攻击两个方向、棱数和实际余时 | `OrganHalo` 有部署和返还，地面金点环+线，非原粒体守域。 |
| 4 神环光束 | `organ_halo`/爪、解构联动发 volley、lightning、parry | 普通选中/拦截/齐射具有数值事件和原版粒子；联动、三款原光束均未挂接。 |
| 5 爪刃 | `organ_claw`/impact 发 sweep 或 hook，瞄向/端点、六元素 | `OrganClaw` 横扫真实、普通 SWEEP_ATTACK+紫粒，钩子紫线；两款原 shader 未接。 |
| 6 爪地震 | slam、leap、aftershock、tsunami；受到奇点吸入联动可反放年龄 | 真实砸地/撑跳已测，普通爆炸/紫粒/云；四款、反放、搭配原材料都未接。 |
| 7 爪场地 | `organ_claw_spikes` 普通、steam、lantern 三式，地形后续/寿命 | 无三式原场地对象；普通砸地的爆炸不是地场。 |

## 按原分类另核对：伤痕／飞索／替身／侦察

| 玩法 | 源原材料与触发 | Java／证据 |
| --- | --- | --- |
| 伤痕与散粒返体（0、1） | `shardMound`、`meteorReturn`；`client/grains/kinds.Shard` 读取服端 wounds/claim 粒号、颜色、物理，拾回与消散用不同动画 | `combat/WoundRecovery` 红心损失只付一次→掉粒→拾回实际测试通过；表现是原版彩粉与连线。`Assimilation` 有积累/落粒的部分数值及近似。P1 另有死散/重生自画粒；不等于两个源 mode。 |
| 飞索持有/断线（4、5） | `fx_rope.h:ropeHeld/ropeBreak`；`kinds.Rope` 锚点/绳长/弯曲/放绳拉紧，离开时残段衰落，另有电脉动共用模式 | `Tether.java:121` 用金线点粒；空处拒绝、有效借 160 粒、还粒实测。没接曲绳原 shader、断绳片/波纹和远端插值，不把装上即功能齐全。此处的飞索模式 4/5 不等于 mode13/15 通用变体轨道。 |
| 侦察眼与标记（6、9、11） | `eyeSwarm`（投眼/落地/返体），`scoutMarks`（脚步、资源、生物），`scoutFrames`（屏幕框）；`server/particle_skills/scout.py`、`kinds.Eye`、marks/screen/scout_controls | Java 仅 `GrainRegions.SCOUT` 粒号定义，未找到侦察真实意图/相机/视野或三个原模式生产入口。三个 shader 和机制均不能标已移植；不能以粒号数组证明侦察存在。 |
| 粒替身本体、离场回收、破碎（独立粒体、1、7/2） | `client/grains/kinds.Decoy/decoy_break`；原替身是独立体素皮肤/粒号 actor，返体复用 mode1，破碎使用 mode7 param 2 | `GrainDecoyRenderer` 低保真原版 humanoid，`Decoy` 通过 POOF、反传送门、粒线；真实创建和召回/864 粒额度已测。mode7/2 函数随 mode7 编译，但生产 `VariantVisuals` 只用 mode7/4；替身没真正调用它。换位/伏击、原粒荷和破碎特效未验。此条不指凑齐的原版羊驼替身（P3）。 |

## 复核凭据与下一项

- 真实游戏：`run/omni-qa/logs/2026-12-13-2.log.gz`，`omni-native-1797156072663` 客户端+内置服，模式 18/19 `linked=true`，`OMNI_P4_SHADER_RESULT pass=true checks=13 failures=0`。技能由 `CombatShaderSteps` 走实际装备与输入包，不是直接塞模式包；真实目标生命至 284.25003。至少查看中性首人称及风暴样本。基岩 `kinds.caster_hand` 明文要求原版第一人称从屏幕**左下方**发束，实机 JAR 开发实例的中性首人称截图吻合，不是左右镜像错误。
- 视觉证据边界：`...-p4-shader-neutral-third.png` 由角色后方正对目标，束被自己遮住大部；`...-p4-shader-brittle-first.png` 切首人称同一 tick 抓旧缓冲，不能作为清楚的第一人称脆化截图。脆化状态/真绘制和独立同机位数据仍有效。后续应至少隔一次绘制再截图，第三人称加入侧视和阻挡测试。
- 竞技机制：`run/omni-qa/logs/2026-12-13-5.log.gz`，`omni-native-1797154756844`，P4 10/10 + 22/22（解构 7 个伤害回执、两炮、三核；羽、召回、神环标记、巨爪）。这是**旧玩法编译**的真实入口回执，不是本报告判断缺失的 shader 的画面测试。P5 净世另见 `docs/qa/bedrock-shader-client-20261213.md`。
- 同机位：`build/shader-pairs/bedrock-vs-forge-offline.{json,png}` 中整批 21 帧；属本报告的 18/19 各 3 帧（共 884,736 像素），RGB、mask、裁剪坐标、颜色、皮肤、表面、色调与光照差异均为 0。该报告的 6 帧不含任何 18 侧束、元素变体或过载，19 不含元素徽标；不把 21 帧全部归给 P4。
- 下个移植顺序：先原 mode23 的 0（J 触发却没原爆点）与 mode18 的四个侧束/准确端点，顺着同一套技能用例比对；然后原 mode20、21 与升起/炮口/击中/吞噬，接模式22 与黑洞完整阶段。之后并行补 26/27/29/30/32 和身体附件；每个独立 param 各自真链接、实际释放、同机位及到期清场，不跑特殊造型仅证明一种中性。基岩真实客户端逐帧、全部过载/自由芯、多人/第三方光影、原始音效音色、跨端光照和帧时都还未验证。
