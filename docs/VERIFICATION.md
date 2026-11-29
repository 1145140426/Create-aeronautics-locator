# 验证记录 / Verification

环境：本机 Windows 10、JDK 21.0.5、NeoForge **21.1.228**（dev userdev）、
NeoGradle 7.0.170、Create 6.0.10、机械动力：航空学 bundled 1.3.2（内嵌 simulated 1.3.2）、
Xaero's World Map 1.46.0 / Minimap 26.5.0 / XaeroLib 1.7.3、Sable 2.0.6。

## 1. 构建

```
gradlew.bat build   →  BUILD SUCCESSFUL
                     →  build\libs\aerolocator-0.1.0.jar
```

编译期直接对着**用户提供的真实发布 jar**（见 `libs/`）编译，没有反射猜测，
所以「我们的类名/方法名与对方模组对不上」这类错误在编译期就会暴露。

## 2. 无头集成自检（真机跑 Minecraft 专用服务器，含 Create + 航空学 + Sable）

触发方式：`runs/server/aerolocator-selftest.flag` 存在时，服务器启动完成后自动执行并关服。

`gradlew.bat runServer` 输出（`runs/server/aerolocator-selftest.result.txt` 同源）：

```
[selftest] PASS item.target                       // lodestone_tracker 里的坐标+维度
[selftest] PASS item.name                         // 自定义名「测试点」
[selftest] PASS item.stack_size                   // 激活后不可堆叠
[selftest] PASS item.temporary_name               // 「临时定位器」可翻译名
[selftest] PASS item.registry                     // aerolocator:locator
[selftest] PASS state.inactive                    // 未激活：无坐标、栈上限 64
[selftest] PASS state.activated                   // 激活：有坐标、栈上限 1
[selftest] PASS state.name_only                   // 只有名字：算激活但无坐标（指针乱指）
[selftest] PASS state.cleared                     // 清空后回到未激活，栈上限 64
[selftest] PASS simulated.nav_table_block_exists  // 导航台方块存在（simulated:navigation_table）
[selftest] PASS navtable.held_item                // 放进导航台槽位
[selftest] PASS navtable.target_type_is_ours      // 导航台解析到 LocatorNavigationTarget
[selftest] PASS navtable.resolved_target          // 导航台算出的目标 = (37.5, 85.5, -18.5)
[selftest] PASS navtable.cross_dimension_no_target// 跨维度时导航台视为无目标
[selftest] RESULT passed=14 failed=0 []
```

这一条链路是**真实调用** `NavTableBlockEntity.setHeldItem()` →
`NavTableBlockEntity.getNavTableItem()` → `NavigationTarget.getTarget()`，
不是单元测试桩，因此「物品放到导航台上会指向地图上那个点」已经被真机证实。

## 3. 客户端（Xaero 右键菜单）

- 类与方法签名全部对着 `xaeroworldmap 1.46.0` + `xaerolib 1.7.3` 的真实类验证过。

### 3.0 第三版：按 XaeroPlus 的方式用 mixin 注入（当前版本）

参照用户提供的 `XaeroPlus-2.36.4`（它 mixin 到 `WaypointReader#getRightClickOptions` 的 RETURN
往路径点菜单里加条目），本模组改成两个 mixin：

| mixin | 目标 | 作用 |
| --- | --- | --- |
| `GuiMapMixin` | `xaero.map.gui.GuiMap#getRightClickOptions()` RETURN | 世界地图右键菜单末尾加「获取定位」（临时定位） |
| `WaypointReaderMixin` | `xaero.map.mods.gui.WaypointReader#getRightClickOptions(Waypoint, IRightClickableElement)` RETURN | 路径点子菜单里加「获取定位（路径点名）」 |

条目本身就是 Xaero 的 `RightClickOption` 子类，所以样式/悬停/键盘操作与原生条目一致；
点击后我们发网络包生成物品并调用 Xaero 公开的 `closeRightClick()` 收菜单，全程不替换它的控件。

mixin 配置：`src/main/resources/aerolocator.mixins.json`，并在 `neoforge.mods.toml` 里用
`[[mixins]] config="aerolocator.mixins.json"` 挂载（`required=false`，没装 Xaero 时静默跳过）。

**实测（开发客户端 debug.log）**：

