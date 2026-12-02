# 音影寻光 · 视觉风格（Night / Beacon）

目标：暗色基底 + 灯标青绿强调，构建高对比、可朗读的无障碍界面；导盲页保留浅色 Neumorphism 浮层，避免 UI 与相机预览混淆。一切颜色以 `ui/theme/Color.kt` 的 token 为准，禁止在界面里硬编码色值。

## 双色板

### Night / Beacon（主风格：登录、首页、商城、设置）

| 用途 | Token | 色值 |
|---|---|---|
| 页面背景 | `NightBackground` | `#101C23` |
| 卡片/浮层 | `NightSurface` | `#20323B` |
| 强调（按钮、进度、开关） | `BeaconAccent` | `#7DDBC0` |
| 高光（用户气泡、主 CTA） | `BeaconLight` | `#A7F0D5` |
| 文本主色 | `NightText` | `#FFFFFF` |
| 文本次色 | `NightMuted` | `#BDCDD1` |

### Neumorphism 薄荷（导盲页专用）

| 用途 | Token | 色值 |
|---|---|---|
| 页面背景 | `NeumorphismBackground` | `#F2F7F6` |
| 表面 / 按压 | `NeumorphismSurface` / `NeumorphismSurfacePressed` | `#FFFFFF` / `#DAEAE5` |
| 主色 / 柔和 | `NeumorphismPrimary` / `NeumorphismPrimarySoft` | `#176554` / `#D3EEE3` |
| 文本主色 / 次色 | `NeumorphismTextPrimary` / `NeumorphismTextSecondary` | `#182D2B` / `#435F57` |
| 描边 | `NeumorphismOutline` | `#A0B8B0` |

规则：同一界面不混用两套色板。旧 DarkGold 色板已删除，新代码不得引用。

## 版面与组件

- 首页是对话流：顶部品牌与「开始导航 / 商城 / 设置」入口，中部消息列表（用户消息 `BeaconLight` 气泡右对齐、圆角 16dp），底部输入框 +「拍照识物」。
- 导盲页：相机预览铺满，浅色 Neumorphism 浮层承载状态与「识别眼前」按钮；预览区双击触发识景。
- 设置：深色渐变头部，分组卡片 `NightSurface` + `BeaconAccent` 描边（约 70% 透明）与开关（`BeaconLight` 拇指 / `BeaconAccent` 轨道）。
- 登录：`NightBackground` + Canvas 灯标同心圆（`BeaconLight` 描边），主按钮 `BeaconAccent` 底 `NightBackground` 字，次按钮 `BeaconLight` 底。
- 插画用矢量 drawable（如 `guide_coast.xml`）；位图放 `drawable-nodpi/` 并加暗色蒙版保证文字可读（蒙版黑色 40%~65%）。

## 可访问性与性能

- 文本与背景对比度 ≥ 4.5:1（WCAG AA）；图片背景衬暗色蒙版。
- 状态栏图标：仅导盲页 `isAppearanceLightStatusBars = true`，其余深色页面用浅色图标（`MainActivity` 按路由切换）。
- 文本可随系统缩放不裁剪；避免在 UI 主线程解码超大图。

## 动效与语音反馈

- 动效 120~220ms，低强度（按钮悬浮、微光移动），禁强烈闪烁。
- 语音复用 `TtsAlertManager` 三级优先：导盲避障最高（随时可打断）、识景与助手回复次之、主动提醒 `speakLowPriority` 排队。

## 验收要点

- 深色页面强调色是否统一走 `Beacon*` token 且对比达标？
- 导盲页浮层是否不遮挡预览、不与 Night 色板混用？
- 新组件是否引用 `Color.kt` 现有 token，而非硬编码或复活 DarkGold？

-- 最后更新: 2026-12-02
