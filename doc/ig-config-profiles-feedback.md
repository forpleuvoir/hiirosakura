# 多档案配置通用化反馈（给 IbukiGourd）

> 来自 HiiroSakura（HS）。对象：IbukiGourd 1.2.0 / nebula 0.5.0 的配置多档案实现（`ClientConfigProfiles`、`ClientProfileSelector`、`ConfigManagerWrapper`、`ConfigRowWrapper`）。
> 结论：nebula 0.5.0 的分层底座是通用的，但 IG 上层的「档案策略」目前是全局单例、对所有 `ClientModConfigManager` 强制生效且只覆盖配置树；HS 需要把它做成**使用 IG 的 mod 的可选能力**，并按 mod/scope 隔离。

## 1. 背景与 HS 的需求

HS 也需要多档案配置，但 HS 的配置分两类：

- `HSConfig`（`ClientModConfigManager`）：功能开关、键位、列表/映射等，IG 现有档案机制理论上可直接覆盖。
- HS 自有数据：`TaskManager.Config`（`script_common_lib` + 快捷任务轮盘样式/键位）、任务列表、事件订阅、自定义轮盘菜单、物品预设，均为独立 JSON 持久化，不在任何 `ClientModConfigManager` 树上。

因此我们希望 IG 的档案机制满足：**可选启用、按 scope 隔离、可扩展到非 Config 数据、可观察切换、失败可诊断**。

## 2. 核心诉求（必须）

### 2.1 可选（opt-in），默认保持旧行为

- 使用 IG 的 mod 可以不启用档案：不显示选择器、不创建 `profiles/`、不写 token，配置行为与 1.1.x 的单文件模式一致。
- 启用必须显式：例如给 `ClientModConfigManager` 传 `profileScope`，或显式 `scope.register(manager)`。不能所有 `ClientModConfigManager` 自动进入同一个全局档案。
- IG 自己要用档案时，IG 自己 opt-in 一个 IG scope；HS 用另一个 HS scope，互不连带。若确实需要「多 mod 共享同一套游戏档案」，也应作为显式共享 scope 加入，而不是隐式全局共享。

### 2.2 按 mod / scope 隔离，而不是全局单例

- 一个 scope 拥有独立的 `profileNames`、`selection`、token 文件、档案根目录和参与者集合。
- 只有显式注册进该 scope 的 manager/资源会参与新建、删除、切换；HS 建/切/删档案不得给 IG 自己的配置写文件，反之亦然。
- token 放在各自 scope 目录（如 `config/<scopeId>/selected-profile.txt`）或由 scope 配置，而不是固定 `config/ibukigourd/selected-profile.txt`。
- 档案目录按 scope 约定，如 `config/<scopeId>/profiles/<转义名>/...`；IG 自己的 scope 可保持现有 `config/ibukigourd/profiles/...`。

### 2.3 可扩展到非 ConfigManager 数据

- 提供 participant / 资源参与抽象，让任意数据管理器能加入同一 scope 的档案生命周期：
  - 切出旧档案时保存当前数据；
  - 切入新档案时加载对应数据；
  - 新建（含复制/默认/合并等起始来源）与删除档案时同步处理该资源。
- 这样 HS 可以让任务设置、任务列表、事件订阅、轮盘菜单、物品预设与 `HSConfig` 共用一套档案与切换。
- 如果 IG 只想先做配置树，也应提供通用的切换回调/保存加载钩子，让 HS 能自己在同一切换事务里接入。

### 2.4 完整的公共 API 与切换通知

- `selection` 变更可观察（`StateFlow` / 回调 / 监听器），非 Compose 数据层也能响应切换。
- 切换、新建、删除至少提供可挂起、返回 `Result` 的 API；不要在 UI 线程 `runBlocking`。
- 选择器 UI 组件接收 scope 参数（如 `ConfigProfileSelector(scope, ...)`），`ConfigManagerWrapper` 和重置按钮只在启用档案的 scope 中显示档案相关 UI。
- 启动后才注册的参与者也能套用当前选择；`restore()` 不应只对当时已注册的 manager 生效。

### 2.5 健壮性与可诊断性

