package moe.forpleuvoir.hiirosakura.lang

import moe.forpleuvoir.hiirosakura.HiiroSakura
import moe.forpleuvoir.ibukigourd.text.MutableText
import moe.forpleuvoir.ibukigourd.text.Translatable

@Suppress("NOTHING_TO_INLINE")
object ProfileLang {

    @PublishedApi
    internal inline fun lang(key: String, vararg args: Any): MutableText =
        Translatable("${HiiroSakura.MOD_ID}.profile.$key", args = args)

    inline val tasks get() = lang("tasks")

    inline val events get() = lang("events")

    inline val radialMenus get() = lang("radial_menus")

    inline val copy get() = lang("copy")

    inline val empty get() = lang("empty")

    inline val loadTasksFailed get() = lang("load_tasks_failed")

    inline val loadEventsFailed get() = lang("load_events_failed")

    inline val loadRadialMenusFailed get() = lang("load_radial_menus_failed")

}