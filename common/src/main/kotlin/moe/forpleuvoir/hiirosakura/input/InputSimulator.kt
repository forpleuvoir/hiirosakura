package moe.forpleuvoir.hiirosakura.input

import com.mojang.blaze3d.platform.InputConstants
import moe.forpleuvoir.ibukigourd.event.events.client.ClientTickEvent
import moe.forpleuvoir.ibukigourd.input.KeyCode
import moe.forpleuvoir.ibukigourd.input.Keyboard
import moe.forpleuvoir.ibukigourd.input.MouseButton
import moe.forpleuvoir.ibukigourd.util.mc
import moe.forpleuvoir.nebula.common.api.Initializable
import net.minecraft.client.KeyboardHandler
import net.minecraft.client.Minecraft
import net.minecraft.client.MouseHandler
import net.minecraft.client.input.KeyEvent
import net.minecraft.client.input.MouseButtonInfo
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

internal const val CLIENT_TICK_MILLIS: Long = 50L
internal val clientTickDuration: Duration = CLIENT_TICK_MILLIS.milliseconds

internal fun Duration.toClientTickCount(): Long {
    if (this <= Duration.ZERO) return 1L
    val tickNanos = clientTickDuration.inWholeNanoseconds
    return ((inWholeNanoseconds - 1) / tickNanos + 1).coerceAtLeast(1L)
}

internal fun Long.toClientTickDuration(): Duration {
    val ticks = coerceAtLeast(1L)
    val millis = if (ticks > Long.MAX_VALUE / CLIENT_TICK_MILLIS) Long.MAX_VALUE else ticks * CLIENT_TICK_MILLIS
    return millis.milliseconds
}

object InputSimulator : Initializable {

    val defaultDuration: Duration = clientTickDuration

    private val client: Minecraft get() = Minecraft.getInstance()

    private val windowsHandler: Long get() = client.window.handle()

    private val keyBoard: KeyboardHandler get() = client.keyboardHandler

    private val mouse: MouseHandler get() = client.mouseHandler

    private val keyPressed: MutableMap<KeyCode, Pair<Long, Long>> = mutableMapOf()

    private val mousePressed: MutableMap<MouseButton, Pair<Long, Long>> = mutableMapOf()

    override fun init() {
        ClientTickEvent.TickEnd.register { tick() }
    }

    private fun tick() {
        val keyRemoveList = mutableListOf<KeyCode>()
        keyPressed.forEach { (keyCode, value) ->
            val (totalTicks, remainingTicks) = value

            val action = if (remainingTicks == totalTicks) {
                InputConstants.PRESS
            } else if (remainingTicks > 0) {
                InputConstants.REPEAT
            } else {
                keyRemoveList.add(keyCode)
                InputConstants.RELEASE
            }

            onKey(keyCode.code, 0, action, 0)
            keyPressed[keyCode] = totalTicks to remainingTicks - 1
        }
        keyRemoveList.forEach { keyPressed.remove(it) }


        val mouseRemoveList = mutableListOf<KeyCode>()
        mousePressed.forEach { (mouse, value) ->
            val (totalTicks, remainingTicks) = value

            val action = if (remainingTicks == totalTicks) {
                InputConstants.PRESS
            } else if (remainingTicks > 0) {
                InputConstants.REPEAT
            } else {
                mouseRemoveList.add(mouse)
                InputConstants.RELEASE
            }

            if (action != InputConstants.REPEAT) onMouseButton(mouse.code, action, 0)
            mousePressed[mouse] = totalTicks to remainingTicks - 1
        }
        mouseRemoveList.forEach { mousePressed.remove(it) }

    }

    fun onKey(keyCode: Int, scancode: Int, action: Int, modifiers: Int) {
        mc.execute { keyBoard.keyPress(windowsHandler, action, KeyEvent(keyCode, scancode, modifiers)) }
    }

    fun keyPress(keyCode: KeyCode, duration: Duration = defaultDuration) {
        val ticks = duration.toClientTickCount()
        keyPressed[keyCode] = ticks to ticks
    }

    fun onMouseButton(button: Int, action: Int, mods: Int) {
        mc.execute { mouse.onButton(windowsHandler, MouseButtonInfo(button, mods), action) }
    }

    fun mousePress(button: MouseButton, duration: Duration = defaultDuration) {
        val ticks = duration.toClientTickCount()
        mousePressed[button] = ticks to ticks
    }

    fun attack(duration: Duration = defaultDuration) {
        MouseButton.fromCode(client.options.keyAttack.key.value)?.let { mousePress(it, duration) }
    }

    fun use(duration: Duration = defaultDuration) {
        MouseButton.fromCode(client.options.keyUse.key.value)?.let { mousePress(it, duration) }
    }

    fun pickItem(duration: Duration = defaultDuration) {
        MouseButton.fromCode(client.options.keyPickItem.key.value)?.let { mousePress(it, duration) }
    }

    fun moveForward(duration: Duration = defaultDuration) {
        keyPress(Keyboard.fromCode(client.options.keyUp.key.value), duration)
    }

    fun moveBack(duration: Duration = defaultDuration) {
        keyPress(Keyboard.fromCode(client.options.keyDown.key.value), duration)
    }

    fun moveLeft(duration: Duration = defaultDuration) {
        keyPress(Keyboard.fromCode(client.options.keyLeft.key.value), duration)
    }

    fun moveRight(duration: Duration = defaultDuration) {
        keyPress(Keyboard.fromCode(client.options.keyRight.key.value), duration)
    }

    fun jump(duration: Duration = defaultDuration) {
        keyPress(Keyboard.fromCode(client.options.keyJump.key.value), duration)
    }

    fun sneak(duration: Duration = defaultDuration) {
        keyPress(Keyboard.fromCode(client.options.keyShift.key.value), duration)
    }

    fun sprint(duration: Duration = defaultDuration) {
        keyPress(Keyboard.fromCode(client.options.keySprint.key.value), duration)
    }


}