- 档案文件加载失败（YAML 损坏等）时：不得把未载入的 source 设为 `writeTarget`，应返回错误并保持切换前状态。
- 切换前旧层保存（`saveDirty`）失败时：必须中止切换或保留脏数据，不得静默丢弃改动；支持回滚。
- `createProfile` / `deleteProfile` / token 写入失败要如实报告；不得吞异常或部分成功仍返回 `true`。
- 档案名校验统一处理：Windows 保留名（`CON`/`NUL`/`COM1` 等）、尾随点/空格、大小写不敏感冲突（Windows）、路径穿越；避免已有 `PvP` 时再建 `pvp` 落到同一目录并覆盖。
- 明确线程/并发约束；选择、切换、保存不要在 Compose 状态上做无同步的跨线程写。

## 3. 当前 1.2.0 实现的问题证据

- **强制生效**：
  - `ClientModConfigManager.kt:36-38` 构造期无条件 `configSourceHost(globalSource)`，每个 `ClientModConfigManager` 都进入全局层/档案模型。
  - `ClientModConfigHandler.kt:51` 启动时无条件 `ClientConfigProfiles.restore()`。
  - `ConfigManagerWrapper.kt:148` 左列无条件渲染 `ConfigProfileSelector`；`ConfigRowWrapper.kt:293-307` 的重置按钮直接读写 `ClientConfigProfiles` 单例。
- **全局单例、跨 mod 共享**：
  - `ClientConfigProfiles.kt:45` 是 `object`；`:55` 单一 `selection`；`:59` 单一 `profileNames`；`:70` token 固定为 `config/ibukigourd/selected-profile.txt`。
  - `:136-146` `refresh()` 取所有 manager 的 `profiles/` 目录并集；`:187-205` `apply()` 遍历 `ClientModConfigHandler.managers` 全部 manager；`:227-247` `createProfile` 给所有 manager 写档案。
  - 当前注册的 manager 只有 IG 的 `IGConfig`（`IbukiGourdClient.kt:65`）与 HS 的 `HSConfig`（`HiiroSakuraClient.kt:40`），所以任一方操作档案都会连带另一方。
- **只覆盖 `ClientModConfigManager`**：
  - `ClientConfigProfiles` 只遍历 `ClientModConfigHandler.managers`；HS 的 `TaskManager.Config` 存在 `data/task_manager.json`（`HiiroSakuraDataManager.kt:27,65-94`、`TaskManager.kt:25-34,91-116`），任务、事件、轮盘、物品预设也都在独立 JSON 中，无法参与档案。
  - `SettingsPage.kt:21-31` 的 `ConfigsWrapper(TaskManager.Config.children)` 没有分层，也没有选择器。
- **无切换通知**：`selection` 只是 Compose `mutableStateOf`（`ClientConfigProfiles.kt:55`），无监听器/Flow/回调。
- **UI 组件与单例耦合**：`ConfigProfileSelector.kt:57-105` 直接调用 `ClientConfigProfiles` 单例，无法复用来驱动 HS 自己的档案集。
- **错误被吞**：
  - `ClientConfigProfiles.kt:189` `manager.saveDirty()` 的失败 Map 被忽略；旧层随后被移除，保存失败可能丢未落盘改动。
  - `:210` `source.load()` 的 `Result` 被忽略。若档案 YAML 损坏，source 的 `document` 为 null 仍被 push 并设为 `writeTarget`；之后任何 `setValue` 在 `requireWritable()` 处抛 `IllegalStateException("writeTarget[profile] is not loaded")`，界面无提示。
  - `:234-241` `createProfile` 对每个 manager 的写入用 `runCatching` 吞异常，只要任一 manager 目录出现就继续，可能部分 manager 没建成；`:257` `deleteProfile` 吞删除失败；`:127-133` `writeToken` 吞写入失败。
- **阻塞调用**：`:189`、`:210` 在调用线程 `runBlocking`；从 HS 的脚本/事件触发切换时会阻塞主线程。
- **名称边界**：`:52,73-83` `escapeName` 不处理 Windows 保留名、尾随点/空格、大小写冲突；`:227-231` 查重仅按字符串精确匹配。
- **生命周期**：`restore()` 只对当时已注册的 manager `apply`；之后注册的新 manager 不会自动挂上当前档案层。

## 4. 建议的 API 形态（示意，命名可调整）

