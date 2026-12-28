# 万象微粒 · P5 逐着色器审核（2026-12-13）

范围：Forge 1.20.1 ✕ @2d，Mode 7、13–16、24–25。只读审核现有玩法和生产代码，另外增加开发离屏脚本，不启动另一轮游戏或构建，不更改基岩、发行 JAR、普通存档、设置或安装。

## 结论

**源画法同输入一致，不等于每个画面已在对应游戏事件完整出现。** 本次扩展比较 324 帧（其中 320 帧有特效、4 个必须无图形的零长度对照），47,775,744 个 RGB 像素全部一致。范围是原程序相同输入、相同镜头/纹理/静态照明时的 GPU 结果；真实客户端还要有正确的触发时机、实体/世界坐标、配方和状态输入。

- Java 生存实机：15 种二元逐个经装备与主技能包接近实战触发、伤/控/位移断言和 Shader 绘制 15/15；32 个变体着色器的原生画面夹具 32/32。真实三元只验证水＋雷共存再加蒸汽，不能把离屏看过其余组合写成正常玩法验收。
- 197 个源玩法绑定都已按函数与生产入口逐行查：**70 接入／125 近似或子分支不完整／1 缺少／1 未触发入口／0 因 Java 缺原实体排除。** “接入”表示找到从玩家/世界事实到服务端处理的通路，不是该项已手操、帧帧都比过。
- 问题优先从“有事但没调用特效”查起：弹簧外骨骼的砸地弹波、磁暴甲召回碎片返回轨迹、琥珀水洼的棱镜轮播、以目标为尾端的感电传导错误压成中心。同源程序本身不能修补这些输入缺失。

## 证据、视角和可读性定义

- **离屏**：`tools/p5_shader_audit.py`，原 @2d GLSL、两张业务图集与完整代理、Java 同一生产 GLSL 的固定模式构建、统一粒龄/样式/摄像机，Intel RaptorLake 桌面 OpenGL，512×288。取真实颜色/画面及变换反馈，检查消隐、几何、颜色、皮肤/表面、色调和光照。当前 `build/shader-pairs/p5-audit/results.json`、`representatives.png`。与既有 21 帧 `build/shader-pairs/bedrock-vs-forge-offline.json` 独立保留。既有 21 帧中，12 帧是过热蒸爆/水锤，3 帧短变体，余6是战斗射线/脆化，不重复计入本报告的324。
- **实机**：隔离 Forge 生存世界 `omni-native-1797156306378`，NVIDIA RTX 4060 Laptop。按该世界 ID 在 `run/omni-qa/logs/2026-12-13-*.log.gz` 查（本次核对时为 `2026-12-13-2.log.gz`，文件轮转时编号会换）。`OMNI_SHADER_P5_MATRIX rendered=15/15`、`OMNI_P5_MATRIX_RESULT triggers=15/15 behavior=15/15`、`OMNI_QA_VARIANT_SHADERS ...32/32`、`OMNI_NATIVE_FINISHED driverError=false`。15 张实际操作图与 32 张夹具图均有 `OMNI_NATIVE_SCREEN` 记录，且该轮没有 `GL_INVALID_OPERATION`。
- 变体夹具用 S2C 送被控动效后到实际渲染、读回主窗口帧与出手前至少五个样点有变化；不是程序链接截图而已，也不是 32 次游戏动作全流程。197 项更不是 54 个代表性数值用例：旧 `VariantSteps` 的54项有52个注入服务端事实；蒸汽立方的固化由真实包提交但解固喷羽仍注入事实；灯球动效真实 world tick 但滚动事实由夹具提交。另有散沙×脉冲的独立 C2S 真扇击验收（伤害且真实位移）。
- **视角**：A/B 的 own 分支使用原效力标志与淡化位，旁观分支用完整值。当事镜头口径对照已覆盖透视近视角、一般旁观、+/-XYZ 目标点编码；不等于第二玩家联机录制。Bedrock 原可设“显示／淡化／关爆发”，Java 默认淡化且 JVM 开关可全显；没有对等游戏内“关爆发”设置。人群叠层负荷时采用各自客户端预算，实际世界的雾/光照/半透玻璃/其它光影包和移动实体插值未宣称一致。
- 状态标签：**接入**（生产事件有通路）；**近似**（有通路但参数/次动作/生态/画面不全）；**缺少**（原关键动作/效果无等价发送/执行）；**未触发**（Java回调未连到生产，或仅夹具直发、未在真实玩法复核，分行注明）；**Java缺原实体排除**（本表0项）。火花粒子不算原 shader 的替代验收。

| 模式 | 新离屏通过 | 实际覆盖 | 现成实机证据 |
|---|---|---|---|
| 7/4（短变体） | 72/72 | 17 个图样/配方 × 2 动效龄 × 2 观察状态 + 4 零长度应消隐的控制 | 17 项画面；另有真实散沙脉冲触发 |
| 13（双端） | 8/8 | 2 种 × 2 时钟 × 2 观察状态 | 2 项定机位画面与 +/−XYZ 端点变换 |
| 14（挂体） | 12/12 | 3 种 × 2 时钟 × 2 观察状态 | 3 项定机位画面 |
| 15（驻场） | 16/16 | 4 种 × 2 时钟 × 2 观察状态 | 4 项定机位画面 |
| 16（池） | 24/24 | 6 种 × 平地/落差拓扑 × 2 观察状态 | 6 项定机位画面 |
| 24（二元） | 96/96 | 15 种 × 3 动效龄 × 2 观察状态，另感电 3/4轮各三帧 | 15 种生存真实施放、行为与绘制收据 |
| 25（共存） | 96/96 | 4 个共存底组 × 每组 4 个第三元素 × 三阶段 × 2 观察状态 | 1 个组合从玩家输入真实施放；其余不标实机 |

## Mode 7：先区分参数，再核对每个 motif

完整源 dispatch 的参数0/1/2/3分别是回旋盘爆散、点火、替身破碎、基础混合内核爆发。**缺少**四条生产 Shader 发送路径：着色器源码在生成程序里，但 `BedrockFxWire.send` 的 Mode7 生产入口 `VariantVisuals` 固定 parameter=4；原生粒子、代理实体或内核伤害不算参数0–3已补。以下只对参数4的原图样逐项判定。原画纹全部有各自源 GLSL分支，以下“近似/缺少”描述生产触发或环境。

