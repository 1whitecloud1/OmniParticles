# 万象微粒着色器逐项验收：形态、材质、视角与平台入口

**结论：Java 形态功能已接入相当一部分，但基岩版的形态着色器、自动适应、第一人称和方块／实体材质没有完整移植。** 会变形、看得到微粒或能操作机关，不代表执行的是基岩版的着色器。上一批专项验证通过的 9 个 Java FX 程序仍然是已验证的那 9 个，不应扩展解释为整包效果一致。

## 口径与版本

- 来源：`@2d` 当前磁盘资源包、行为包，各自 `pack_manifest.json` 都是 **0.2.43**、声明最低引擎 **1.21.130**；Git `main` 的 HEAD 为 `acb7de8833c0a0f1ec84c0174b454743ca48cd0c`，工作树不干净，按**实际文件字节**而非 HEAD 中的历史内容取证。Windows CRLF 与 LF 转换不算功能变化。
- 目标：`@op` Minecraft **Java 1.20.1 / Forge 47.4.29 / JDK 17**。未解析到有意义的目标 Git HEAD，以正式包 `build/libs/omniparticles-1.0.jar`（SHA-256 `db5ed2685edb5b86dad0aaa15851cf2185408f5ecb0d57163c8e753adaf59725`）、磁盘源码及实际运行日志交叉确认。不改正式类、资源、普通存档、已安装的游戏/光影。
- **相同**：相同渲染实现且在报告指明的已测条件下同机位通过；**近似**：Java 有可见模型/粒子、并非源着色器；**未接**：没有这个效果的 Java 绘制入口；**未验**：静态有候选，但没有足够实际画面或输入证据；**排除**：1.20.1 无原生实体，不要求新增。动作、数值、渲染入口、真实截图、同机位源程序比对分别记，不用一种取代另一种。
- 原始包只有一份 `resource_pack_2c9bd536/materials/entity.material`，**13 个自定义材质定义、11 个有 client entity JSON 的绘制载体、2 个动态附加给目标的描边材质**。不是 13 个独立效果，也不是 11 个要移植的生物。
- 7 个顶点、3 个片元作者入口经 `#include` 可达全部 95 个本地头文件（105 个 GLSL 文件）；入口以外的 95 个是依赖/函数库，不计为可独立触发的效果。环境自带 `entityVertexUtil.h`、`entityFragmentUtil.h` 不算项目资源。未发现从全部入口完全不可达的本地 GLSL 文件；这**不**表示所有函数/分支有运行触发。`client/shader_warmup.py` 是预热，不计为玩家效果。粒子 JSON、音效、贴图 UI 与引擎内置方块渲染不假称为新增 GLSL。
- 没找到本包独立的地形/天空后处理 program；这里的 `grain_screen` 是画到视口上的独立 actor 材质，方块上的邻遮光、足部接触色也在玩家变形/方块投影材质内，并不是世界地形着色器。不要与其他 F5 工程的场景 shader 混读。

## 13 个活动材质：从定义到实际 Java 入口

定义位于资源包 `materials/entity.material`。除专门的 icon 控制器外，11 类 actor 的相应默认材质通过 `controller.render.voxel_morph.particles` 绑定；描边是例外，由脚本临时加两遍。源包的“材质已定义”“玩家能触发”“Java 有替代画面”“完整移植”分开记录。

