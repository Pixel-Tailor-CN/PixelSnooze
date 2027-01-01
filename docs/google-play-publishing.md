# Google Play 自动发布说明

## 触发与构建

### 1. 内部测试发布

[内部测试发布工作流](../.github/workflows/google-play-internal.yml)支持两种触发方式：

1. 监听 `main` 主分支的 push，仅当本次推送最后一个提交的信息包含 `ci`（不区分大小写、按子串匹配）时运行。例如 `ci: 发布内部测试版本` 或 `fix: 修复自动更新调度 [ci]`。
2. 通过 GitHub Actions 手动 `workflow_dispatch` 触发（默认不设置 `changesNotSentForReview`，必要时可勾选 `changes_not_sent_for_review`）。

一次 push 包含多个提交时，仅检查最后一个提交；不会逐个提交构建。其他分支推送、删除分支、推送标签不会触发此流程。不带 `ci` 的推送会跳过此工作流的发布任务。GitHub 自带的 `[skip ci]` 等跳过指令仍然生效。

流程会先将最新 `json/holiday.json` 同步到 `app/src/main/assets/holiday.json`，保留完整 Git 历史与 Release 签名配置，执行 `:app:bundleRelease`，通过 `r0adkll/upload-google-play` 将签名 AAB 发布到 `internal` 渠道（`status: completed`）。此工作流不提取 APK，不创建 GitHub Release。

Play Console 内部测试发布名称采用 `版本号 (versionCode) · CI 年-月-日 时:分:秒`，例如 `1.1.4 (120) · CI 2027-01-01 14:00:00`。版本号读取 `gradle/libs.versions.toml`，`versionCode` 使用 Git 提交数，时间记录本次 CI 开始构建前的北京时间（UTC+8）。

主分支发布任务共用 `google-play-internal` 并发组，不取消正在执行的发布，并使用 `queue: max` 避免同时提交 Google Play 编辑事务。

### 2. 正式版发布

[标签 Release 工作流](../.github/workflows/release.yml)监听 `v*` 标签推送：

1. `build-and-release` 任务同步最新 `json/holiday.json`、构建签名 AAB、通过 `bundletool` 提取通用 APK，并基于 `CHANGELOG.md` 创建 GitHub Release。
2. `submit-to-google-play` 任务依赖 `build-and-release` 完成后执行：直接从该 GitHub Release 下载已签名 AAB 与更新日志，按 `zh-CN` / `en-US`（可选，以 `【Added】`/`【Fixed】`/`【Improved】` 分段）生成 `whatsnew` 目录并校验每语言不超过 Google Play 500 字符上限，随后提交到 Google Play `production` 正式轨道并自动送审（`status: completed`、`changesNotSentForReview: 'false'`）。
3. 若提交 Play 阶段因临时问题失败，可直接重跑 `submit-to-google-play` 任务，无需重新构建与重发 GitHub Release。

## 一次性配置

### 1. Google Cloud 项目和 API

1. 打开 [Google Cloud Console](https://console.cloud.google.com/)，选择已有项目或新建项目。
2. 启用 [Google Play Android Developer API](https://console.cloud.google.com/apis/library/androidpublisher.googleapis.com)。
3. 在「IAM 和管理 → 服务账号」中创建发布专用服务账号（例如 `pixelsnooze-github-publisher`），记录其邮箱。

### 2. Play Console 授权

1. 打开 [Play Console](https://play.google.com/console/) → 用户和权限 → 邀请新用户，填入服务账号邮箱。
2. 仅添加 Pixel Snooze（`vip.mystery0.pixel.snooze`）的应用权限，授予：
   - 查看应用信息（只读）
   - 向测试轨道发布应用
   - 向生产环境发布、排除设备以及使用 Play 应用签名（用于 `release.yml` 自动发布正式版）
3. 核对「应用完整性」中的上传证书与 CI 使用的 keystore 一致。

### 3. GitHub Secrets

在仓库 `Settings → Secrets and variables → Actions` 配置以下 Secrets：

| Secret | 内容 |
| --- | --- |
| `GOOGLE_PLAY_SERVICE_ACCOUNT_JSON` | 服务账号 JSON 密钥文件完整原文（不做 Base64 编码） |
| `SIGN_KEY_STORE_BASE64` | Release 签名 keystore 的 Base64 内容 |
| `SIGN_KEY_STORE_PASSWORD` | keystore 密码 |
| `SIGN_KEY_ALIAS` | 密钥别名 |
| `SIGN_KEY_PASSWORD` | 密钥密码 |

## 维护与常见问题

- **`versionCode` 递增要求**：`versionCode` 由 `git rev-list HEAD --count` 生成。请保持主分支提交历史持续前进，避免对同一提交重复上传导致版本号冲突。
- **`changesNotSentForReview` 说明**：内部测试默认不显式传 `changesNotSentForReview`；若 Play Console 因存在待处理审核驳回等状态拒绝自动送审，可通过 `workflow_dispatch` 勾选 `changes_not_sent_for_review` 重试。
- **更新日志限制**：`CHANGELOG.md` 需以 `【新增】`、`【修复】` 或 `【优化】` 开头，每种语言正文不超过 500 字符，否则正式版发布会在上传前主动报错拦截。
