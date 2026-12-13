# 音影寻光 · 视觉风格（双主题：Night/Beacon + 浅色薄荷）

目标：一套语义色板支撑浅色/深色双主题，默认跟随系统；高对比、可朗读的无障碍界面。一切颜色以 `ui/theme/Color.kt` 的 `App*` 语义 token 为准，**禁止硬编码色值**。相机取景器浮层用 `Cam*` token，刻意不随主题翻转。

## 主题模式

`ThemeMode`：`SYSTEM`（跟随系统，默认）/ `LIGHT` / `DARK`，设置页「外观」可切，持久化在 `AppSettings.themeMode`。`ClientTheme` 读取模式解析出深浅后派生色板写入 `AppThemeState.palette`，语义 token 为状态支撑的顶层 getter，组合/绘制任意上下文均可读取。

## 语义色板

| Token | 深色（Night/Beacon） | 浅色（薄荷奶白） | 用途 |
|---|---|---|---|
| `AppBg` | `#101C23` | `#F1F6F4` | 页面背景 |
| `AppSurface` | `#20323B` | `#FFFFFF` | 卡片、浮层 |
| `AppSurfacePressed` | `#2A3F4A` | `#E3EEEA` | 按压态、禁用底 |
| `AppText` | `#FFFFFF` | `#16302B` | 文本主色 |
| `AppTextMuted` | `#BDCDD1` | `#55706A` | 文本次色 |
| `AppAccent` | `#7DDBC0` | `#12715C` | 描边/进度/光标/开关轨道；强按钮填充 |
| `AppOnAccent` | `#101C23` | `#FFFFFF` | AppAccent 填充上的文字 |
| `AppSoftFill` | `#A7F0D5` | `#D3EEE3` | 用户气泡、主 CTA、选中芯片 |
| `AppOnSoft` | `#101C23` | `#142926` | AppSoftFill 上的文字（两主题均深墨） |
| `AppAccentText` | `#A7F0D5` | `#12715C` | 强调文字/链接/价格 |
| `AppOutline` | `#35505C` | `#B7CCC5` | 描边、分隔 |

**双角色规则**：`AppBg` 只做背景，反色文字一律 `AppOnSoft` / `AppOnAccent`；`AppAccentText` 只做文字，填充一律 `AppSoftFill`。改色时成对检查对比度 ≥ 4.5:1（WCAG AA）。

## 相机浮层（主题无关）

导盲页取景器上方元素始终深蒙版浅字（`Cam.scrim` / `Cam.text` / `Cam.accent` / `Cam.pillBg`），保证任意画面上可读，浅色主题下不翻转。相机浮层之外的界面一律走 `App*` token。

## 版面与组件

- **图标**：统一使用 `ui/theme/Icons.kt` 的 `AppIcons` 线性图标（24dp 网格、圆头描边，tint 决定颜色），禁止混用 emoji 或裸文字当按钮标识。
- 首页是对话流：顶部品牌与「开始导航 / 商城 / 设置」入口，中部消息列表（用户消息 `AppSoftFill` 气泡 + `AppOnSoft`），底部输入卡 +「拍照识物」。
- 卡片圆角 20~24dp，按钮 14~18dp，气泡 16dp；设置页分组卡片带 3dp 轻投影。
- 登录/注册/设置头部用 `AppBg → AppBg 95%` 竖向渐变；品牌灯标为 `AppAccentText` 同心圆。
- 插画用矢量 drawable（如 `guide_coast.xml`）；位图放 `drawable-nodpi/`，压暗色蒙版保文字可读。
- 默认 M3 控件（按钮/对话框/滑杆）由 `ClientTheme` 映射色板，深色默认主色保持 `#176554` 既有观感。

## 可访问性与性能

- 文本与背景对比度 ≥ 4.5:1；状态栏图标浅色主题用深色图标（`MainActivity` 按主题+路由切换，导盲页固定深色图标）。
- 文本随系统缩放不裁剪；避免 UI 主线程解码超大图。

## 动效与语音反馈

- 动效 120~220ms 低强度，禁强烈闪烁。
- 语音复用 `TtsAlertManager` 三级优先：导盲避障最高、识景与助手回复次之、主动提醒 `speakLowPriority` 排队。

## 验收要点

- 设置页切「浅色 / 深色 / 跟随系统」全界面即时翻转，重启后保持。
- 浅色下价格/链接（`AppAccentText`）与气泡/按钮（`AppSoftFill` + `AppOnSoft`）对比达标。
- 导盲页取景器浮层两种主题下观感一致（不翻转）。
- 新组件引用 `Color.kt` 现有 token，无硬编码色值、无已废弃的 Night/Beacon/Neumorphism 旧名。

-- 最后更新: 2026-12-02
