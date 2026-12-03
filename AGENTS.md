# AGENTS.md — 稳定约定（每轮自动生效）

工程：**Aeronautics Locator**（NeoForge 1.21.1，`aerolocator`）。详细交接见 `HANDOFF.md`。

## 铁律

1. **用户在玩游戏时，不要跑 `gradlew build` / `runClient` / `runServer`**（本机仅 7.5 GB 内存，曾因此导致游戏启动崩溃）。需要构建时先问一句，或趁用户说关游戏了再做。
2. 每次构建/真机验证之后，跑 `.tools\Kill-DevRuns.ps1` 清理 java 进程（含 Gradle 守护进程），并在回复里说明"已清理，无残留"。
3. 交付必须有证据：`exitCode`、日志行、自检结果、jar 路径。禁止"应该可以"。
4. 不改测试来让测试通过；失败先定位实现。
5. 中文回复，技术名词保留英文（Create / Navigation Table / Xaero / mixin …）。

## 构建与验证

```powershell
cd C:\Users\44713\mcstudio\mod-202611270917
.\gradlew.bat build
# 无头自检（22 条）：先建 runs\server\aerolocator-selftest.flag，再 .\gradlew.bat runServer
# 离线路径点扫描测试：javac/java 跑 .tools\WaypointScanTest.java（14 条）
```

## 发布

改 `gradle.properties` 的 `mod_version` → build → 复制到 `releases\` → 换进用户实例 → 更新 README/`docs\curseforge-page.md` → commit → tag `vX.Y.Z` → push（代理挂了就用 `git -c http.proxy= -c https.proxy= push`）→ GitHub API 建 Release + 传 jar。

## 用户实例（部署目标）

- 真实整合包：`C:\mc\versions\Mechanomania\mods` ← 用户在玩这个
- PCL 开发实例：`F:\minecraft\.minecraft\versions\{1.21.1-NeoForge_21.1.268,1.21.1-NeoForge_21.1.266,test}\mods`

## 不要倒退的设计

- 导航台指向靠物品标签 `simulated:rotate_with_nav_arrow`；`LocatorAngle` 在方块实体场景返回 **`0.0`**（指针朝上帧）。不要再自己算绝对方位。
- Xaero mixin：两份配置 + `required:false` + `@Inject(require = 0)`；**不要加 MixinConfigPlugin**。
- `WaypointScanner` 必须同时支持单机 / `mp/<server>/` / `Multiplayer_<server>/`，以及 `waypoints.txt` 与 `mw$*.txt`。
- simulated / Xaero 的所有调用都要 try/catch 或 ModList 守卫，版本不匹配时降级而不是崩溃。