| 基岩材质 | 顶点／片元及实际入口 | 本轮判定 |
|---|---|---|
| `voxel_morph_particles` | `voxel_morph.vertex/.fragment`。 `client/appearance.py:311` 创建 `particles` carrier；同材质由 `transfer_visuals.py:52` 构造移动代理，`entity_skill_fx.py:47` 也会复用。普通端点重组、拟态、锁格、纸船、形态过渡、光照和自动适应在此分派。 | **近似/有缺项**。Java 用 `MorphRenderer` / `PrimitiveGrains` / `MimicView`、原版方块/实体绘制，没有这个着色器。 |
| `voxel_morph_grains` | `voxel_morph_grains.vertex/.fragment`。 `client/grains/figure.py` 的 `grain_body`，`appearance.grain_view` 为稳定人形/压块/虫群、部分受伤人形到达提供；锁格、载具、专门迁移等会切回上一入口。 | **近似**。Java 的 `HumanGrains` 与 `PrimitiveGrains` 用 CPU 顶点和原版 `RenderType`，没有源身体着色材质。 |
| `voxel_morph_remains` | `voxel_morph_remains.vertex` + 继承 grains FS。 `client/body_remains.py` 衰落沉积/复活回聚代理；token、跨维度/远距离换地点、恢复皮肤。 | **近似**。Java `BodyRemains` 确有坍散和回聚，真实死亡复活已测；曲线、颗粒朝向轨迹、源片元材质并未移植。 |
| `voxel_morph_mob` | `voxel_morph_mob.vertex` + grains FS。 `client/assimilation/reserve.py:21,46` 的 mob body 代理；动态实体维持、碎屑和外壳，不等于玩家自己的拟态模型。 | **未接同一着色器**。Java 普通拟态用原生模型/粒子；敌人同化动作的功能细分见战斗台账。不能拿蓝羊拟态的截图替代这一入口。 |
| `voxel_morph_attachments` | `voxel_morph_attachments.vertex` + grains FS。 `client/grains/attachments.py` 单代理并发翼/环/爪，按身形/姿态重配 socket、增长配送、第一人称标记。 | **近似**。Java `CombatAppearance` 的程序化外件可见，但并非原同一 shader/socket 表；外件动作详见战斗台账。 |
| `voxel_morph_reaction_icon` | 自有 `voxel_morph_reaction_icon.vertex/.fragment`。 `reaction_marks.py` 打包帧序、时间、显隐；单独 icon 控制器，双线性图集采样。 | **近似**。已复制原图集，Java 用 `ReactionVisuals` billboard，没移植该 VS/FS。反应主体 mode 24 的等价证据不能算图标 shader。 |
| `voxel_morph_fx` | 共用 `voxel_morph_fx.vertex` + grains FS，`VM_FX_BASE` 模式 0–16，`grain_fx` → `fx_materials/kinds`。 | **部分相同**。当前 Java 可实际加载 7／13／14／15／16；7 只认可已经接入/有证据的参数支线，不算整个 BASE，0–12 的详细见基础脱离特效台账。 |
| `voxel_morph_fx_combat` | 同 FX + grains FS，`VM_FX_COMBAT` 模式 17–30，`grain_fx_combat`。 | **部分相同**。Java 18、19、24、25 有专门程序；其余逐项看战斗/P5 台账。 |
| `voxel_morph_fx_forms` | 同 FX + grains FS，`VM_FX_FORMS`，只有 mode 31，`client/grains/form_moves.py` 收 27 个动作。 | **27/27 未接原 mode 31**；多项机制已有普通 Java 粒子或不同变体着色器，下表逐项分开。 |
| `voxel_morph_fx_organs` | 同 FX + grains FS，`VM_FX_ORGANS`，mode 32，外件技能特殊动画。 | **未接该专门程序**。即使 Java 外件/羽毛等可见，也不能作为此 shader 等价，细项见战斗台账。 |
| `voxel_morph_screen` | 继承 FX BASE；`DisableDepthWrite`、`depthFunc=Always`。`client/grains/screen.py:52,73` 的粉末/侦察，`client/grains/marks.py:74` 共享 actor。 | **未接原视口程序**。Java RenderLevelStage 对 mode 10/11 存在识别条件并不代表已装载这两个 program；现有 9 项中没有 10/11。普通 HUD 不是替代验收。 |
| `voxel_morph_echo_mask` | 继承 NetEase 原生 outline base，写 stencil、禁止写色/深度、Always。`client/functional.py:132` 的目标 mark → `outline.py` 添加 mask。 | **未接原材质**。现有 `MimicSenses.sense("echo")` 只给附近实体头顶发送 `NOTE` 粒子并播放蝙蝠声，没有写模板的遮罩，不能当成原描边。 |
| `voxel_morph_echo_edge` | 继承 NetEase 原生 outline，禁止写深度、Always。与 mask 同个 actor 合加；任一失败回退，计时移除。 | **未接原材质**。目标 mark 还有绑定且关闭深度检测的 ◇ 文本板，那个是文字叠层，不是第二遍模板。 |

核对 `@op/build.gradle` 的生成白名单与实际 `BedrockFxRenderer`：**7、13、14、15、16、18、19、24、25**。完整 FX 源作为模板留在资源里，不代表构建、装载或触发了每个分支。材质 atlas 逐字节复制仅证明资源，不能给没有绑定 atlas 的绘制器加分。

## 身体/材质/视角逐项

