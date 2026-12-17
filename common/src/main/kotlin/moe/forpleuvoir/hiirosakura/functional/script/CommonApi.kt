package moe.forpleuvoir.hiirosakura.functional.script

import com.mojang.blaze3d.platform.InputConstants
import kotlinx.coroutines.delay
import moe.forpleuvoir.hiirosakura.HSLang
import moe.forpleuvoir.hiirosakura.HiiroSakura
import moe.forpleuvoir.hiirosakura.functional.customradialmenu.CustomRadialMenuManager
import moe.forpleuvoir.hiirosakura.functional.event.HSEventManager
import moe.forpleuvoir.hiirosakura.functional.itemeditor.ItemStackEditor
import moe.forpleuvoir.hiirosakura.functional.itemeditor.asCommand
import moe.forpleuvoir.hiirosakura.input.InputSimulator
import moe.forpleuvoir.hiirosakura.input.toClientTickCount
import moe.forpleuvoir.hiirosakura.ui.compat.closeScreen
import moe.forpleuvoir.hiirosakura.ui.compat.openComposeScreen
import moe.forpleuvoir.hiirosakura.util.logger
import moe.forpleuvoir.ibukigourd.input.KeyCode
import moe.forpleuvoir.ibukigourd.input.MouseButton
import moe.forpleuvoir.ibukigourd.task.scheduleEndTick
import moe.forpleuvoir.ibukigourd.task.scheduleStartTick
import moe.forpleuvoir.ibukigourd.text.Texts
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Text
import moe.forpleuvoir.ibukigourd.ui.sokitsu.toast.ToastHandler
import moe.forpleuvoir.ibukigourd.ui.util.values
import moe.forpleuvoir.ibukigourd.util.mc
import moe.forpleuvoir.ibukigourd.util.sendMessage
import moe.forpleuvoir.nebula.common.util.defaultLaunch
import kotlin.time.Duration

@Suppress("unused")
interface CommonApi {

    companion object {

        val INSTANCE by lazy {
            object : CommonApi {}
        }

        private val logger = logger("CommonApi")

        private val globalData = mutableMapOf<String, Any>()

    }

    fun logger(msg: Any) = logger.info(msg.toString())

    val logger get() = Companion.logger

    fun import(className: String): Class<*> {
        return HiiroSakura.javaClass.classLoader.loadClass(className)
    }

    fun sendMessage(message: String) {
        mc.sendMessage(message)
    }

    fun sendCommand(command: String) {
        if (command.startsWith("/")) {
            mc.sendMessage(command)
        } else {
            mc.sendMessage("/$command")
        }
    }

    fun sendNotification(title: String, content: String) {
        moe.forpleuvoir.hiirosakura.util.sendNotification(title, content)
    }

    fun toast(content: Any) {
        ToastHandler.showContent { Text(Texts.inlineStyle(content.toString())) }
    }

    fun onKey(keyCode: Int, scancode: Int, action: Int, modifiers: Int) {
        InputSimulator.onKey(keyCode, scancode, action, modifiers)
    }

    fun keyPress(keyCode: Int, duration: Duration) {
        InputSimulator.keyPress(KeyCode.fromCode(keyCode), duration)
    }

    fun keyPress(key: String, duration: Duration) {
        InputSimulator.keyPress(KeyCode.fromCode(InputConstants.getKey(key).value), duration)
    }

    fun mousePress(mouseCode: Int, duration: Duration) {
        MouseButton.fromCode(mouseCode)?.let { InputSimulator.mousePress(it, duration) }
    }

    fun mousePress(mouse: String, duration: Duration) {
        MouseButton.fromCode(InputConstants.getKey(mouse).value)?.let { InputSimulator.mousePress(it, duration) }
    }

    fun attack(duration: Duration = InputSimulator.defaultDuration) {
        InputSimulator.attack(duration)
    }

    fun use(duration: Duration = InputSimulator.defaultDuration) {
        InputSimulator.use(duration)
    }

    fun pickItem(duration: Duration = InputSimulator.defaultDuration) {
        InputSimulator.pickItem(duration)
    }

    fun moveForward(duration: Duration = InputSimulator.defaultDuration) {
        InputSimulator.moveForward(duration)
    }

    fun moveBack(duration: Duration = InputSimulator.defaultDuration) {
        InputSimulator.moveBack(duration)
    }

    fun moveLeft(duration: Duration = InputSimulator.defaultDuration) {
        InputSimulator.moveLeft(duration)
    }

