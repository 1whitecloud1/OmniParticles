# P5 · 54 个形态配方的服务端接入与验收边界

**实机复测通过（`omni-native-1797154756844`，Forge 1.20.1，生存模式）**：按 `form + recipe` 去重，54 个不同配方的 54 项代表性行为断言均通过。另测客户端选散沙、装配脉冲、主技能扇击，选中、扣血、实际位移三项均为真；卸装和恢复人形通过。这不等于 197 个源绑定已逐个验收。

## 如何解读

- 参考：基岩侧 `behavior_pack_03ffeccc/VoxelMorphScripts/server/variants/{registry,human,cube,ball,swarm,puddle,ribbon,paper,sand,shell}.py` 的 `events`。9 种形态 × 6 组精确配方，197 个源事件绑定，不是 197 个独立技能，也不是 197 项已经验收。
- Java：`src/main/java/com/whitecloud233/modid/omniparticles/variants/`。入口 `VariantHooks` 只消费服务器已经确认的动作和受击事件，不接收客户端自报命中。共用空间查询、友敌过滤、定时限额属于 `VariantRule`；各形态独立实现。基础形态由 `forms` 持有；元素反应、表面转化、充能与配方由 `elements` 持有。
- 以原生 world gameTime 计时，基岩脚本 30 Hz 的持续时间向上取整到 Java 20 TPS。形态、维度、精确配方变化使瞬态规则失效；已完成的丝线单独保存抛出时的配方，随记录过期、主动撤线、脱离维度、死亡或下线退出。自由配方不会触发 54 个专属分支。
- 表中的“2D 事件入口”是每个源配方需要检查的入口全集，不表示全部无差异映射。伤害类修正尽量并入确定的主击前，接触型反馈在实际命中后处理；硬控使用原生减速、虚弱与移除目标近似，不改生物 AI 开关。限时灯、红石脉冲、动态表现、跨形态遗留、击杀结算和多人边界不可凭本表宣称一致。
- QA：`src/qa/java/com/whitecloud233/modid/omniparticles/qa/VariantSteps.java`，仅隔离测试源集。52 个配方在启动后的真实集成服里投递动作事实，观察实体生命、状态、速度、蓄能或数值返回；另外 2 个配方等真实世界 tick，其中蒸汽立方体通过客户端姿态包固化。另有客户端选择散沙、脉冲配方、发出主技能并验证目标位移与扣血的独立链路。不是 54 次手操通关、逐帧画面对比或多人联机验收。

## 验收证据

- 游戏启动后在独立单人世界执行，NVIDIA GeForce RTX 4060 Laptop GPU。最终日志：`OMNI_QA_VARIANTS passed=54/54 total=54 uncoated=true mode=SURVIVAL injected=server_contacts`。逐行核对 54 个 (form,recipe) 键均唯一，与下表集合相同。
- 立方蒸汽：`braced=true launchY=1.21`。滚动光球：生命值由 12 恢复到 13，同时获得速度效果。客户端散沙×脉冲：测试目标出手前 `stationary=true effectiveAi=true hp=20.0`，操作后 `selected=true damaged=true moved=true`，采样前后位移约 (0, 5.480, 6.815) 格；该目标无重力，位移用于确认冲量生效，不是自然战斗距离平衡数据。
- 清场：`OMNI_QA_VARIANTS_CLEAN pairCleared=true human=true`；整轮 `driverError=false`。时间点截图：`run/omni-qa/screenshots/omni-native-1797154756844-variants-{45,205,340}.png`。这些是抽样记录，不代表每个分支的画面均验收。
- 仍缺两条精准派发：萤火精灵直接瞄准盟友的治疗蜂刺，以及弹射跳索空挥撞墙时的反蹬。已有普通蜂刺后群体治疗、命中后弹跳等不同作用，不应替代前述两项。

## 首轮散沙输入复查（`omni-native-1797154173682`）

- 服务端规则观测脉冲散沙扇击的速度向量为 `(0, 0.55, 0.95)`，客户端发键后的独立目标检查为 `selected=true damaged=true moved=false`。这是两项不同检查，后者不计入 54 个见证。
- 该位移场景原先生成 NoAI 尸壳。Forge 映射中的 `Mob.isEffectiveAi` 检查 `isNoAi`，实体的本地控制和 `LivingEntity.travel` 也受这一判断影响。第二轮测试只移除假人的自主行为目标，不关闭物理；出手前先验证静止，出手后保留原位移平方阈值 0.2，另外要求沿视线前进超过 0.35、向上超过 0.25 格。

### human · 18 个源事件绑定

