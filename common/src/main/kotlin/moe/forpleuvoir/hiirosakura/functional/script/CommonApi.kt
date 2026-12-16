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
import moe.forpleuvoir.ibukigourd.util.ModLogger
import moe.forpleuvoir.ibukigourd.util.mc
import moe.forpleuvoir.ibukigourd.util.sendMessage
import moe.forpleuvoir.nebula.common.util.defaultLaunch
import kotlin.time.Duration.Companion.milliseconds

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

    fun keyPress(keyCode: Int, duration: Long) {
        InputSimulator.keyPress(KeyCode.fromCode(keyCode), duration)
    }

    fun keyPress(key: String, duration: Long) {
        InputSimulator.keyPress(KeyCode.fromCode(InputConstants.getKey(key).value), duration)
    }

    fun mousePress(mouseCode: Int, duration: Long) {
        MouseButton.fromCode(mouseCode)?.let { InputSimulator.mousePress(it, duration) }
    }

    fun mousePress(mouse: String, duration: Long) {
        MouseButton.fromCode(InputConstants.getKey(mouse).value)?.let { InputSimulator.mousePress(it, duration) }
    }

    fun attack(duration: Long = 1) {
        InputSimulator.attack(duration)
    }

    fun use(duration: Long = 1) {
        InputSimulator.use(duration)
    }

    fun pickItem(duration: Long = 1) {
        InputSimulator.pickItem(duration)
    }

    fun moveForward(duration: Long = 1) {
        InputSimulator.moveForward(duration)
    }

    fun moveBack(duration: Long = 1) {
        InputSimulator.moveBack(duration)
    }

    fun moveLeft(duration: Long = 1) {
        InputSimulator.moveLeft(duration)
    }

    fun moveRight(duration: Long = 1) {
        InputSimulator.moveRight(duration)
    }

    fun jump(duration: Long = 1) {
        InputSimulator.jump(duration)
    }

    fun sneak(duration: Long = 1) {
        InputSimulator.sneak(duration)
    }

    fun sprint(duration: Long = 1) {
        InputSimulator.sprint(duration)
    }

    fun getGlobalData(key: String): Any? {
        return globalData[key]
    }

    fun setGlobalData(key: String, value: Any) {
        globalData[key] = value
    }

    fun delayLaunch(duration: Long, action: Runnable) = defaultLaunch {
        delay(duration.milliseconds)
        action.run()
    }

    fun scheduleStartTick(delay: Int, runner: Runnable) {
        mc.scheduleStartTick(delay) { _, _ -> runner.run() }
    }

    fun scheduleEndTick(delay: Int, runner: Runnable) {
        mc.scheduleEndTick(delay) { _, _ -> runner.run() }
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
