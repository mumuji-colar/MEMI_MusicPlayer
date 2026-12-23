# 上游同步台账（MEMI 輕音）

## 基线

- MEMI 初始 fork 基线：NeriPlayer `51f0100c`（2026-11-06，见首个提交）。
- 2026-12-23 完成第一轮“地基模块对齐”的上游快照：`bd65d2f93`（2026-12-16）。
  - 该快照保存在本地 git 的 `upstream/master`，可直接 `git show upstream/master:<path>` 查看原文件。
  - 上游后续（12 月下旬）的 PR 尚未全部合入，需要按补丁继续移植。

## 已对齐模块

### 设置通用层

- `app/src/main/java/.../ui/screen/tab/settings/page/SettingsSearchIndexAliases.kt`
  - 从 `SettingsSearchIndex.kt` 拆出搜索别名与分词扩展，结构对齐上游；
  - 页面枚举和别名表保留 MEMI 自己的聚合页面（GeneralHub / PlaybackHub / ...）与自定义别名。

### 本地媒体写入/扫描栈（对齐 `bd65d2f93`）

- `modules/local/src/main/java/.../data/local/media/**`：55 个文件，按上游快照完整替换（包名 `moe.ouom.neriplayer` → `com.mmc.merimusicplayer`）。
  - 新增 document / inspection / sidecar / tags 等拆分后的组件（`SidecarWriter`、`EditableMetadataWriter`、`LocalMediaCompanionTransaction`、`ResolvedLocalMediaSource` 等）；
  - 已移除 MEMI 旧的大文件 partial 实现（`LocalMediaSupportSaf.kt`、`LocalMediaSupportLyrics.kt`、`LocalMediaSupportMetadata.kt` 等）。
- 调用点适配：
  - `modules/model/.../SongItem.kt`：补充 `youtubeContentLabel` 字段及 `YouTubeContentLabel` 枚举（上游快照同步）。
  - `modules/local/.../audioimport/LocalAudioImportId3Metadata.kt`、`LocalAudioImportModels.kt`：改用新的 `media.tags.*` 与 `sidecar.findNearbyLyricFilesImpl`。
  - `modules/local/.../storage/host/LocalImportCacheAndroid.kt`：封面缓存锁改用 `LocalMediaSupport.embeddedCoverFileAccessMonitor()`。
  - `modules/download/.../metadata/DownloadedAudioTagWriter.kt`：改用 `media.tags.EmbeddedMetadataPropertyPlan` 与 `media.tags.normalizeWritableComments`。
- 测试：`modules/local/src/test/java/.../data/local/media/**` 同步上游快照（121 个测试文件）。

## 已知测试注意事项

- 媒体测试在 Windows 上有一批平台相关失败（`View 'unix' not available`、符号链接、POSIX 权限、`file://` URI 反斜杠格式等），并非业务断言失败；在 Linux/macOS/CI 上应以全通过为准。
- `LocalMediaTargetedRecoveryTest` 的并发取消用例在 Windows 的 `runBlocking` 单线程调度下会自锁，测试类暂时标记了 `@org.junit.Ignore`；同步上游后续测试结构调整时应重新评估。
- `LocalAudioImportOriginalMetadataTest` 中依赖旧内部 mock 的 `detailed import does not promote metadata display fallback into original lyrics` 一条随旧实现移除（本地 audioimport 仍是旧结构，尚未对齐上游新 audioimport）。

## 尚未对齐（后续目标）

1. `modules/playback/runtime/.../persistence/metadata/**`：上游已拆为 `LocalSongAssetWriter` / `SongCustomMetadata` / `SongLyricPersistence` / `SongMetadataPublication` 等；本地仍由 `PlayerManagerPersistenceExtensions` 等单体文件承担。后续可把 #1069 的写权限/提交完成度修复按本地结构适配；若要对齐新结构，需连带迁移 `PlayerManager` 的元数据端口。
2. `modules/download/runtime`：下载存储/迁移栈（165 个上游文件本地缺失），如要做下载相关功能再对齐。
3. 设置页面 UI：MEMI 保留自己的 11 个一级入口聚合与 Mochi 视觉，不跟随上游页面拆分；只同步通用设置注册/搜索/图标层。

## 已移植的上游修复

- **#1069（本地编辑写权限与保留已保存修改）**：2026-12-23 移植。
  - 媒体写入栈：`LocalMediaSupport`、`SidecarWriter`、`EditableMetadataWriter`、`LocalMediaCompanionTransaction`、`ResolvedLocalMediaSource`、`SharedAudioPathWriteTarget`、`DocumentTree`、`LocalFileMetadata`、`QueriedContentInfo` 及对应测试按上游补丁更新。
  - 写权限与 UI：`LocalMediaWriteAccess.planSidecars`、`LocalCurationWriteAccess` 单曲授权校验、`NowPlayingSongEditOwner`/`EditSongInfoSheet`/`NowPlayingViewModel` 的填词与保存前授权、保存忙碌态、非阻塞失败提示。
  - 本地旧播放持久化层：`PlayerManagerPersistenceExtensions`/`PlayerManagerManualMetadataApply` 对单曲编辑接受 `SIDECAR_ONLY`（仍提示），本地歌词目录同步在 `NonCancellable` 内完成，不再依赖可能已结束的播放 `ioScope`；`resolveLocalSidecarWriteSong` 对齐可写侧文件与文件名回退。
  - 未移植：`LocalMediaWriteAccessPlanTest` 的新增用例（本地测试版本较旧、上下文冲突）及依赖上游新 `PlayerManager.localAssets` 架构的回归测试；本地旧 `PlayerManagerLocalMetadataEditRegressionTest` 中通过 `LocalMediaSupportFacadeInspectKt` 静态 mock 的用例在 Plan B 后仍按旧内部类名编写，需后续单独更新。

