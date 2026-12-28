# 万象微粒 1.20.1：2d 页面来源与实机验收（2026-12-13）

这里记录的是万象微粒 Forge 1.20.1，不是 Herobrine Companion 的 F5。只读基岩源，改动只在 Java 工程。轮盘、HUD、偏好/房间设置、自动形变和元素着色器的实现另有各自负责的代码，这里只说明本次页面接入和操作。

## 真正挂载的页面

| 基岩入口 | Java 入口和实现 | 已接上的操作 |
| --- | --- | --- |
| 行囊中的万象微粒手册；BP `customBooks/voxel_morph_guide/{book,category,entry}` | 手持书右键 → `client/ui/GuideScreen`、`BookArtwork`、`guide/book_zh_cn.json` | 分类→条目→正文，左右翻双页，外侧返回/关闭，内页的 3×3 合成页；保留作者颜色控制码与原图标 |
| 独立实体图鉴；RP `ui/voxel_morph_entities.json:entity_book` | N（可改键）→ `mimic/client/MimicJournalScreen`，306×210 | 10 类、每页 4×2、上/下页、同类变体、选择/变身、可用技能和质量提示；只向房主显示相应规则按钮 |
| 菜单中的完整图鉴（不是独立 N 页）；RP `ui/voxel_morph.json:morph_menu` | R → 菜单的方块/实体/配方入口 → `client/ui/MorphDrawer` | 分类/翻页、筛选已知、收藏、选中变体、套用；合成层含六个基岩预设、自由配方、准心/已知图鉴取样、固定到快切；设置交给 `MorphSettingsScreen` |
| 实体仓库；RP `ui/voxel_morph_entities.json:entity_cargo` | 生存变为载货体，J；近处有权限的同伴沿交互入口 → `mimic/client/JournalCargoScreen` | 按原 303×162 窗口摆放 27 个位置，按形态开放格子。选择空格存主手整组，选择已有物品格取回；不是原版箱子 UI |

**数据与输入职责。** `mimic/MimicJournal` 生成按玩家、解锁与房间规则筛选的分页；`JournalLooks` 负责服务端持有的变体；`mimic/client/JournalView` 处理分页响应顺序。客户端只发服务器当次签发的条目/请求标识，不构造实体 NBT；收藏与固定快切仍由服务端复查。只列已有 Java 对应的实体，不添加缺失的基岩实体。仓库的服务端权限、容量、槽位过滤及会话失效由 `mimic/JournalCargo` 处理，原私人仓储保留。准心和图鉴的原料处理走 `elements/BookInfusion` / `ElementWheel`，不是界面内改背包或质量。客户端构建和服务端需要使用同一网络协议版本。

## 内容量与原资源校验

- 经 `python tools/verify_bedrock_guide.py <2d工程路径>` 逐类别、条目、页面及插图核对：**11 类、52 条、306 页、1 个合成页、41 个不同作者图标**。保留基岩排序、文字、配色控制码，不是原先扁平化说明；重复出现的图标按资源去重，不删正文。
- 作者独立图鉴/仓库定义原样保留，目标 `src/main/resources/assets/omniparticles/ui/bedrock_entities.json` SHA-256：`061ca0aa3b08e5b02b21e635024cb5a7903eaca589e1ec62cbe5aea2d41902bd`。手册的结构化数据 SHA-256：`608c9035829f160051bc9c9a82c6cad696c164e3202b9070b1b60ff9fd47a66b`。
- 实际 NetEase 内建图书由 `vanilla_netease/ui/netease/illustrated_book/book_preset.json` 定义；它不在 2d 作者资源包里。最终 Java 使用 268×200 书框、左右内容区、30px 原九宫边距，原书脊、题签、页边翻页和退出按钮。优先使用玩家提供的 Java 资源包 `assets/omniparticles/textures/book_gui/`，其次是本机已有 MCStudio 的对应版本书皮；没有原图时保持布局，回退 Java 纸张。不会把网易自带书皮、字体打进可分发 JAR。
- 本地内建书皮也可显式指定：系统属性 `omniparticles.neteaseBookArt` 或环境变量 `OMNI_BEDROCK_BOOK_ART` 指向 `textures/ui/book_gui`。未显式指定时 Windows 只查游戏所在驱动器约定安装位置，读取本项目用到的书皮名；不要求普通游戏存档或修改用户资源包设置。

## 实机证据怎样看

