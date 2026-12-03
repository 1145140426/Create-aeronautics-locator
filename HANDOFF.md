# HANDOFF — Aeronautics Locator（交接文档）

> 新会话请先读这份文件，再动手。它记录：目标、当前状态、已定方案、构建/发布流程、踩过的坑、待办。

---

## 1. 这是什么

**Aeronautics Locator**（mod id `aerolocator`，物品 `aerolocator:locator`）：
给 **Create: Aeronautics（`simulated`）的导航台**用的定位罗盘 —— 保存一个坐标/维度，放到导航台上让飞艇朝它飞；支持 Xaero 地图的「获取定位」与路径点自动补全。

- 平台：**Minecraft 1.21.1 · NeoForge ≥ 21.1.228**
- **完全由 AI 编写**（人类提需求 + 测试），README/CurseForge 页都已写明 AI 声明
- 当前版本：**1.1.1**
- 仓库：https://github.com/1145140426/Create-aeronautics-locator
- CurseForge 项目 ID：**1839879**（slug `create-aerolocator`，提交审核中）

---

## 2. 现在到哪一步了

| 项目 | 状态 |
|---|---|
| 代码 | 33 个 Java 文件 + 77 个资源文件；`gradlew build` 通过 |
| 自动化验证 | 专用服务器自检 **22/22 PASS**；离线扫描器测试 **14/14 PASS** |
| 版本归档 | `releases\aerolocator-0.1.0 → 1.1.1`（8 个 jar，逐步演进历史） |
| GitHub | main 已推到 `1c4d166`，tag `v0.2.0 … v1.1.1`，每个 tag 都有 Release + jar |
| CurseForge | 项目已建（Mods / Create 分类 / MIT / AI 声明），**等审核**；1.1.1 的 jar 与文案已备好但**尚未上传** |
| 用户侧部署 | 真实整合包 `C:\mc\versions\Mechanomania\mods` 与 3 个 PCL 实例都已放 `aerolocator-1.1.1.jar` |

---

## 3. 关键设计决定（不要倒退）

1. **两态物品**：未激活（可堆叠 64，暗红指针恒指上）/ 激活（堆叠 1，亮红指针指向目标，坐标存在 `minecraft:lodestone_tracker`，维度一起存）。
2. **导航台指向走 Simulated 官方机制**：物品登记进标签 `simulated:rotate_with_nav_arrow`（`src/main/resources/data/simulated/tags/item/rotate_with_nav_arrow.json`），由**导航台自己旋转物品**。
   - 因此 `LocatorAngle` 在「方块实体渲染」场景必须返回 **`0.0`**（帧映射 `帧号 = (16 + angle*32) % 32`，0.0 → `locator_active_16` 指针朝上）。
   - **千万别再自己算绝对方位**（那需要局部坐标系，历史上有过「南北对、东西反」的镜像 hack，已删）。
3. **Xaero 是可选项**：mixin 拆两份配置，`aerolocator.xaero.mixins.json` 里 `required:false` + 每个 `@Inject(require = 0)`；**不要加回 MixinConfigPlugin**（实测它会缓存 false 把注入整体挡掉）。事件类只走 `ModList.isLoaded`，不 import xaero 类。
4. **路径点扫描是纯文件系统逻辑**（`WaypointScanner`，无 MC 依赖，可离线测试）。必须同时支持：
   - 单机 `xaero/minimap/<世界>/dim%N/`
   - 联机新版 `xaero/minimap/mp/<服务器>/dim%N/`
   - 联机旧版 `xaero/minimap/Multiplayer_<服务器>/dim%N/`（用户实机就是这种）
   - 文件名 `waypoints.txt` **和** 多世界检测的 `mw$<id>_<n>.txt`
5. **兼容优先于功能**：所有 simulated 调用都包 try/catch；依赖区间放宽（Create 6.0.0+/Aeronautics 1.2+/Sable 2.0.0+/XWMap 1.38+/XMMinimap 23.9+）。

---

## 4. 构建 / 验证 / 发布