```kotlin
// 一个 scope 对应一个 mod 或一组显式共享的参与者
class ConfigProfileScope(
    val id: String,
    val rootDir: Path,              // 如 config/hiirosakura
    val tokenFile: Path = rootDir.resolve("selected-profile.txt"),
) {
    fun register(manager: ClientModConfigManager)   // 配置树参与者
    fun register(participant: ProfileParticipant)   // 非 Config 数据参与者

    val selection: StateFlow<ProfileSelection>
    val profileNames: StateFlow<List<String>>
    fun onSelectionChanged(listener: (from: ProfileSelection, to: ProfileSelection) -> Unit)

    suspend fun selectGlobal(): Result<Unit>
    suspend fun selectProfile(name: String): Result<Unit>
    suspend fun createProfile(name: String, start: ProfileStart): Result<Unit>
    suspend fun deleteProfile(name: String): Result<Unit>
    fun refresh()
}

// 非 ConfigManager 数据参与档案切换
interface ProfileParticipant {
    val id: String
    /** 切出当前档案前保存当前数据。 */
    suspend fun saveCurrent(): Result<Unit>
    /** 切入目标档案后加载对应数据；Global 表示全局数据。 */
    suspend fun activate(target: ProfileSelection): Result<Unit>
    /** 新建档案时的起始内容（由 start 决定）；空档案可返回成功不做事。 */
    suspend fun create(profile: String, start: ProfileStart): Result<Unit>
    /** 删除档案对应的数据。 */
    suspend fun delete(profile: String): Result<Unit>
}

// 配置管理器：不传 scope 即不启用档案，行为与 1.1.x 相同
abstract class ClientModConfigManager(
    modId: String,
    name: String,
    persistence: context(ModConfigManager)() -> ConfigPersistence = { yaml() },
    val profileScope: ConfigProfileScope? = null,
) : ModConfigManager(modId, name, persistence)

// UI 接受 scope；未启用档案时不显示
@Composable fun ConfigProfileSelector(scope: ConfigProfileScope, modifier: Modifier = Modifier)
@Composable fun ConfigManagerWrapper(manager: ConfigManager, modifier: Modifier = Modifier, profileScope: ConfigProfileScope? = null, ...)
```

补充：`ConfigProfileScope` 需要自己拥有 `ConfigSourceStack` / source 生命周期（或复用 nebula 的 `ConfigSourceHost`），不要把状态放在全局 object 里。IG 自己的 `IGConfig` 可以自己创建一个 `ConfigProfileScope(id = "ibukigourd", ...)`，保持现有 `config/ibukigourd/profiles/...` 路径作为默认即可。

## 5. HS 侧的验收场景

1. HS 启用一个 HS scope（`HSConfig` 加入）；IG 自己的 scope 独立；两边的档案名、当前选择、token、目录互不影响。
2. HS 未启用 scope 时：无选择器、无 `profiles/`、无 token，配置读写与 1.1.x 一致。
3. HS 内新建/切换/删除档案只影响 HS 注册的参与者，不向 `config/ibukigourd` 写任何档案文件。
4. 档案切换时：旧档案先保存、新档案加载成功后才原子切换；任一步失败返回错误、保持切换前状态，不出现不可写的 `writeTarget`。
5. `TaskManager.Config` 与任务/事件/轮盘/物品预设可通过 `ProfileParticipant` 与 `HSConfig` 一起切换；切换通知能驱动非 Compose 数据层重载。
6. 切换/新建/删除均为挂起接口，可在 IO 线程执行；结果用 `Result`/错误信息上报给 UI。
7. 名称校验在 Windows 上不会因大小写、保留名、尾随点/空格导致合并或覆盖已有档案。

## 6. 备注

- nebula 侧现有的 `ConfigSource` / `LocalFileSource` / `InMemorySource` / `ConfigSourceStack` / `ConfigSourceHost` / `ConfigManager`（`resolve`、`materialize`、`promote`、`clearLayer`、`saveDirty`、`origin`、`inherit`、`inheritAll`）本身足够通用，不需要为多档案改语义；需要改的是 IG 上层的策略与 UI 耦合。
- 如果 IG 决定不做通用化，也请明确回复，HS 会自行基于 nebula 实现自己的档案层，避免两边都维护一套相互耦合的全局逻辑。
