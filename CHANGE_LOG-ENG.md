> Entries for v4.0.0+alpha and earlier are maintained in Chinese only; see `CHANGE_LOG.md`.

v4.3.1+alpha
  - Requires `IbukiGourd` `1.2.1`
  - **[Utility]** Added in-world measurement tools: the wheel binds a tool to the held item for distance / angle / circle / ellipse / sphere / area-volume modes; right-click anchors points, with through-wall lines and labels, HUD readouts and notices; modifier combinations clear anchors, adjust shape radius with the wheel and switch the ellipse semi-axis with middle click; added a Utility Tools config group
  - **[Gameplay]** Placement form locking now supports pre-selecting adjustable properties (repeater delay, comparator mode, noteblock note, door / trapdoor / fence gate open, daylight detector inverted) and advances the placed block by simulated use interactions until it matches; when no block is targeted it enumerates the block's own forms and shows a temporary preview along the view
  - **[UI]** Keybind rows in the task editor and custom radial menu settings use IbukiGourd 1.2.1 `KeybindSetGroup`; removed redundant theme wrappers
  - **[Rendering]** Fixed the local player not rendering while the camera switcher is active by adding `LevelExtractorMixin`
  - **[Script]** Script inputs in the task editor, event subscriber editor and script matchers now render JEXL syntax highlighting; restored highlighting in config / format / matcher editors and highlighted script previews in task rows and matcher tooltips
  - **[Script]** Duration parameters in `InputSimulator` and `CommonApi` now use `kotlin.time.Duration`; added `ScriptCommonApi` as the JEXL `common` namespace so scripts keep passing client tick counts numerically. `delayLaunch`, `scheduleStartTick` and `scheduleEndTick` now accept `Duration` (1 tick = 50 ms)
  - **[Script]** Configuration script and profile-data exceptions, error messages and console logs are now English-only (for example `Config value type mismatch: expected ..., got ...`); `common:setConfig` value validation, profile targeting and task-setting paths are unchanged
  - **[Docs]** Updated scripting documentation (multi-profile reads/writes, read-only view, value coercion, cross-profile example, Duration vs tick semantics) and feature docs for multi-profile data paths and dependency versions; AGENTS now requires English-only production logs and error messages

v4.3.0+alpha
  - Requires `IbukiGourd` `1.2.0`
  - **[Config]** Added multi-profile configuration: the config page now has a Global / Custom switch in the lower-left of the sidebar. Custom profiles only store overridden entries and inherit the rest from Global; profiles can be created from defaults, Global or another profile, and deleted. Holding the restore-to-global key (Shift by default) while clicking reset removes the entry from the current profile
  - **[Config]** Task data (including task settings), event subscriptions and custom radial menus now share the same profiles: when creating a profile each data type independently chooses between copying (from Global or another profile) and empty; each profile keeps an independent full snapshot at runtime without inheriting from Global, and read failures show an error and fall back to empty data. The item editor is not part of profiles yet
  - **[Script]** Config read/write scripts now support profiles: `getConfig(key, profile)` / `setConfig(key, value, profile)` read or write Global or a named custom profile (omitting the profile keeps operating on the current profile), with `getCurrentProfile()` / `getProfiles()` added; task setting paths (`hiirosakura.data.task_manager.*`) are also readable and writable from scripts, and writing a non-active profile persists immediately to its config layer or task snapshot. Written values are type-checked against the config entry and mismatches fail with an error instead of being stored

v4.2.0+alpha
  - Requires `IbukiGourd` `1.1.1-alpha`
  - **[Gameplay]** Added placement form locking: the direction and form of a placement is pinned before placing, covering facing, slab half, axis, 16-way rotation and every other state. Locks are either temporary (cleared when the held block changes) or global (remembered per block), and both lock buttons plus the menu key are configurable; up to 8 candidates use a radial menu and more use a slider, with icons rendering the block from the player's current viewpoint. The target form is also previewed in the world with an outline and configurable opacity, hidden when the placement is not possible
  - **[UI]** Blocks with no matching item (water, lava, piston head, ...) are now rendered from the block model in the item / block browser instead of an empty placeholder
  - Fixed emoji in chat bubbles being pushed to the start of the line and overlapping the line above: line wrapping now uses the code-point-safe API, so surrogate pairs no longer split across lines
  - **[Build]** `compose-minecraft` is now provided transitively by `IbukiGourd` and is no longer declared here

v4.1.1+alpha
  - Fixed chat filtering and the message-receive event not applying to server system messages: the mixin now hooks the entry point that writes into the chat queue, so both player and system messages are handled

v4.1.0+alpha
  - Updated to `Minecraft` `26.3` (Fabric API `0.165.0+26.3` / Loader `0.20.1` / Loom `1.19.3` / Fabric Kotlin `1.14.2+kotlin.2.4.21`; NeoForge `26.3.0.99` / moddev `2.0.148` / neoForm `26.3-1` / Kotlin for Forge `6.4.0`; ModMenu `21.0.0`)
  - Toolchain updated to `Kotlin` `2.4.21` / `Gradle` `9.8.2`; `Mixin` `0.8.7` + MixinExtras `0.5.5`
  - Requires `IbukiGourd` `1.1.0-alpha` (coordinates `-26.3`); the UI requires `compose-minecraft` `0.2.0`
  - **[Rendering]** Custom render pipelines follow 26.3 to `renderpearl`: `RenderPipeline` / `BlendFunction` / `ColorTargetState` / `DepthStencilState` / `PrimitiveTopology` now live in `com.mojang.renderpearl.api.pipeline` and `FilterMode` in `com.mojang.renderpearl.api.textures`; pipelines bind the projection and dynamic-transform bind groups
  - **[Rendering]** Overhead text in the world (dropped item names, chat bubbles, TNT and creeper fuse progress) uses the new pose rotation API; facing and tilt are unchanged
  - **[Input]** Input simulation uses the vanilla key action constants; unrecognised mouse buttons are no longer dispatched
  - **[Item editor]** The `map_color` component was removed in 26.3, so its editor row is gone; `swing_animation` is split into `attack_animation` and `interact_animation` rows
  - **[Script]** `isShovel` / `isHoe` / `isAxe` now resolve through item tags
  - **[Gameplay]** Disabling the firework interaction while gliding now uses the new swing and item-use animation APIs
  - **[Breaking]** Dependency coordinates follow the Minecraft version: `moe.forpleuvoir:ibukigourd-<platform>-26.3` / `compose_minecraft-<platform>-26.3`