| 号 | motif | 时长(s) | 源阶段 | Java发送处 | 范围／遗漏 |
|---|---|---|---|---|---|
| 0 | `geyser_pillar` | 1.10 | 贴地圈→蒸汽涡柱→冠与余烬 | Cube 蒸汽泄压、热水洼主喷/冲浪、孔明纸抬升 | 原参数 vent/3 已送；定期占池的小比例喷泉与动态蓄压外观没有。 |
| 1 | `chain_arc` | 0.65 | 主电弧推进→复击→分叉及落点火花 | 雷铠受伤、避雷墩、磁轨球、池雷轨、带电缎带 | 部分 arc 从本体每次重起，源串链的上一目标作为下一起点；撞墙金属标签取的是脚格。 |
| 2 | `elastic_wave` | 0.80 | 双方形环、面墙、弹珠及白闪 | 脉冲人的爆发/反弹、立方/弹珠、蜂阵/脉冲水洼、飞扑/纸/沙 | 外骨骼落地踩踏没有这条 cue；弹射跳索空挥撞墙反蹬无入口，红石信号也缺。 |
| 3 | `spore_bloom` | 1.20 | 三臂萤火螺旋、落叶和地面花 | 光合、本体绽放、球孢子、蜂群治疗和授粉、藤花、甲片回复 | 多数够到 shader；林灯环境发光/花朵灯源未移，盟友定向治疗针没接。 |
| 4 | `hydro_vortex` | 0.95 | 环吸水冠与定向双螺旋两支 | 人形水花/反冲、配重落/刹、水滴、池喷、激流、沙泥、破甲 | A/B和原生32夹具为有终点分支；原地环在多处生产接，水面润湿/排水/地形冷却不全。 |
| 5 | `crystal_chime` | 1.00 | 六边符文→晶体升起/音鸣→碎裂 | 人形破印、黏球、蜂茧碎裂、水洼、黏丝、沙环守护、紫晶碎甲 | 造型对；易漏条件为换形态后旧标记不再提供破印玩法（虽然挂体仍可能显示）。 |
| 6 | `whip_slash` | 0.50 | 银白边弯月鞭、尾火花 | 沸汽蜂群冲刺、沸汽缎带命中、纸片水切、穿丝 | 实机年龄≈.348，第三/第一 A/B；实际操作锚按脚伤/BB clip，源部分水面/遮挡裁剪不同。 |
| 7 | `prism_talisman` | 1.00 | 分层符字逐笔书写并折叠 | 纸符/引雷闪避、缠茧 | 水洼琥珀 ambient 轮播和散沙落垫原符箓短爆没有完整发 cues，持续 Mode15 晶圈不是替代证据。 |
| 8 | `sand_surge/pulse` | 0.90 | 方格红石压力环、层级脉冲推进 | 散沙主键触发 | 实际 C2S 脉冲扇击伤/位移另实机通过；GPU夹具缩放在同等矩阵，没对照采原版目标受击。 |
| 8 | `sand_surge/steam` | 0.90 | 冷热流花和灰蒸汽筋 | 散沙主键触发 | 作战灰烬云还是近似；实际阻水/楼梯/拐角没有真游戏对拍。 |
| 8 | `sand_surge/storm` | 0.90 | 交绞电弧和磁层 | 散沙主键触发 | 已有倾斜终点的原 21 A/B 独立样；磁屏截来袭弹和全部敌方枪弓环境未验。 |
| 8 | `sand_surge/lantern` | 0.90 | 花粉叶带、萤光和扇向光团 | 散沙主键触发 | 短画面同源；实际低光照、对友/负面效果/催熟为原生近似。 |
| 8 | `sand_surge/water` | 0.90 | 水泥推进+波浪弧 | 散沙主键触发 | 泥化实际地面不执行源场景冷却；shader为原版推进。 |
| 8 | `sand_surge/amber` | 0.90 | 多边晶带与旋进六角截面 | 散沙主键触发 | 源 fan / mat 双入口，只有 fan 确认射线才发沙涌，mat 单独为沙环。 |
| 9 | `shell_vent` | 0.75 | 六喷口／旋转甲片或返身轨迹 | 实际掉片 (Steam/Pulse) | 两配方向外喷的 shader 可达；磁暴甲从远端碎片召回的实体路径没有发 `end`，返身轨迹缺。 |
| 10 | `lotus_lantern` | 1.30 | 开莲、灯焰、上旋与叶缘 | 水洼喷洒、球灯/藤花步行 | 短爆和长驻莲灯分别接好，不等于原物理发光方块。 |
| 11 | `thermal_flash` | 0.85 | 白闪／冰落／火升／交叉双环 | 热人裂解、冰球刹车、蜂翅蒸腾/灼击、沙扇 | 不同场景画纹接上；部分热/冷条件按 Java 濡湿与地面标签。 |

## Mode 13–15：键控对象逐样式

原 256 粒代理槽与 Mode13 的 \((-X,+Y,-Z)\) 绳索轴保留。有 TTL/撤销/snapshot 的渲染路径，不证明所有换身后玩法残留都在。9 个样式每个4离屏、1原生夹具。

| 模式.样式 | 对象 | 源形状 | Java 生产生命周期 | 状态 |
|---|---|---|---|---|
| 13.0 | storm_link | 双束、分叉电光、端部环 | RibbonRules.strike/wire；90原tick，活判距≤16 | 带电真实双目标打击和追踪有入口，未用两位真人分别走跨墙、切形态与断开；源旧路径“据上次接触点到下一点”未全等。 |
| 13.1 | life_vine | 双股绕行、向受疗端流光 | RibbonRules.lunge_aim 友方可接；120原tick | 锚在实体受击点可随动；底层盟友双端 snare 不支持，不能拿这条普通治疗藤证明双盟丝已迁。 |
| 14.0 | seal | 头侧旋纸封印 | PaperRules.inscribe/unfold，105原tick | 能追随目标，禁止射击/传送筛选 Java API 有限；换姿态/多区域交叠未对拍。 |
| 14.1 | amber_mark | 旋转琥珀八面体 | HumanRules.mark / confirmed 消耗，120原tick | 只保留同世界换形态贴图租期；伤害到期绑定部分还原。 |
| 14.2 | cocoon | 围绕受束一圈蜂房 | SwarmRules wrap_start/wrap_end，75源tick最大租期 | 随敌PVE，结束明确 stop；队友选择/不能发射的真战斗录像未验。 |
| 15.0 | dandelion | 含种飞絮蒲公英 | BallRules.walkLamp 每4格、4键、240源 tick | 源生成临时方块光未完成；第一/三人称球真正联动走位未逐项实机。 |
| 15.1 | lotus | 永续莲花灯、旋瓣和金粒 | PuddleVariantVisuals.lamps 三个可分开的边缘，24源 tick的渲染租期 | 基于 Java 的图并刷新；源世界 light 仍缺，Java 液面与源物理表面不同。 |
| 15.2 | vine_flower | 四瓣扎根、随时钟摆动 | RibbonRules 攀爬每4格或命中回放 | 可直接看到；灯槽限制/原本真实照明租约未全移。 |
| 15.3 | sand_ring | 双环反向和八个晶体 | SandRules.ring 三个位置，120源tick | 有实地状态和 TTL；挂圈多敌、跨形态残留伤、悬空台阶不算完全。 |

## Mode 16：六种池表面图案

`PuddleVariantVisuals` 使用已展开的 PuddleFlow 真实拓扑和露出上格，11 格、原螺旋选择、高度字和半径打包均已有。区分 shader 动画、水划格几何、真实环境灯；前者已覆盖，后两者不能混报。

| 配方/编号 | 原视觉阶段 | 生产状态/边界 |
|---|---|---|
| steam/1 | 汽泉圈、破泡、上升白雾 | 液面接到裸露格，未再现原版水原生透/反射；热泉低强度轮播短 motif 和夏夜光线未验。 |
| storm/2 | 水面爬电、两端电火花 | 来源选择紫染玻璃全高；shader按source full-cell高度正确，但 Java 底面不是实际玻璃原生几何。 |
| pulse/3 | 方波、压弹与软跳粒珠 | 源彩色全高面同上；在占池时会弹，但自身跳与临时红石缺。 |
| lantern/4 | 睡莲、小灯、弱波环和金粒 | 实地莲灯按边缘三个槽；原水面环境光、临时方块灯未对齐。 |
| water/5 | 三股白沫争旋、远处被带离细线 | 开放半径按路径格编码和原式，Java原生流体贴合/坡边不是全样；确认冲浪路线与地面多面。 |
| amber/6 | 六边晶波、膨蜂蜜泡和黄紫闪 | 源全高染玻璃底色未渲，原低强度棱镜轮播与琥珀池全段受击未拍。 |

## Mode 24：逐个二元反应

全15个源函数用同编号、同名和原时长；每项有正常 C2S 施放的实机证据和本次逐龄两视角 A/B（6个样本；感电另有两种段数）。实机截图取窗内单一龄期，并不证明各起承转折、鬼影后层、地形、断开丢包都相同。模式24同路径还会画飘浮图标，Java 使用原图集做手编四边形，不是基岩专用 reaction_icon GLSL 的逐帧互换。着色器不能链接时的 Java 手编 ReactionGeometry fallback 不算原版。

