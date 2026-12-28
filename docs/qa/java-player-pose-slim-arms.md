# Java 原版动作与 Slim 手臂（OmniParticles 1.0.5）

范围：Forge 1.20.1。粒子人形原先由着色器单独摆臂，未读取原版挥手和持物姿势；人体着色器也固定使用 4 像素宽手臂。两处是独立问题。

- 由渲染时的原版玩家模型采样关节姿势，再提交粒子身体和持物。动作快照不保留共享模型的引用；着色器清理本帧不用的关节状态，不把动作带到下一人、其他形态或移动代理。原有粒子呼吸、漂移、飞行和受力特效保持各自的渲染分支。
- 每次按被绘制的玩家选择 Slim 3 像素或 Classic 4 像素和各自的手臂、袖层 UV；不改变 1,728 个粒子 ID。未启用的袖层不会覆盖底图。不到场的代理按拥有者皮肤资料选择宽度。

## 已取得的证据

- `python -B tools/check_vanilla_joint_gpu.py`：实际 OpenGL 着色器离屏回读，正式身体程序 22 组、替身程序 16 组，共 38 组。输入为合成关节矩阵，不是实际按键或真机画面对照。
- `python -B tools/check_arm_skin_gpu.py`：5 个程序编译链接，3/4 像素手臂和四种袖层组合 8/8，核对 18,432 个手臂面采样及 64,512 个非手臂面采样。
- 正常 `test build` 完成，发布包未包含 QA 类。构建包 `build/libs/omniparticles-1.0.5.jar`，SHA-256 `a234e6dc62b13e3a2f567e635aff9100b2ce39a2dc5fb945f47ae1bcf2d88554`。

## 仍待实机

不要在使用中的 Minecraft 旁另开客户端。独立生存测试使用 `-PomniQa -PomniName=OmniSlimQA -PomniPhase=SHADER_VANILLA_POSE,SHADER_SLIM_ARMS runClient`，以实际日志和截图验收；如需独立 Classic 客户端复验，用名称 `OmniWideQA` 顺序另跑。读 `OMNI_VANILLA_POSE_RESULT` 和 `OMNI_SLIM_ARMS_RESULT`，不能用启动退出码代替。多人、光影叠加、第三方自定义动作也不计作本轮实机验证。
