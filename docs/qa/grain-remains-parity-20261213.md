# 玩家死亡散落、残骸与重生回聚（Forge 1.20.1）

## 入口和实际修复

来源是当前 @2d 的 `VoxelMorphScripts/server/body_remains.py`、`client/body_remains.py`、`server/particle_skills/wounds.py`；资源包的 `body_remains.entity.json` 将这个独立的 1,728 格实体接到 `voxel_morph_remains.vertex`，继承的片元是 `voxel_morph_grains.fragment`。死亡不是“原地播放普通元素身体着色器”，也不是受伤碎片的 BASE 0/1。

之前 Forge 是每帧用 Java 计算两个批次，颜色/皮肤有了，但所有格子共用一条下落曲线。粒子没有各自的滚动、旋转、分批着地和两次回弹；近地点提前重生时还会直接跳到散完的地面。现在：

- `DeathStrike` 在真实致命伤害时只读记录受力方向、红心损失和死亡前速度。方向性击退和飞行速度经源公式 `velocity*4.2+impulse*1.45`、逐轴限幅，再换成模型坐标。原版的死亡、掉落、碰撞及形态重置不由渲染改写。
- `DeathBodies` 记录实际脚底、落点、朝向、缩放、四个护甲槽。裸肤使用相同格号位置的皮肤像素；有材质的区域用源金属色，Java 自定义染皮保留其明确染色。旧协议仍是四个整数，低 24 位仍是旧版可读 RGB。
- `BodyRemains` 驱动源四组参数，`RemainsProgram` 用同一份静态 1,728 格面索引 VBO 做一次 GPU 绘制。种子、分时、地面径向分布、落地/弹跳、翻滚及反向收束来自源残骸顶点程序，没有另外放一层 Java 粒子凑数。程序未成功链接不遮蔽原人物。
- 源 30 Hz 的散落 38 刻、等待 2 刻、回聚 30 刻分别换算为 1.267 秒、0.067 秒、1 秒。近地点（距离 ≤ 12 格且同一维度）先把同一批粒子落完再倒序回聚；远距离/跨维度在新位置建地面起点，不从千格外拉出长线。回聚追踪活人的脚底。重复包按 token/阶段过滤，维度切换时过早到达的消息短暂挂起；每观察者限六份，结束不留实体。玩家在回复原身后主动切换新形态会交还主体显示。
- 仅覆盖本来就含微粒死亡逻辑的 9 个基础形态。该效果没有借用独立眼睛、拟态实体或其他种类的死亡实体效果；普通未变身玩家保持原版。

## 同输入 GPU 对照（不是 MCStudio 实机）

运行 `tools/paired_remains_frames.py --bedrock <2d 根目录> --engine <3.10.0.467018/data/shaders/glsl>`。左/上参考直接读取原基岩活动资源、游戏引擎头、源几何 UV 和 Steve 皮肤，不生成一个模拟的“基岩 shader”；右/下是 Forge 实际随包着色器和它的 Java 四边面序列。

Intel RaptorLake-S，384×256。测试原皮、四槽甲材、大/小体型、0/上抛/下砸动量和移动目标四套条件，各自取散落和收回两个方向，每个方向八帧。**64 对全部通过**：6,291,456 个画面位置全部 RGB 一致，累计 601,679 个参考前景像素；顶点齐次坐标、粒色、皮肤采样、光/雾四个通道组的最大绝对差分别都是 0。每次场景间隔至少 2,296 个像素发生变化，不是拿静止画面重复比。每个管线每帧 62,208 个三角顶点样本，共 3,981,312 个样本。

- [每帧结果、资源 SHA](../../build/shader-pairs/remains/results.json)
- [双端接触表](../../build/shader-pairs/remains/paired-grid.png)（每小格先基岩，再 Forge）。
- 来源材质实际共用的雾和照明在上面的配对使用相同外部输入。该对照不等于 MCStudio 与 Forge 在不同世界光照或不同显卡上每帧完全一致，也不包含联机远端角色、自定义 4D 图集或外部光影包。自定义皮革是 Java 保留项，不把与源特意不相同的自定义染色计入相同图像。

## Forge 生存入口（与离屏证据分开）

`SHADER_REMAINS / RemainsShaderSteps` 和独立的 `SHADER_REMAINS_CROSS / CrossRemainsSteps` 只进入新建的隔离生存地图。两项使用正常变身输入、服务端真实致命伤、原版死亡界面和原版重生；等待实际客户端/服务端与渲染状态再推进，避免较早测试中冷下界生成延迟让后续固定刻误判。没有主动注入 S2C 渲染包。

2026-12-13，隔离世界 `omni-native-1797164792042`，RTX 4060 Laptop，`driverError=false`。原日志：`run/omni-qa/logs/2026-12-13-1.log.gz`，可按世界名和如下查验标记定位。

| 游戏场景 | 结果与证据 |
| --- | --- |
| 近地点和相距 24 格，`OMNI_SHADER_REMAINS_RESULT` | 18/18。近地点每粒走完散落再回聚（相位 1 → 0.000333），第一人称可见，过程中移动玩家时粒子仍追到脚下，紫色染甲、金甲等没有因实际装备掉落而丢色；远地点在正确重生处从相位 0.954 开始长回，不从 24 格外拉粒线。近、远两次结束均返回正常身体。实机截图：[近址散落](../../run/omni-qa/screenshots/omni-native-1797164792042-shader_remains-23.png)、[第一人称近址回聚](../../run/omni-qa/screenshots/omni-native-1797164792042-shader_remains-36.png)、[远址死亡](../../run/omni-qa/screenshots/omni-native-1797164792042-shader_remains-85.png)、[远址重生](../../run/omni-qa/screenshots/omni-native-1797164792042-shader_remains-86.png)。 |
| 下界死亡、主世界重生，`OMNI_SHADER_REMAINS_CROSS_RESULT` | 9/9。真实下界死亡画面中能看到方粒分散：[早相位](../../run/omni-qa/screenshots/omni-native-1797164792042-shader_remains_cross-31.png)、[后相位](../../run/omni-qa/screenshots/omni-native-1797164792042-shader_remains_cross-32.png)。下一张自动截图恰逢切维加载，不用它证明回聚；主世界新编号粒子在真实复活点绘制、与下界编号不同，以及完成后没有残留代理，均由实际 GPU draw 帧的测试断言分别确认。 |

这是 Java 隔离生存实机和同输入 GPU 对照，不包含 MCStudio 并排实录、外部光影包或双客户端联机复查。