| 代码名 | 配方 | 中文 | 时长(s) | 基岩视觉阶段 | 生产状态／未覆盖 |
|---|---|---|---|---|---|
| flash_boil | 蒸汽＋水 | 过热蒸爆 | 1.10 | 冷压圆盘→双冠汽柱→白核冰屑 | 真实触发致盲；原被动霜冻地形替换（frost_burst）未移。 |
| overload_arc | 蒸汽＋雷 | 热等离子 | 0.85 | 0.12s内爆→八鞭放电罩→灼地余辉 | P5 正常点火或击推与持续燃烧；没有同帧实战记录内爆及八鞭的自他观察。 |
| piston_burst | 蒸汽＋脉冲 | 汽缸爆冲 | 0.75 | 三堵方形压力墙串行、蒸雾和落地十字 | 计时碰壁/落地补伤会走后端，P5目标设无重力只证明前冲，源真实连续落地/边界未验。 |
| pyro_spore | 蒸汽＋森灯 | 焦孢燃爆 | 1.35 | 两浮空孢质核先后爆开 | +8 Java tick 双地点二段伤成立；额外火焰使用原生粒子，两个定时地形光租约没迁。 |
| thermal_shatter | 蒸汽＋琥珀 | 熔糖淬裂 | 1.00 | 岩红裹覆→冰化→十六晶刺 | 主伤及敌范围烧有；基岩主伤 piercing=True，Java通用反应伤害类型无这次防御穿透。 |
| electro_conduct | 水＋雷 | 感电传导 | 0.80 | 沿实体末端水幕＋双螺线；extra=3/4段 | 干靶有多段、离屏两种段数；Java水/雨不认虚拟水洼湿化。源末端取末次合法导电目标，Java发送目标自身位置作为尾端，退化为近中心；多个湿坑和雨天未实机。 |
| hydro_hammer | 水＋脉冲 | 水锤冲击 | 0.90 | 管道高浪向前；底部方纹；5格伸展 | 真向前波、减速、位移；Java用目标脚点而不是源体积选取，过遮挡/壳体不同宽度需再试。原21 A/B含此六帧。 |
| verdant_bloom | 水＋森灯 | 丰饶绽放 | 1.05 | 水卷收束→八瓣碧莲→金孢逸散 | 两棵果能真实结算，但持续果为原生粒子代理；MODE27 果实着色器没在生产调用。 |
| quicksand_freeze | 水＋琥珀 | 凝沼固化 | 1.00 | 四根褐水触须拢→八角根锁 | 锁/泥区有；原持续泥面用 mode27，Java FallingHoney 近似不能算完整。 |
| railgun_boost | 雷＋脉冲 | 磁轨加速 | 0.70 | 六盘加速环和白枪线→声爆锥 | 有合法移位和加速；源穿越敌人的逐实体碰撞、下一次免费冲刺 handoff 未补齐。 |
| catalyze_surge | 雷＋森灯 | 激化过充 | 0.95 | 藤蔓圣星→回归胸核 | 下次命中易伤真触发；缺蜂群+25能量、时间 credit二次取整，出生时胸口位置而非每帧跟踪，持续易伤徽记未迁。 |
| piezoelectric | 雷＋琥珀 | 压电晶鸣 | 2.45 | 0/.8/1.6 秒三次方晶罩、环与台 | 实机二段及后续总伤证据，离屏三龄；未见所有实际画面时序同源，晚段额外 ENCHANT 粒子和硬控标志近似。 |
| spore_scatter | 脉冲＋森灯 | 弹射播撒 | 0.95 | 果冻罩反跳，散开蒲公英伞 | 真实冲击有；盟友列表 Java 用 Player，原其它友善生物范围更广；多次缓落未录像。 |
| crystal_shatter | 脉冲＋琥珀 | 晶壳碎击 | 1.05 | 弹力锤→扇形碎片→余粒返身 | 造成实际范围伤、盈余有；甲壳恢复1片未接，回收点仍取触发瞬间。 |
| gilded_cocoon | 森灯＋琥珀 | 琥珀蜜茧 | 1.10 | 玉藤和蜜带合拢→旋转蜂格茧 | 实际多段扣血有；断茧、最低血量友方治疗、换体离开、PVP不同过滤未同场全验。 |

通用输入差：源每帧从观察者胸核读取回收端点；Java 在触发时取 `owner.position + 18/16 × effectiveScale` 打包，真实移动不会随动修正。源用玩家形态状态的标称 scale，Java用有效体型并乘自身 radius；非默认体型、涨落或药水时的绝对画面尺寸未等验。源 `e.detail` 可登记每段末端，Java只为磁轨/水锤/特定感电路径给端点。原模式26光环与模式27长驻果/凝沼等仍是周边未移的着色器，不能用此表24证明。

## Mode 25：四个共存 × 第三元素逐项

时长 1.45s，共三段：0–.18s 双色卷吸并接第三道落矛；.18–.90s 三色冲击穹、三角/六芒阵和主次反应倾环；.90–1.45s 碎粒归胸。四个源底组的色码、编号、强者主判/弱者0.6结算和时钟已有；源码状态只允许相异第三元素。第三元素每项 3 个龄期 × 自己淡化/旁观取色两种共6 A/B，16项均同输入同画；JAR 真实输入证据不全。

| 编号 | 共存底（30Hz ticks） | 第三 | 主／次 | 正常游戏输入 |
|---|---|---|---|---|
| 0 | 水＋雷（90） | 蒸汽 | 热等离子／过热蒸爆 | 真实施放/Shader |
| 0 | 水＋雷（90） | 脉冲 | 磁轨加速／水锤冲击 | 未触发实机 |
| 0 | 水＋雷（90） | 森灯 | 丰饶绽放／激化过充 | 未触发实机 |
| 0 | 水＋雷（90） | 琥珀 | 压电晶鸣／凝沼固化 | 未触发实机 |
| 1 | 水＋琥珀（60） | 蒸汽 | 熔糖淬裂／过热蒸爆 | 未触发实机 |
| 1 | 水＋琥珀（60） | 雷 | 感电传导／压电晶鸣 | 未触发实机 |
| 1 | 水＋琥珀（60） | 脉冲 | 晶壳碎击／水锤冲击 | 未触发实机 |
| 1 | 水＋琥珀（60） | 森灯 | 丰饶绽放／琥珀蜜茧 | 未触发实机 |
| 2 | 森灯＋雷（90） | 蒸汽 | 热等离子／焦孢燃爆 | 未触发实机 |
| 2 | 森灯＋雷（90） | 水 | 丰饶绽放／感电传导 | 未触发实机 |
| 2 | 森灯＋雷（90） | 脉冲 | 磁轨加速／弹射播撒 | 未触发实机 |
| 2 | 森灯＋雷（90） | 琥珀 | 压电晶鸣／琥珀蜜茧 | 未触发实机 |
| 3 | 森灯＋琥珀（60） | 蒸汽 | 熔糖淬裂／焦孢燃爆 | 未触发实机 |
| 3 | 森灯＋琥珀（60） | 雷 | 压电晶鸣／激化过充 | 未触发实机 |
| 3 | 森灯＋琥珀（60） | 脉冲 | 晶壳碎击／弹射播撒 | 未触发实机 |
| 3 | 森灯＋琥珀（60） | 水 | 丰饶绽放／凝沼固化 | 未触发实机 |

实际输入证据 `OMNI_P5_TERNARY_RESULT ... [ELECTRO_CONDUCT, OVERLOAD_ARC, FLASH_BOIL]`；Mode25 真实链接且有原生绘制。遮挡、两本尊多人、双技能同帧远近自视、换形态中正在回归、换维度后轨迹没有逐组实录。源收归每帧动态读取胸口，Java 当前胸部参数只在一开始快照。此差在静止矩阵对照不显露。

## 附表：197 个原版玩法事件落实状态

来源 `server/variants/registry.py` 与9个 `server/variants/<form>.py::events`。此表按 **形态＋精确配方＋源入口**，包含非视觉事件（如加伤/飞行/退出），防止把良好的孤立画面误当成事务全通。帧频标称30Hz；Java 通常20TPS。凡“接入”但没指定逐个实际操作，代表源码可达，未宣称这个动作实机专门验收。对应 Java 类在 `src/main/java/com/whitecloud233/modid/omniparticles/variants/`，事件来自 `forms`、`elements` 和 Forge 已接受事实。

