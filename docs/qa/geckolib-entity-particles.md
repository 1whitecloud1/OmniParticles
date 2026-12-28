# GeckoLib 生物模型粒子化（Forge 1.20.1）

原实现只在 `LivingEntityRenderer` 的原版模型提交点替换几何。GeckoLib 4 的 `GeoEntityRenderer` 是另一条渲染链路，所以旧版会保留原生物加通用粒子，不会采到真实骨骼模型。

- `GeckoEntityBodyMixin` 是可选、仅客户端的接入点。它只替换受标记生物主模型的顶点接收器；GeckoLib 仍负责更新动画、遍历骨骼和选择贴图，独立附着层仍交给原渲染器。
- `GeckoBodyAdapter` 按一次绘制事务收集已变形的四边形。外部身体服务复用原有的表面粒子和残骸逻辑。遇到不支持的动态贴图、特殊材质、几何或超出预算时保留原绘制。没有导入 GeckoLib 的类，也没有改变伤害、命中、AI 或掉落。
- `PosedQuads` 仅拒绝非有限/极端 UV；取样先插值，再按实际静态纹理元数据的 clamp/repeat 规则取色。Bunbug 有零厚度的触角和腿，且有跨纹理边界的 UV，不能按旧规则把整个蒙皮作废。

## 复现

依赖锁定为官方发布的 GeckoLib 4.8.6 与 More Critters 1.4.3，仅加入隔离开发配置。先运行 `-PomniQa -PomniGeckoQa prepareOmniExternalFixtures` 获取并校验 SHA-512，再运行：

```text
--offline -PomniQa -PomniThirdPartyQa -PomniGeckoQa -PomniGeckoMobs=more_critters:mangotrice,more_critters:bunbug -PomniPhase=SHADER_EXTERNAL_MOB runClient
```

用 `run/omni-gecko/omni-qa/logs/latest.log` 中的 `OMNI_EXTERNAL_MOB_VOXEL_CHECK`、`OMNI_EXTERNAL_MOB_VOXEL_DONE` 和 `OMNI_NATIVE_FINISHED` 判断，不用 Gradle 退出码代替视觉断言。测试存档和截图均隔离，不修改日常安装。光影、多人和其他 GeckoLib 版本不由这组测试覆盖。

## Windows 实机

Forge 47.4.29 / Java 17 / NVIDIA RTX 4060，隔离生存世界 `omni-native-1797222907365`，15/15。两只 Mangotrice 同时命中，按各自模型姿势采样 68 面、339 颗、17 色，到期原 UUID 恢复普通外观；Bunbug 采样 36 面、290 颗、15 色，死亡实体移除后仍保留原贴图颜色的残粒，虫群可回收。原版人形命中、无伤、无敌都未误做全身体替换。截图位于 `run/omni-gecko/omni-qa/screenshots/`，重点后缀 `-same-model-two-live-poses`、`-second-whole`、`-retained-body-debris-after-entity-removal`、`-retained-body-gather`。More Critters 的 Carrybug 动画资源有独立 Molang 解析警告，未参与此测试。

未安装 GeckoLib 的对照：Ender Zoology 8.0.3 + Puzzles Lib 8.1.33，隔离生存世界 `omni-native-1797223086405`，恐狼与猫头鹰 15/15。没有 GeckoLib 类的启动会提示可选 Mixin 目标不存在，实际进入游戏且正常完成断言。两轮实机是开发客户端，不等同于在普通启动器中运行正式 JAR。

## 1.0.7：光影阶段、残粒尺寸和回退

1. `BodyFxFrame.shadowPass()` 通过可选的 Oculus API 识别真正的阴影轮次。阴影仍画原生模型，不采集、不登记 `DRAWN`、不消耗 GPU 取样，也不清空主帧状态。主画面中的 `GrainPass` 沿用原版实体材质和独立缓冲；不要把它与自定义着色器的合成后绘制混为一谈。
2. `GeckoEntityBodyMixin` 在 `render` 入口、`preRender` 缩放之前保存实体变换，按实体和 PoseStack 匹配本次调用。`ExternalMobParticles` 保存从模型到实体的相对矩阵。活体通过原渲染矩阵缩放一次，死亡、移除后的堆积及回收用保留的矩阵转换粒子中心；粒子半径分别沿 X/Y/Z 缩放，落地高度取 Y 半径。
3. `GeckoBodyAdapter` 将传入的原始 `VertexConsumer` 交给 `NativeBodyCapture`。采样失败或顶点超限时，按原顺序将顶点与属性只回放一次，不再调用 `getBuffer(material)` 获取可能不同的接收器。