| 基岩效果（代码抓手） | Java 现状及审核 |
|---|---|
| 人形 1,728 粒、皮肤/袖层、盔甲不同材质金属高光（`layout`、`skin`、`color`、`grains.vertex`） | **近似**。Java `GrainBodyLayout` / `HumanGrains` / `BodyMaterial` / `GrainArmor`，使用原生玩家的皮肤和 Classic/Slim 映射并替换身体。四种盔甲能分色；原 fleck、高光、皮肤权重/4D 图集取样没有同一路径。 |
| 人体步行/下蹲/跃落摊开、像素关节、受力扭转（`pose`、`joint flags`、`body_force`） | **近似**。Java 基于原版姿态与 `BodyMotion` 测速、跳/落展开；源贴身/受力碰撞形变、landing slide、按模型各骨骼相位未逐帧对应。 |
| 压块静止、锁位/解锁（源 tile 18） | **近似**。Java `SolidMotion` 锁定与固定色微粒；外角定位、地面着色并非基岩实现。 |
| 虫群（源 scatter、附每粒飞姿、色、轨迹） | **近似**。Java `PrimitiveGrains` 逐粒周期摆动，移动/飞升是真实形态；源身体组合和摄影视角边缘不一致。 |
| 水洼・缩体、铺展的可连通地表，收拢的残留面（`appearance._report_puddles`、`blockSurface`、`first_person`） | **近似/部分子类有专用 shader**。Java `PuddleMotion/PuddleDraw` 有真实低体型/透明面/铺展，六种元素的 mode 16 单列；基础水面的几何映射、混合、临界边缘不算同一 shader。 |
| 流带・软身、尾迹、贴地/攀附（源 tile 2） | **近似**。Java `PrimitiveGrains` 正弦尾带和实体运动；源余辉、身体采样与特殊过渡没有同一绘制。 |
| 陀螺球・普通/滚动/挂载（tile 1/15） | **近似**。Java球体旋转和滚动/货物力学；球粒分布及拖尾是不同画法，技能源 mode 31 独立。 |
| 纸片・正片、侧身、贴壁、折翼、纸船（tiles 3/8/7/11/17） | **分片**：Java 正片、侧身可见；`SurfaceMotion` 提供部分墙/滑翔/水面姿态机制；Java 主 primitive 只为 edge 单独旋转，其余没有原纸壁/折翼/纸船造型 shader。未把机制当全部造型。 |
| 潜沙・未埋、埋下、沙柱（tiles 4/9/16） | **分片**：Java 沙堆及 buried 高度变化；普通云/沙类替代，不具源沙柱/颗粒边缘、地表动画。 |
| 碎片外甲・核心，石、冰、黑曜石、岩浆、木、金属（5/10/12/13/14/19/20） | **近似**。Java core/外板几何、部分颜色、实际吸附/掉片；源硬壳每行上亮下暗、板/布/脸分开取样、元素细纹没有等价对照。 |
| 水上载具、船头摆动、第一人称船壳在世界空间 | **近似**。Java `ParticleBoatRenderer` 真实可乘的船和定制船壳（不是玩家额外绘一艘），不等于源 `voxel_morph_boat.h` 各顶点或首视角合成。 |
| 缩放/返祖/跨形态逐粒出发和归位（0.35×／1×／2×、伤口继承、运动光迹） | **分片**。Java 体型/碰撞服从真实切换，可见 9 tick 新形态抖散和缩放；不实现原两端点逐粒轨迹 `grainProgress/travel`、伤口可见性、双材质沿轨迹插值。静态对比和持续动作都不当成逐帧同轨迹。 |
| 窄处穿行、渡送轨迹（auto 61/62，`transferVertex`） | **近似**。Java `SqueezeMotion` 检查物理路线/落点，原版 POOF/CLOUD 和 human squeeze 外形；原源转移着色器的路径位置/门洞切片/粒子流未接。 |
| 余粒膨胀、压缩安全与星粒（`swell`、`stormStar`、`autoBody`） | **分片**。Java 已有体型/碰撞、压力、安全回弹；原身体星粒、外边缘星光不等于脱离 FX，也没有原身体 shader。 |
| 第一人称空手手臂/袖子 | **近似**。Java `FirstPersonGrains` 仅人形空手相关 `RenderArmEvent` 用 192 格皮肤样本替换单只胳膊，物品/地图仍走原版；不是源身体着色器近眼臂或完整视口。 |
| 第一人称四周微粒/过渡扫边、落地腿粒、压迫镜头拖拽、星边及自动适应短闪（`eyeGrain`、`forceEye`、`autoGlimpse`） | **未接**。Java 小格 HUD/空手有绘制，也不等于相机边沿的 shader；未找到源公式/屏幕空间的等价挂接。粉幕和观察框另属 `grain_screen`，见上。 |
| 拟态方块・每粒方块多面采样、邻接面遮光和折返／贴图替换（`voxel_morph_block_light/surface/tile`） | **近似**。Java `MimicView` 用原生 block state 渲染，支持门双段等。不是原每粒方块贴图、近邻遮蔽或过渡两端混色。 |
| 拟态方块・草/叶/藤/荷叶染色、泥湿光、火热光和 Sculk 标记 | **分片**。原生模型本身的 tint/light 与 Java 个别机制存在，不是 Bedrock biometint 采样、折射/发光规则及两遍 NetEase stencil。不可据图集字节相同打勾。 |
| 功能方块・操作状态（发光/熔岩/红石灯、方块边沿供电/合成产出微粒） | **分片**。Java 继电/灯及独立机器已测可运行，原生方块状态变化可见；源码 `functionKind` 在形态 shader 内的多面 emissive/模拟粮颗粒路径不全。 |
| 拟态实体・关节、皮湿/游泳、质地与眼睛 emissive、组织（包括史莱姆单外面凝胶） | **近似/部分未验**。Java `MimicView` 原生实体代理/NBT外观即可见蓝羊/鱼/船；没有基岩 `voxel_morph_entity_profiles/gear/skin` 的粒子关节、凝胶定向面/眼睛发光逐一替换。版本缺失的实体不要求创建，同一 1.20.1 实体适配也不算 shader 逐像素。 |
| 死亡坍散、衣甲残留、近处回聚、远处/跨维度及清除 | **近似**。本地死亡+复活重聚/恢复遮蔽路径实机通过；跨维度、两玩家、其他观察者没有在本轮重测。Java CPU 残骸不同于源 `voxel_morph_remains.vertex`。 |
| 翼、环、爪的不同宿主 socket 和由体内送粒／装配 | **近似/专案**。源 `attachments.py` 有九形和侧纸、潜沙、折翼、载球等不同 socket 及插值。Java已有外件和部分颗粒槽逻辑，非原同一材质，逐动作归战斗报告。 |

