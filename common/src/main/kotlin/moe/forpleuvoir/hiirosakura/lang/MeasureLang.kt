package moe.forpleuvoir.hiirosakura.lang

import moe.forpleuvoir.hiirosakura.HiiroSakura
import moe.forpleuvoir.hiirosakura.functional.utility.measure.MeasureMode
import moe.forpleuvoir.ibukigourd.text.MutableText
import moe.forpleuvoir.ibukigourd.text.Translatable

@Suppress("NOTHING_TO_INLINE")
object MeasureLang {

    @PublishedApi
    internal inline fun lang(key: String, vararg args: Any): MutableText =
        Translatable("${HiiroSakura.MOD_ID}.measure.$key", args = args)

    fun modeName(mode: MeasureMode) = lang("mode.${mode.id}")

    fun wheelHint() = lang("wheel.hint")

    fun hudTitle(mode: String) = lang("hud.title", mode)

    fun hintNoTool() = lang("hint.no_tool")

    fun hintClosedMode(mode: String) = lang("hint.closed_mode", mode)

    fun hintTargetCleared() = lang("hint.target_cleared")

    fun hintAnchorsCleared() = lang("hint.anchors_cleared")

    fun hintNoBlock() = lang("hint.no_block")

    fun hintDuplicate() = lang("hint.duplicate")

    fun hintFull() = lang("hint.full")

    fun hintNoCenter() = lang("hint.no_center")

    fun hintAxis(name: String) = lang("hint.axis", name)

    fun distanceEmpty() = lang("readout.distance.empty")

    fun distanceOneMore() = lang("readout.distance.one_more")

    fun distanceSegment(dx: String, dy: String, dz: String) = lang("readout.distance.segment", dx, dy, dz)

    fun distanceCells(cx: String, cy: String, cz: String) = lang("readout.distance.cells", cx, cy, cz)

    fun distanceHorizontal(value: String) = lang("readout.distance.horizontal", value)

    fun distanceSpatial(value: String) = lang("readout.distance.spatial", value)

    fun distanceTotal(total: String, segments: String) = lang("readout.distance.total", total, segments)

    fun angleEmpty() = lang("readout.angle.empty")

    fun angleNeedArm1() = lang("readout.angle.need_arm1")

    fun angleNeedArm2() = lang("readout.angle.need_arm2")

    fun angleDegenerate() = lang("readout.angle.degenerate")

    fun angleValue(value: String) = lang("readout.angle.value", value)

    fun angleArms(arm1: String, arm2: String) = lang("readout.angle.arms", arm1, arm2)

    fun areaEmpty() = lang("readout.area.empty")

    fun areaOneMore() = lang("readout.area.one_more")

    fun areaSize(w: String, h: String, d: String) = lang("readout.area.size", w, h, d)

    fun areaBase(value: String) = lang("readout.area.base", value)

    fun areaVolume(value: String) = lang("readout.area.volume", value)

    fun areaSurface(value: String) = lang("readout.area.surface", value)

    fun circleEmpty() = lang("readout.circle.empty")

    fun circleNeedRadius() = lang("readout.circle.need_radius")

    fun circleValues(radius: String, diameter: String, cells: String) = lang("readout.circle.values", radius, diameter, cells)

    fun ellipseEmpty() = lang("readout.ellipse.empty")

    fun ellipseNeedAxes() = lang("readout.ellipse.need_axes")

    fun ellipseFirstAxis() = lang("readout.ellipse.first_axis")

    fun ellipseAxes(a: String, b: String, axis: String) = lang("readout.ellipse.axes", a, b, axis)

    fun ellipseDiameters(da: String, db: String) = lang("readout.ellipse.diameters", da, db)

    fun sphereEmpty() = lang("readout.sphere.empty")

    fun sphereNeedRadius() = lang("readout.sphere.need_radius")

    fun sphereValues(radius: String, diameter: String, cells: String) = lang("readout.sphere.values", radius, diameter, cells)

    fun axisName(index: Int) = lang(if (index == 0) "axis.a" else "axis.b")

    fun shapeShell(count: String) = lang("readout.shape.shell", count)

    fun shapeDegraded() = lang("readout.shape.degraded")

    fun volumeLabel(value: String) = lang("label.volume", value)

    fun axisLabel(name: String, value: String) = lang("label.axis", name, value)
}