```powershell
cd C:\Users\44713\mcstudio\mod-202611270917

# 构建（产物 build\libs\aerolocator-<ver>.jar）
.\gradlew.bat build

# 专用服务器自检（22 条断言，无头，跑完自动停服）
New-Item -ItemType File -Force runs\server\aerolocator-selftest.flag
.\gradlew.bat runServer      # 看日志里的 [selftest] RESULT passed=22 failed=0

# 离线路径点扫描测试（不需要启动游戏）
& "C:\Program Files\Java\jdk-21\bin\javac.exe" -encoding UTF-8 -cp build\classes\java\main -d .tools\scantest-out .tools\WaypointScanTest.java
& "C:\Program Files\Java\jdk-21\bin\java.exe" -cp ".tools\scantest-out;build\classes\java\main" com.example.aerolocator.client.WaypointScanTest
```

**发布流程**（每一步都要真的跑）

1. 改 `gradle.properties` 的 `mod_version`
2. `gradlew build` → 复制到 `releases\`
3. 把新 jar 换进用户实例（见 §6 路径清单）
4. 更新 README 的 Changelog + `docs/curseforge-page.md`
5. `git commit` → `git tag vX.Y.Z` → `git push origin main` → `git push origin vX.Y.Z`
6. 用 GitHub API 建 Release + 上传 jar（token 从 `git credential fill` 取，见 §7）
7. 跑 `.tools\Kill-DevRuns.ps1` 清理进程

---

## 5. 代码地图（关键文件）

```
src/main/java/com/example/aerolocator/
  Aerolocator.java            入口：注册物品、模拟层对接
  LocatorItem.java            物品行为、tooltip（含 Create 风格的 Shift 概要与配色）
  LocatorData.java            两态数据：lodestone_tracker + custom_data(LocatorName/Dimension/Source/Uid/Color)
  Net.java                    网络包：CreateLocatorPayload / EditLocatorPayload
  ModCommands.java            /aerolocator give|selftest|navcheck|probe|compat
  ServerSelfTest.java         无头自检 22 条
  compat/
    SimulatedIntegration.java   simulated 注册表 + simulated:target 组件（全程 try/catch）
    LocatorNavigationTarget.java 导航台目标解析（只读 lodestone_tracker，跨维度返回 null）
    CompatReport.java          /aerolocator compat 报告
  client/
    LocatorEditScreen.java     编辑界面（黄铜条名称框 / X-Z 行 / 维度下拉 / √+垃圾桶；Tab 填当前坐标）
    LocatorAngle.java          指针角度：手持走原版指南针；方块实体返回 0.0（配合导航台旋转）
    LocatorWaypoints.java      读路径点（MC 侧包装）+ Xaero 调色板反射取色
    WaypointScanner.java       纯文件系统扫描（单机/联机/多世界/兜底，离线可测）
    WaypointLocatorButton / WaypointUiEvents / XaeroCompat / NavTableHints / LocatorGoggleHud …
  mixin/                      3 个 Xaero 注入（GuiMap / WaypointReader / GuiWaypoints）