| 配方 / 变体 | 2D 事件入口 | Java 机制 | 实机断言目标 | 差异或待复核 |
|---|---|---|---|---|
| steam / 霜焰行者 | `tick`、`burst`、`strike_damage`、`strike` | 地面冷热切换、蓄热与隔次近战破裂 | 蓄热后基础伤害 1→3 | 热源方块集合、视觉温标未逐条对照 |
| storm / 雷铠重装 | `hurt`、`strike` | 有效近战补电，受击优先向攻击者及邻近目标放电 | 近战充能 +0.35 | 多人放电待验证 |
| pulse / 跃动脉冲体 | `burst`、`rebound` | 爆发抛飞与反冲上勾 | 同时观测伤害与 Y 速度 | 收益统一走 Java 战斗账本 |
| lantern / 森灯守望者 | `tick`、`burst` | 白昼驱散亡灵、爆发治疗 | 亡灵燃烧且自己回血 | 白昼开窗条件为原生天空可见性近似 |
| water / 深海潮汐手 | `strike`、`jet_wall`、`jet_hit` | 凝结充能、命中水花、撞墙反冲 | 喷水目标减速与推离 | 不同障碍墙面角度未全测 |
| amber / 晶响律者 | `burst`、`hurt`、`strike`、`mark_damage`、`confirmed` | 标记→友方追击加伤→消耗并范围回声 | 标记下 1→4，确认后还原 1 | 跨形态残留符印尚未延续 |

### cube · 14 个源事件绑定

| 配方 / 变体 | 2D 事件入口 | Java 机制 | 实机断言目标 | 差异或待复核 |
|---|---|---|---|---|
| steam / 蒸汽锅炉 | `tick`、`unbrace`、`damaged` | 静置增压，解固、跳起或受击时泄压并产生蒸汽 | 真等待后解固 Y 速度 >1.05 | 站在立方体上的其他玩家未实测 |
| storm / 磁暴避雷墩 | `tick`、`unbrace`、`damaged` | 静置吸附、拦截来袭弹、三层放电 | 固化态弹伤 8→2 | 投射物拦截曲线按原生速度推算 |
| pulse / 红石弹簧踏板 | `tick` | 友方弹跳与缓落、近敌击退 | 近敌升空 | 不写入临时红石信号 |
| lantern / 光合盆栽 | `tick` | 固化或扎根后催熟附近作物、群体治疗 | 固化状态回血 | 未放置原版临时光源 |
| water / 深海配重块 | `tick`、`brace`、`landed`、`damaged` | 水下压沉、液压冲击、落地砸击 | 固化击退并减速 | 不额外改变附近流体 |
| amber / 蜂蜜音箱 | `tick`、`hurt` | 近身黏滞、受击反黏、静置声呐 | 攻击者被减速 | 私有提示代替原版多目标侦测着色器 |

### ball · 21 个源事件绑定

| 配方 / 变体 | 2D 事件入口 | Java 机制 | 实机断言目标 | 差异或待复核 |
|---|---|---|---|---|
| steam / 冰火保龄球 | `roll_cell`、`impact`、`brake` | 按经过的地面单元累计霜层，撞击或急刹热爆 | 经过四格后急刹灼烧与致盲 | 冰面速度与单位换算待调 |
| storm / 磁轨铁球 | `rolling`、`bounce`、`impact`、`damaged` | 滚动吸附、碰撞放电、防爆 | 近敌向球体移动 | 碰壁取材点、穿甲金属名单近似 |
| pulse / 红石弹珠 | `bounce`、`impact_bonus`、`impact`、`tick` | 反弹叠连击，撞击结算，超时归零 | 碰壁后额外伤害 +1.5 | 连续真实弹道未逐条复核 |
| lantern / 蒲公英光球 | `rolling`、`tick` | 限长孢子路径，沿路友方治疗加速、敌方减速 | 经真实世界 tick 获得治疗与速度 | 无四格间隔实体灯槽 |
| water / 水压涡轮球 | `drive`、`brake` | 水中推进、急刹水浪 | 急刹伤害与减速 | 先起滚再推进，水面自动上岸未完全还原 |
| amber / 块魂粘球 | `impact_bonus`、`impact`、`rolling`、`bounce`、`brake`、`roll_stop` | 按体积区分携带或减速，停滚、反弹时抛出 | 停滚后伤害和抛出 | 牵引使用原生速度，不强制穿墙瞬移 |

### swarm · 38 个源事件绑定

