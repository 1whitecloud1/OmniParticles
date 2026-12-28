# P5 形态变体 · 基岩着色器移植核对

## 边界

- Java Forge 1.20.1 客户端使用 2D 资源包里的程序化 GLSL 轮廓、调色和时序，不用普通烟雾、暴击、发光粉尘替代 **已接入的变体着色器**。游戏代码仍由已确认的碰撞、命中、路径和铺展拓扑提交事实。
- Java 只负责代理坐标、受击和地面座标、镜头、深度、局部亮度、资源和包的适配。Java/基岩本身的雾、世界着色、透明物体排序、水面材质、HUD，以及延迟/实体插值不能凭这次移植宣称像素级相同。
- 本文只跟踪基础变体着色器 Mode 7（参数 4）、13–16。装备、战斗、替身、反应、法器、涨落和身体网格各有单独审计，不包含在此结论里。

## 接口与覆盖

| 分支 | 基岩源头 | Java 绑定 | 输入 |
|---|---|---|---|
| Mode 7, param=4 | `variant_fx.py` / `voxel_morph_variant_fx.h` / `voxel_morph_sand_fx.h` | `VariantVisuals` | 到达/碰撞点、配方、半径、强度、附身/第一人称，12 motif，其中 sand surge 展开六种配方 |
| Modes 13–15 | `variant_fx.object_uniforms` / `variant_catalog.OBJECT_STYLES` | `VariantObjects` | 电链/生命藤双端、封印/印记/茧跟随实体，蒲公英/莲灯/藤花/沙环固定，保留 TTL 与同维度切形态的短时残留 |
| Mode 16 | `puddle_fx.sample` / `voxel_morph_puddle_fx.h` | `PuddleVariantVisuals` | 真实水洼拓扑和露出的上表面；原螺旋抽样、每种配方、最多 11 个编码格，荷灯按边缘分布，其他药剂/冰材质遮盖时不冒充基础配方 |
| 共享绘制 | `voxel_morph_fx.vertex`, grain FX packed UV（256 粒 cube）、`voxel_morph_grains.fragment` | `BedrockFxWire` / `BedrockFxRenderer` / `bedrock_fx.vsh` | S2C 只读提示；无客户端自报中心点、命中和伤害 |

网格从 2D `grain_fx.geo.json` 生成的 256 粒、1,536 张面和 6,144 个顶点的 UV，与 Java 同一静态种子网格逐项比对为 0 差异。`proxyMatrix` 单独保留双端绳索 `(-X,+Y,-Z)`，其余常规模型空间 `(X,+Y,-Z)`；不通过翻转 GLSL 图案修正世界座标。

固定动效秒数顺序与源端一致：geyser 1.1、chain .65、elastic .8、spores 1.2、vortex .95、crystal 1、whip .5、talisman 1、sand .9、vent .75、lotus 1.3、thermal .85。

## 原始资源核对

路径 `resource_pack_2c9bd536/shaders/glsl/`。对 Java 顶点程序中对应 `BEGIN/END ORIGINAL` 边界之间的内容，将内部 include 展开复原后与 Bedrock 比较；3 个着色器块的 GLSL 词序一致（仅换行/展开标记）。

- `voxel_morph_variant_fx.h`: `f92f31506b7b467fe7fda7c49e579ba7049524b36d5d0745a6de30d59b54c393`
- `voxel_morph_sand_fx.h`: `9d77761742f3bd633fb17288723d2aa34ced82f96a403e3c8496f7f6acc8339e`
- `voxel_morph_puddle_fx.h`: `a2e9f3cd11555343957d4b7b7f55a3b358af956df4bb176f03e1c414b6a88477`

## 仍需逐项核查