```

资源要点：
- `data/simulated/tags/item/rotate_with_nav_arrow.json` ← 导航台旋转的关键
- `data/aerolocator/recipe/locator.json` ← 4× Brass Casing + Redstone（compass 形）
- `assets/aerolocator/textures/item/locator_active_00..31.png` + `locator_idle.png`（从原版追溯指针重上色，配色取自 Create 黄铜机壳）
- `assets/aerolocator/textures/gui/`（编辑界面底图 + 从 Create GUI 图集抠的 √/垃圾桶图标）
- `aerolocator.mixins.json`（空壳）+ `aerolocator.xaero.mixins.json`（3 个注入，required:false）

---

## 6. 环境与路径（容易搞混，务必看）

| 用途 | 路径 |
|---|---|
| 工程 | `C:\Users\44713\mcstudio\mod-202611270917` |
| **用户实际在玩的整合包** | **`C:\mc\versions\Mechanomania\mods`**（PCL 的 launcher 目录是 `C:\mc`，不是 F:） |
| 三个 PCL 开发实例 | `F:\minecraft\.minecraft\versions\{1.21.1-NeoForge_21.1.268, 1.21.1-NeoForge_21.1.266, test}\mods` |
| Xaero 数据（真实包） | `C:\mc\versions\Mechanomania\xaero\minimap\Multiplayer_play.simpfun.cn\dim%N\mw$*.txt` |
| 构建环境适配 | `maven-local\`（本地 maven 仓库）、`.gradle-home\init.d\neoforge-mirror.gradle`（把 maven.neoforged.net 指向本地）、`gradlew.bat` 里设 `GRADLE_USER_HOME` |
| 工具脚本 | `.tools\`：`Kill-DevRuns.ps1`、`ShowBuiltJar.ps1`、`WaypointScanTest.java`、`MakeLocatorTextures10.java`、`MakeGuiAssets.java`、`MakeModIcon.ps1`… |

构建用的是 **NeoGradle 7.0.170**（不是 moddev，NFRT 拉不下来）；`libs\` 里是用户的真实发布 jar（compileOnly，不入库）。

---

## 7. 踩过的坑（照着做，别再踩）

| 坑 | 处理 |
|---|---|
| **git push 报 `Failed to connect ... over proxy 127.0.0.1:7897`** | 用户代理经常没开。直连可达时用 `git -c http.proxy= -c https.proxy= push ...`；全局代理配置可 `git config --global --unset http.proxy` |
| **推送时 exit code 1 但其实成功** | git 的进度输出走 stderr，PowerShell 当错误。看输出里的 `main -> main` 即可 |
| **git 命令在我这边 `command not found`** | 环境 PATH 是安装前快照，用绝对路径 `C:\Program Files\Git\cmd\git.exe` |
| **游戏启动崩在 `Loading ImmediateWindowProvider fmlearlywindow`** | 与本模组无关的原生崩溃（`lwjgl.dll 0xc0000005`），环境/内存问题；可在实例 `config\fml.toml` 设 `earlyWindowProvider = "dummyprovider"` 绕过 |
| **装错版本导致 FML 拒绝加载**（如 `simulated 1.3 or above` 错误） | 用户实例里的 jar 往往不是最新；部署后要核对 `mods` 目录里的文件名 |
| **MixinConfigPlugin 导致注入静默失效** | 已删除，别加回 |
| **指针 180° 反向** | 帧映射 `(16 + angle*32) % 32`；指针朝上 = `0.0`，不是 `0.5` |
| **写文件被 BOM 破坏** | 用 `[System.IO.File]::WriteAllText(path, text, [System.Text.UTF8Encoding]::new($false))`；`.ps1` 反过来要带 BOM 才能被 PS5.1 正确读中文 |
| **本机只有 7.5 GB 内存** | 用户玩游戏时**不要**跑 `build` / `runClient`；跑完用 `.tools\Kill-DevRuns.ps1` 清理（含 Gradle 守护进程） |

---

## 8. 待办（下一步）

1. **CurseForge 上传 1.1.1**（项目页 → Files → Upload File）：
   - jar：`releases\aerolocator-1.1.1.jar`，勾 **1.21.1 + NeoForge**，Release type 自选
   - Changelog：`docs\curseforge-changelog-1.1.1.md`（短版）或 `-combined.md`（若线上还停在 1.0.x）
   - 描述：`docs\curseforge-page.md`（全文），截图在 `releases\curseforge-screenshots\`（配文 `captions.txt`）
2. **验证 1.1.1 导航台指向**（用户做）：静止朝向 4 个方向 + 飞船移动/转向时。
3. 可选：把 1.1.1 的截图（导航台指针）补进 README/CurseForge 画廊。
4. 可选：`LICENSE` 里 `Copyright (c) 2026 <YOUR NAME HERE>` 换成真实署名。

---

## 9. 与新会话的协作约定

- 每次改动后：构建 → 归档到 `releases\` → 部署到用户实例 → 提交推送 → （需要时）发 Release → 清理进程
- 报告要带**真凭实据**（exitCode / 日志行 / 测试结果），不许只说"应该可以"
- 用户玩游戏时只做只读操作；要构建先问一句
- 中文回复，术语保留英文原文（Create / Navigation Table / Xaero …）