    fun moveRight(duration: Duration = InputSimulator.defaultDuration) {
        InputSimulator.moveRight(duration)
    }

    fun jump(duration: Duration = InputSimulator.defaultDuration) {
        InputSimulator.jump(duration)
    }

    fun sneak(duration: Duration = InputSimulator.defaultDuration) {
        InputSimulator.sneak(duration)
    }

    fun sprint(duration: Duration = InputSimulator.defaultDuration) {
        InputSimulator.sprint(duration)
    }

    fun getGlobalData(key: String): Any? {
        return globalData[key]
    }

    fun setGlobalData(key: String, value: Any) {
        globalData[key] = value
    }

    fun delayLaunch(duration: Duration, action: Runnable) = defaultLaunch {
        delay(duration)
        action.run()
    }

    fun scheduleStartTick(delay: Duration, runner: Runnable) {
        mc.scheduleStartTick(delay.toClientTickCount().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) { _, _ -> runner.run() }
    }

    fun scheduleEndTick(delay: Duration, runner: Runnable) {
        mc.scheduleEndTick(delay.toClientTickCount().coerceAtMost(Int.MAX_VALUE.toLong()).toInt()) { _, _ -> runner.run() }
    }

    fun setConfig(key: String, value: Any) {
        setConfig(key, value, null)
    }

    /** 写入配置：省略 [profile] 或传 null / 空串时写入当前选中档案；"global" 写入全局；其余按自定义档案名解析。 */
    fun setConfig(key: String, value: Any, profile: String?) {
        val location = ScriptConfigSupport.findLocation(key)
        if (location == null) {
            ToastHandler.showContent { Text(component = HSLang.Script.setConfigFailNotFound(key)) }
            return
        }
        runCatching {
            ScriptConfigSupport.setConfig(location, value, profile).getOrThrow()
        }.onSuccess {
            ToastHandler.showContent { Text(component = HSLang.Script.setConfigSuccess(key, value.toString())) }
        }.onFailure { t ->
            ToastHandler.showContent { Text(component = HSLang.Script.setConfigFail(key, value.toString(), t.message)) }
            logger.warn(t)
        }
    }

    fun getConfig(key: String): Any? = ScriptConfigSupport.findLocation(key)?.config

    /** 读取指定档案的配置只读视图；目标档案省略或为 null 时读取当前选中档案。 */
    fun getConfig(key: String, profile: String?): Any? =
        ScriptConfigSupport.readConfig(key, profile)
            .onFailure { logger.warn("Failed to read config [$key] from profile [$profile]", it) }
            .getOrNull()

    /** 当前选中档案标识："global" 或 "profile:档案名"。 */
    fun getCurrentProfile(): String = ScriptConfigSupport.currentProfile()

    /** 所有自定义档案名（不含全局）。 */
    fun getProfiles(): List<String> = ScriptConfigSupport.profileNames()

    fun enableEvent(name: String, enable: Boolean) {
        HSEventManager.subscribers.values().find { it.name == name }?.let {
            HSEventManager.setEnabled(it, enable)
            ToastHandler.showContent { Text(component = HSLang.Event.enableEvent(name, enable)) }
        } ?: ToastHandler.showContent { Text(component = HSLang.Event.enableEventNotFound(name)) }

    }

    fun openMenu(menuKey: String) {
        CustomRadialMenuManager.customRadialMenus[menuKey]?.open()
    }

    /**
     * 打开物品编辑器，并以主手物品作为初始内容。
     *
     * 确认编辑结果后：创造模式下把结果写入当前选中的快捷栏槽位并发包同步给服务端；其它模式下把
     * `/give` 指令写入剪贴板并弹出提示。主手为空时不打开界面。
     */
    fun editItem() {
        mc.execute {
            val player = mc.player ?: return@execute
            val editing = player.mainHandItem
            if (editing.isEmpty) return@execute
            openComposeScreen(renderParent = true) {
                ItemStackEditor(
                    value = editing,
                    onDismissRequest = { closeScreen() },
                    onValueChange = { edited ->
                        if (player.isCreative) {
                            mc.gameMode?.handleCreativeModeItemAdd(edited, 36 + player.inventory.selectedSlot)
                        } else {
                            runCatching {
                                val command = edited.asCommand(player.level().registryAccess())
                                mc.keyboardHandler.clipboard = command
                                ToastHandler.showContent { Text(command) }
                            }.onFailure { logger.warn(it) }
                        }
                        closeScreen()
                    },
                )
            }
        }
    }

}
