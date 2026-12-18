package moe.forpleuvoir.hiirosakura.lang

import moe.forpleuvoir.hiirosakura.HiiroSakura
import moe.forpleuvoir.ibukigourd.text.MutableText
import moe.forpleuvoir.ibukigourd.text.Translatable

@Suppress("NOTHING_TO_INLINE")
object GameplayLang {

    @PublishedApi
    internal inline fun lang(key: String, vararg args: Any): MutableText =
        Translatable("${HiiroSakura.MOD_ID}.gameplay.$key", args = args)

    inline fun blockBreakProtection(supplier: Any) = lang("block_break_protection.toast", supplier)

    inline fun itemUseIntercepted(supplier: Any) = lang("item_use_intercept.toast", supplier)

    inline fun itemDropIntercepted(supplier: Any) = lang("item_drop_intercept.toast", supplier)

    inline fun placementDirectionWheelHint() = lang("placement_direction.wheel_hint")

    inline fun placementDirectionSliderHint() = lang("placement_direction.slider_hint")

    inline fun placementDirectionAdjust(property: String) = lang("placement_direction.adjust.$property")

    inline fun placementDirectionAdjustValue(value: String) = lang("placement_direction.adjust.value.$value")
}