Java 1.20.1 的无来源项按图鉴/注册表排除而不是硬凑（如原生没有的 bogged、creaking）。此前已单独交付的 WIND 兼容不等于它们是 1.20.1 原生，也不在本轮新增/删除。源的 135 实体、47 功能组是清单数量，不是材质实机通过数；见 `../mimic-p3-port-audit.md`。此前对 1.20.1 原生羊驼/竹筏/热带鱼的通过仅算原生能力和外观，不算 `mob_body.vertex` 等价。

当前正式图鉴声明的 12 个 `type` 缺项：`camel_husk`、`armadillo`、`nautilus`、`happy_ghast`、`ghastling`、`copper_golem`、`zombie_nautilus`、`bogged`、`parched`、`creaking`、`ominous_item_spawner`、`elder_guardian_ghost`。另 3 项 `breeze`、`wind_charge_projectile`、`breeze_wind_charge_projectile` 是上一批已有、明确使用 `omniparticles:` 命名空间的兼容实现，不列为 1.20.1 原生。静态读 JSON 的 120 项 `minecraft:` 映射不是 120 项实际画面通过；实际取用仍由 `Species.present()` 查本版运行时注册表。

## 形态技能 mode 31：27 个着色器分支逐项

源 `client/grains/form_fx.py:11–23` 声明稳定 0..26 的 kind，`client/grains/form_moves.py:338–357` 将实际技能消息映射进去，`voxel_morph_fx_forms.h` 分派。下表 Java 的「已接」严格指动作/替代粒子；**本包的 mode 31 shader 派发为 0/27**（没有生成、没有注册、没有给这些动作发送 31）。即便同一动作经 `VariantHooks` 另画 mode 7/16，也只能算并行变体，不能勾销该条。

