# 把本模组上传到 GitHub（一步步照做）

> 本工程已经按「可直接推上 GitHub」整理好了：`.gitignore`、`README.md`（英文主页）、`README.zh-CN.md`（中文技术文档）、`LICENSE`、`.gitattributes` 都已就位。
> 仓库体积约 **0.9 MB / 127 个文件**（`libs/` 里的第三方 jar 与 `build/`、`runs/` 等都不入库）。

---

## 0. 先装 Git

你这台机器目前**没有安装 git**。任选一种：

| 方式 | 做法 |
|---|---|
| **Git for Windows**（推荐） | https://git-scm.com/download/win 下载安装，默认选项一路下一步即可（会自动带上 Git Bash） |
| 命令行安装 | 管理员 PowerShell 里执行 `winget install --id Git.Git -e --source winget` |
| 不想用命令行 | 装 **GitHub Desktop**（https://desktop.github.com/），它自带 git，全图形界面 |

装完在 PowerShell 里执行一次身份配置（只需一次）：

```powershell
git config --global user.name "你的名字"
git config --global user.email "你的GitHub邮箱"
```

---

## 1. 在 GitHub 上建一个空仓库

1. 打开 https://github.com/new
2. Repository name：`aeronautics-locator`
3. 可见性：Public
4. **不要**勾选 "Add a README file" / ".gitignore" / "license"（本工程已经有这些文件，勾了会冲突）
5. Create repository → 复制页面给出的仓库地址，形如：
   `https://github.com/你的用户名/aeronautics-locator.git`

---

## 2. 在本工程目录里初始化并推送

打开 PowerShell，进入工程目录：

```powershell
cd C:\Users\44713\mcstudio\mod-202611270917

git init
git add .
git commit -m "Initial commit: Aeronautics Locator 0.2.0"

# 把 main 作为默认分支
git branch -M main

# 关联远程仓库（换成你自己的地址）
git remote add origin https://github.com/你的用户名/aeronautics-locator.git

git push -u origin main
```

推送时会弹窗要求登录 GitHub。推荐用 **Personal Access Token**（Settings → Developer settings → Personal access tokens → Tokens (classic) → Generate new token，勾 `repo`），把它当密码粘贴。

> 如果 `git add .` 之后想确认到底会提交哪些文件：
> `git status --short` —— 不应该出现 `build/`、`runs/`、`.gradle-home/`、`libs/*.jar` 里的任何东西。

---

## 3. 发布 jar（Releases，而不是直接提交进仓库）

仓库和二进制分开：**jar 放 Releases**，仓库里只放源码。

**网页方式**

1. 仓库页面右侧 → *Releases* → *Create a new release*
2. Tag：`v0.2.0`（点 "Create new tag on publish"）
3. Title：`Aeronautics Locator 0.2.0`
4. 上传 `releases\aerolocator-0.2.0.jar`
5. 描述可以直接粘 `docs/curseforge-description.md` 里的 Changelog 段
6. Publish release

**命令行方式**（需要 GitHub CLI）

```powershell
gh release create v0.2.0 "releases\aerolocator-0.2.0.jar" --title "Aeronautics Locator 0.2.0" --notes "Xaero is now optional; waypoint autocomplete; dimension picker; cross-dimension safety."
```

---

## 4. 之后每次更新

```powershell
# 改完代码、构建出新的 jar 之后
git add .
git commit -m "feat: 你的改动说明"
git push
```

新版本再走一次第 3 步（把 tag 换成 `v0.2.1` 之类）。

---

## 5. 常见坑

| 现象 | 原因 / 处理 |
|---|---|
| `git push` 报 403 / 要求密码 | GitHub 已不支持账号密码，改用 Personal Access Token 当密码 |
| 推上去后发现 `build/` 等目录也在 | `.gitignore` 只在文件未跟踪时生效；先 `git rm -r --cached build .gradle .gradle-home runs maven-local libs` 再提交 |
| 别人 clone 后构建失败 | `libs/` 里的第三方 jar 没有随仓库分发（版权原因），需按 `README.md` 的 *Building from source* 自己放进去 |
| 文件里换行符变了导致整篇 diff | `.gitattributes` 已设 `* text=auto eol=lf`，Windows 脚本单独设 `crlf` |
| 仓库里出现 `hs_err_pid*.log` | 已在 `.gitignore` 里排除；若已提交，`git rm --cached` 掉 |

---

## 6. 建议顺手加的

- **仓库描述**（About 右侧齿轮）：`A Create-style locator compass that steers Create: Aeronautics Navigation Tables. Supports Xaero waypoints.`
- **Topics**：`minecraft`, `minecraft-mod`, `neoforge`, `create-mod`, `aerolocator`, `xaero`
- **README 里的素材**：`docs/curseforge-icon-400.png`、`docs/locator-ui-preview.png` 已经用相对路径引用，推上去就会显示。