### human · 18 项（接入5、近似13、缺少0、未触发0）

| 配方 | 原事件 → 函数 | 生产入口或缺口 | 状态 | 核对结果 |
|---|---|---|---|---|
| 蒸汽 | `tick` → `temperature` | VariantHooks.tick | 近似 | 地面/流体冷热接入；火热、冷霜和相邻接触的完整材料集合未逐项相同。 |
| 蒸汽 | `burst` → `heated` | ElementBurstEffects.cast | 接入 | 成功内核爆发后设置 180 源 tick 破裂窗口；这是备战事件，不要求独立着色器。 |
| 蒸汽 | `strike_damage` → `fracture_damage` | VariantHooks.damage + aimed | 近似 | Forge 普通近战同帧判定 +2，未乘源攻击伤害系数；非普通近战不能偷触发。 |
| 蒸汽 | `strike` → `fracture` | VariantHooks.paid + aimed | 近似 | 冷击或破裂、灼烧/击退/范围热闪已发；Java 伤害冷却和 AABB/有效目标判定不同。 |
| 雷 | `hurt` → `rebound` | VariantHooks.paid | 近似 | 被接纳的受击可用电荷反击两人；每段 Java 从本体重起电弧，不保留源串联折点。 |
| 雷 | `strike` → `charge_melee` | VariantHooks.paid + aimed | 接入 | 真实普通近战入账 +0.35 充能；无独立 burst。 |
| 脉冲 | `burst` → `pulse_burst` | ElementBurstEffects.cast | 近似 | 内核爆发抛飞/上举/弹波，未复制原独立计算的战斗回馈收益。 |
| 脉冲 | `rebound` → `uppercut` | InfusionActions.landing → ElementBurstEffects | 接入 | 反弹事件与落地检查接入；上勾弹波可达，未实际走一次此配方落地输入。 |
| 森灯 | `tick` → `dawn` | VariantHooks.tick | 近似 | Java 白天且见天通行；源 light_open 的充能/开窗、受地表光条件不同。 |
| 森灯 | `burst` → `sun_bloom` | ElementBurstEffects.cast | 近似 | 回血、再生、亡灵烧与孢爆接入；战斗奖与友军分组有差。 |
| 水 | `strike` → `condense` | VariantHooks.paid + aimed | 接入 | 普通实际击中加 .25 水压。 |
| 水 | `jet_wall` → `backwash` | ElementBurstEffects.jet/block ray | 近似 | 壁面反冲已发 shader，Java 实际射线方块碰撞与源命中回溅筛选不同。 |
| 水 | `jet_hit` → `splash` | ElementBurstEffects.jet/paid hit | 近似 | 地面野怪实际喷中接入水涡，允许第一个实际命中；水中景和友军不在原生见证。 |
| 琥珀 | `burst` → `mark` | ElementBurstEffects.cast | 近似 | 约束六敌、Mode14 琥珀印记；不同形态切换只有标记画面续存，源残留还能结算。 |
| 琥珀 | `hurt` → `countermark` | VariantHooks.paid | 近似 | 只有 Forge 含攻击人的接纳伤害才反标；待核与源高低伤门槛。 |
| 琥珀 | `strike` → `strike_mark` | VariantHooks.paid + aimed | 接入 | 未引爆同一 tick 后补印，12 tick touch；与普通近战输入路径已接。 |
| 琥珀 | `mark_damage` → `mark_damage` | VariantHooks.damage | 近似 | 有印记+3 已接；缺源限制非琥珀其他元素不准追击，附加伤乘法不同。 |
| 琥珀 | `confirmed` → `detonate` | VariantHooks.paid | 近似 | 破印爆晶与清贴图接入；已卸形/换涂层不能消费旧标记。 |

### cube · 14 项（接入3、近似11、缺少0、未触发0）

| 配方 | 原事件 → 函数 | 生产入口或缺口 | 状态 | 核对结果 |
|---|---|---|---|---|
| 蒸汽 | `tick` → `boil` | VariantHooks.tick | 近似 | 站稳/固化积压、三档、烟雾；无源端 public pressure 体色状态联动。 |
| 蒸汽 | `unbrace` → `vent` | SolidMotion.brace/tick | 接入 | 真实姿态键固化后累压；夹具注入解固事实，观测喷泉冲量 launchY1.21。 |
| 蒸汽 | `damaged` → `vent` | LivingHurtEvent → 按伤害类型翻译 | 近似 | 受伤可泄压；不保证源受击取消、发动机无碰撞腾空/乘员联动。 |
| 雷 | `tick` → `shield` | VariantHooks.tick | 近似 | 静置吸引及轨道预测拦截；Java 敌对发射物种类/贴身状态与源略异。 |
| 雷 | `unbrace` → `discharge` | SolidMotion.brace/tick | 接入 | 解固消耗现有层并向附近敌放电；独立压缩/解绑未实机触发。 |
| 雷 | `damaged` → `absorb` | LivingHurtEvent → 按伤害类型翻译 | 近似 | 近敌计层、投射伤四分之一；源另禁击退，Java 只改伤害。 |
| 脉冲 | `tick` → `spring` | VariantHooks.tick | 近似 | 原生跳跃/站顶/近敌弹开和缓落有；未产生源地形红石脉冲。 |
| 森灯 | `tick` → `greenhouse` | VariantHooks.tick | 近似 | 扎根作物/友疗接通，未放置源实体光源和临时地形租约。 |
| 水 | `tick` → `ballast` | VariantHooks.tick | 近似 | 水中持续下沉和水呼吸；虚拟水漫过立方体未比对。 |
| 水 | `brace` → `hydraulic` | SolidMotion.brace | 近似 | 液压冲击已发水涡；没有源冷却地表方块。 |
| 水 | `landed` → `slam` | VariantHooks.tick 地面边缘 | 近似 | 蓄下落高度/真实落地砸击、推飞，没完整冷却写入。 |
| 水 | `damaged` → `fall` | LivingHurtEvent → 按伤害类型翻译 | 近似 | Native LivingHurt fall 免摔与砸击，护甲/地形状态没有逐一运行。 |
| 琥珀 | `tick` → `sonar` | VariantHooks.tick | 近似 | 黏着被动/声浪接入；源私有 shader 声呐标帧改成聊天 Actionbar，且没有多体查询包。 |
| 琥珀 | `hurt` → `sticky` | VariantHooks.paid | 接入 | 真实受击人按敌对判定减速附着。 |

### ball · 21 项（接入9、近似12、缺少0、未触发0）

