package moe.forpleuvoir.hiirosakura.functional.utility.measure

import moe.forpleuvoir.ibukigourd.ui.sokitsu.Text
import moe.forpleuvoir.ibukigourd.ui.sokitsu.toast.ToastHandler
import moe.forpleuvoir.ibukigourd.ui.sokitsu.toast.ToastStrategy

/**
 * 测量操作的瞬时反馈统一以 IbukiGourd toast 展示,不占用 HUD 读数区域。
 */
object MeasureNotices {

    private const val TAG = "hiirosakura:measure"
    private val strategy = ToastStrategy.Tagged.Replace(TAG, ToastStrategy.Enqueue)

    fun toast(text: String) {
        ToastHandler.showContent(strategy = strategy) {
            Text(text = text)
        }
    }
}
