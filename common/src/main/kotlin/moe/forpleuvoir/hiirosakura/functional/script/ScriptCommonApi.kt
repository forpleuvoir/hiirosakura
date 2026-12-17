package moe.forpleuvoir.hiirosakura.functional.script

import moe.forpleuvoir.hiirosakura.input.toClientTickDuration

/** JEXL 命名空间 `common`：脚本层的模拟输入以客户端 tick 计数传入，再换算为 Kotlin Duration。 */
@Suppress("unused")
object ScriptCommonApi : CommonApi {

    fun keyPress(keyCode: Int, ticks: Long) {
        CommonApi.INSTANCE.keyPress(keyCode, ticks.toClientTickDuration())
    }

    fun keyPress(key: String, ticks: Long) {
        CommonApi.INSTANCE.keyPress(key, ticks.toClientTickDuration())
    }

    fun mousePress(mouseCode: Int, ticks: Long) {
        CommonApi.INSTANCE.mousePress(mouseCode, ticks.toClientTickDuration())
    }

    fun mousePress(mouse: String, ticks: Long) {
        CommonApi.INSTANCE.mousePress(mouse, ticks.toClientTickDuration())
    }

    fun attack(ticks: Long = 1) {
        CommonApi.INSTANCE.attack(ticks.toClientTickDuration())
    }

    fun use(ticks: Long = 1) {
        CommonApi.INSTANCE.use(ticks.toClientTickDuration())
    }

    fun pickItem(ticks: Long = 1) {
        CommonApi.INSTANCE.pickItem(ticks.toClientTickDuration())
    }

    fun moveForward(ticks: Long = 1) {
        CommonApi.INSTANCE.moveForward(ticks.toClientTickDuration())
    }

    fun moveBack(ticks: Long = 1) {
        CommonApi.INSTANCE.moveBack(ticks.toClientTickDuration())
    }

    fun moveLeft(ticks: Long = 1) {
        CommonApi.INSTANCE.moveLeft(ticks.toClientTickDuration())
    }

    fun moveRight(ticks: Long = 1) {
        CommonApi.INSTANCE.moveRight(ticks.toClientTickDuration())
    }

    fun jump(ticks: Long = 1) {
        CommonApi.INSTANCE.jump(ticks.toClientTickDuration())
    }

    fun sneak(ticks: Long = 1) {
        CommonApi.INSTANCE.sneak(ticks.toClientTickDuration())
    }

    fun sprint(ticks: Long = 1) {
        CommonApi.INSTANCE.sprint(ticks.toClientTickDuration())
    }

}