| 配方 | 原事件 → 函数 | 生产入口或缺口 | 状态 | 核对结果 |
|---|---|---|---|---|
| 蒸汽 | `roll_cell` → `frost_track` | SolidMotion.roll/rolling → 按脚格推导 | 近似 | rolling 后按当前脚格推导霜路，非原逐碰撞段 traversed cells；无挂身霜层等级。 |
| 蒸汽 | `impact` → `steam_hit` | CombatHit.ball_impact | 接入 | 滚撞蓄满后范围热闪/灼烧已接。 |
| 蒸汽 | `brake` → `steam_brake` | SolidMotion.action | 接入 | 真刹车且有敌时可提前释放满霜热闪。 |
| 雷 | `rolling` → `magnet` | SolidMotion.roll | 近似 | 速度够抓小敌与掉落/经验点；实际运动按原生碰撞路径。 |
| 雷 | `bounce` → `wall_arc` | SolidMotion.roll | 近似 | bounce 当前是球体脚位，不是被碰金属墙方块位置；三伤金属电弧不可靠。 |
| 雷 | `impact` → `hit_arc` | CombatHit.ball_impact | 近似 | 真实已扣血滚撞，按原版装备名识别金属；未用源装备属性读取。 |
| 雷 | `damaged` → `blast` | LivingHurtEvent → 按伤害类型翻译 | 近似 | 将 source damaged 编译到 blast；只认 style rolling，不含可能仍有速度的 laden 载货态。 |
| 脉冲 | `bounce` → `combo` | SolidMotion.roll | 接入 | bounce 叠连击和弹波入口存在。 |
| 脉冲 | `impact_bonus` → `combo_damage` | SolidMotion.roll → prehurt | 接入 | 原生滚撞前按 1.5×连击加伤。 |
| 脉冲 | `impact` → `cash_in` | CombatHit.ball_impact | 近似 | 实命中上举/冲击，顶层花费；原多连击公开外观未移植。 |
| 脉冲 | `tick` → `expire_combo` | VariantHooks.tick | 接入 | 超时清台，未做不同阶段/加载切换组合检查。 |
| 森灯 | `rolling` → `lamp` | SolidMotion.roll | 近似 | 4格蒲公英/4个键控灯饰、孢子轨已接；LED 实际方块灯未迁移。 |
| 森灯 | `tick` → `spores` | VariantHooks.tick | 近似 | 按 8t/16t 扫描、粒子与治疗；源轨迹接触节奏/移动高低未做逐帧。 |
| 水 | `drive` → `turbine` | SolidMotion.roll | 近似 | 已滚且入水调用 drive；原版前按自动入滚，入水压航、半潜出岸/水线均不完整。 |
| 水 | `brake` → `brake` | SolidMotion.action | 近似 | 急刹水浪、减速和推离，缺地表冷却。 |
| 琥珀 | `impact_bonus` → `honey_damage` | SolidMotion.roll → prehurt | 接入 | 体积/已有挂载判定大目标 +2。 |
| 琥珀 | `impact` → `stick` | CombatHit.ball_impact | 近似 | 真命中抓小体，其它减速爆晶；跨类型尺寸未逐测。 |
| 琥珀 | `rolling` → `carry` | SolidMotion.roll | 近似 | 携带用拖拽速度而非源实际短位移路径/身体位置，依原生碰撞。 |
| 琥珀 | `bounce` → `fling` | SolidMotion.roll | 接入 | 碰壁释放/抛出取消坐标绑定。 |
| 琥珀 | `brake` → `fling` | SolidMotion.action | 接入 | 刹车释放/抛出取消坐标绑定。 |
| 琥珀 | `roll_stop` → `fling` | SolidMotion.roll | 接入 | 自停滚释放，Native 功能用包围模拟实机实体但触发事实由夹具注入。 |

### swarm · 38 项（接入18、近似19、缺少0、未触发1）

| 配方 | 原事件 → 函数 | 生产入口或缺口 | 状态 | 核对结果 |
|---|---|---|---|---|
| 蒸汽 | `flight` → `evaporate` | SwarmMotion.tick | 近似 | 湿翼改成 .26 且可飞，有热闪；未加原额外 10 能量。 |
| 蒸汽 | `sting` → `scald` | CombatHit.swarm_stinger | 接入 | 接纳毒刺灼烧2秒与失明1秒、热闪。 |
| 蒸汽 | `dash` → `smoke` | SwarmMotion.dash | 接入 | 成功冲刺起末真实坐标及原瞄向斩焰，留烟带。 |
| 蒸汽 | `tick` → `screen` | VariantHooks.tick | 近似 | 帧限烟域持续灼烧、忘仇；Java 按近邻/视线和碰撞盒取样，不是原 shooter 定向逻辑。 |
| 蒸汽 | `shot` → `block_shot` | EntityJoinLevelEvent | 近似 | Projectile spawn hook 拦截已围目标射击；无法覆盖没有 owner 的原生投射物，未实际验炮塔/远程。 |
| 蒸汽 | `worker_burst` → `worker_scald` | SwarmMotion.work + CombatHit.swarm_worker | 接入 | 工蜂收割命中上火、失明；热闪实际跟目标点。 |
| 蒸汽 | `vortex_contact` → `steam_scald` | SwarmMotion.vortex | 接入 | 涡流接触保留灼烧路径；非接纳伤也可在权威接触点上色。 |
| 蒸汽 | `vortex_release` → `steam_blast` | SwarmMotion.vortex + CombatHit.swarm_vortex | 近似 | 释放伤并入主 hit bonus 后烧和盲，与源施放作用接入；单元半径一次，原延迟总和未逐验。 |
| 雷 | `sting_bonus` → `chain_damage` | SwarmMotion.flight → prehurt | 接入 | 无邻靶败补 +1.5，击前判断其他两个候选。 |
| 雷 | `sting` → `chain` | CombatHit.swarm_stinger | 近似 | 有副靶电链走实际接纳点，但选取/二段目串接沿路径不是原同一点序列。 |
| 雷 | `worker_burst` → `worker_jolt` | SwarmMotion.work + CombatHit.swarm_worker | 近似 | 工蜂额外伤所有目标已并入，源索引前两个才加伤；闪电不是严格原轨迹。 |
| 雷 | `vortex_contact` → `electrocute` | SwarmMotion.vortex | 接入 | 涡流接触短暂眩晕有。 |
| 雷 | `vortex_release` → `storm_eye` | SwarmMotion.vortex + CombatHit.swarm_vortex | 近似 | 释放前置额伤和源 storm eye 三格竖电弧；多个目标推进/被拦障碍待测。 |
| 脉冲 | `sting` → `ricochet` | CombatHit.swarm_stinger | 近似 | 立即循环到下一目标；无源逐段重新寻路的飞针轨迹/滞空声。 |
| 脉冲 | `wrap_start` → `inflate` | SwarmMotion.action | 接入 | 真裹挟构建重置三段上挑计数。 |
| 脉冲 | `wrap_tick` → `juggle` | CombatHit.swarm_wrap | 近似 | 合法接纳 wrap 伤才 juggles；原逻辑固定节拍，不一定要求血量变化。 |
| 脉冲 | `wrap_end` → `pop` | SwarmMotion.tick | 接入 | 收招抛起并弹波；玩家死亡/退形等中断是否播放未逐测。 |
| 脉冲 | `worker_burst` → `worker_pop` | SwarmMotion.work + CombatHit.swarm_worker | 近似 | 真工蜂命中和冲量；原“重体不可推”判定换原生宽高。 |
| 脉冲 | `vortex_release` → `pulse_launch` | SwarmMotion.vortex + CombatHit.swarm_vortex | 近似 | 涡流抛起和1.5副伤并入本次原生受击，未验证全部面积外延。 |
| 森灯 | `flight` → `fireflies` | SwarmMotion.tick | 接入 | 原生昼夜不同能量损耗进入飞行动力；未实机昼夜切换。 |
| 森灯 | `sting` → `nectar` | CombatHit.swarm_stinger | 接入 | 真钉针后采蜜、半径内群体回复。 |
| 森灯 | `heal_sting` → `heal` | 没有生产投针/命中调用 | 未触发入口 | heal_sting 回调可回血3加速，但 SwarmMotion 操作只锁敌；没有友方针命中生产调用。 |
| 森灯 | `wrap_start` → `bloom` | SwarmMotion.action | 接入 | 缠绕后绽放，回血、加速和生长。 |
| 森灯 | `vortex_release` → `bloom` | SwarmMotion.vortex + CombatHit.swarm_vortex | 接入 | 真漩涡释放后范围绽放。 |
| 森灯 | `pollinate` → `pollinate` | SwarmMotion.tick/WorkerFields.use | 近似 | 工蜂可用时调用；原自身独立授粉行为与作物生长范围略不同。 |
| 森灯 | `worker_burst` → `worker_nectar` | SwarmMotion.work + CombatHit.swarm_worker | 近似 | 工蜂实际伤害对象路径回血；种植仍是 Java 权限检查独立视觉。 |
| 水 | `flight` → `shoal` | SwarmMotion.tick | 近似 | 湿态免耗、.58水向、呼吸；源是否沾雨与水下引擎推力边界不同。 |
| 水 | `sting` → `droplet` | CombatHit.swarm_stinger | 接入 | 针刺溅退、减速灭火。 |
| 水 | `worker_burst` → `worker_rinse` | SwarmMotion.work + CombatHit.swarm_worker | 近似 | 工蜂冲洗敌和盟可用；未迁移冷却地形。 |
| 水 | `vortex_release` → `waterspout` | SwarmMotion.vortex + CombatHit.swarm_vortex | 近似 | 漩涡结算减速与副伤，缺地形冷却，影子测试只覆盖合成束。 |
| 琥珀 | `sting` → `resin_sting` | CombatHit.swarm_stinger | 接入 | 实际针刺树脂减速与碎晶。 |
| 琥珀 | `wrap_start` → `cocoon` | SwarmMotion.action | 接入 | 目标 BBox 包茧绑定随实体，Mode14=2 可达。 |
| 琥珀 | `wrap_tick` → `hold` | CombatHit.swarm_wrap | 近似 | 裹挟有效伤害后定身和打断；源每事实时移动控制与箭技中止不是同一实现。 |
| 琥珀 | `wrap_end` → `shatter` | SwarmMotion.tick | 接入 | 结束移除茧视觉并震碎附近敌。 |
| 琥珀 | `gather` → `gather` | SwarmMotion.gather | 接入 | 采集半径9、12个上限、加速度增益进入 SwarmMotion。 |
| 琥珀 | `shot` → `silence` | EntityJoinLevelEvent | 近似 | Projectile Join 取消茧中敌射；非引擎插件自建射击/owner 到达时机未逐测。 |
| 琥珀 | `worker_burst` → `worker_resin` | SwarmMotion.work + CombatHit.swarm_worker | 接入 | 工蜂实际命中黏滞。 |
| 琥珀 | `vortex_release` → `amber_gust` | SwarmMotion.vortex + CombatHit.swarm_vortex | 近似 | 涡流副伤、减速、碎晶华；命中与之相互的控制锁不完全同源。 |

