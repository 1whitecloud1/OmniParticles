# Forge 1.20.1 第三方实体粒子模型实机夹具

这套夹具只用于开发者在隔离的客户端验证第三方实体，不是玩家的前置。普通构建、普通 `runClient` 与发布 JAR 不拉取或打包这两个模组；不要把它们复制到平时使用的 `.minecraft/mods`。

## 来源与样本

- [Ender Zoology 8.0.3（Forge 1.20.1）](https://modrinth.com/mod/ender-zoology/version/587S3cKr)：Fuzs 发布，Modrinth 项目 `CUQhzQjg`、固定文件版本 `587S3cKr`，487,256 字节。项目元数据许可 CC0-1.0。本测试使用发布版完整 JAR，不复制其代码、模型或贴图到正式包中。原作者将新版纹理署名给 Tamlighter。
- [Puzzles Lib 8.1.33（Forge 1.20.1）](https://modrinth.com/mod/puzzles-lib/version/mIyVGf3d)：同作者的必需前置；项目 `QAGBst4M`、固定文件版本 `mIyVGf3d`，1,342,987 字节，原包许可 MPL-2.0。包内附有 puzzlesaccessapi / MixinExtras，无需再装额外前置。仅固定该版本，避免浮动解析或误选 Fabric/NeoForge。两份原始文件均按 Modrinth 发布的文件长度和 SHA-512 校验；锁定值见 `gradle/qa-external-mods.gradle`。
- [1.20.1 注册表](https://github.com/Fuzss/ender-zoology/blob/1.20.1/Common/src/main/java/fuzs/enderzoology/init/ModRegistry.java) 分别注册了 `enderzoology:dire_wolf` 与 `enderzoology:owl`。前者拥有自定义四足模型，原渲染器还会放大 1.2 倍；后者为自定义鸟形，具有自身的扇翼动画逻辑。两者使用不同的模组纹理，不是换名称的原版僵尸。参见作者的 [DireWolfRenderer](https://github.com/Fuzss/ender-zoology/blob/1.20.1/Common/src/main/java/fuzs/enderzoology/client/renderer/entity/DireWolfRenderer.java) 和 [OwlRenderer](https://github.com/Fuzss/ender-zoology/blob/1.20.1/Common/src/main/java/fuzs/enderzoology/client/renderer/entity/OwlRenderer.java)。

## 复现（项目根目录、JDK 17；gradle 指本机 Gradle 8.8）

```text
gradle -PomniQa prepareOmniExternalFixtures
gradle --offline -PomniQa verifyOmniExternalFixtures
gradle --offline -PomniQa -PomniThirdPartyQa -PomniPhase=SHADER_EXTERNAL_MOB runClient
```

第一条仅将两个 HTTPS 上游原件写入项目忽略的 `.gradle/omni-external-fixtures/modrinth-v1`；无编译、无安装、无游戏启动。首次需要 curl 及网络，其余外部夹具运行可离线（Forge 本身的开发依赖、映射、资源需已缓存）。损坏的文件不会被加载。第二条可独立检查原件。第三条通过 ForgeGradle `fg.deobf` 使用已验证的本地仓库，仅隔离 QA 的运行时类路径可见，本项目编译不依赖任何 Ender Zoology API。

客户端仅使用 `run/omni-external/omni-qa`；首次建立测试设置时限制 60 FPS、渲染视距 8、模拟距离 6，不覆盖已有设置。测试记录、截图与独立存档按游戏 QA 驱动写在这一目录，不打开日常游戏存档。生产打包另行执行不带任何 QA 开关的 `gradle build`。此夹具只覆盖上述两种普通实体渲染器路径，不代表 GeckoLib、手写 GPU 模型、多 pass 或所有第三方模组都已验证。