第一轮新建隔离生存世界 `omni-native-1797161572962`；对照 `src/qa/java/com/whitecloud233/modid/omniparticles/qa/UiPagesSteps.java`，日志为 `SHADER_UI_PAGES`。**18/18 检查通过**，轮盘与实体图鉴的按键没有用焦点兜底。模型/着色器的独立结论不在这个数字里。

| tick | 该轮实机检查 |
| --- | --- |
| 18 / 30 / 42 / 62 | 真实背包手册右键 → 总目录 → 分类 → 正文 → 合成页，并返回。此轮手册外框仍为旧实现，**不能**用它证明最终网易书皮效果。 |
| 88 / 113 / 137 | N 打开独立实体图鉴、真实分页/类目、切到羊的另一颜色；服务端按所得房间权限允许选择驴并使玩家变身。 |
| 171 / 183 | 以驴形态按 J 打开载货仓，可用 15／27；向槽位存入 7 个圆石，主手变空，再取回 7 个，无复制/丢失。 |
| 216 / 237 / 254 | R 后选择实体图鉴；真实服务端收藏保存再读；切换方块、配方及图鉴取样界面。 |

第一轮 PNG 相对目录：`run/omni-qa/screenshots/omni-native-1797161572962-shader_ui_pages-<tick>.png`。独立实体图鉴较大的标题、选中形态名和较小的分类/按钮是源文件刻意分层；在低 GUI 倍率下 Java 的小汉字可能丢笔画。不能用“按钮点得通”推断字体像素一致。实际鼠标、键位、隔离存档和联网数据流的通过不等于双端同机位截图差分：本轮未在网易客户端重新录制同场景，未验证所有分辨率/触摸硬件、双客户端，亦未逐页拍摄全部 306 页。本报告不拿这些未测项目充当通过项。

## 最终内容复测（内建原书皮）

新隔离世界 `omni-native-1797162091407` 再走同一条完整链；日志给出 `OMNI_UI_PAGES_BOOK_ART local-native-art`、`checks=18 failures=0 windowFocusFallback=false`，世界正常结束，`driverError=false`。原分辨率截图均在 `run/omni-qa/screenshots/omni-native-1797162091407-shader_ui_pages-<tick>.png`。推荐先看 18（棕色原书皮、12 个书脊、分类图标），62（左侧第五页，右侧第六页的真实 3×3 合成图、输出手册），113（实体图鉴的羊、双行形态格），171（驴仓），237（方块图鉴），254（配方入口）。翻页图可看到真实游戏 HUD 和场景，不是静态示意。此轮解决的是书皮、页面和可操作入口；部分汉字与正文换行仍不能认定 Bedrock 逐像素一致。

### 小号中文：原字模一样，不等于截图一样

1. 核对 `voxel_morph_entities.json` 与公共 `voxel_morph.button/caption`：标题/所选形态是 normal，分类、容量、说明、按钮是 small；无自定义字体，也没有叠乘的字号系数。不能为了让按钮看起来大而换成 normal。
2. 本机只读对照：从网易正式包 `vanilla/font/glyph_XX.png` 的 16×16 字格读取透明度位图，同时从 Java 1.20.1 自带 `minecraft:font/unifont.zip` 的 `unifont_all_no_pua-15.0.06.hex` 解码对应 16×16 点阵。21 个实际页面字（图鉴空分类货驴上一页换变体关闭农牧羊牛设仓）逐位均无差异，未把字体打包或改写。
3. Java 截图 113/171/237 可见：标题正常，small 中文碎笔、按钮和格名比同处的英文难读。单独分析 **16×16→8×8 最近邻一个采样相位**：“上”原图 35 个有墨像素，缩小后 0 个；“空”53 个，最近邻采到 7 个目标像素（折合 28 个源像素），而 30 个目标格实际上覆盖了墨迹。这是采样实验，不代表每次绘制“上”都不可见。网易的 [UI 说明（label）](https://github.com/MCNeteaseDevs/netease-bedrock-wiki/blob/main/mcguide/18-%E7%95%8C%E9%9D%A2%E4%B8%8E%E4%BA%A4%E4%BA%92/30-UI%E8%AF%B4%E6%98%8E%E6%96%87%E6%A1%A3.md) 也区分默认字号与额外倍率，并提醒小字号跨设备可能模糊。
4. 冻结版保留作者小号比例，**未更换字体或宣称中文字像素通过**。如继续处理，应在原字号、坐标、颜色不动的前提下单独比较覆盖率采样、原始最近邻与真实基岩截图，包含 GUI 缩放 1/2/3、亮/暗背景和中英文；不可用放大字或截图后处理冒充原版。