### puddle · 18 项（接入7、近似11、缺少0、未触发0）

| 配方 | 原事件 → 函数 | 生产入口或缺口 | 状态 | 核对结果 |
|---|---|---|---|---|
| 蒸汽 | `pool` → `spring` | PuddleMotion.pulse | 近似 | 活池占用采样 10 Java tick，源池事件约2 Java tick；有热泉治疗、灼伤，但 ambient 小喷泉并未按源轮播。 |
| 蒸汽 | `spray` → `geyser` | PuddleMotion.spray | 接入 | 成功主喷喷水柱，喷泉进入原 GLSL。 |
| 蒸汽 | `surf_end` → `geyser` | PuddleMotion.stopSurf | 接入 | 实际冲浪抵达后才喷水柱；落点角色角度未配对录制。 |
| 蒸汽 | `tick` → `mist` | VariantHooks.tick | 近似 | 正在活跃的优先烟区压制视觉与仇恨；SurfaceAlchemy 的烟带仍不等同源场景动态。 |
| 雷 | `surf_cell` → `rail` | PuddleMotion.advance | 接入 | 已抵达 surf_cell 设置限量雷轨，两连点着色。 |
| 雷 | `spray` → `snake` | PuddleMotion.spray | 近似 | 已确认喷射沿射线遮挡，当前宽碰撞/副电段锚点不同；未比对垂直表面。 |
| 雷 | `tick` → `charged_path` | VariantHooks.tick | 近似 | 雷轨定期震击和逐体冷却；按点附近扫描，不同于原连续身体到轨最近距离。 |
| 脉冲 | `pool` → `trampoline` | PuddleMotion.pulse | 近似 | 实际占用弹起友敌和缓降；本体明确不弹、无瞬时方块电路。 |
| 脉冲 | `spray` → `elastic_spray` | PuddleMotion.spray | 近似 | 喷射的上挑有，未复制原按跳跃时自己弹起及红石租约。 |
| 森灯 | `pool` → `lotus` | PuddleMotion.pulse | 近似 | 浮莲码流、边缘灯饰和治疗/诱敌接上；真实方块灯、native水面/物理位置非逐帧。 |
| 森灯 | `spray` → `lotus_spray` | PuddleMotion.spray | 接入 | 喷洒治疗/致盲/灭火和四格莲涌。 |
| 水 | `pool` → `vortex` | PuddleMotion.pulse | 近似 | 按Java液面占用把敌与掉落向池心吸附；源采样接触所有实际物件与三维连续边界。 |
| 水 | `spray` → `wave` | PuddleMotion.spray | 近似 | 六格水浪的宽实体范围和被墙拦截近似；入射方位来自原生目视。 |
| 水 | `collapse` → `wave` | PuddleMotion.spread | 接入 | 活池收起后才可触发水浪，真实闭池回调已接。 |
| 琥珀 | `pool` → `resin` | PuddleMotion.pulse | 近似 | 定身延迟、锁击和溅及周边；Java 活池样本周期粗，仍无原 ambient 棱晶雾。 |
| 琥珀 | `spray` → `resin_spray` | PuddleMotion.spray | 接入 | 喷溅增加硬控和碎裂。 |
| 琥珀 | `surf_end` → `resin_spray` | PuddleMotion.stopSurf | 接入 | 真到达冲浪终点时启动喷溅。 |
| 琥珀 | `confirmed` → `echo` | VariantHooks.paid | 近似 | 付伤后份额回声，源可理解池中己方攻击的细节；队友和池塌回落未实机。 |

### ribbon · 29 项（接入6、近似22、缺少1、未触发0）

