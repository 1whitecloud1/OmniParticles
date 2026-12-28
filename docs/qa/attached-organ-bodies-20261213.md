# 基岩 2d → Forge 1.20.1：常驻三个外件

本次范围是已经装到身体上的千羽解构翼、背生神环、畸变巨爪。不是 `mode 32` 那一套飞出的羽弹、放出的环、砸地或刀痕，那一套不能证明玩家身上的外件有画面。基岩参考工程只读；没有添加 Java 中原本不存在的生物。

## 实现入口

- 基岩：`voxel_morph_attachments.vertex`、`voxel_morph_grains.fragment` 及其翼型、关节、神环、爪型、挥击曲线和右臂皮肤文件；参数来自 `client/grains/{attachments,attachment_growth,organ_body,wing_strokes}.py`。
- Java：`client/render/{AttachedOrganRenderer,AttachmentGeometry,AttachmentPose,AttachmentWingStroke}.java`，`shaders/core/attached_{wings,halo,claw}.*`、`shaders/core/attached_organ.fsh`、`shaders/include/attached_organs/`。使用随构建解出的原有 `bedrock_functions.png`＋`bedrock_atlas.png` 和当前玩家皮肤。翼 0–465，环 466–813，爪 814–1401，额外蓄力 1402–1599；按原全局 UV 编号分开提交三个不重叠的 VBO。
- 协议：`CombatLook` S→C v2（两端必须同步更新）。`OrganTelemetry` 携带实际装备时间、翼扑动与冲刺、环射击/拦截、爪接触/朝向等，不接收客户端命中。离开视野后重新跟踪按服务端时间显示，不会把已装备很久的部件当新装再长出来。
- 在原八站轮盘上使用专属外件按钮；底层麦块服务器输入是 `special/wings|halo|claw`、`special/detach:<id>`。最多同时装三件。主副键还是已有的 `primary`、`secondary`；第一人称角色专用翼/顶部环/右手爪由相机路径独立绘制，不通过第三人称模型代替。翼在站立且不出招时本就不该常亮。
- 三件分别用原作 22／20／18 个 30 Hz 脚本刻装配、14 刻归还；中途卸载或重新装备会从当前进度反向。人／方块／虫群／水洼／流带／球／纸片／潜沙／外甲及贴墙等变体各走原 socket 并插值。保留翼七套元素姿势的独立飞行及推进关键帧、羽片/棱晶剩余掩码、盾挡/回收、爪皮肤和蓄力追加粒子。
- 对普通基础形态，`morph_body.vsh` 使用 `voxel_morph_attachment_flow.h`。仅在未伪装且隐藏粒总数与三插槽健康数总和相等时走此路径；另有伤口或非器官借粒时回原兼容路径，避免补回本应缺失的粒子。人形双翼飞行员身体是另一套专用 shader，不能把外件本体通过当作那套身体全程通过。

## 实测方法与界限

1. `tools/paired_attached_organs.py` 用真实桌面 GPU 跑基岩原始着色器＋网易客户端 3.10.0.467018 引擎头，再用 Forge 原有 atlas、真实分段几何和移植着色器渲染同一套 uniform。比较 9 形态 × 7 种（无元素与六元素）× 4 装备组合、独立生长和真实触发状态的着色器，并检查应不可见的静止翼/放出环。这是固定输入的逐像素离屏对照，不是 MCStudio 实机。
2. `qa.AttachedOrganSteps` 在隔离的 Forge 生存世界走真网络入口；在三件分别绑定、一起绑定、所有九个普通形态和第一人称触发时为每一个常驻独立绘制测量通过深度测试的片元数，保存 `<world>-attached-*.png`。不会用脱离效果的 draw count 冒充。
3. 本轮未测试其他玩家双端、其他第三方光影或普通存档；没有改任何正常存档。完整形态保真声明必须区分本体、外件层、脱离效果和被另一个技能占用的身体。

## 本次发布版实测结论

- Forge／RTX 4060 的独立生存档 `omni-native-1797162091407`：47/47 通过，3 支程序均成功链接，脱离攻击计分 0。13 张 1100×660 实机图见 `run/omni-qa/screenshots/omni-native-1797162091407-attached-*.png`。`human-all` 可见双翼、彩环、右手爪同帧；`puddle-pulse` 的三种部件贴合低位水洼；`first-charge` 从第一人称可见右下的三根爪指和蓄力腕部。截图不是基岩客户端截图。
- Intel 硬件固定输入双着色器对照：321 组里 **319 组 RGB 和轮廓完全相同**。水洼＋琥珀的单翼、三件合装截了同一处硬边，两张各差 1 像素，不是两组伤害行为差异。全组 1,729,017 个基岩着色像素样本，结果在 `build/shader-pairs/attached-organs/results.json`。独立候选排除坐标的恒零加法后 321/321 完全相同，见 `noadd-candidate/results.json`；**该候选不在本次原生验证或发布包内**。
- 不在这 321 幅着色器对照或生存验收的范围：人形骑翼时飞行员身体的原始着色器、单独由基岩 `wing_effects.py` 发出的冰晶/余烬颗粒与拍翼声、多人及其它光影。常驻部件本体与这些外围表现不能合并计数。
