v4.3.1+alpha
  - **【脚本】**`InputSimulator` 与 `CommonApi` 的时长参数改用 `kotlin.time.Duration`；新增 `ScriptCommonApi` 作为 JEXL 命名空间 `common`，保留脚本按客户端 tick 计数传参的写法。`delayLaunch`、`scheduleStartTick`、`scheduleEndTick` 改为接收 `Duration`（1 tick = 50 ms）
  - **【脚本】**配置读写脚本与档案数据的异常、错误消息及控制台日志统一为英文（例如 `Config value type mismatch: expected ..., got ...`）；`common:setConfig` 值类型校验、档案选择与任务设置路径支持保持不变
  - **【文档】**更新脚本文档（多档案读写、只读视图、值类型转换、跨档案示例、Duration 与 tick 语义）以及功能文档中的多档案数据路径与依赖版本说明；AGENTS 增加生产日志与错误消息禁用中文的规范

v4.3.0+alpha
  - 依赖`IbukiGourd` `1.2.0`
  - **【配置】**新增多档案配置：配置页左下可切换「全局 / 自定义」；自定义档案仅保存覆盖项、其余继承全局，支持从默认值 / 全局 / 其他档案新建与删除，按住恢复全局键（默认 Shift）点重置可把当前项摘除回全局
  - **【配置】**任务（含任务设置）、事件订阅与自定义轮盘接入同一套配置档案：新建档案时每类数据独立选择复制（全局或其他档案）或空；运行期各档案保存完整独立快照，不继承全局，读取失败会提示并按空数据处理；物品编辑器暂不参与档案
  - **【脚本】**配置读写脚本支持多档案：`getConfig(key, profile)` / `setConfig(key, value, profile)` 可读取或修改全局与指定自定义档案（省略档案时保持操作当前档案），新增 `getCurrentProfile()` / `getProfiles()`；任务设置路径（`hiirosakura.data.task_manager.*`）也可通过脚本读写，修改非当前档案时立即写入其配置层或任务快照；写入前校验配置值类型，类型不符会提示失败且不写入

v4.2.0+alpha
  - 依赖`IbukiGourd` `1.1.1-alpha`
  - **【玩法】**新增放置形态锁定：手持方块时先固定放置方向与形态再放置，覆盖朝向、半砖、轴向、16 向旋转等全部状态；锁定分临时与全局，临时锁定在切换手持方块时清空、全局锁定按方块记忆，两个锁定按键与打开菜单的快捷键均可在设置中修改；候选不超过 8 个用轮盘、超过用进度条选择，图标按玩家当前视角渲染对应方块；世界内渲染目标形态的预览与轮廓，透明度可调，无法放置时不显示
  - **【界面】**物品 / 方块浏览器里没有对应物品的方块（水、岩浆、活塞头等）改按方块模型渲染，不再显示空占位
  - 修复聊天气泡中 emoji 被挤到行首并与上一行文字重叠：折行改用码位安全接口，代理对不再跨行拆分
  - **【构建】**`compose-minecraft` 改由`IbukiGourd`传递提供，本项目不再单独声明其版本

v4.1.1+alpha
  - 修复聊天过滤与消息接收事件对服务端系统消息不生效：注入点改为 ChatComponent 写入聊天队列的入口，玩家消息与系统消息都会经过处理

v4.1.0+alpha
  - `Minecraft`版本更新至`26.3`（Fabric API `0.165.0+26.3` / Loader `0.20.1` / Loom `1.19.3` / Fabric Kotlin `1.14.2+kotlin.2.4.21`；NeoForge `26.3.0.99` / moddev `2.0.148` / neoForm `26.3-1` / Kotlin for Forge `6.4.0`；ModMenu `21.0.0`）
  - 工具链更新至`Kotlin` `2.4.21` / `Gradle` `9.8.2`；`Mixin` `0.8.7` + MixinExtras `0.5.5`
  - 依赖`IbukiGourd` `1.1.0-alpha`（坐标 `-26.3`），UI 依赖`compose-minecraft` `0.2.0`
  - **【渲染】**自定义渲染管线随 26.3 迁到`renderpearl`：`RenderPipeline` / `BlendFunction` / `ColorTargetState` / `DepthStencilState` / `PrimitiveTopology` 改在`com.mojang.renderpearl.api.pipeline`，`FilterMode` 改在`com.mojang.renderpearl.api.textures`；管线改挂投影矩阵 + 动态变换矩阵两个绑定组
  - **【渲染】**生成世界中的头顶文字（掉落物名称、聊天气泡、TNT 与苦力怕引信进度）改用新的姿势旋转接口，朝向与倾斜效果不变
  - **【输入】**输入模拟改用原版的按键动作常量；无法识别的鼠标键码不再发包
  - **【物品编辑器】**`map_color` 组件在 26.3 已移除，对应编辑行删除；`swing_animation` 拆成`attack_animation`与`interact_animation`两行
  - **【脚本】**`isShovel` / `isHoe` / `isAxe` 改按物品标签判定
  - **【玩法】**滑翔中禁用烟花交互改用新的挥手与物品使用动画接口
  - **【破坏性变更】**依赖坐标随 MC 版本变为`moe.forpleuvoir:ibukigourd-<platform>-26.3` / `compose_minecraft-<platform>-26.3`

