package moe.forpleuvoir.hiirosakura.functional.utility.measure

import moe.forpleuvoir.hiirosakura.lang.MeasureLang
import java.util.Locale
import kotlin.math.abs
import kotlin.math.round

/**
 * 生成屏幕 HUD 上指定工具的文本读数行。
 */
object MeasureReadouts {

    fun fmt2(value: Double): String = String.format(Locale.ROOT, "%.2f", value)

    fun fmtNumber(value: Double): String =
        if (abs(value - round(value)) < 1e-9) round(value).toLong().toString() else fmt2(value)

    fun signed(value: Int): String = if (value > 0) "+$value" else value.toString()

    fun lines(mode: MeasureMode): List<String> {
        val anchors = MeasureState.anchors(mode)
        val out = ArrayList<String>()
        when (mode) {
            MeasureMode.DISTANCE -> distanceLines(anchors, out)
            MeasureMode.ANGLE -> angleLines(anchors, out)
            MeasureMode.AREA_VOLUME -> areaLines(anchors, out)
            MeasureMode.CIRCLE -> shapeLines(mode, anchors, out)
            MeasureMode.ELLIPSE -> shapeLines(mode, anchors, out)
            MeasureMode.SPHERE -> shapeLines(mode, anchors, out)
        }
        return out
    }

    private fun distanceLines(anchors: List<MeasureAnchor>, out: MutableList<String>) {
        if (anchors.isEmpty()) {
            out.add(MeasureLang.distanceEmpty().string)
            return
        }
        if (anchors.size == 1) {
            out.add(MeasureLang.distanceOneMore().string)
            return
        }
        val last = MeasureGeometry.segment(anchors[anchors.size - 2].pos, anchors.last().pos)
        out.add(MeasureLang.distanceSegment(signed(last.dx), signed(last.dy), signed(last.dz)).string)
        out.add(MeasureLang.distanceCells(last.cellsX.toString(), last.cellsY.toString(), last.cellsZ.toString()).string)
        out.add(MeasureLang.distanceHorizontal(fmt2(last.horizontal)).string)
        out.add(MeasureLang.distanceSpatial(fmt2(last.spatial)).string)
        var total = 0.0
        for (i in 1 until anchors.size) {
            total += MeasureGeometry.segment(anchors[i - 1].pos, anchors[i].pos).spatial
        }
        out.add(MeasureLang.distanceTotal(fmt2(total), (anchors.size - 1).toString()).string)
    }

    private fun angleLines(anchors: List<MeasureAnchor>, out: MutableList<String>) {
        when (anchors.size) {
            0 -> out.add(MeasureLang.angleEmpty().string)
            1 -> out.add(MeasureLang.angleNeedArm1().string)
            2 -> out.add(MeasureLang.angleNeedArm2().string)
            else -> {
                val metrics = MeasureGeometry.angle(anchors[0].pos, anchors[1].pos, anchors[2].pos)
                if (metrics == null) {
                    out.add(MeasureLang.angleDegenerate().string)
                } else {
                    out.add(MeasureLang.angleValue(fmt2(metrics.degrees)).string)
                    out.add(MeasureLang.angleArms(fmt2(metrics.arm1), fmt2(metrics.arm2)).string)
                }
            }
        }
    }

    private fun areaLines(anchors: List<MeasureAnchor>, out: MutableList<String>) {
        when (anchors.size) {
            0 -> out.add(MeasureLang.areaEmpty().string)
            1 -> out.add(MeasureLang.areaOneMore().string)
            else -> {
                val box = MeasureGeometry.box(anchors[0].pos, anchors[1].pos)
                out.add(MeasureLang.areaSize(box.w.toString(), box.h.toString(), box.d.toString()).string)
                out.add(MeasureLang.areaBase(box.baseArea.toString()).string)
                out.add(MeasureLang.areaVolume(box.volume.toString()).string)
                out.add(MeasureLang.areaSurface(box.surfaceArea.toString()).string)
            }
        }
    }

    private fun shapeLines(mode: MeasureMode, anchors: List<MeasureAnchor>, out: MutableList<String>) {
        val shape = MeasureState.shapeState(mode)
        when (mode) {
            MeasureMode.CIRCLE -> {
                if (anchors.isEmpty()) {
                    out.add(MeasureLang.circleEmpty().string)
                    return
                }
                if (!shape.radiusInitialized) {
                    out.add(MeasureLang.circleNeedRadius().string)
                    return
                }
                out.add(MeasureLang.circleValues(fmt2(shape.radius), fmtNumber(shape.radius * 2), fmtNumber(shape.radius * 2 + 1)).string)
                appendShapeTail(mode, out)
            }

            MeasureMode.SPHERE -> {
                if (anchors.isEmpty()) {
                    out.add(MeasureLang.sphereEmpty().string)
                    return
                }
                if (!shape.radiusInitialized) {
                    out.add(MeasureLang.sphereNeedRadius().string)
                    return
                }
                out.add(MeasureLang.sphereValues(fmt2(shape.radius), fmtNumber(shape.radius * 2), fmtNumber(shape.radius * 2 + 1)).string)
                appendShapeTail(mode, out)
            }

            MeasureMode.ELLIPSE -> {
                if (anchors.isEmpty()) {
                    out.add(MeasureLang.ellipseEmpty().string)
                    return
                }
                if (!shape.aInitialized) {
                    out.add(MeasureLang.ellipseNeedAxes().string)
                    return
                }
                out.add(MeasureLang.ellipseAxes(fmt2(shape.semiA), fmt2(shape.semiB), MeasureLang.axisName(shape.activeAxis).string).string)
                val geometry = MeasureState.shapeGeometry(mode)
                if (geometry == null) {
                    out.add(MeasureLang.ellipseNeedAxes().string)
                } else {
                    out.add(MeasureLang.ellipseDiameters(fmtNumber(shape.semiA * 2), fmtNumber(shape.semiB * 2)).string)
                    if (anchors.size == 2) out.add(MeasureLang.ellipseFirstAxis().string)
                    appendShapeTail(mode, out)
                }
            }

            else -> Unit
        }
    }

    private fun appendShapeTail(mode: MeasureMode, out: MutableList<String>) {
        val geometry = MeasureState.shapeGeometry(mode) ?: return
        if (geometry.degraded) {
            out.add(MeasureLang.shapeDegraded().string)
        } else {
            out.add(MeasureLang.shapeShell(geometry.shellCount.toString()).string)
        }
    }
}