| ID / 基岩效果 | Java 入口核对（原 shader 一列全部未接） |
|---|---|
| 0 `SHELL_ABSORB`，吸震/来向碎片 | `SolidMotion` 收据与受击 `CRIT` 有路径；没有源带种类/来向的吸附图形。 |
| 1 `SHELL_BURST`，震散外甲 | `SolidMotion` 实际释放和 POOF，用不到源外甲发散。 |
| 2 `SHELL_GUARD`，抬护甲朝来向挡住 | 有槽位/防护，未见原方向性的护挡运动独立图层。 |
| 3 `SHELL_RECOVER`，碎片回甲 | `SolidMotion` chip/recall/回收与块色判定；没有跟随带材质碎片的收束轨迹。 |
| 4 `SWARM_DASH`，虫群直冲尾迹 | `SwarmMotion` 移动和 CLOUD 分段；不是源尾迹。 |
| 5 `SWARM_STING`，蜂刺持续/治疗分色 | `SwarmMotion` 路径、电火花、命中回执；只确认替代绘制，未验治疗分支的原色形。 |
| 6 `SWARM_VORTEX`，蓄/持续龙卷 | `SwarmMotion` 目标和 CLOUD；未接源续流时间、风眼及水/元素各色分支。 |
| 7 `SWARM_RELEASE`，定向/圆形散出 | `SwarmMotion` 释放、粒子/变体；未接原定向/圆形像素形。 |
| 8 `SWARM_GATHER`，多掉落卷回 | `SwarmMotion` gather 范围和拾取；原多物体飞线/位置合并没有相同绘制。 |
| 9 `SWARM_JAB`，包裹中的啄击 | `SwarmMotion` wrap/真实伤害和普通微粒，原围身体格的啄刺轮廓未接。 |
| 10 `SWARM_PART`，包裹退出拨散 | 有结束/解除与 `wrap_end`，原两翼拨开轮廓未接。 |
| 11 `RIBBON_HOOK`，出手拉丝 | `RibbonSnare` 锁端点和轨迹粒子，不能替代原出手几何。 |
| 12 `RIBBON_LUNGE`，飞扑拖尾 | `SurfaceMotion` 移动/END_ROD 及变体回调，原片状拖尾未接。 |
| 13 `RIBBON_BIND`，目标绑缚环 | `RibbonSnare` 拉/缚、连线，原随目标体宽/身高绑定的卷层未接。 |
| 14 `RIBBON_SNAP`，绷断／散放 | 已有清理/通知以及相关变体，未见与源断裂图形等价的独立帧。 |
| 15 `BALL_ROLL`，球态持续滚动尾迹 | `SolidMotion` 实际驱动和 POOF；真实验了蓄力球体/移动，不是源尾迹。 |
| 16 `BALL_HIT`，撞中目标冲粒 | `SolidMotion` 命中/元素回执；原专用目标脚边冲击形态未接。 |
| 17 `BALL_BOUNCE`，撞地/墙弹粒 | 有反弹及 POOF；源有入射法线、球半径及高，Java并非同一。 |
| 18 `WATER_SPRAY`，喷水灭火圆弧 | `PuddleMotion` SPLASH、灭火和元素喷射；正面像素水弧不是原程序。 |
| 19 `WATER_SURF`，顺流身体轮廓 | `PuddleMotion` 每路径 SPLASH 与水洼真实下台阶；没有原沿身体宽度的滑水 shader。 |
| 20 `SAND_DIVE`，潜沙卷粒 | `SurfaceMotion` 切埋和部分原版粒子/变体；非原朝内卷动的 shader。 |
| 21 `SAND_EMERGE`，浮沙散粒 | `SurfaceMotion` emerge 路径和 CLOUD；非原色泽和逐粒高度。 |
| 22 `BALL_PARRY`，球挡来弹弧 | 有弹道/球形态条件和部分元素覆盖；未验证独立原底色格挡弧，不能用任一撞墙回执替代。 |
| 23 `PAPER_SLIP`，纸片闪开弹道 | 有投射物闪避与纸片姿态；原贴身体的薄面亮弧未接。 |
| 24 `HANDOFF_AMBUSH`，退出伪装突袭 | 有拟态／基础形态切换与其他攻击入口；未找到基岩此种类画面 Java 同一派发，未把一般攻击代替。 |
| 25 `HANDOFF_SHOCK`，形态承接冲击 | 有形态切换/独立冲击/变体；没有这一 shader 的定向外扩。 |
| 26 `SWARM_WORKER`，工蜂/收割，按命中与作物数着色 | `SwarmMotion` `worker_burst`、HAPPY_VILLAGER，游戏能收割。不是源按命中/收割数量组装的粒群。 |