| 配方 | 原事件 → 函数 | 生产入口或缺口 | 状态 | 核对结果 |
|---|---|---|---|---|
| 蒸汽 | `lunge` → `whip` | CombatHit.ribbon_lunge | 近似 | 真实接纳扑击、灼盲、原 aimed 斩；源瞬移回撤1.8格，Java 是 -.6 冲量。 |
| 蒸汽 | `snare_cast` → `steam_cast` | RibbonSnare.connect | 接入 | 已实际连接的丝段生成蒸汽烟幕，源仍需看模式27而不是只看线。 |
| 蒸汽 | `snare_tick` → `steam_snare` | RibbonSnare.tick | 近似 | 真实线段范围持续火/失明；聚合时间与源段类型/快速扫描不同。 |
| 蒸汽 | `snare_cross` → `steam_cross` | RibbonSnare.tick swept 接触 | 近似 | 玩家/敌穿线物理回调可触发；换形态后贴涂画面按旧蜡，附着逻辑仍读取当前配方。 |
| 雷 | `lunge` → `link` | CombatHit.ribbon_lunge | 近似 | 活双端雷链和近邻、接触电弧，Java 绑定首次/后两目标优先顺序不同。 |
| 雷 | `tick` → `live_wire` | VariantHooks.tick | 接入 | 电链端点保留、检验距离16、越线伤/僵直，真实多实体测过没有。 |
| 雷 | `snare_tick` → `storm_snare` | RibbonSnare.tick | 近似 | 丝段周期放电/伤敌，源索引限额不同。 |
| 雷 | `snare_cross` → `storm_cross` | RibbonSnare.tick swept 接触 | 近似 | 友加速/敌放电，有；跨配方附着仍取当前配方。 |
| 脉冲 | `lunge` → `wall_kick` | CombatHit.ribbon_lunge | 近似 | 命中弹力和源弹波接上；空挥撞墙 no-target 反蹬无生产事件。 |
| 脉冲 | `snare_cast` → `pulse_cast` | RibbonSnare.connect | 缺少 | 脉冲 cast 只通用收线记录，源双锚红石 pulse 没搬，不能算接入。 |
| 脉冲 | `snare_impact` → `pulse_impact` | RibbonSnare.tick 靠拢 | 近似 | 两端挤近击中的抛高，Java 从线周围再搜而非目标对。 |
| 脉冲 | `snare_cross` → `pulse_cross` | RibbonSnare.tick swept 接触 | 近似 | 友跳穿线、敌反弹；Java 用当前 dy 正号代替源跳跃按键与端点联系。 |
| 森灯 | `lunge_aim` → `vine` | SurfaceMotion.lunge | 近似 | 友方瞄准可医疗/返负数消费真实动作，绑定随实体；需复核是否首实体挡线或镜头角判偏。 |
| 森灯 | `lunge` → `thorn_heal` | CombatHit.ribbon_lunge | 接入 | 真伤触发刺疗和花饰。 |
| 森灯 | `climbing` → `flower` | SurfaceMotion.ribbon | 近似 | 攀爬累计4格的小花、原 GLSL 和色板；没有原环境灯源。 |
| 森灯 | `unclimbed` → `leave_wall` | SurfaceMotion.ribbon | 接入 | 离墙清采样位置，Java 距离累计行为需做跳墙复核。 |
| 森灯 | `snare_cast` → `vine_cast` | RibbonSnare.connect | 近似 | snare_cast 能挂视觉/屏障，但 End.live 只接受敌端；源 ally_link 两个明确盟友端点缺少。 |
| 森灯 | `snare_tick` → `vine_snare` | RibbonSnare.tick | 近似 | 生命藤吸血给盟：Java 就近在丝线挑盟作替代，非源 anchor pair。 |
| 森灯 | `snare_cross` → `vine_cross` | RibbonSnare.tick swept 接触 | 近似 | 穿线友疗接上；源吸附计时/效果共享边界未验。 |
| 森灯 | `ally_damage` → `protect` | VariantHooks.damage active/detached | 近似 | 75% 减伤可达，默认以单端/近线盟友映射，未测试叠多个所有者/抗装备覆盖。 |
| 水 | `lunge` → `pierce` | CombatHit.ribbon_lunge | 近似 | 扑击侧推、灭火及原 aimed 水涡，缺沿路径地形冷却。 |
| 水 | `tick` → `current` | VariantHooks.tick | 接入 | 水或雨在身速度增益。 |
| 水 | `snare_tick` → `water_snare` | RibbonSnare.tick | 近似 | 水丝拖拽落物和小敌，缺沿途冷却和确切张力。 |
| 水 | `snare_cross` → `water_cross` | RibbonSnare.tick swept 接触 | 近似 | 友按视角借速、敌侧推和伤；旧丝附着配方跟随当前编码差。 |
| 琥珀 | `lunge` → `snare_chime` | CombatHit.ribbon_lunge | 近似 | 真扑击减速绑对象并发碎晶，不能把替代伤叠加发 cue 算成原每条都已满。 |
| 琥珀 | `tick` → `collision` | VariantHooks.tick | 接入 | 双目标临近触发碰撞和僵；这一分支要双实体实测，不能以单靶替代。 |
| 琥珀 | `snare_tick` → `amber_snare` | RibbonSnare.tick | 近似 | 丝线黏和记录两碰出发，轨迹离散取样。 |
| 琥珀 | `snare_cross` → `amber_cross` | RibbonSnare.tick swept 接触 | 近似 | 敌穿线黏滞，有；规则只作已识别敌玩家/敌体。 |
| 琥珀 | `mark_damage` → `amber_echo` | VariantHooks.damage | 近似 | 绑敌由受击者传 30% 给另一个；对源条件和合法 tag 变体注入未逐一。 |

### paper · 24 项（接入7、近似17、缺少0、未触发0）

| 配方 | 原事件 → 函数 | 生产入口或缺口 | 状态 | 核对结果 |
|---|---|---|---|---|
| 蒸汽 | `gliding` → `lift` | SurfaceMotion.paper | 接入 | 真滑翔跳跃、3次受限借热与喷柱。 |
| 蒸汽 | `landed` → `reset` | VariantHooks.tick 地面边缘 | 接入 | 原生落地复位借热。 |
| 蒸汽 | `unfold` → `fog` | SurfaceMotion.attachPaper/foldPaper | 近似 | 已发蒸汽喷柱和盲雾；Java unfold 含进入贴墙而非仅离开 wall/edge，可能过早。 |
| 雷 | `tick` → `storm_charge` | VariantHooks.tick | 接入 | edge/glide 20Hz 蓄电并维护阶段。 |
| 雷 | `dodge` → `charge` | VariantHooks.edge 或 FormMotion 弹体拦截 | 近似 | 敌发射体命中前登记射手，Java 分类按所有有效 Projectile 而非 Bedrock 确切射具白名单。 |
| 雷 | `unfold` → `retaliate` | SurfaceMotion.attachPaper/foldPaper | 近似 | 真实展开报复可达；未区分老姿态，时间上可能入墙就反击。 |
| 雷 | `landed` → `retaliate` | VariantHooks.tick 地面边缘 | 接入 | 真实落地依蓄电/射手反击；未手操全部蓄电阶段。 |
| 脉冲 | `dodge` → `parry` | VariantHooks.edge 或 FormMotion 弹体拦截 | 接入 | 入射投射物贴纸真实反射并转 owner，QA旧P2 only ordinary parry; P5具体源点未逐拍。 |
| 脉冲 | `on_wall` → `kick` | SurfaceMotion.paper | 近似 | 跳跃让墙面蹬出经夹具方向推算；缺源碰撞后的红石租约。 |
| 脉冲 | `gliding` → `mark_glide` | SurfaceMotion.paper | 接入 | Glide 事实记忆即将落地 15源tick。 |
| 脉冲 | `unfold` → `pulse_wave` | SurfaceMotion.attachPaper/foldPaper | 近似 | 展开发弹波/反弹周围弹，旧/新状态没按源限制（可能入墙也发）。 |
| 脉冲 | `landed` → `pulse_land` | VariantHooks.tick 地面边缘 | 近似 | 仍有滑翔窗口开始落地弹波，缺信号脉冲/多支援同步。 |
| 森灯 | `on_wall` → `leaf` | SurfaceMotion.paper | 近似 | 贴墙扎根疗和忘仇；行为筛选按 Java 原生视线，非源几何世界。 |
| 森灯 | `gliding` → `leaf_rain` | SurfaceMotion.paper | 近似 | 叶雨回友血、盲敌与减速均可触发；无临时灯源。 |
| 森灯 | `unfold` → `leave_leaf` | SurfaceMotion.attachPaper/foldPaper | 接入 | 离贴墙后清锚；当前未过滤进入墙，部分动作重置更早。 |
| 水 | `immersed` → `boat` | SurfaceMotion.paper | 近似 | 湿态浮力推进有，未变原定型折船、上岸姿态；深水浮升和横向岸相碰未比验。 |
| 水 | `unfold` → `cut` | SurfaceMotion.attachPaper/foldPaper | 近似 | 展开切边生成原 aimed 喷斩，但握手触发年、捕捉角和 end 都是 Java 世界光标原生结果。 |
| 水 | `dodge` → `cut` | VariantHooks.edge 或 FormMotion 弹体拦截 | 近似 | 实际闪避喷斩，缺地形冷却与间歇性湿触发。 |
| 琥珀 | `tick` → `inscribe` | VariantHooks.tick | 近似 | 每主动/被动布封，挂体 shader、阻断使用物品及定时烧；阈值/扫描节奏不同。 |
| 琥珀 | `unfold` → `seal` | SurfaceMotion.attachPaper/foldPaper | 近似 | 展开封印设限，进入贴墙也会发一次，非源“展开仅”。 |
| 琥珀 | `mark_damage` → `seal_damage` | VariantHooks.damage | 近似 | 加 +2 之前真实击中；未加源只认琥珀附着/兼容旧标条件。 |
| 琥珀 | `confirmed` → `shatter` | VariantHooks.paid | 近似 | 追击冷却和碎晶；不按源奖励/多段结算。 |
| 琥珀 | `shot` → `silence` | EntityJoinLevelEvent | 近似 | 真 Projectile spawn owner hook 缓冲；Forge非投射物射击和外来实体不能保证。 |
| 琥珀 | `teleport` → `silence` | Forge EntityTeleportEvent | 近似 | Forge 传送事件可对被封敌怪阻止；明确不拦 Java ServerPlayer 传送。 |