```
Found mixin config MixinConfig[config=aerolocator.mixins.json, requiredMods=[]]
Mixing GuiMapMixin from aerolocator.mixins.json into xaero.map.gui.GuiMap
  aerolocator.mixins.json:GuiMapMixin @Inject::aerolocator$addGetLocatorOption(...)
Mixing WaypointReaderMixin from aerolocator.mixins.json into xaero.map.mods.gui.WaypointReader
```

坐标：照抄 Xaero `GuiMap.render` 的公式（`cameraX/cameraZ/scale` + `Misc.getMouseX/Y(mc,false)`），
优先读取 Xaero 已写好的 `mouseBlockPosX/Z`。Y 轴用玩家高度兜底（Xaero 非洞穴模式用 32767 表示未知）。

### 3.1 第二版设计（已废弃，留档说明为什么不用外挂浮层）

第一版是「关掉 Xaero 的原生菜单、用它的类新建一个带我们条目的菜单再塞回私有字段」。
`GuiRightClickMenu` 其实是挂在 `GuiMap` 上的 `DropDownWidget`（不是 Screen），归 Xaero 自己
创建/定位/清理，被外部替换后既可能画不出来、也会打断它的开关状态 —— 这正是玩家反馈的
「右键没反应 + 窗口 bug」。

第二版改成**完全不碰 Xaero 控件树**：

- Xaero 的原生右键菜单照常弹出；
- 我们在它正下方贴一行自己的「获取定位」（`XaeroLocatorOverlay`，自绘 + 自收点击）；
- 点击这一行时才发网络包生成物品，并调用 Xaero 的公开方法 `closeRightClick()` 收菜单；
- 浮层渲染与点击全程 try/catch，出错只记一次日志，绝不影响地图渲染。

坐标来源做了双保险（`XaeroIntegration.computeTarget`）：

1. 读 `GuiMap.mouseBlockPosX/Z + mouseBlockDim`（Xaero 自己在 `render` 里写的）；
2. 若还没写，就照抄 Xaero `GuiMap.render` 的公式自己算：
   `world = camera + (mouseGui - guiSize/2) * (guiScale / scale)`，维度取
   `mapProcessor.getMapWorld().getCurrentDimension().getDimId()`。

Y 轴：Xaero 非洞穴模式给哨兵值 `32767`（未知），用玩家当前高度兜底；导航台只关心平面方向。

### 3.2 现场排查命令

打开世界地图后执行 `/aerolocator-xaero-probe`：

```
raw（mouseBlockPos、camera、scale）/ computed（自己算出来的坐标）
rightClickMenu（下拉菜单控件与矩形）/ native options
overlay（浮层状态与矩形）/ hooks: press=N release=M
```

- `hooks` 全 0 → 事件没进来（模组没加载）；
- `computed` 为空 → 取坐标两条路都失败（把这段发我）；
- `overlay` 有矩形但看不到 → 浮层位置/渲染层问题，把矩形发我即可校准。

### 3.3 仍未做的验证

开发客户端里**用鼠标真点一次地图右键**这一步没做（本机 `mcstudio_game` 缺探针 jar，
无法注入键鼠/截图），浮层的视觉与手感需要你在真实整合包里确认一次。


## 4. 用户环境崩溃报告分析（`错误报告-2026-11-27_19.55.28.zip`）

结论：**不是本模组引起的**，也不是任何模组引起的。

证据：

1. `latest.log` / `debug.log` 在 19:54:47.904 记录到
   `Loading ImmediateWindowProvider fmlearlywindow` 后**直接断掉**，
   没有任何 FML 模组发现/加载日志 —— 此时磁盘上的 mod jar 还没开始读。
2. PCL 记录 JVM 返回值 `-1073741819`，即 `0xC0000005`（访问冲突，原生崩溃），
   PCL 自己的崩溃分析也是「发现 0 个报错项」。
3. 同一台机器上，本工程的开发客户端成功创建了 GL 4.6 上下文
   （`Requested GL version 4.6 got version 4.6`，AMD Radeon Graphics），
   说明显卡本身能跑，问题在**该实例的早期窗口/natives 环境**。

建议按顺序试（都不涉及改模组）：

1. `F:\minecraft\.minecraft\versions\1.21.1-NeoForge_21.1.266\config\fml.toml` 里
   把 `earlyWindowControl = true` 改成 `false`（这是该崩溃签名最常见的绕过方式）。
