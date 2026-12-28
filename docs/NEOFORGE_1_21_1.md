# OmniParticles 1.21.1 / NeoForge

这是原 Forge 1.20.1 项目的独立移植目录。注册名仍为 `omniparticles`，不要把两个版本的 JAR 同时放入同一个实例。当前构建使用 **JDK 21、Minecraft 1.21.1、NeoForge 21.1.268**。

## 启动与打包

在项目根目录的 PowerShell 下执行。使用 IntelliJ IDEA 时，把 Gradle JVM 设为 JDK 21，并从 Gradle 面板运行同名任务。

```powershell
# 构建并运行回归检查，产物位于 build/libs
.\gradlew.bat build

# 常规开发客户端，无测试脚本
.\gradlew.bat runClient

# 独立测试客户端：创建新的生存测试世界，检查手册、轮盘、变形、恢复
.\gradlew.bat -PomniQa runClient
```

常规构建的主产物为 `build/libs/omniparticles-neoforge-1.21.1-1.0.9.jar`。运行游戏时使用独立的 1.21.1 实例和新世界。保留了模组自己的物品、实体和存档键名，但这不表示可以无损升级整个 Forge 世界，尤其是其他模组的数据。不要在唯一的原存档上试迁移。

## 模块边界

- **启动和注册**：`Omniparticles` 只组装各功能，`OmniClientConfig` 负责物理客户端设置页。未参与游戏的 MDK 示例方块、示例物品、示例配置与空 Mixin 已从工作树移除。
- **网络**：`OmniPayloads` 在 NeoForge 载荷注册事件里组织模块，`PayloadChannel` 负责标识、协议、方向和编解码桥接。每个功能保留自己的消息和服务器判定；不把客户端的选择直接当成生效结果。
- **形态与战斗**：`forms` 管形态运动、缩放与眼高，`mimic` 管拟态、存储和自动形变，`combat` / `elements` / `variants` 管战斗与元素。可修改伤害走伤害前事件，实际生命扣减回执走伤害后事件；吸收量转换统一在 `HealthDamage`。
- **渲染**：`ActorView` 处理新版本矩阵，`NativeBodyCapture` 负责模型几何和回退重放。渲染失败不得吞掉原模型；光影或第三方渲染器是否完全兼容，必须按照具体版本实测。
- **资源与数据包**：`gradle/omni-assets.gradle`、`gradle/bedrock-ui.gradle` 解包和校验大图、界面并生成专用着色器。请修改 `src/main/asset-sources` 或 `src/main/resources` 的输入，而非 `build/generated`。使用 1.21.1 的 `recipe`、`advancement`、`loot_table`、`tags/block` 和 NeoForge 生物群系修饰器路径。

## 判断验收结果

`omniChecks` 会执行独立的逻辑、组件和回放断言；只看 Gradle 的 `test` 任务不能代表这些断言已经跑过。原生测试在 `run/omni-qa` 下创建独立世界，检查 `logs/latest.log` 的 `OMNI_121_SMOKE_RESULT pass=true`，并核对 `screenshots` 中对应世界的截图。仅有 `BUILD SUCCESSFUL`、加载到标题页或材质文件存在，均不足以判定实机画面通过。

单人集成服通过不代表独立专服或双客户端通过；普通光影关闭下的测试也不能代替 Iris、Sodium、GeckoLib 及第三方模型的实际验证。默认构建不自动安装这些外部模组。

### 可选开发场景

```powershell
# 仅编译所有测试入口，不启动游戏，不把它们打进发行包
.\gradlew.bat compileOmniScenarios

# 运行指定场景，场景名见 src/qa/java 下的 NativeQaDriver.ALL_SCENARIOS
.\gradlew.bat -PomniQa -PomniPhase=P1 runClient
.\gradlew.bat -PomniQa -PomniPhase=SHADER_FORMS runClient
```

`-PomniPlay` 启动独立的手动测试目录（不自动进世界）。`-PomniObserve=host` 或 `guest` 配合 `-PomniQa` 为本机回环的观察者场景，不会随正常构建自动启动。图形诊断另需 `-PomniIrisQa` 和可用的 NeoForge 版 Iris、Sodium；沿用旧场景名 `SHADER_OCULUS_LANES` 与 `SHADER_OCULUS_SKILL_DEPTH`，不代表可在 1.21.1 中安装 Forge 版 Oculus。图形诊断的 `-PomniPack` 用于核对已启用的光影包名称；不改普通游戏配置。仅适用于旧 Forge 环境的三个启动脚本已移除；不把旧版测试依赖放进 NeoForge 发行包。

## 本次验证记录

逐项截图、真实玩法与直接特效测试的区别、专服、回环、光影和第三方模型的验证范围，见 [1.21.1 原生画面与兼容性记录](qa/native-1.21.1-20261214.md)。

在 2026-12-14 的隔离客户端（未装外部模组）中，`omni-1211-smoke-1797247697385` 的首个手册、指南、轮盘、服务端形态切换、客户端同步、第三人称粒子立方体绘制、恢复均通过。已核对该世界的 `-cube.png` 画面。52 个特效程序链接成功，不等同于逐技能实机验收。首次启动配置的空值崩溃经修复后，通过了真实新配置创建和内存回归检查。

本次 `omniChecks` 的 13 组检查覆盖配置、第三方网格采样与两组顶点回放、粒子池与数量上限、元素规则与两组反应检查、自动形变时窗与规则、跨维度消息暂存及乘船许可。