## 自动适应的身体特效码

每项来自 `client/auto_visuals.py` 的 CUES/RULES/DISC 及 `voxel_morph_auto_apply.h` 的绘制分派。不是方块功能同义词，也不是 FX mode 编号。Java 没有移植和挂接这一套原身体 GLSL 路线；即便 Minecraft 里存在发光、保护、靴子、挖掘或类似粒子，这 **34 项都不能评为原 shader 完整**。未逐种实机演示没有接入的源效果。

| 码 | 源身体视觉 | 码 | 源身体视觉 |
|---:|---|---:|---|
| 1 | wind，防风衣粒 | 3 | cocoon，包裹 |
| 4 | umbrella，伞面 | 5 | sonic，声波环/胸口开纹 |
| 6 | mask，南瓜罩 | 7 | gold，金饰 |
| 8 | felt / quiet_feet，毛毡或静音足粒 | 9 | anchor，锚 |
| 10 | mirror，反照面 | 11 | shed，壳层脱落 |
| 13 | spring，脚弹簧 | 14 | anvil，全体铁砧化，独立于 autoPiece |
| 16 | gills，鳃 | 17 | pollen，蜂群/花粉 |
| 18 | lamp，灯具 | 19 | reach，前臂伸展/辅助装具 |
| 20 | charge_storm / storm，电弧 | 21 | beacon_ray，信标 |
| 22 | conduit_ring，潮涌环 | 23 | DISC，唱片三频段环 |
| 24 | survey，侦察鸟 | 25 | dodge，收缩/残影 |
| 26 | stilt，高跷 | 27 | back_furnace，背炉 |
| 28 | spectacle，护目镜 | 29 | seam，危险接缝/标记 |
| 30 | frost / snow_run，霜 | 31 | shore_shiver，岸上颤动与紫光 |
| 32 | loosen_web，挣脱蛛网变形 | 33 | berry_step，护胫 |
| 34 | soul_float，灵魂微火 | 35 | shelf，书带 |
| 36 | affinity，心形 | 37 | tunnel，矿感应 |

`2/12/15` 在源代码明确退役且直接返回不绘制，不列缺失；`0` 是无显示；`60/61/62` 是独立身体协议分支（半透明染色、转移、穿缝），不是自动适应物件码。另有 `autoGlimpse` 的短时第一人称下缘闪光，已经在视角行标为未接。

## 当前源入口指纹（完整字节）

递归局部依赖数量含入口自身，未计引擎外部头；依赖互相共享，不能相加当文件数。

| 入口 | 局部可达文件数 | SHA-256 |
|---|---:|---|
| `voxel_morph.fragment` | 4 | `6d829c603098785ae7a87c4e2ed252e3adbea1b0c23463ad946ed925ef17e28a` |
| `voxel_morph.vertex` | 35 | `62fae9a3094186261301d4aed410155e2f741fa39220a303e197f86ecade0d81` |
| `voxel_morph_attachments.vertex` | 14 | `ef9107220c37cbf16c6f67bc595ddd766c76513cbc372c8be358a4e5d20bb788` |
| `voxel_morph_fx.vertex` | 46 | `0668aab4987a9ec08d4a9dfadb62a46616589a4041127be3d10bdef8d55edd51` |
| `voxel_morph_grains.fragment` | 4 | `8e5d87cd9feb9bbdc8f77054e02837267135f54769a9521ec56281eacc911ae4` |
| `voxel_morph_grains.vertex` | 37 | `4cc1753491edb21324222180497c043c1486ee6c50ed6deea915c83c957bf791` |
| `voxel_morph_mob.vertex` | 12 | `c0fd0e57eada04891100d07156b62d369ca5837938cd084a46bd0c9bb25fe008` |
| `voxel_morph_reaction_icon.fragment` | 1 | `496511daccccb67f79d95f0cc12de3aa5b7c1993c7b7584dd4a0763104174190` |
| `voxel_morph_reaction_icon.vertex` | 3 | `5a98102b24bea921dfd0992118d7ea49f699b9908f7e675f9a4c0beb81cd1ff9` |
| `voxel_morph_remains.vertex` | 5 | `8aee86ff6838ec0ce2cb4b64cd31be83050a9074d07ec1e012a9cda597fa5a0b` |

## 本轮真实 Forge 客户端证据

