# OmniParticles 1.0.8：多人移植、操作与核查边界

**结论：** 已补上本机双人互动和同步的多处缺口；通过的双端链路不等于所有多人玩法已完全与基岩一致。

- 发行包：`build/libs/omniparticles-1.0.8.jar`，`test build` 退出码 0（1 分 44 秒），19,010,616 字节，1,122 个条目 CRC 通过且无重名，不含 QA 入口。
- SHA-256：`5f3d5e72d2697f36d438ac47b48321fc372d8879eb7241a858c9dc0ec1750582`。
- 搭乘授权纯 Java 检查 `BoardingPolicyCheck passed: 24/24`。检查显式关闭、显式开启、未设置与继承授权/劳作/同乘偏好的组合；这不是玩家实机上车测试。

目标是 Java Forge 1.20.1。基岩版 2d3 的 VoxelMorphScripts 只用作对照，不改它的玩法包。这里只记录本次多人代码和试验，不把之前的单人、着色器测试折算为多人通过。

## 安装与升级

- 服务端、开房玩家及每位加入者使用同一版 1.0.8，替换旧版，不并装。拟态同步、元素同步和房间设置分别升级为协议 4、4、2。旧客户端不应混用。
- 新增的房间粒子体积衰减有“自动/开/关”。未设置的房间保持自动：依有效派对模式决定。房间参数只由单人集成服房主或专用服具备 2 级权限者写入。个人联机偏好不是管理员权限。
- 服务器按原版队伍和同名 `vm_team_*` 标签识别队友。无明确队伍默认友善；涉及实体拟态且发生实际 PvP 伤害的双方可进入约 20 秒的临时敌对。友善不等于有权读取库存。服务器关闭 PvP 时，技能不能替它开启。
- 新增协作均由服务端择人或校验目标，客户端不提交任意世界坐标。默认键位见下文；改键时以游戏“控制”页面为准。
- 粒子船、有独立搭乘开关的拟态：手动开关优先于联机偏好；没有手动选择时才继承默认授权。本次最后单独修复了“已关闭搭乘”仍因全局允许而能重新上车。已有粒子船的持久开关继续生效；拟态的手动状态随本次形态清理。

## 两人操作检查表

