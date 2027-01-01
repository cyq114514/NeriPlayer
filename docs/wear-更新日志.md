# NeriPlayer-Wear 实验分支更新日志

记录 `experiment/wear-material3` 分支（手表实验客户端 `:wear` 模块）的阶段性变更与验证结论。上游主仓库与本分支互不影响，手机端代码不在此分支修改。

## 2027-01-01：第二阶段收尾与 CI 全绿

### 变更摘要

| 类别 | 内容 | 提交 |
| --- | --- | --- |
| 功能（上一阶段遗留收尾） | 第二阶段：收藏/喜欢、最近播放历史、搜索历史、B站/网易云扫码登录、云端歌单点播、表冠音量页、OLED 深色主题、Wear OS 磁贴（详见提交 33bf947 说明） | `33bf947` |
| 编译修复 | `WearSearchHistoryLogic.decode` 的 `buildList` 显式指定 `String` 类型实参（Kotlin 2.4 推断限制） | `c0dfaa6` |
| Lint 修复 | 磁贴 `FONT_WEIGHT_MEDIUM` 属 `ProtoLayoutExperimental` 实验性 API，在 `NeriWearTileService` 类级别补 `@ProtoLayoutExperimental` 标注 | `8770405` `569c28f` `1982f8a` |
| CI 迁移 | Fork 仓库 `cyq114514/NeriPlayer` 的 GitHub Actions 被平台禁用（dispatch 返回 422「Actions has been disabled」，权限接口仍显示 enabled，API 重新启用无效），改在非 Fork 仓库 `cyq114514/NeriPlayer-Wear` 同步分支并运行 wear-ci | 无代码变更 |
| CI 稳定性 | 模拟器不再模拟"充电中"（充电会触发系统 ChargingActivity 盖住应用导致 UI 等待超时），改为拔电 + 大屏超时 + 每 20s 唤醒；全部模拟器任务追加 `-dns-server 8.8.8.8` 修复 wear 镜像 DNS 解析失败 | `7f5a7fd` `00faef3` `087025b` |
| 冒烟测试健壮性 | 等待上限放宽（节点 150s / 播放器初始化 90s）；点击前把节点中心校正到可视区中央（圆屏边缘/列表端部节点中心出屏会点击落空）；真实播放的结果条目等待改为滚动等待 | `3aa7110` `e938a66` `4dce42e` |

### 验证证据

- CI 全绿运行：<https://github.com/cyq114514/NeriPlayer-Wear/actions/runs/53133336276>
  - `Build Wear APKs, unit tests and lint`：编译 / 单元测试 / Lint 通过，Release APK R8 收缩并用独立实验密钥签名
  - `Phone app regression build`：手机端 `:app:assembleDebug` 回归通过
  - `Emulator smoke` 6 路全过：240 方屏、320/400/454 圆屏、Android 9 小屏、Android 14 方屏
  - `Release APK cold launch smoke`：签名 Release 包可在 Wear OS 模拟器安装并冷启动
  - `Real playback smoke`（非门禁）：`playback playing=true positionMs=533 mediaUrl=https://upos-*.bilivideo.com/...`，真实 B站搜索→点播→播放链路打通
- 产物校验（Release APK，sha256）：`0ec12ce7dee6b62689561e1512e0b6f15e88b1fd7a0766ae43cce8da3209149e`
- 签名指纹（V2 证书 SHA-256）：`ebfc1992d89fb93b8d90699cc025ae2314393c21088b14800c48cbeb710e95df`（CN=NeriPlayer-Wear Experimental，密钥仅存于仓库 Secrets，本地未保留副本）

### 已知限制与未验证项

- 真机（华为 Watch 4 / 一加手表等）尚未安装实测，圆屏裁切、表冠、后台播放需真机复测。
- `Real playback smoke` 依赖 CI 模拟器外网与 B站公开接口，属非门禁任务，存在网络波动导致的偶发失败。
- 网易云扫码登录链路未做真实账号验证（仅 B站链路有真实播放证据）。
- Fork 仓库 `cyq114514/NeriPlayer` 的 Actions 平台禁用未解除，如需恢复需向 GitHub Support 提单。

## 2026-12-19：第一阶段

- 新增独立 `:wear` 应用模块（包名 `moe.ouom.neriplayer.wear`），复用上游播放/音源/歌词/设置模块；首页、搜索（B站/网易云）、播放控制与队列、基础歌词、歌单入口、音质/关于/协议设置。
- 引入 Wear Compose Material 3 1.7.2 + foundation + navigation，支持圆屏/方屏与旋转输入。
- 建立 `wear-ci.yml`：双构建、单测、Lint、6 路模拟器冒烟、真实播放验证（非门禁）、手机端回归。
