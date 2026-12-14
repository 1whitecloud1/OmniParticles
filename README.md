# OmniParticles · NeoForge 1.21.1

Minecraft Java 版的粒子形态模组。当前分支为 `neoforge-1.21.1`，源码版本 `1.0.10`。需要其他版本请查看[版本导航](https://github.com/1whitecloud1/OmniParticles/tree/main)。

## 构建

- Minecraft 1.21.1，NeoForge 21.1.268。
- 使用 JDK 21，将 `JAVA_HOME` 指向对应的 JDK。本分支包含 Gradle 8.8 Wrapper。
- 在仓库根目录执行下列命令之一。首次构建需要联网下载依赖。

- Windows：`.\gradlew.bat build`
- Linux/macOS：`./gradlew build`

构建产物为 `build/libs/omniparticles-neoforge-1.21.1-1.0.10.jar`。只安装与当前游戏版本和加载器匹配的一个 JAR，不要同时安装模组的新旧版本。

`src/main/asset-sources/` 是构建所需的资源输入。普通构建不需要外部光影包、第三方测试模组或本机存档。

## 球形弹反

使用默认键位，在有支撑的地面按 `C` 变为压块，再按 `L` 锁格。用 `R` 轮盘切换到陀螺球，或按本体主操作 `H` 滚出，即可获得 4 秒弹反窗口。直接切球不会触发弹反。

## 许可

见 [LICENSE](LICENSE)。
