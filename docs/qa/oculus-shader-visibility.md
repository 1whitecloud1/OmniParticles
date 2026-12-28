# OmniParticles 1.20.1：Oculus 最终画面可见性核查

本页是隔离实机测试的复现说明。看到 shader 编译/链接或 GL_SAMPLES_PASSED 非零，不代表颜色进入最终画面。不要把 Herobrine Companion 的结果当成本项目结果，也不要把“光影开启”误认成仅仅安装 Oculus。

## 2026-12-13 实测结论

**会吞掉大部分世界特效，不是把所有着色器都吞掉。** 在同一份 Forge 1.20.1 工程上串行启动两次原生客户端。关闭光影时，第三人称基础微粒人形完整。开启 Complementary Reimagined r5.4 后，同一场景的 HUD 和背景仍在，整个第三人称微粒身体看不见。反过来，第一人称转头时画面周围的微粒眼缘两边都能看到。这两项对照取自正常绘制帧，不是把某个东西故意关了才观察到的现象。

| 证据 | 已安装 Oculus，光影关闭 | 同一 Oculus，光影开启 |
|---|---:|---:|
| 52 个世界技能着色程序，经生产 AFTER_PARTICLES 路径实际到达 draw | 52/52；52 个能写 RGB | 52/52；**0 个能写 RGB，0 个能写 Alpha 或深度** |
| 九个玩法场景中非阴影视图的“着色程序 + 视角”分组 | 44/44 分组能写 RGB | **38/44 被锁，6/44 能写 RGB** |
| 完整保存的终帧 A/B/B/A 组 | 28 组 | 28 组 |
| 第一人称眼缘：转头样本（测试刻 62）实际改色像素 / 1100×660 | 110,055 | **107,044** |

- **确认被挡：**第三人称基础微粒身体、三个外件在世界中的模型、第三人称替身和迷彩、受检的内建生物粒子身、斥候身体、死亡遗骸，以及物体/绳索/组合技等实际触发的世界特效。控制扫描另外覆盖了全部 52 条技能渲染程序；这是管线覆盖，不是 52 招逐招视觉或伤害验收。第三方生物使用的普通实体材质微立方体与这里内建 `mob_particle` 不同，不能据此判定恐狼或猫头鹰开光影时的结果。
- **确认仍能看见：**微粒眼缘；第一人称右下方的畸变巨爪；第一人称顶部的神环菱形。巨爪和神环都分别对比了只静音各自程序的终帧，确认不是原版手臂、HUD 或其他特效。
- **可写，不等于完整：**第一人称翼、替身本体视角层（skill 5）、迷彩视角层（skill 7）在真实 draw 时没有被锁，连同前述三项构成 6 个可写分组。翼的静止视角对照不够明显；此次未验收第一人称的全部飞行、替身和迷彩动画，不能据此宣布它们全部正常。
- **原因：**这些世界效果使用普通自定义 `ShaderInstance`。Oculus 1.8.0 在接管世界主渲染目标的阶段会把这类程序 RGB、Alpha、深度写入关掉；程序仍成功链接，模型也仍提交。第一人称眼缘等在不同阶段绘制，不受同样的锁。不是“所有贴图丢了”或“技能一定没触发”。
- **范围：**以上结论来自两个已确认的独立生存客户端，一次关、一次开同一款光影；未测试其他包、多人或全部招式视角。本次只诊断并补隔离 QA，没有修改正式渲染代码或安装目录，不能视为修复。需要完整显示上述世界特效，当前已验证的临时办法是关掉光影，不必卸载 Oculus。

**证据归档：**OFF 世界 `omni-native-1797173981418`；ON 世界 `omni-native-1797174281017`。两次都记录了 `driverError=false`，详情看每个世界自己的 `environment.txt`、`write-states.txt` 和原图。给玩家的实机对照图在 `build/reports/omni-oculus/oculus-visibility-real-client.jpg`，光影开关与全部原始数据在本页下文的隔离目录。


## 受检配置