v4.0.0+alpha
  - `Minecraft`版本更新至`26.2`（Fabric API `0.157.0+26.2` / Loader `0.19.3` / Loom `1.17.19`；NeoForge `26.2.0.59` / moddev `2.0.143`；ModMenu `20.0.1`）
  - 依赖`IbukiGourd` `1.0.0-alpha`，UI 全面改用其组件库与屏幕 / 面板 / 浮层骨架；渲染改用自研`compose-minecraft` `0.1.0`
  - 界面适配新骨架，包括：
    - 物品编辑器（组件编辑浮层、HolderSet 编辑浮层、取色器弹窗、物品列表页）
    - 任务管理器与事件订阅页
    - 自定义轮盘菜单页与快捷任务执行界面
    - 连锁开门、自动补种、方块→物品映射等配置浮层改为卡片式
    - 聊天过滤、聊天注入、服务器配置、音效列表与匹配器映射改用列表 / 映射骨架
  - 物品编辑器：组件编辑器统一「类型标签 + 控件」排版，新增展示字段与开关控件；按住快速动作键点编辑 / 添加改为打开 JSON 编辑器；修复动态注册表 Holder 未绑定导致的崩溃
  - 新增多物品选择器与浮动添加按钮；修复物品选择器切换分类卡死
  - 径向菜单新增 3D 倾斜（指针离中心越远、盘面越向指针方向倾斜），倾斜角度可配置；自定义轮盘菜单设置面板新增倾斜角度滑块；修正默认半径与滚轮翻页方向
  - 聊天气泡改用 sokitsu 图集渲染并支持文本样式
  - 修正世界纹理管线与引信内条长度
  - 修正配置浮层字段顺序、烟花匹配与键冲突提示

v3.6.0+alpha
  - `Minecraft`版本更新至`26.1.2`
  - 全面迁移至 Compose UI，包括：
    - 物品编辑器
    - 任务管理器
    - 匹配器编辑器（方块信息匹配器、物品匹配器）
    - 选择器组件（音效选择等）
    - ChatBubbleServerConfig 配置编辑
    - 代码编辑器
  - 新增 Compose 通用语法高亮系统
  - 新增事件管理 UI 及事件类型国际化
  - 新增自定义轮盘菜单管理页面及边框设置
  - 径向菜单组件接入快捷任务执行界面
  - 新增 OpenGameMenu 事件
  - 完善本地化并调整配置默认值
  - 修复了聊天气泡匹配玩家时可能导致的崩溃问题

v3.5.3+beta
 - 修复了聊天气泡匹配玩家时可能导致的崩溃问题
 - 物品编辑器新增对`Consumable`,`KineticWeapon`,`PiercingWeapon`,`Fireworks`,`FireworkExplosion`,`LodestoneTracker`,`DyeColor`组件的适配

v3.5.2+beta
 - 修改了轮盘菜单的渲染方式,由原来地渲染四边形改为圆形
 - 完善了i18n

v3.5.1+beta
 - 新增自定义轮盘菜单
 - 在脚本 API 中新增了键盘和鼠标输入模拟功能

v3.5.0+beta
 - `Minecraft`版本更新至`1.21.11`
 - 新增连锁开门功能
 - 物品编辑器新增组件适配
 - 脚本引擎由`nashorn`更换为`jexl`
 - 部分功能优化

v3.4.0+beta
 - `Minecraft`版本更新至`1.21.10`,并且支持`Neoforge`
 - 物品编辑器新增一些数据组件适配器