| 项目 | 操作 | 应看到的结果和拒绝分支 |
| --- | --- | --- |
| 远端形态 | A 先变粒子人形，B 后进；A 还原再变形。B 离开追踪范围、返回，再断线重进 | B 看到当前形态；已卸载的旧玩家对象不能继续返回旧形态。进入新世界后不播放旧维度的动作 |
| 牵引救援 | A 开启劳作联机和允许牵引，以非原版身体潜行，站高处瞄准下方可见的 B，按 O。B 用 O 或主动作 H 确认，再按取消 | 发起范围 12 格、高差大于 0.8 格；4 秒内未确认不移动。接受后最多持续 5 秒。遮挡、松开潜行、跨维或离线等终止。O 独立于形态主动作 |
| 同乘 | A 开启接收同乘或已登记拟态自身的搭乘开关。B 对准 A 的可骑乘拟态右键；自动路线要求 A 开启劳作和同乘、为标准粒子人形，B 手持三叉戟按 H | 按同维、可见、友好及乘客状态判定；4.5 格内生效。自动路线按环境尝试马、骆驼、水中海豚，生存检查已登记形态，派对可用默认外观。自动路线下客后尝试还原，非自动拟态不强退 |
| 剪毛与访客互动 | A 拟态红羊，B 右键用剪刀；A 在草地使用主动作。另测雪傀儡剪南瓜、棕哞菇喂花后用碗、铁锭修铁傀儡、虚弱僵尸村民用金苹果 | 不重复发剪取产物。治疗等待 8 秒，取消由提供者的私有账退回，背包满不把苹果扔在地上 |
| 马铠 | A 拟态马，B 手持马铠右键。B 再潜行右键取回；测试改变形态、退出、背包满后重进 | 生存下原件由 B 托管，外观只同步物品标识与染色，不同步整件 NBT。使用 64 点临时耐久，非穿甲事件伤害乘 0.45；耗尽则破损，未破损的解除后归还 B |
| 锁格工作站 | A 拟态可用站点，在平整地面通过轮盘锁格，潜行按副动作 J 授权共享。明确同队的 B 在 4.5 格内无遮挡主手右键。A 再潜行 J 或解除锁格 | 先授权再使用；距离、队伍、同维、存活、视线和菜单都要继续匹配。不共享玩家背包。末影箱始终开访问者自己的箱子；普通站点箱为该形态的存储。处理器取出经验归实际取出者 |
| 双人货仓 | 两名有权限的访问者打开同一形态货仓，先后操作同一格；再测主人换形或自动拾取 | 已换内容的旧令牌首次操作只刷新、不拿错新物品；离开该形态时撤销旧令牌。实体货仓继续要求原有的原版盟友授权，不因无队友善开放 |
| 移动磁石 | 主人拟态磁石并按 J 开共享；明确同队的访客四格内拿单枚未绑定的普通指南针右键；潜行右键空气解绑 | 绑定者手持时在快捷栏上方获八方向提示；不改写原版磁石绑定。主人切形、跨维或退出时停止指示。只在允许时向绑定者发方位，不向物品写入主人的实时坐标 |
| 移动重生锚 | 主人在允许重生锚的维度保持充能拟态并按 J 共享。明确同队的访客双手空、潜行右键，`/omni_unbind_anchor` 解除 | 在绑定维度死亡、主人仍在线授权且安全时改道，成功才扣一次。原版锚优先，失效时沿用正常复活结果，不改写既有复活点 |
| 外件/战斗 | A 选择外件和焦点，B 后追踪；A 切维、退出再回到合法基础形态。再测主动还原、死亡、同化中离线 | 选择记录和施法分离；不恢复按住的输入、已释放的技能或相机控制。B 只收公开飞行/侦察画面，不能收到 A 的私有落点预览。离开旧世界清理同化占用 |
| 残粒/元素 | A 死亡后，不追踪 A 的 B 再进入残粒所在地；B 远离再返回。A 切换元素与维度 | 在寿命内按观察者补发残粒并去重，已经过期的不重放；元素表面以当前世界、玩家 UUID 及实体 ID 匹配。跨维、重生和卸载用不同时间点检查 |

## 代码对应关系

| 2d3 参照 | Java 职责 |
| --- | --- |
| `server/autoform/cooperation.py` | `coop/RescueTether` 管邀请与确认，`RescueLanding` 管移动与碰撞，`MimicRiders` 管载客与下客，`CooperativeWater` 管水中协助 |
| `server/entity/interactions.py`、`server/entity/senses.py` | `MimicVisitorActions`、`MimicVisitorArmor` 管实体交互与托管，`JournalCargo` 管私有货仓和修订校验，`MimicSenses` 限制仅施术者可见的探测 |
| `server/community.py`、`server/stations.py` | `MimicNavigation` 管移动站点绑定和复活，`StationVisitors` 管授权与有效期；`MimicStations` 仍负责原生菜单与存储，`MimicProcessors` 管加工 |
| `server/particle_skills/combat_targets.py` 及实体队伍规则 | `PlayerRelations` 只回答关系，`CombatRelations` 和具体效果再执行 PvP、友伤、宠物与目标类型校验 |
| 形态重连、旁观、战斗场景 | `ClientMorphs`、`ClientGrowth`、`MimicView`、`ElementPalette` 处理视图寿命；`DeathBodies`、`TransitWire` 处理晚追踪；`OrganSelection` 只持久化选择，不保存施法实例 |
| `tests/live/multiplayer_server.py`、`tests/live/multiplayer_client.py` | `src/qa` 的 Java 双进程场景以同类交互核验。不同启动时序、服务器断言和真实远端绘制分别标注，不能互推 |