实际启动 Forge 1.20.1，NVIDIA RTX 4060 Laptop，隔离世界 `omni-native-1797157805984`（本地 04:30–04:31），用已有游戏按键/界面和普通 C2S 输入路径，不用单测冒充游戏。P1 的空手、死亡、复活聚合和清除全通过；P3 的图鉴、双段方块恢复、独立炉界面、真实箭命中、继电器开／持续／关闭全通过。39 项 P2 碰撞/动作断言另算。真实程序退出 0、`driverError=false`，后者只代表测试驱动没有异常，不是额外的视觉断言。

新增 `SHADER_PLATFORM` 的 **20/20 是 Java 形态/绘制入口检查，不是 20 个同位相原 shader**。从真实 GPU 帧缓冲保存图片，确认下列画面：

| 截图 tick | 真实 Java 画面/入口 |
|---:|---|
| 9、17 | 带皮肤和盔甲的人形、立方形。tick 13 另外拍到切换第 3 tick，记录的是 Java 过渡。 |
| 42、51 | 充能球和虫群的绘制回调通过；有实际滚动/普通白颗粒，快照中主体分别被白颗粒部分遮挡，不能从这两张确认完整微粒轮廓。 |
| 72、83 | 矮蓝水洼、流带；tick 76 另拍到流带切换第 2 tick，不等于逐帧重组验收。 |
| 93、101、111 | 纸片两种可见角度，侧身成为细薄一列；低沙堆。 |
| 119、128、137 | 碎片外甲核心、0.35 倍、2 倍均有实际画面。未逐个取样六种板材/全部元素的边沿光泽。 |
| 146、165 | 还原后的原生人物；船为真实乘坐，有蓝色水面和一部分船壳。低角度单帧不能确认全船壳。 |
| 207、366、412 | 挤缝所在时点的白色替代微粒、铺展水面、放大的人形前体，都是 Minecraft 帧中的可见输出，不是原 `transferVertex` / `swellInk`。 |
| 611、625、641 | 实见空手微粒手臂、持剑用原版物品渲染、X 后回到正常第三人称；没出现基岩版四周微粒层。 |

截图目录 `run/omni-qa/screenshots`，前缀 `omni-native-1797157805984-shader_platform-`；P1 的死亡/回聚和 P3 的门/羊/机器用同一世界对应前缀。查看[形态拼图](../../build/shader-audit-platform/omni-native-1797157805984-body.png)和[第一人称拼图](../../build/shader-audit-platform/omni-native-1797157805984-view.png)。拼图只裁切、排列本次实机截图，不是同机位基岩对照。没有启动含本项目的网易基岩客户端，没有用直接发包模拟出不存在的 Java 着色器。两客户端、多设备、装光影包继续未验。

**补拍**：`omni-native-1797158238790`（同版 Forge、隔离生存，退出 0），第三人称俯角，`OMNI_PLATFORM_STATIC_RESULT actual=4/4`。亲看帧 [24 静止陀螺球](../../run/omni-qa/screenshots/omni-native-1797158238790-shader_platform_static-24.png)、[49 虫群](../../run/omni-qa/screenshots/omni-native-1797158238790-shader_platform_static-49.png)、[73 水洼](../../run/omni-qa/screenshots/omni-native-1797158238790-shader_platform_static-73.png)、[122 载具](../../run/omni-qa/screenshots/omni-native-1797158238790-shader_platform_static-122.png)。前三帧没有白粒遮挡，可清楚辨认球形、棕金虫粒及低蓝圆面。载具确认实际坐上且水面能看到金色边沿与部分桨/壳，船体其余部分在水面下被遮，不能用它验收完整船壳或第一视角材质。补拍不改变基岩同 shader 判定；正式 JAR SHA-256 再核对不变。

[105 文件、材质、依赖和原始指纹总索引](shader-audit-20261213-source-index.json)与本页效应表配合使用。

## 优先顺序

1. 先补玩家会马上感知的缺口：第一人称瞄准边缘/转换动画，分开移植主身体与双端点重组 shader。保留 Java 真实体碰撞、原版主副手与地图。
2. 再按 mode 31 的 27 个消息 kind 接通源着色器并匹配 H/J、第一人称和持续释放；先做目前已经有真实机制的水洼、陀螺球、虫群，便于逐条同触发验收。
3. 功能方块的邻遮光/双遍模板以及 34 个自动适应独立核对。不新增 1.20.1 原版没有的实体。已证明部分 FX 的程序限界方法可复用，避免一次链接全着色器再触发显卡瓶颈。
