# 存活时的伤片：推移、踩碎与回缝（Forge 1.20.1）

## 这项动效原来缺在哪

基岩版 `VoxelMorphScripts/server/particle_skills/wounds.py` 会实际更新着地后的伤片位置与寿命；`client/grains/kinds.py::Shard.draw/leave` 会把平滑后的点、单粒速度、剩余时间和真实身体粒号交给 BASE 0 着色器，再视距离播放 BASE 1 回缝。旧 Java 虽然有这两套着色器，伤片的着地点却只是一个常量，渲染传入的速度也始终是零。所以只检查“BASE 0、1 能画”会漏掉这项动作。

## 改动与边界

- `WoundRecovery` 管伤势、粒号额度、拾回、销毁与期限；独立的 `WoundShardContacts` 每 0.1 秒读取伤片周围 1.5 格内最多 12 个实际生物。新盟友进入时伤片朝主人移动最多 2.5 格，每次延长两秒；同一盟友静止覆盖，不会每次扫描都续期。起始弹出和后续推移都沿 0.18 格的步长，用约 0.18 格宽高的实际方块碰撞盒逐段检查；未加载的方块不穿过。
- 敌方脚点需在 0.8 格内连续踩踏 0.3 秒；离开即重置。踩碎不返还任何生命；若主人离碎片在 5.5 格以内且不是自然到期，仍可播放基岩侧本来就有的**纯视觉**回缝。自然到期静默消散。非接触的全血剩余残片使用原有拾取路径，不增加盟友/敌人的相互作用。
- `ShardGlide/WoundShardDraw` 将服务端最后一次可见位置、目标和相对时钟转成源 30 Hz 的响应：`shown += (goal-shown) * .6`，刻间线性插值；位移导数按原每秒模型像素送进实际 VBO 渲染。没有在模型旁再生一圈独立假粒子，也没有改变伤势力度、可回血额度、寿命的基础值或伤害判定。
- `SHADER_WOUND_CONTACT / WoundContactSteps` 只允许新建的隔离生存世界。使用正常变身输入、两次真实受伤、两只实际驯服的狼、实心障碍与一只实际敌对僵尸，分别检验推移、期限、碰撞、踩踏离开重入、实际渲染、真实拾回及一次性回血。未注入客户端着色器通知。该入口不构成双客户端多人对照，也没有运行网易 MCStudio。

源文件与完整原始帧可分别见基岩 `server/particle_skills/wounds.py`、`server/particle_skills/travel.py`、`client/grains/kinds.py`，以及隔离 Forge 测试目录中标记 `shader_wound_contact` 的截图。死亡/重生散落使用独立程序，见[死亡残骸对照](grain-remains-parity-20261213.md)。

## Forge 生存实测结果

2026-12-13，RTX 4060 Laptop，隔离世界 `omni-native-1797163685094`，`OMNI_SHADER_WOUND_CONTACT_RESULT pass=true checks=20 failed=0`。原日志：`run/omni-qa/logs/2026-12-13-2.log.gz`，按世界名和标记定位。

- 两次实际受伤分别产生伤片。第一只狼推移 2.5 格；第二只狼把伤片推至墙前。客户端实际绘制记录到了过渡中的位置与非零速度。伤片到期刻为 2342 → 2382 → 2422，两次续期各恰好 40 刻，原地不动不重复续期。
- 僵尸短踩再离开未毁片，第二次连续踩够才销毁；主人在远处不回血，也不冒出回缝。下一片由真正接近拾取触发，回缝实际进了绘制，生命只返还一次相应额度，收束后着色器不残留。
- 现场截图：[第一只狼介入](../../run/omni-qa/screenshots/omni-native-1797163685094-shader_wound_contact-32.png)、[障碍与第二次推移](../../run/omni-qa/screenshots/omni-native-1797163685094-shader_wound_contact-59.png)、[僵尸重返点位](../../run/omni-qa/screenshots/omni-native-1797163685094-shader_wound_contact-80.png)、[玩家实际拾回时身体回缝](../../run/omni-qa/screenshots/omni-native-1797163685094-shader_wound_contact-126.png)。画面不替代日志里的距离、期限和回血断言。