| 配方 / 变体 | 2D 事件入口 | Java 机制 | 实机断言目标 | 差异或待复核 |
|---|---|---|---|---|
| steam / 沸汽炙蜂 | `flight`、`sting`、`dash`、`tick`、`shot`、`worker_burst`、`vortex_contact`、`vortex_release` | 湿翼蒸发、灼刺、蒸汽烟带、干扰射手、漩涡灼烧 | 蜂刺灼烧与致盲 | 未复刻额外滞空能量反馈 |
| storm / 雷云蝗群 | `sting_bonus`、`sting`、`worker_burst`、`vortex_contact`、`vortex_release` | 单体补偿、近敌连锁、工蜂与风眼电击 | 单体蜂刺触发虚弱 | 工蜂多目标额外加伤上限待校准 |
| pulse / 跳弹蜂阵 | `sting`、`wrap_start`、`wrap_tick`、`wrap_end`、`worker_burst`、`vortex_release` | 弹射、裹挟连挑、解脱抛射、工蜂与漩涡升空 | 蜂刺使目标升空 | 弹射为即时命中链，不是每段独立寻路实体 |
| lantern / 萤火精灵 | `flight`、`sting`、`heal_sting`、`wrap_start`、`vortex_release`、`pollinate`、`worker_burst` | 昼夜能耗、采蜜治疗、援护、授粉与绽放 | 蜂刺后自己回血 | heal_sting 已实现回调，友方瞄准入口尚未从 P2 接入 |
| water / 水滴鱼群 | `flight`、`sting`、`worker_burst`、`vortex_release` | 湿翼水下推进、激流、工蜂灭火与水龙卷 | 水滴击退和减速 | 漩涡流体冷却不强改方块 |
| amber / 蜜蜂工坊 | `sting`、`wrap_start`、`wrap_tick`、`wrap_end`、`gather`、`shot`、`worker_burst`、`vortex_release` | 树脂刺、茧禁射、挣脱碎茧、强化采集 | 减速且采集半径 9 | 控制用原生状态与中断，非脚本硬锁 |

### puddle · 18 个源事件绑定

| 配方 / 变体 | 2D 事件入口 | Java 机制 | 实机断言目标 | 差异或待复核 |
|---|---|---|---|---|
| steam / 间歇温泉 | `pool`、`spray`、`surf_end`、`tick` | 热泉、喷泉、冲浪末端蒸汽及雾区 | 喷泉抛高 | 池范围复用 P2 占用采样间隔 |
| storm / 电磁雷池 | `surf_cell`、`spray`、`tick` | 滑行带电路径、贯穿电流 | 目标虚弱 | 穿透采用原生体积射线 |
| pulse / 果冻蹦床 | `pool`、`spray` | 弹床、喷射上挑 | 喷射击退上挑 | 红石脉冲和喷射自跳未完整还原 |
| lantern / 莲灯星潭 | `pool`、`spray` | 莲池治疗和诱敌、喷洒治疗和致盲 | 友方治疗与敌方致盲 | 没有持续三灯边缘光源 |
| water / 深渊涡流 | `pool`、`spray`、`collapse` | 池中吸附、喷射和收池水浪 | 沿射线推离 | 落物与经验球只处理已采样池格 |
| amber / 金蜜晶潭 | `pool`、`spray`、`surf_end`、`confirmed` | 树脂停留缠绕、喷溅禁锢、受击回声 | 喷溅同时减速和虚弱 | 锁定时刻按 P2 采样离散化 |

### ribbon · 29 个源事件绑定

| 配方 / 变体 | 2D 事件入口 | Java 机制 | 实机断言目标 | 差异或待复核 |
|---|---|---|---|---|
| steam / 沸汽炙鞭 | `lunge`、`snare_cast`、`snare_tick`、`snare_cross` | 炙鞭灼伤、反冲、热线接触与蒸汽 | 命中致盲与灼烧 | 后撤为速度向量，不是强制位移 |
| storm / 高压闪电链 | `lunge`、`tick`、`snare_tick`、`snare_cross` | 限时双端电链、穿线电击与友方加速 | 命中电击带虚弱 | 双体相交优先级需多人复核 |
| pulse / 弹射跳索 | `lunge`、`snare_cast`、`snare_impact`、`snare_cross` | 冲刺弹起、丝线弹冲、友方起跳缓落 | 双方同时升空 | 缺受阻空挥触发蹬墙的 P2 入口；不写入红石脉冲原点 |
| lantern / 生命光藤 | `lunge_aim`、`lunge`、`climbing`、`unclimbed`、`snare_cast`、`snare_tick`、`snare_cross`、`ally_damage` | 指向治疗、挂藤减伤、攀爬开花、丝线吸取 | 刺击回血 | 友方连接兜底使用几何靠近；未放置光源方块 |
| water / 激流水蛟 | `lunge`、`tick`、`snare_tick`、`snare_cross` | 湿润加速、穿刺侧推、丝线引流 | 侧向速度达到 0.8 | 沿路冷却地形未还原 |
| amber / 黄金黏丝 | `lunge`、`tick`、`snare_tick`、`snare_cross`、`mark_damage` | 黏丝、双目标碰撞、回声传导 | 刺击目标受减速 | 双端绑定和跨体续效需多人复核 |

