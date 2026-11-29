# 航空定位器 / Aeronautics Locator

把 Xaero 大地图上的一个坐标做成一件**可以放进「机械动力：航空学」导航台**的定位物品，
导航台就会指向那个坐标 —— 给飞艇/载具做航线目标用。

> **AI 生成声明**：本模组为**完全由 AI 设计并实现**（Java 代码、材质贴图、GUI 界面、提示文本与文档全部由 AI 生成），
> 由人类提供需求、设计取舍、参考素材并做真机测试。详见下方「AI 生成声明」一节。

- 目标平台：**NeoForge 1.21.1**（`neo_version >= 21.1.228`，航空学要求的版本区间是 `[21.1.228,)`）
- mod id：`aerolocator`，物品：`aerolocator:locator`（材质沿用原版磁石指南针的指针贴图）
- 编译期对接（`libs/` 内，均为用户提供的真实发布 jar，`compileOnly`）：
  - Create `create-1.21.1-6.0.10.jar`（+ 其 JarJar 内嵌 ponder 1.0.82 / flywheel 1.0.6 / registrate 1.3.0）
  - 机械动力：航空学 `create-aeronautics-bundled-1.21.1-1.3.2.jar`
    → 内嵌 `simulated 1.3.2`（导航台就在这个模组里）、`aeronautics 1.3.2`、`offroad 1.3.2`
  - Xaero's World Map `xaeroworldmap-neoforge-1.21.1-1.46.0.jar`
  - Xaero's Minimap `xaerominimap-neoforge-1.21.1-26.5.0.jar`
  - XaeroLib `xaerolib-neoforge-1.21.1-1.7.3.jar`（上面两个 jar 的 JarJar 内嵌）
  - Sable `sable-neoforge-1.21.1-2.0.6.jar`（`simulated` 的必需依赖）

## 玩法

1. 打开 Xaero 大地图，在任意位置**右键** → 原生右键菜单里多出一行 **「获取定位」**
   （右键到某个路径点附近时，这一行会变成「获取定位（路径点名）」）。
2. 点它 → 背包里得到一枚「临时定位」/「路径点名」的定位器。
3. 把定位器放到**机械动力：航空学的导航台**上 → 导航台指向该坐标，四个侧面按方向输出红石。

物品本身是「可指向任意坐标的磁石指南针」：

| 数据 | 组件 / 位置 | 用途 |
| --- | --- | --- |
| 坐标 + 维度 | `minecraft:lodestone_tracker`（`tracked=false`） | 指针动画、tooltip、导航台解析 |
| 物品名 | `minecraft:custom_name` | 「临时定位」是可翻译组件；路径点定位是字面量 |
| 原始名 / 来源 | `minecraft:custom_data`（`LocatorName` / `LocatorDimension` / `LocatorSource`） | 程序读取、诊断 |
| 导航目标类型 | `simulated:target` = `aerolocator:locator` | 让导航台把物品识别成我们的目标类型 |

### 两态与交互（v0.2）

| 状态 | 判定 | 堆叠 | 指针 | 获取方式 |
| --- | --- | --- | --- | --- |
| **未激活** | 没有坐标也没有名字 | **64** | 暗红，恒指向正上方 | 合成：黄铜机壳 ×4 + 红石（形状同原版指南针）；创造模式物品栏 |
| **已激活** | 有坐标**或**有名字 | **1** | 亮红，指向目标；只有名字时乱指 | 消耗 1 枚未激活定位器后由「获取定位」得到；或用 UI 填写 |

- 只有坐标、没有名字 → 自动命名为「**临时定位器**」。
- 已激活物品带随机 UUID，所以即便坐标名字完全相同也不会互相合并。
- **手持右键**：打开编辑 UI（名称 + X/Z + √ 保存 / 垃圾桶清空）。
- **手持 Shift + 右键**：一键清空坐标与名字，回到未激活状态。
- 材质：以原版**追溯指针** 32 帧为基底程序化换色 —— 指针（青色宝石→红，未激活暗红 / 激活亮红），
  外壳蓝绿部分→黄铜色，其余→黄铜机壳的木质色，类内按亮度线性插值做渐变。

### 导航台对接原理（来自 `simulated` 1.3.2 的真实 API）

```
NavTableBlockEntity.getNavTableItem()
  → NavigationTarget.ofStack(stack)            // 直接读 simulated:target 组件
  → SimRegistries.NAVIGATION_TARGET（Registry<NavigationTarget>）
```

`simulated` 自带的 `simulated:compass` 只支持「绑定到子结构/飞船的磁石」或「世界出生点」，
**不支持任意坐标**，所以本模组注册了自己的目标类型 `aerolocator:locator`
（`LocatorNavigationTarget`）：

- `getTarget()` 从 `minecraft:lodestone_tracker` 读坐标；维度不一致时返回 `null`（导航台无目标）
- `getMaxRange()` 返回 `0`，表示不设距离上限（与指南针 / 地图目标一致）

没装航空学时整个对接层不会被加载（`SimulatedIntegration` 用 `ModList` 判定，类引用延迟解析）。

## 命令

| 命令 | 说明 |
| --- | --- |
| `/aerolocator give <玩家> <坐标> [名字]` | 没有 Xaero 时的兜底「获取定位」，坐标支持 `~ ~ ~` |
| `/aerolocator selftest` | 自检：组件、命名、维度、跨维度判定、堆叠数 |
| `/aerolocator navcheck` | **真机证据**：扫描附近导航台，打印它拿到的目标类型与算出的坐标 |
| `/aerolocator probe` | 打印航空学对接状态 |
| `/aerolocator-xaero-probe`（客户端） | Xaero 诊断：当前屏幕、原生菜单条目、解析到的鼠标方块坐标 |