### sand · 17 项（接入6、近似11、缺少0、未触发0）

| 配方 | 原事件 → 函数 | 生产入口或缺口 | 状态 | 核对结果 |
|---|---|---|---|---|
| 蒸汽 | `fan` → `ash` | SurfaceMotion.sandFan | 近似 | 真扇击烧/伤与蒸汽扫沙，起点是本体而末端由 Java clip；灰释场位置和被遮挡细节待测。 |
| 蒸汽 | `mat` → `hot_mat` | SurfaceMotion.landed | 接入 | 实落地标记 hot_mat，服务端持续灼烫范围。 |
| 蒸汽 | `tick` → `smoke` | VariantHooks.tick | 近似 | 灰/垫 tick伤、失明，烟域用通用分段，落地受击多帧验收待做。 |
| 雷 | `tick` → `survey` | VariantHooks.tick | 近似 | 埋藏吸经验、小怪电弧、私有矿点；目标提示是几粒原生电火花非源长挂屏态。 |
| 雷 | `fan` → `screen` | SurfaceMotion.sandFan | 近似 | 扇击接上磁屏、来袭弹清除、精确 motif8; 弹类型/前向筛选不是源所有条件。 |
| 脉冲 | `emerge` → `breach` | SurfaceMotion.bury/sand | 近似 | 弹沙钻出抛升、有弹波；原临时红石脉冲/收益未取齐。 |
| 脉冲 | `mat_land` → `pad` | SurfaceMotion.cushioned | 接入 | 匹配落地垫的友可被向上弹起；只有 Java 真实 friend fall hook。 |
| 脉冲 | `fan` → `sonar` | SurfaceMotion.sandFan | 近似 | 扇击 +2 和上挑，原射线/脉冲地形没有全等；真实 C2S伤/向前向上位移已通过。 |
| 森灯 | `tick` → `soil` | VariantHooks.tick | 近似 | 埋土时旋转原生作物成熟，缺地形浇灌与持续发光点。 |
| 森灯 | `fan` → `pollen` | SurfaceMotion.sandFan | 近似 | 友方扇治，负面状态缩短，伤敌有；缺源完整光照和农业环境。 |
| 水 | `fan` → `mud` | SurfaceMotion.sandFan | 近似 | 原 aimed 沙形和水环、灭火／推进，没按源更换/冷却地形。 |
| 水 | `tick` → `undertow` | VariantHooks.tick | 接入 | 埋藏暗流低伤加减速已接通。 |
| 琥珀 | `fan` → `ring` | SurfaceMotion.sandFan | 近似 | 扇击定键三圈、蓄时单次护体和原沙涌；未全面复制扇光距离/所有近体。 |
| 琥珀 | `mat` → `ring` | SurfaceMotion.landed | 接入 | 实落垫生成晶圈，Mode15 沙环按 TTL。 |
| 琥珀 | `tick` → `hourglass` | VariantHooks.tick | 近似 | 埋藏时静置计时，环晕/减速；碰撞体边界与原不同。 |
| 琥珀 | `emerge` → `arm` | SurfaceMotion.bury/sand | 接入 | 离开已埋地形且满20 Java tick 则赋一次守护。 |
| 琥珀 | `damaged` → `guard` | LivingHurtEvent → 按伤害类型翻译 | 接入 | 真伤首次拿半数，晶环震开，之后正常伤量；未逐验投射/坠落的组序。 |

### shell · 18 项（接入9、近似9、缺少0、未触发0）

| 配方 | 原事件 → 函数 | 生产入口或缺口 | 状态 | 核对结果 |
|---|---|---|---|---|
| 蒸汽 | `tick` → `propel` | VariantHooks.tick | 接入 | 真实甲片的每片6%移动速度，经 AttributeModifier。 |
| 蒸汽 | `chip` → `vent` | SolidMotion.absorb | 接入 | 吸收消耗后喷甲原 Mode7，喷力按片数/3封顶。 |
| 蒸汽 | `exit` → `leave_propulsion` | VariantHooks.resolve/release + 挖掘过滤 | 接入 | 退出形态或卸配方 removeModifier；非持久写入。 |
| 雷 | `tick` → `recall` | VariantHooks.tick | 近似 | 自动回收范围5 已接，缺源从碎甲点到身体的 shell_vent 连线视觉。 |
| 雷 | `chip` → `shock` | SolidMotion.absorb | 接入 | 吸收消耗实际片数时两目标电击，不是无伤输入仿造。 |
| 雷 | `damaged` → `blast` | LivingHurtEvent → 按伤害类型翻译 | 近似 | 满甲爆伤 ×.4；基材板原生挡伤还会叠加，源最终防爆/僵直差尚未逐验。 |
| 脉冲 | `tick` → `spring` | VariantHooks.tick | 接入 | 有甲片时定期跳跃属性。 |
| 脉冲 | `landed` → `landing` | VariantHooks.tick 地面边缘 | 近似 | 实际落地踩踏有伤和推飞，但 ShellRules.landing 未派发原 elastic_wave。 |
| 脉冲 | `damaged` → `fall` | LivingHurtEvent → 按伤害类型翻译 | 近似 | 摔伤为 zero 和踩踏，原弹波同样缺，无“枪击效果等于已接”。 |
| 脉冲 | `chip` → `shrapnel` | SolidMotion.absorb | 接入 | 真吃伤消耗后按使用片数打近敌并喷甲。 |
| 森灯 | `tick` → `regrow` | VariantHooks.tick | 近似 | 按光照与定时回片；源读实际级别、器官照明与自己覆盖列表不同。 |
| 森灯 | `chip` → `mend` | SolidMotion.absorb | 接入 | 真掉片事件给周围盟友治疗并出孢花。 |
| 森灯 | `regrowth_credit` → `credit` | ReactionEffects 或 SolidMotion 回收 | 近似 | 发射反应催化加速给的是40(已换算)，ShellRules 又按30Hz换一次成27 Java tick；回收 +1 也不是源60。 |
| 水 | `tick` → `dive` | VariantHooks.tick | 近似 | 按湿态提升水下移动与挖掘，不保留源速度溢出和完整下潜控制。 |
| 水 | `chip` → `water_ring` | SolidMotion.absorb | 接入 | 真掉片后的水环推、减速和灭火。 |
| 水 | `exit` → `leave_dive` | VariantHooks.resolve/release + 挖掘过滤 | 近似 | 水下开采倍率仅服务器事件生效；形态退出 stop，呼吸/海豚可自然多存约40t，源状态恢复不完全同步。 |
| 琥珀 | `tick` → `honey` | VariantHooks.tick | 接入 | 真实碎片存在才在其附近慢化和伤害。 |
| 琥珀 | `chip` → `barbs` | SolidMotion.absorb | 近似 | 源真掉片相反伤、周围黏着与附着；12格射手距离已接，持续/不受击冷却不做强制越界。 |

## 建议修复和下一轮验收顺序

1. 配方与同一施放的反馈补齐：甲壳落地弹波与回收的定向尾端、雷传导跨湿敌路径/段数、蜂群盟友投针、脉冲丝线落锚/无目标碰墙、纸入墙误当展开。每件先从实际游戏动作触发并断言 Shader 接收，然后核短起/中/收三帧。
2. 区分长驻与短闪：表面药剂/水真实材质、照明租约与环境响应、原 aura halo/果实/泥流、换形态后遗留的玩法数据而非只留皮肤。关卡日光、黑暗、淋雨、浅水/洞口、金属墙和同渲染器受击色分别设对照。
3. 为每个共存底组建 4 个第三元素的实际 C2S 用例，检查仪表/接触 tick/主副次序、模式25从卷吸到收归的三阶段，以及友敌观察位置。剩余15组当前只证同源 GPU，未实机触发。
4. 任何未有 Java 原生实体的 P3 拟态条目继续按其专表排除。本表没有以此理由跳过任何 P5 变体，也没有拿别的生物代替后宣布源实体已实现。