2. 删除实例目录下的 `1.21.1-NeoForge_21.1.266-natives` 文件夹，让启动器重新解压原生库。
3. 关掉 Discord/RTSS/MSI Afterburner 等注入 OpenGL 的覆盖层，更新 AMD 驱动。
4. 想彻底确认与本模组无关：把 `aerolocator-0.1.0.jar` 从 mods 里挪走再启动一次，
   若同样在 `fmlearlywindow` 处崩，就与本模组无关。

## 5. 定位器材质（v0.3，按用户逐像素指定重做）

生成器：`.tools/MakeLocatorTextures2.java`（原版追溯指针 32 帧 → 逐像素换色）。

### 5.1 像素分类与目标色

先把 16×16 原图按颜色分成三类（实测分类结果）：

```
    0123456789012345
  1 .....BBBBBB.....      B = 深色本体/描边（保留原样）
  2 ...BBggWgggBB...      g/W = 灰白表圈（→ 黄铜色）
  3 ..BggCCCCCCggB..      C = 青色（分两种，见下）
  4 .BggCBBBCBBCggB.      ↑ 中间那簇随帧转动 = 指针（→ 红）
```

- **描边 / 深色本体（近黑 + 深蓝绿）**：原样保留，与追溯指针完全一致；
- **灰白色块**（表圈、高光）→ 黄铜机壳的黄铜色（`create:brass_casing` 实测 `#f7cb6c`）；
- **青色、且 32 帧里位置基本不动**（边缘刻度盘）→ 黄铜机壳的木质色（`#9e6947`）；
- **青色、随帧转动**（指针）→ 红色：未激活 `#7a0f0f`（暗红）/ 激活 `#ff2626`（亮红），形状不变。

「静止/转动」由 32 帧逐像素统计得出（某像素在 32 帧里都是青色 → 静止；否则 → 指针），
不是靠半径猜的，所以刻度盘和指针不会串色。

### 5.2 亮度处理

把每一类在原图里的亮度范围统计出来，线性映射到目标色的亮度区间
（黄铜 `[0.32, 1.0]`、木色 `[0.18, 0.62]`），因此**明暗层次与原图一一对应**（单调），
只是整体落在黄铜/木色应有的亮度带上（灰白最亮只有 0.66，若严格同亮度会显得发灰）。

### 5.3 指针方向修复（180° 偏移 bug）

原版 `assets/minecraft/models/item/compass.json` 的映射是
`angle 0.0 → item/compass`，而该模型用的是 **`compass_16`** 贴图。
之前本模组是 `angle 0 → locator_active_00`，正好差半圈（180°）—— 这就是「指针不指向目标」的原因。

现在改成与原版一致：第 i 个阈值（`i/32`）→ `locator_active_(16+i)%32`。
`aerolocator:angle` 的数值约定（0 = 正前方，0.25 = 右手）与指针贴图顺时针旋转一致。

### 5.4 指针方向第三次修复（改为复用原版实现，不再自己推导）

前两次失败的根因：我自己推导了「角度 → 帧」的约定，方向（符号）和角速度都对不上，
而且 `entity == null` 时直接返回 0，导致展示框/导航台里指针冻住。

现在的做法是**完全复用原版**：

1. **角度计算**：直接用 `net.minecraft.client.renderer.item.CompassItemPropertyFunction`，
   通过它的 `CompassTarget` 回调把我们的目标坐标喂进去：
   ```java
   new CompassItemPropertyFunction((level, stack, entity) -> LocatorData.target(stack).orElse(null))
   ```
   于是转向方向、角速度、摆动、以及展示框里（原版用 `stack.getEntityRepresentation()`
   拿到展示框实体）的表现，与原版指南针逐字节一致。
2. **帧表**：`.tools/MakeModelFromVanilla.java` 直接解析原版
   `assets/minecraft/models/item/compass.json` 的 33 条角度表，原样映射到我们重上色的
   `locator_active_NN`（帧号一一对应）：

   ```
   0.000000→16  0.015625→17  ...  0.453125→31  0.484375→00  ...  0.953125→15  0.984375→16
   ```

3. **方块实体（导航台）**：原版在 `getEntityRepresentation()` 为 null 时返回 0（冻住）。
   这里改为「绝对方位」：画面正上方 = 正北，所以导航台里指针也会真实指向目标方位。

验证要点：手持面朝北、目标在正东 → 指针应指向**右**（与原版指南针一致）；
放进展示框 → 指针跟展示框朝向一致地指向目标；放进导航台 → 指针指向目标方位（北=上）。