- Minecraft Java 1.20.1、Forge 47.4.29；对照两组都安装 Oculus 1.8.0 与 Embeddium 0.3.31+mc1.20.1，只切换光影。
- 主样本：Complementary Reimagined r5.4（原 ZIP SHA-256 13af6c439ef8651916b18d2d658f134b07ce3c2e835d23d37d5d24c5d43284de）。第二光影 MakeUp-UltraFast-9.1c 可选，不自动计为已测。
- 仅开发阶段的映射 JAR 与用户保留的测试光影包按 SHA-256 核验。发布方版本信息：[Oculus 1.8.0](https://modrinth.com/mod/oculus/version/iQ1SwGc3)、[Embeddium 0.3.31](https://modrinth.com/mod/embeddium/version/UTbfe5d1)。
- 仅使用 `run/omni-oculus/omni-qa` 临时游戏资料；生存、固定种子、视距 8、模拟距离 6、60 FPS 上限；不改普通存档、设置或光影包；不并行运行两个客户端。
- 与第三方恐狼/猫头鹰研究用的 `-PomniThirdPartyQa` 组合会被拒绝。它们不属于本测试的数据集。

## 两个关键测点

1. 在真实的 `VertexBuffer._drawWithShader` 内，等 `ShaderInstance.apply`（包括 Oculus 修改）执行完、真正调用 `draw` 前，逐个读取活跃 draw buffer、颜色/Alpha 写入掩码、深度掩码、实际 program 和 FBO。将主视图与阴影 pass 分开记录。Oculus 的 `MixinShaderInstance` 会在覆盖世界 shader 的阶段对普通 `ShaderInstance` 调用 `DepthColorStorage.disableDepthColor`。不能把这一条件泛化到所有绘制阶段。
2. 在真实生存场景中，若同一着色器和视角连续、相机稳定，在渲染完成后记录 A/B/B/A 四帧。A 是正常画面，B 只跳过目标效果的非阴影绘制；原版世界、HUD、其他特效和阴影保留。相机明显变动、截图不连续或目标已结束时不出结果。归因图只标记两次“有/无”颜色变化同向，且大于同状态帧波动的像素；它不等于原样复刻，不自动判定所有动画都合格。

## 受检路径

| 功能 | 生产着色器/时机 |
|---|---|
| 基础及元素身体、转场 | `morph_body`，第三人称挂在实体绘制，转场亦有世界阶段 |
| 替身自身/本体、迷彩 | `disguise_body`，按实际 Detail.skill 分组；第一、第三人称分别统计 |
| 千羽解构翼、背生神环、畸变巨爪 | 三个独立 shader；第三人称随玩家绘制，第一人称经 AFTER_LEVEL |
| 第一人称眼缘 | `morph_eye`，AFTER_LEVEL；普通原版第一人称手臂不是这个着色器 |
| 原版生物实体微粒、碎解 | `mob_particle`，活体事件和 AFTER_ENTITIES |
| 尸骸、斥候 | `morph_remains`、`scout_body` |
| 技能、元素、变体等材质 | `bedrock_fx.programs` 声明 52 个专用程序，经 AFTER_PARTICLES 绘制；“52”是程序，不是技能数 |

专用的 `SHADER_OCULUS_LANES` 逐个用同一生产入口绘制 52 个程序，只读取当前颜色、深度状态。只用一个临时本地特效，不伤害实体、不给玩家发包。日志中 `controlled_` 的条目代表受控的 GPU 管线测试，不代表 52 个技能分别正常触发或样子正确。

## 运行和核验

在项目根使用 JDK 17/Gradle 8.8。两次串行运行，将第二次的 `off` 改成 `complementary`：

```text
gradle --offline --console=plain --max-workers=2 -I src/qa/oculus/omni-oculus.gradle -PomniQa -PomniOculusProfile=off -PomniPhase=SHADER_EYES,SHADER_BASE,SHADER_WING_TRIO,SHADER_MOB_ASSIMILATION,SHADER_DECOY_CAMO,SHADER_COMBO,SHADER_REMAINS,SHADER_SCOUT,SHADER_OCULUS_LANES,SHADER_ATTACHED runClient
```

每次必须看到 `OMNI_OCULUS_CONFIRMED`（读运行时 API，确认实际包名/开关）、`OMNI_OCULUS_DRAW`、`OMNI_OCULUS_PAIR`、`OMNI_OCULUS_CONTROLLED_LANES` 和正常退出。实际游戏触发的截图与受控程序探针分开解读。诊断用的 B 帧故意不提交特定 draw，因此同一时段的普通 QA “片元必须非零”断言不可替代单独的非诊断回归。

```text
python src/qa/oculus/compare_frames.py --input run/omni-oculus/omni-qa/oculus-audit --output build/reports/omni-oculus/pixels
```

每个独立生存世界的证据在 `run/omni-oculus/omni-qa/oculus-audit/<profile>/<world>/`，可打开 PNG 查看。脚本输出 CSV 与 JPG 对照图，保留各次独立运行。先确认主视图是否禁止 RGB 与 Alpha/深度写入，再看匹配的实际画面；仅颜色写入放行不证明人眼可见，仅无差异也不能单独证明被吞。