## 测试记录

**环境：** Java Forge 47.4.29，Minecraft 1.20.1，JDK 17。生产代码和 QA 源集均通过编译；双端运行的是 QA 开发配置，不是给现有玩家存档热替换 JAR。单独执行的发行构建不把 `src/qa` 调试入口带入生产包。

**复测前记录（已定位并修复）：** 第五次启动流程首次实际拉起双客户端。访客日志含 `OMNI_OBSERVE_LATE_TRACK`、`OMNI_OBSERVE_RESTORE`、第二次 `OMNI_QA_DRAW form=human … topology=1728`、`OMNI_OBSERVE_UNTRACK`、`OMNI_OBSERVE_RETRACK`。重连时测试脚本只清了客户端世界，没有先断开连接，旧连接被同名新连接顶下，房主端未识别第二次加入，后续阶段未执行。该轮 `role=guest pass=false`，不计整体验收通过。

**结果：** 第六轮集成服双端验收退出码 0，`OMNI_LOOPBACK_VERIFIED`，耗时 2 分 51 秒。核对访客前后截图：红羊从带红毛变为剪毛外观，快捷栏新增红羊毛。本次开发双端运行早于最后一条搭乘授权优先级修订；该修订单独列证据，不把它算进这次实机结果。

**复测：** 修正双端脚本，断线时先关闭连接再卸载世界；同一 UUID 通过新实体实例判定重连，访客等 60 客户端 tick 后才再次连接。剪毛后等待 5 个客户端 tick 再截屏。

| 验证层 | 本次证据 | 结论 |
| --- | --- | --- |
| 本机回环 | 同一集成服 `OmniHost` 与独立进程 `OmniWitness`，房主两次识别加入，访客第一次正常断线再连回 | 两端 `OMNI_OBSERVE_RESULT … pass=true` |
| 访客客户端 | 先有人形后连入；还原；再变粒子人形；192 格出范围使旧实体状态清空；返回时新实体再次显示 1,728 粒子；重连重画 | 6 个阶段通过 |
| 访客交互 | 房主在重连后采样红羊，访客向实际玩家发右键，检查红羊的 `Sheared` 标志和红羊毛净增一 | `remoteProxySheared=true receivedRedWool=1` |
| 两名在线玩家的服务端关系 | 无队、同 `vm_team_*`、异队、服务器关 PvP 四种组合，检查双方关系和攻击资格 | 4/4，`scope=server_predicates` |
| 两名在线玩家的服务端救援 | 未许可拒绝、墙阻拒绝、只邀请不移动、确认后上升、取消后停止 | 5/5，`scope=server_handler` |

**证据位置（项目相对路径）：** `run/omni-multiplayer/omni-observe-host/logs/latest.log`、`run/omni-multiplayer/omni-observe-guest/logs/latest.log`。访客目录的 `screenshots/omni-loopback-rejoined-grains.png`、`screenshots/omni-loopback-red-sheep-remote-before.png` 和 `screenshots/omni-loopback-red-sheep-remote-after.png` 对应重连、剪毛前后。重新运行夹具会更新这些文件。

**与基岩测试顺序的区别：** 基岩 `tests/live/multiplayer_server.py` 先设红羊再晚加入，且检查吃草长毛、隔墙拒乘、开路后骑骆驼。Java 本次的晚加入目标是粒子人形，待第二次加入后才进入红羊场景；未把这些不同的顺序与未执行的动作算作通过。

### 第六轮关键标记

以下按房主／访客分组摘取两端本次日志，省略时间和 logger 前缀。首次尝试中的错误没有挪作通过证据。