- 12 个短动效并不等于 197 条玩法绑定或每个基岩样片逐帧完成。状态挂点的跟随由 Java 服务端定期发真实实体偏移；不可把某个测试快照当成所有移动角度和多人并发的表现。
- 水洼上画纹使用源端程序；Java P2 的半透明水面表示、真实水块/染色玻璃材质、方块光照和多水面叠层仍有引擎差异。
- 这次不更改用户已安装的光影包、设置、普通存档或基岩工程。不同 Java 光影包的注入/混合顺序没有由标准 Forge 客户端运行证明。
- 基岩客户端的历史 54 项着色器离线审计脚本为 `tools/audit_54_variants.py`；Java 的 `VariantShaderSteps` 在集成 NVIDIA OpenGL 客户端中触发对应折射/喷射/对象/水面 shader 工作，不自动等于双游戏逐帧眼验。

## 实机结果

- 首轮 `omni-native-1797155711982` 发现合并后的单一大程序在 NVIDIA 上虽有初步 Java 日志，但实际调用出现 `GL_INVALID_OPERATION / No active program`。不能用首轮 draw callback 当画面通过。
- 复测 `omni-native-1797156072663`：Forge 1.20.1 隔离生存集成世界，NVIDIA GeForce RTX 4060 Laptop GPU。按 Mode 切分后的 07、13、14、15、16 均链接成功。整轮日志没有 `GL_INVALID_OPERATION`、指令超限或 `No active program`，结束 `driverError=false`。
- 有方向的接触检查使用实际绘制采用的 `proxyMatrix`，覆盖五种端点向量 (2,1,2)、(-2,-1,-2)、(0,2,0)、(0,-2,0)、(0.1,-0.06,0)。Mode 7 的有目标喷射和 Mode 13 双端绳链都通过世界向量逆校验；同时确认打包浮点字段、池格索引和追踪记录清理。
- **32/32 个可见性样本通过**。通过条件为 S2C 发送成功、真实 GL 绘制且中心画面输出相对出手前画面至少 5 个采样点变化。测得 97–8,072 个（画面每两像素采样；不是帧差百分比）。这证明并非只有动作事件或空 draw call；不代表完整实机基岩/Java 图像逐帧相减为零。本轮变体直接读回客户端 framebuffer，未自动保存单项 PNG。

| 用例 | Mode | 年龄（秒） | 画面变化采样点 |
|---|---:|---:|---:|
| `geyser_pillar` | 7 | 0.597 | 1246 |
| `chain_arc` | 7 | 0.395 | 533 |
| `elastic_wave` | 7 | 0.496 | 2326 |
| `spore_bloom` | 7 | 0.597 | 1021 |
| `hydro_vortex` | 7 | 0.592 | 636 |
| `crystal_chime` | 7 | 0.598 | 1672 |
| `whip_slash` | 7 | 0.348 | 265 |
| `prism_talisman` | 7 | 0.593 | 1003 |
| `sand_surge` | 7 | 0.596 | 340 |
| `shell_vent` | 7 | 0.493 | 1164 |
| `lotus_lantern` | 7 | 0.594 | 1166 |
| `thermal_flash` | 7 | 0.542 | 776 |
| `sand_surge_steam` | 7 | 0.593 | 421 |
| `sand_surge_storm` | 7 | 0.595 | 314 |
| `sand_surge_lantern` | 7 | 0.595 | 465 |
| `sand_surge_water` | 7 | 0.594 | 665 |
| `sand_surge_amber` | 7 | 0.598 | 401 |
| `storm_link` | 13 | 0.596 | 8072 |
| `life_vine` | 13 | 0.597 | 425 |
| `seal` | 14 | 0.594 | 97 |
| `amber_mark` | 14 | 0.593 | 205 |
| `cocoon` | 14 | 0.600 | 387 |
| `dandelion` | 15 | 0.597 | 161 |
| `lotus` | 15 | 0.599 | 492 |
| `vine_flower` | 15 | 0.597 | 396 |
| `sand_ring` | 15 | 0.600 | 1224 |
| `puddle_steam` | 16 | 0.593 | 1155 |
| `puddle_storm` | 16 | 0.595 | 369 |
| `puddle_pulse` | 16 | 0.593 | 809 |
| `puddle_lantern` | 16 | 0.593 | 496 |
| `puddle_water` | 16 | 0.593 | 571 |
| `puddle_amber` | 16 | 0.596 | 910 |