### 隔离复测

本机已缓存开发映射的 Oculus 1.8.0、Embeddium 0.3.31 及上述两项 GeckoLib 夹具。脚本校验 SHA-256 并仅向隔离目录复制 `shaderpacks/photon_v1.3b.zip`，副本旁开启 `ENTITY_SHADOWS=true`。两条命令串行执行，不与日常客户端并开：

```text
gradle --offline --max-workers=1 -I src/qa/oculus/omni-gecko.gradle -PomniQa -PomniThirdPartyQa -PomniGeckoQa -PomniGeckoMobs=more_critters:mangotrice,more_critters:bunbug -PomniPhase=SHADER_EXTERNAL_MOB -PomniGeckoShaders=off runClient
gradle --offline --max-workers=1 -I src/qa/oculus/omni-gecko.gradle -PomniQa -PomniThirdPartyQa -PomniGeckoQa -PomniGeckoMobs=more_critters:mangotrice,more_critters:bunbug -PomniPhase=SHADER_EXTERNAL_MOB -PomniGeckoShaders=on runClient
```

检查 `run/omni-gecko-oculus/{off,on}/omni-qa/` 下的 `logs/latest.log` 与 `screenshots/`。对应日志条目为 `actual_shader_profile`（查询运行时 Iris API）、`gecko_live_world_scale`、`gecko_shadow_did_not_consume_main`、`gecko_detached_pile_keeps_live_scale`；截图重点对照 `second-native-before`、`second-whole`、`second-pile-first-visible`、`retained-body-debris-after-entity-removal` 和 `retained-body-gather`。

### 最终版本实机证据

- Photon 开（`omni-native-1797224674413`）：19/19，`driverError=false`。运行时 `active=true pack=photon_v1.3b.zip`。第 199 tick，Bunbug 在阴影阶段跳过采集 65 次，主画面提交 65 次，最近一次 GPU 取样 125,099。第 281 tick，活体和残粒的基准缩放均为 1.2000003，140 次残粒提交中 84 次在实体移除后。核对双目标、原模型、粒子身体、死亡散开、实体移除后和虫群回收 6 张截图。
- Photon 关（`omni-native-1797224865388`）：19/19，`driverError=false`。运行时 `active=false`。同一时间点阴影跳过 0 次，主画面提交 65 次，最近一次 GPU 取样 125,841；活体与残粒均为 1.2000003，实体移除后 84 次。另核对同样 6 个场景。较早的关光影冒烟测试使用均值半径，未计入终版结果。
- 未装 GeckoLib（`omni-native-1797225020745`）：Ender Zoology 8.0.3 / Puzzles Lib 8.1.33，15/15，`driverError=false`。复核两只恐狼、猫头鹰粒子化和猫头鹰移除后残粒的 3 张截图。日志在 `run/omni-external/omni-qa/logs/latest.log`，复现参数为 `--offline -PomniQa -PomniThirdPartyQa -PomniPhase=SHADER_EXTERNAL_MOB runClient`。

实测边界：开发客户端、单人生存、上述模组版本和一种光影包，不代表所有光影、所有 GeckoLib 实体、多人或日常启动器中的正式 JAR。Bunbug 为等比 1.2 倍，未另找非等比缩放生物实机验证。开启与关闭光影都可以看见粒子和残粒，但 Bunbug 的细触角呈断续黑色粒子，未做到原模型每条细线都连续。回退为独立接收器测试，未强制某第三方模组在游戏中运行到顶点预算溢出。

### 回退与构建

- 在测试运行时类路径中独立执行 `NativeBodyCaptureCheck.main`：3/3，覆盖带装饰的原接收器、4 / 2,048 / 2,055 个顶点、重复恢复与属性顺序。原有 `NativeCaptureCheck.main`：11/11，含 4,105 顶点、非等比负缩放矩阵、奇异变换拒绝和成功提交不重画。两组为独立断言，不计入 53 项游戏检查。
- 正式 `test build` 成功，`build/libs/omniparticles-1.0.7.jar` 共 18,942,632 字节，SHA-256：`55e05e0af528651a3aa728e1306a7ea18ca2f4b907fafb35026e102551d55341`。归档 CRC 和 1,097 个条目唯一性检查通过，未打入测试夹具或第三方依赖。复查正式包字节码，保留开发与发布两种 `render` 入口名；适配器调用阴影判断和直接接收 `VertexConsumer` 的 `begin`，未发现重新取缓冲的调用。未自动安装。