- **#1070（保留内嵌译文）**：2026-12-23 移植。
  - `NowPlayingLyricsLoadPolicy` 统一 `resolveNowPlayingLyricText`；`FastStage` / `Resolution` 共用同一规则；本地导入的空译文基线仅在没有独立译文和译文 sidecar 时忽略，显式清空与独立译文仍优先；补了本地双语歌词单测。

- **#1041（同步归档 V5 与大备份恢复）**：2026-12-23 移植。
  - 应用 V5 archive（baseline+patch、共享歌词池、legacy 账本压缩与容量上限、V4→V5 迁移确认、GitHub/WebDAV 接缝、大备份流式恢复与共享文本池）等 100+ 文件；手工合并 `SyncArchiveRepository`、`SyncProtocolUpgradeRepository`、`GitHubSyncBackend`、`WebDavSyncBackend`、`WebDavApiClient`、`BackupManager`/`BackupJsonReader`、`LocalPlaylistRoomStore` 等冲突文件。
  - 保留 MEMI 既有的远端文件名前缀 `memiplayer-sync-*`（与本地已有远端归档兼容）；桌面互操作测试 fixture 在测试内映射前缀。
  - 未移植与 #1041 无关的上游新功能（如 dislike 同步、`hourlyTotals` 统计、上传快照日志、playlist checkpoint 等）。
    - 测试环境说明：Windows 上 sync 测试仍有 `PlaybackDatasetLease` 强制文件锁（44 条左右）、目录 fsync/rename/DataStore rename 等平台性失败；在 Android/Linux 环境应作为 CI 验证目标。

  - **#1068（切歌/返回过渡性能优化，第一批+第二批）**：2026-12-24 按本地结构适配，未整体套用（上游补丁 92 个文本文件中 22 个已有文件冲突、17 个缺失）。
    - 过渡启动：`NowPlayingContainerMorph` 打开等待 2→1 帧；`HostPredictiveBackTransition` 支持 `readTargetState` 快照读取；`NowPlayingScreen` 新增 `readLyricsScreenState` 并在独立歌词页布局由 `MemiApp` 传入 `{ showNowPlayingLyrics }`，状态提交即启动转场。
    - 主题/高亮色：`MemiTheme` 从每色 `animateColorAsState` 改为单 `AnimationState` + 整 `ColorScheme` lerp（保留 420ms 与 Clean/Mochi 配色逻辑）；`NowPlayingActiveHighlightColor` 返回 `State<Color>`，在控件内延迟读取。
    - 歌词数据：新增 `parsePlaybackLyricTimeline`（WeakReference 容量 3 缓存）并在 Fast/Background/PlayerLyricsProvider 接入；YRC 改预编译 `Pattern` 流式解析（同时保留括号与空音节）；`BilingualLyricDisplay` 改码点扫描；`LyricTimelinePolicy`/`LyricTranslationMatcher`、`NowPlayingLyricsLoadOwner`、`AdvancedLyricsView` 初始行对齐与音译按需解析等随补丁同步。
    - 封面飞行层：`NowPlayingLyricsCoverFlightLayer` 按目标大封面测量一次、每帧仅 `placeWithLayer` 缩放/平移，圆角裁切按实际像素路径；缺图占位符底色随飞行缩放、音符保持端点尺寸。
    - 共享播放状态：新增 `NowPlayingSharedPlayback`/`LocalNowPlayingSharedPlayback`，`NowPlayingScreen` 外层统一收集 currentSong/isPlaying/controlPlaying/routeMuted/usbPreparing/playbackSound/queue/queueDisplayRevision/marquee/controlLayout，`LyricsScreen`、`NowPlayingPortraitSplit`、`NowPlayingSecondaryActions` 复用并保留无 provider 回退。
    - 未做（留待第三批）：`WindowRefreshRateController` 与 `MainActivity` 刷新率整合、`PlaybackLyricOverrideProjection` 的后台投影/版本校验（本地调用点不在每次切歌热路径）、整体 NowPlaying/MemiApp 重排。
    - 说明：本机无 ADB 设备，未实机测帧时间；仅仪器测试的 `NowPlayingActiveHighlightColorTest` 已适配 State 返回值，`compileDebugAndroidTestKotlin` 仍受本地基线中与本 PR 无关的旧测试引用错误影响（`PreviewThemePromptRepository`、`documentChildrenCache` 等）。
  
  ## 同步方法

1. 确认目标上游提交（建议选 release 或 `upstream/master` 的快照），记录到本文件。
2. 先同步低耦合的模块文件：按路径映射复制后统一替换包名 `moe.ouom.neriplayer` → `com.mmc.merimusicplayer`。
3. 编译 `:local:compileDebugKotlin` / `:app:compileDebugKotlin`，逐个适配本地调用点和模型差异。
4. 同步该模块测试并运行；记录 Windows 与 Linux 环境差异。
5. 只移植高价值的上游 PR；每次移植在 commit message 写清上游 PR 编号和基线 hash。