```text
OMNI_OBSERVE_LISTEN loopback:25947
OMNI_OBSERVE_JOIN number=1
OMNI_OBSERVE_JOIN number=2
OMNI_OBSERVE_RELATIONS pass=true checked=unassigned,sameTeam,opposingTeams,pvpDisabled scope=server_predicates
OMNI_OBSERVE_RESCUE pass=true checked=denied,wall,offerOnly,consentedLift,cancelled scope=server_handler
OMNI_OBSERVE_RESULT role=host pass=true guest disconnected twice after rejoining; relations=passed rescue=passed
OMNI_QA_DRAW form=human scale=1.0 player=OmniHost topology=1728
OMNI_OBSERVE_LATE_TRACK actual remote human draw
OMNI_OBSERVE_RESTORE actual remote original render
OMNI_QA_DRAW form=human scale=1.0 player=OmniHost topology=1728
OMNI_OBSERVE_UNTRACK old entity detached and no active grain state
OMNI_OBSERVE_RETRACK new remote entity actual grain draw
OMNI_QA_DRAW form=human scale=1.0 player=OmniHost topology=1728
OMNI_QA_DRAW form=entity scale=1.0 player=OmniHost topology=extension
OMNI_OBSERVE_RED_SHEEP pass=true remoteProxySheared=true receivedRedWool=1
OMNI_OBSERVE_RESULT role=guest pass=true late tracking, untrack, retrack, reconnect and red wool shared interaction visible
```

### 复核方法

Windows 隔离配置使用一次 Gradle 任务。以下为场景入口（仍需本地 JDK 17 和已经配置的 ForgeGradle；不是普通玩家启动参数）：

```
gradle -I src/qa/multiplayer/omni-loopback.gradle -PomniQa -PomniObserve=host -PomniObserveRedSheep -PomniObserveRelations -PomniObserveRescue runClient
```

- 一次主任务，经 `run/omni-multiplayer/omni-observe-host` 和 `omni-observe-guest` 两个独立游戏目录，测试房主只监听 `127.0.0.1:25947`。在隔离生存超平坦世界用夹具设置位置、物品、临时障碍和测试队伍。这是可重复的功能检查，不是自然流程通关。
- 以本次两个 `logs/latest.log` 的 `OMNI_OBSERVE_RESULT`、访客截图和 `OMNI_LOOPBACK_VERIFIED` 为验收依据。仅主机开服、Gradle 启动成功、记录收到网络包、单端通过，都不足以证明两端通过。
- 远端人形和拟态观察使用客户端渲染路径；红羊用访客客户端发起右键。队伍矩阵在同服两名真实玩家对象上运行服务端谓词；救援用同服两名对象运行正式处理函数，不等同于两名玩家实际按下 O 键。跨维、站点、托管和其他表格行在没有独立证据时只算代码已接入。

## 尚不能等同的部分

- 适配差异：移动磁石用绑定者专属 HUD 而非原版指针贴图；移动重生锚在复活后校验改道而非不断覆盖原版复活点。访客站点要求显式开启、明确同队，货仓沿用原版盟友限制，马铠只退给供甲者。
- 侦测隐私修正：回声使用施术者私有的九条方块射线反馈，不再把附近隐身玩家坐标当回声发送。当前采用 Java 音符提示，非基岩专用轮廓着色器。海豚遗迹方向和要塞引导的专用表现未按基岩画面逐项等同。床、TNT、刷怪笼等有持久或破坏性影响的特殊访客行为，不借工作站授权自动开放。
- 救援逻辑有接受／取消提示，本版未复刻基岩 `client/entity_effects.py` 的八点火花连线；剪刀耐久按 Java 创造权限，不是单独按派对开关免耗。实体拟态右键沿用 Forge 的交互距离，只有同乘等有额外上限的路线再做短距判定。未将三项视为完全一致。
- 不补 Java 1.20.1 没有的实体或护具，例如鹦鹉螺、铜傀儡、沼骸、狼铠、鹦鹉螺护甲。没有把第三方新增实体算进原版清单。
- 本机回环集成服不是专用服，不能证明独立服务器 classloading、跨机器延迟、多人压测或所有画面逐帧一致；也没有把基岩脚本的存在当成 Java 客户端通过。