## 构建环境（本机特有的三处适配）

这台机器连不上 `maven.neoforged.net`（TCP 超时），且 CJK 镜像只覆盖了该 maven 的一部分，
所以工程里做了三处适配，**换到能联网的机器上也不需要删**（本地仓库优先，缺的会走公网）：

1. `maven-local/`：从 Gradle 缓存导出的 file-maven 仓库（NeoForge/Forge 工件、FML、NeoForm、
   Gradle 插件等），外加一个根据 Mojang 1.21.1 版本清单生成的
   `net.neoforged:minecraft-dependencies:1.21.1` POM，以及两个**测试专用**占位工件
   （`junit-fml` / `testframework`，本工程没有测试，仅用于解析测试 classpath）。
2. `.gradle-home/init.d/neoforge-mirror.gradle`：把所有指向 `maven.neoforged.net` 的仓库
   透明改写到 `maven-local`（插件自己会加那个仓库，build.gradle 里改不到）。
3. `gradlew.bat` 里把 `GRADLE_USER_HOME` 默认指到工程内 `.gradle-home`，构建不依赖
   `%USERPROFILE%\.gradle` 是否可写。

另外：NeoForge 官方 `neoform-runtime` 在此网络下不可得，因此构建用
**NeoGradle 7.0.170**（`net.neoforged.gradle.userdev`）而不是 moddev；源码与资源按 UTF-8 编译，
因为本机 Gradle 守护进程默认字符集是 GBK。

常用任务：

```bat
gradlew.bat build          :: 产物 build\libs\aerolocator-0.1.0.jar
gradlew.bat deployMods     :: 把联动的四个模组 jar 拷进 runs\client\mods
gradlew.bat runClient      :: 开发客户端
gradlew.bat runServer      :: 开发服务端（配合无头自检，见下）
```

无头自检（不需要显卡、不需要探针）：

```bat
echo eula=true > runs\server\eula.txt
type nul > runs\server\aerolocator-selftest.flag
gradlew.bat runServer
:: 结果在 runs\server\aerolocator-selftest.result.txt 与控制台 [selftest] 行
```

## 装进整合包时的注意事项

1. **`config/fml.toml` 里的 `earlyWindowControl` / `earlyWindowProvider` 与本模组无关**：
   它们是 NeoForge 加载器自己的启动期设置（是否在游戏主窗口之前先建一个 GL 上下文做加载窗口）。
   NeoForge 源码原话：*"Disabling this disables new GL features and can be bad for mods that
   rely on them."* 这两项**只能**通过 fml.toml 设置（FMLConfig 里没有 `System.getProperty`
   覆盖），是**整实例全局**、可回滚的开关。它们只是排查「早期窗口原生崩溃」时的临时手段，
   正式整合包**不要**顺手抄过去，除非那台机器确实崩在这一步。
2. 本模组对其它模组只有两处接触，且都是「追加式」的：
   - `simulated`（机械动力：航空学）：往它的 `NAVIGATION_TARGET` 注册目标类型
     `aerolocator:locator`，并给定位物品写 `simulated:target` 组件，写入失败只记日志；
   - Xaero：两个 mixin，只在 `getRightClickOptions()` 的返回值里 **append** 一条，
     `required=false` + 全程 try/catch。
   - 没装其中任何一个时：对应对接层不会被加载 / mixin 不生效，物品与命令照常可用，
     **不会因为缺依赖而崩**。
3. 同类 Xaero 附属（如 XaeroPlus）同样是「往同一个返回列表里加条目」，可以共存；
   真正要留意的是 **Xaero 附属与 Xaero 本体版本必须匹配**（实例里出现过 XaeroPlus 2.37.2
   要求 WorldMap 1.47.0 / Minimap 26.6.0，而本体是 1.46.0 / 26.5.0，导致加载失败，与本模组无关）。
4. 建议先在**独立的版本实例**里验证：日志出现
   `Mixing GuiMapMixin ... into xaero.map.gui.GuiMap`、右键菜单出现「获取定位」之后，
   再把 jar 放进日常整合包。

## 已验证 / 未验证

见交付说明与 `docs/VERIFICATION.md`。

## AI 生成声明

**本模组为完全由 AI 设计并实现的项目**：Java 源码、物品材质、GUI 界面、提示文本与全部文档均由 AI 生成，
人类负责提出需求、做设计取舍、提供参考素材并进行真机测试。

这意味着：

* **AI 编写、人类把关**：每个功能都由作者提出并验收，具体实现、资源与文案由 AI 产出；
* **已测试，但仍请谨慎**：核心逻辑有专用服务器无头自检覆盖（22 条断言：两态、提示文本、导航台目标、
  跨维度红石、维度绑定等），并在真实游戏内验证过；但 AI 代码仍可能存在没人踩到的边界情况。
  上服务器前建议先读一遍源码并备份存档；
* **不提供任何担保**：以 MIT 协议按「现状」发布，见 `LICENSE`；
* **可审查**：没有混淆，所有文件都在本仓库里，安装前可以完整读到它做了什么；
* **素材来源可追溯**：物品材质是用原版/Create 的调色板程序化生成的，UI 里两个按钮图标取自 Create 自带的 GUI 图集，
  不包含任何第三方代码或美术资源的再分发。

如果你不愿意使用 AI 生成的模组，这也是完全合理的选择 —— 这份声明就是为了让你在知情的前提下决定。

