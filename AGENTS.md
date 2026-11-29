# MzDKPlayer 项目指引

## Google 官方 Android 技能

本项目的 Codex 对话可以使用 Android Studio 安装在 `~/.android-studio/skills/` 下的技能。用 `rg --files --hidden ~/.android-studio/skills -g 'SKILL.md'` 查询本机目录。遇到相关任务时，按各技能的 `name` 和 `description` 选择，先读取该目录下的 `SKILL.md`，再按需读取其中引用的资料。用户点名技能时，直接查找对应的技能目录。

| 任务 | 技能目录 |
| --- | --- |
| 部署 APK、操作模拟器、检查界面和执行 Journey 验证 | `android-cli/` |
| 建立或调整 Android 测试体系 | `testing-setup/` |
| 将 Leanback 界面迁移到 Compose for TV | `leanback-to-compose-tv-migration/` |
| 排查 Jetpack Compose 性能问题 | `jetpack-compose-performance/` |

部署时按目标设备选用 `tv` 或 `phone` 构建变体。已有可用的模拟器时优先复用。`android` CLI 不可用时，可用 Android SDK 中的 `platform-tools/adb` 完成安装、界面检查和日志采集。
