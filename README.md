# OmniParticles

Minecraft Java 版的粒子形态模组。两个子目录是独立的 Gradle 工程，共用模组 ID `omniparticles`。当前源码版本：`1.0.10`。

| 工程 | 游戏版本 | 加载器 | 构建环境 |
| --- | --- | --- | --- |
| [Forge](forge-1.20.1/) | 1.20.1 | Forge 47.4.29 | JDK 17、Gradle 8.8 |
| [NeoForge](neoforge-1.21.1/) | 1.21.1 | NeoForge 21.1.268 | JDK 21、Gradle 8.8（含 Wrapper） |

## 构建

把 `JAVA_HOME` 指向对应的 JDK，在所选子目录运行构建。首次构建需要联网下载依赖。

- Forge：安装 Gradle 8.8，然后运行 `gradle build`。
- NeoForge：Windows 运行 `.\gradlew.bat build`，Linux/macOS 运行 `./gradlew build`。

成品位于所选工程的 `build/libs/`。只安装与游戏版本和加载器匹配的 JAR，不要同时安装新旧版本。

`src/main/asset-sources/` 是构建输入。普通构建不需要外部光影包、第三方测试模组或本机存档。

## 弹反

站在有支撑的地面，按 `C` 变成压块，再按 `L` 锁格。用 `R` 轮盘切换陀螺球，或按本体主操作 `H` 滚出，即可获得 4 秒弹反窗口。直接切球不会反箭。

## 许可

见仓库根目录的 [LICENSE](LICENSE)。