### paper · 24 个源事件绑定

| 配方 / 变体 | 2D 事件入口 | Java 机制 | 实机断言目标 | 差异或待复核 |
|---|---|---|---|---|
| steam / 孔明纸 | `gliding`、`landed`、`unfold` | 限次借热升空、落地复位、展开烟雾 | 展开致盲 | 展开时机与墙面切换需复核 |
| storm / 引雷符纸 | `tick`、`dodge`、`unfold`、`landed` | 侧身或滑翔蓄电，闪避记录射手，展开或落地反击 | 闪避后落地电击 | 真实箭矢与多人优先级未穷尽 |
| pulse / 回旋纸鹤 | `dodge`、`on_wall`、`gliding`、`unfold`、`landed` | 反射弹体、蹬墙、滑翔落地与展开震波 | 滑翔标记后落地抛飞 | 未产生红石信号 |
| lantern / 树叶隐画 | `on_wall`、`gliding`、`unfold` | 贴墙扎根、叶雨援护与遮蔽 | 叶雨治疗及致盲 | 未放置光源方块 |
| water / 油纸折船 | `immersed`、`unfold`、`dodge` | 水面浮力、切边喷水、闪避水斩 | 水斩推离并减速 | 未完全复刻折船姿态及上岸判定 |
| amber / 镇魔符箓 | `tick`、`unfold`、`mark_damage`、`confirmed`、`shot`、`teleport` | 封印、禁射与禁传送、灼伤、友击额外伤害 | 封印减速与伤害 1→3 | 不阻止玩家传送；只拦截敌对生物 Forge 传送事件 |

### sand · 17 个源事件绑定

| 配方 / 变体 | 2D 事件入口 | Java 机制 | 实机断言目标 | 差异或待复核 |
|---|---|---|---|---|
| steam / 火山热沙 | `fan`、`mat`、`tick` | 灰烬扇、热垫、蒸汽散布 | 扇击扣血并灼烧 | 热垫和灰烬呈现为原生粒子 |
| storm / 磁铁黑砂 | `tick`、`fan` | 埋藏探测、吸附战利品、扇形屏障与电弧 | 直接电击虚弱 | 矿脉提示仅自己可见的原生粒子，不提供透视 UI |
| pulse / 震波沙虫 | `emerge`、`mat_land`、`fan` | 钻出抛射、垫上弹跳、扇形震波 | 扇击升空，另测真实 C2S | 不写临时红石 |
| lantern / 沃土萤沙 | `tick`、`fan` | 土壤催熟、花粉治疗和缩短负面状态 | 花粉治疗与再生 | 未放置夜间光源 |
| water / 深海流沙 | `fan`、`tick` | 泥浪灭火、埋藏暗流 | 推离和减速 | 地形流体冷却未改 |
| amber / 流晶沙漏 | `fan`、`mat`、`tick`、`emerge`、`damaged` | 限量流沙环、蓄力或潜伏触发一次伤害减半 | 首次 8→4，第二次仍为 8 | 晶环未采用专用着色器 |

### shell · 18 个源事件绑定

| 配方 / 变体 | 2D 事件入口 | Java 机制 | 实机断言目标 | 差异或待复核 |
|---|---|---|---|---|
| steam / 沸汽机甲 | `tick`、`chip`、`exit` | 每片甲速度 +6%，脱甲撤销，崩甲蒸汽 | 崩甲灼烧且致盲 | 退出移除临时属性；动画未对照 |
| storm / 电磁重甲 | `tick`、`chip`、`damaged` | 自动召回、崩甲电击、满甲抗爆 | 电击与回收范围 5 | 基础材质与变体复合减免待调 |
| pulse / 弹簧外骨骼 | `tick`、`landed`、`damaged`、`chip` | 跳跃、缓落、踩踏和破甲反击 | 反击且免摔 | 原生跳跃体感待调 |
| lantern / 古木守卫 | `tick`、`chip`、`regrowth_credit` | 光照回复、回收抵时、破甲治疗 | 破甲回血 | 原生光照与源端读数不同 |
| water / 深潜水甲 | `tick`、`chip`、`exit` | 潜泳呼吸及水下开采修正，破甲水环 | 水环推离和减速 | 开采速度为服务端事件调整，客户端进度需复核 |
| amber / 紫晶反甲 | `tick`、`chip` | 碎甲区域减速、反伤 | 攻击者扣血及减速 | 碎片视觉受 P2 生命周期约束 |
