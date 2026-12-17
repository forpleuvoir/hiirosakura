package moe.forpleuvoir.hiirosakura.functional.utility.measure

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import moe.forpleuvoir.hiirosakura.lang.MeasureLang
import moe.forpleuvoir.ibukigourd.ui.configwrapper.asState
import moe.forpleuvoir.ibukigourd.ui.overlay.OverlayService
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Surface
import moe.forpleuvoir.ibukigourd.ui.sokitsu.Text
import moe.forpleuvoir.ibukigourd.util.mc
import moe.forpleuvoir.nebula.common.api.Initializable
import kotlin.math.roundToInt

/**
 * 测量状态 HUD:注册到 IbukiGourd 全局覆盖层 [OverlayService],由常驻 Compose 场景渲染。
 *
 * 每个已激活工具有独立卡片,多张卡片按可用宽度自动换行排列;瞬时操作反馈以 toast 展示。
 * 仅在原版界面未打开且存在激活工具时参与组合。
 */
object MeasureHud : Initializable {

    private const val OVERLAY_KEY = "hiirosakura:measure_hud"

    override fun init() {
        OverlayService.register(OVERLAY_KEY, present = { isPresent() }) {
            MeasureHudContent()
        }
    }

    private fun isPresent(): Boolean {
        if (mc.player == null || mc.gui.screen() != null || mc.gui.hud.isHidden()) return false
        return MeasureState.activeModes().isNotEmpty()
    }

    @Composable
    private fun MeasureHudContent() {
        val revision = MeasureState.hudRevision
        val hudPosition by Measurement.hudPositionConfig.asState()
        val cards = remember(revision) {
            MeasureState.activeModes().map { mode ->
                MeasureLang.hudTitle(MeasureLang.modeName(mode).string).string to MeasureReadouts.lines(mode)
            }
        }
        if (cards.isEmpty()) return
        FlowRow(
            modifier = Modifier.layout { measurable, constraints ->
                val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                val freeX = (constraints.maxWidth - placeable.width).coerceAtLeast(0)
                val freeY = (constraints.maxHeight - placeable.height).coerceAtLeast(0)
                layout(placeable.width, placeable.height) {
                    placeable.place(
                        (freeX * hudPosition.x()).roundToInt(),
                        (freeY * hudPosition.y()).roundToInt(),
                    )
                }
            },
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            for (card in cards) {
                Surface(contentAlignment = Alignment.TopStart) {
                    Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)) {
                        Text(text = card.first)
                        for (line in card.second) {
                            Text(text = line)
                        }
                    }
                }
            }
        }
    }
}
