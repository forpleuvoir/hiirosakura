package moe.forpleuvoir.hiirosakura.functional.utility.measure

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import moe.forpleuvoir.hiirosakura.lang.MeasureLang
import moe.forpleuvoir.hiirosakura.render.HSRenderType
import moe.forpleuvoir.ibukigourd.util.mc
import net.minecraft.client.gui.Font
import net.minecraft.client.renderer.SubmitNodeCollector
import net.minecraft.client.renderer.SubmitNodeStorage
import net.minecraft.client.renderer.feature.CustomFeatureRenderer
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.state.level.LevelRenderState
import net.minecraft.core.Direction
import net.minecraft.locale.Language
import net.minecraft.network.chat.FormattedText
import net.minecraft.util.ARGB
import net.minecraft.world.phys.Vec3
import org.joml.Quaternionf
import org.joml.Vector3f
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * 世界内测量叠加层:轴线、角度弧、形状壳标记与数值标签。
 *
 * 几何顶点按相机相对坐标提交到世界渲染批次;标签以相机朝向的 billboard 文字提交。
 */
object MeasureRenderer {

    private const val FULL_BRIGHT = 0xF000F0
    private const val LABEL_SCALE = 0.025F

    private val COLOR_X = ARGB.colorFromFloat(0.9F, 1F, 0.33F, 0.33F)
    private val COLOR_Y = ARGB.colorFromFloat(0.9F, 0.33F, 1F, 0.33F)
    private val COLOR_Z = ARGB.colorFromFloat(0.9F, 0.33F, 0.33F, 1F)
    private val COLOR_LINE = ARGB.colorFromFloat(0.95F, 1F, 1F, 0.85F)
    private val COLOR_ANCHOR = ARGB.colorFromFloat(0.95F, 1F, 1F, 1F)
    private val COLOR_ARM1 = ARGB.colorFromFloat(0.95F, 1F, 0.67F, 0.2F)
    private val COLOR_ARM2 = ARGB.colorFromFloat(0.95F, 0.2F, 0.87F, 1F)
    private val COLOR_ARC = ARGB.colorFromFloat(0.95F, 1F, 0.95F, 0.6F)
    private val COLOR_CIRCLE = ARGB.colorFromFloat(0.95F, 0.4F, 0.87F, 1F)
    private val COLOR_ELLIPSE = ARGB.colorFromFloat(0.95F, 1F, 0.67F, 0.2F)
    private val COLOR_SPHERE = ARGB.colorFromFloat(0.95F, 0.8F, 0.55F, 1F)
    private val COLOR_TEXT = ARGB.colorFromFloat(1F, 1F, 1F, 1F)
    private val COLOR_LABEL = ARGB.colorFromFloat(1F, 1F, 0.95F, 0.6F)
    private val COLOR_LABEL_BACKGROUND = ARGB.colorFromFloat(0.45F, 0F, 0F, 0F)

    private class Line3(val a: Vec3, val b: Vec3, val color: Int, val width: Float)

    private class Label3(val pos: Vec3, val text: String, val color: Int)

    @JvmStatic
    fun submit(poseStack: PoseStack, collector: SubmitNodeCollector, levelRenderState: LevelRenderState) {
        val activeModes = MeasureState.activeModes()
        if (activeModes.isEmpty()) return
        val camera = levelRenderState.cameraRenderState
        val camPos = camera.pos
        val lines = ArrayList<Line3>()
        val labels = ArrayList<Label3>()
        for (mode in activeModes) {
            val anchors = MeasureState.anchors(mode)
            if (anchors.isEmpty()) continue
            when (mode) {
                MeasureMode.DISTANCE -> buildDistance(anchors, lines, labels)
                MeasureMode.ANGLE -> buildAngle(anchors, lines, labels)
                MeasureMode.AREA_VOLUME -> buildArea(anchors, lines, labels)
                MeasureMode.CIRCLE, MeasureMode.ELLIPSE, MeasureMode.SPHERE -> buildShape(mode, anchors, lines, labels)
            }
        }
        val seeThrough = Measurement.seeThrough
        if (lines.isNotEmpty()) {
            if (seeThrough) {
                submitAfterTerrainLines(poseStack, collector, lines, camPos)
            } else {
                collector.submitCustomGeometry(poseStack, RenderTypes.linesTranslucent()) { pose, buffer ->
                    emitLines(pose, buffer, lines, camPos)
                }
            }
        }
        if (labels.isNotEmpty()) {
            val displayMode = if (seeThrough) Font.DisplayMode.SEE_THROUGH else Font.DisplayMode.NORMAL
            for (label in labels) {
                submitLabel(poseStack, collector, camPos, camera.orientation, label, displayMode)
            }
        }
    }

    /**
     * 穿墙线直接提交到 afterTerrain 阶段:经典透明流程中该阶段位于半透明地形之后,且使用不测试深度的线条管线。
     */
    private fun submitAfterTerrainLines(
        poseStack: PoseStack,
        collector: SubmitNodeCollector,
        lines: List<Line3>,
        camPos: Vec3
    ) {
        val renderer = SubmitNodeCollector.CustomGeometryRenderer { pose, buffer ->
            emitLines(pose, buffer, lines, camPos)
        }
        val storage = collector as? SubmitNodeStorage
        if (storage != null) {
            storage.order(0).afterTerrain.submit(
                CustomFeatureRenderer.Submit(
                    poseStack.last().copy(),
                    HSRenderType.MEASURE_LINES_SEE_THROUGH,
                    renderer
                )
            )
        } else {
            collector.submitCustomGeometry(poseStack, HSRenderType.MEASURE_LINES_SEE_THROUGH, renderer)
        }
    }

    private fun emitLines(pose: PoseStack.Pose, buffer: VertexConsumer, lines: List<Line3>, camPos: Vec3) {
        for (line in lines) {
            val ax = (line.a.x - camPos.x).toFloat()
            val ay = (line.a.y - camPos.y).toFloat()
            val az = (line.a.z - camPos.z).toFloat()
            val bx = (line.b.x - camPos.x).toFloat()
            val by = (line.b.y - camPos.y).toFloat()
            val bz = (line.b.z - camPos.z).toFloat()
            val normal = Vector3f(bx - ax, by - ay, bz - az)
            if (normal.lengthSquared() > 1.0e-12F) normal.normalize() else normal.set(0F, 1F, 0F)
            buffer.addVertex(pose, ax, ay, az).setColor(line.color).setNormal(pose, normal).setLineWidth(line.width)
            buffer.addVertex(pose, bx, by, bz).setColor(line.color).setNormal(pose, normal).setLineWidth(line.width)
        }
    }

    private fun buildDistance(anchors: List<MeasureAnchor>, lines: MutableList<Line3>, labels: MutableList<Label3>) {
        val centers = anchors.map { MeasureGeometry.center(it.pos) }
        for (center in centers) addCross(lines, center, COLOR_ANCHOR, 0.16)
        for (i in 1 until centers.size) addLine(lines, centers[i - 1], centers[i], COLOR_LINE, 2.5F)
        if (anchors.size < 2) return
        val minX = anchors.minOf { it.pos.x }
        val maxX = anchors.maxOf { it.pos.x }
        val minY = anchors.minOf { it.pos.y }
        val maxY = anchors.maxOf { it.pos.y }
        val minZ = anchors.minOf { it.pos.z }
        val maxZ = anchors.maxOf { it.pos.z }
        val x0 = minX.toDouble()
        val y0 = minY.toDouble()
        val z0 = minZ.toDouble()
        val x1 = maxX + 1.0
        val y1 = maxY + 1.0
        val z1 = maxZ + 1.0
        addAxisBox(lines, x0, y0, z0, x1, y1, z1)
        addBoxDimLabels(labels, x0, y0, z0, x1, y1, z1, maxX - minX, maxY - minY, maxZ - minZ)
        for (i in 1 until anchors.size) {
            val segment = MeasureGeometry.segment(anchors[i - 1].pos, anchors[i].pos)
            val mid = centers[i - 1].add(centers[i]).scale(0.5).add(0.0, 0.35, 0.0)
            labels.add(Label3(mid, MeasureReadouts.fmt2(segment.spatial), COLOR_LABEL))
        }
    }

    private fun buildAngle(anchors: List<MeasureAnchor>, lines: MutableList<Line3>, labels: MutableList<Label3>) {
        val centers = anchors.map { MeasureGeometry.center(it.pos) }
        for (center in centers) addCross(lines, center, COLOR_ANCHOR, 0.16)
        if (anchors.size >= 2) addLine(lines, centers[0], centers[1], COLOR_ARM1, 2.5F)
        if (anchors.size < 3) return
        addLine(lines, centers[0], centers[2], COLOR_ARM2, 2.5F)
        val vertex = centers[0]
        val metrics = MeasureGeometry.angle(anchors[0].pos, anchors[1].pos, anchors[2].pos)
        if (metrics == null) {
            labels.add(Label3(vertex.add(0.0, 0.55, 0.0), MeasureLang.angleDegenerate().string, COLOR_LABEL))
            return
        }
        val text = MeasureLang.angleValue(MeasureReadouts.fmt2(metrics.degrees)).string
        val theta = Math.toRadians(metrics.degrees)
        val arcRadius = min(metrics.arm1, metrics.arm2) * 0.25
        if (metrics.degrees > 0.5 && metrics.degrees < 179.5 && arcRadius > 0.05) {
            val u = centers[1].subtract(vertex).normalize()
            val w = centers[2].subtract(vertex).normalize()
            val sinTheta = sin(theta)
            val samples = 24
            var prev: Vec3? = null
            for (i in 0..samples) {
                val t = i.toDouble() / samples
                val direction = u.scale(sin((1 - t) * theta) / sinTheta).add(w.scale(sin(t * theta) / sinTheta))
                val point = vertex.add(direction.scale(arcRadius))
                prev?.let { addLine(lines, it, point, COLOR_ARC, 2.0F) }
                prev = point
            }
            val midDirection = u.scale(sin(0.5 * theta) / sinTheta).add(w.scale(sin(0.5 * theta) / sinTheta))
            val length = midDirection.length()
            val unit = if (length > 1.0e-6) midDirection.scale(1.0 / length) else Vec3(0.0, 1.0, 0.0)
            labels.add(Label3(vertex.add(unit.scale(arcRadius + 0.5)), text, COLOR_LABEL))
        } else {
            labels.add(Label3(vertex.add(0.0, 0.55, 0.0), text, COLOR_LABEL))
        }
    }

    private fun buildArea(anchors: List<MeasureAnchor>, lines: MutableList<Line3>, labels: MutableList<Label3>) {
        val centers = anchors.map { MeasureGeometry.center(it.pos) }
        for (center in centers) addCross(lines, center, COLOR_ANCHOR, 0.16)
        if (anchors.size < 2) return
        val a = anchors[0].pos
        val b = anchors[1].pos
        val minX = minOf(a.x, b.x)
        val maxX = maxOf(a.x, b.x)
        val minY = minOf(a.y, b.y)
        val maxY = maxOf(a.y, b.y)
        val minZ = minOf(a.z, b.z)
        val maxZ = maxOf(a.z, b.z)
        val x0 = minX.toDouble()
        val y0 = minY.toDouble()
        val z0 = minZ.toDouble()
        val x1 = maxX + 1.0
        val y1 = maxY + 1.0
        val z1 = maxZ + 1.0
        val box = MeasureGeometry.box(a, b)
        addAxisBox(lines, x0, y0, z0, x1, y1, z1)
        addBoxDimLabels(labels, x0, y0, z0, x1, y1, z1, box.w, box.h, box.d)
        val center = Vec3((x0 + x1) / 2.0, (y0 + y1) / 2.0, (z0 + z1) / 2.0)
        labels.add(Label3(center, MeasureLang.volumeLabel(box.volume.toString()).string, COLOR_LABEL))
    }

    private fun buildShape(
        mode: MeasureMode,
        anchors: List<MeasureAnchor>,
        lines: MutableList<Line3>,
        labels: MutableList<Label3>,
    ) {
        val centerAnchor = anchors[0]
        val centerPoint = MeasureGeometry.center(centerAnchor.pos)
        val shape = MeasureState.shapeState(mode)
        when (mode) {
            MeasureMode.CIRCLE -> {
                val (uAxis, vAxis) = MeasureGeometry.planeAxes(centerAnchor.face)
                val origin = centerPoint.add(stepVec(centerAnchor.face))
                val uVec = stepVec(uAxis)
                val vVec = stepVec(vAxis)
                addPlaneCross(lines, origin, uVec, vVec, COLOR_CIRCLE)
                for (anchor in anchors) {
                    addCross(lines, MeasureGeometry.center(anchor.pos), COLOR_CIRCLE, 0.1)
                }
                if (!shape.radiusInitialized) return
                addPlanarLoop(lines, origin, uVec, vVec, shape.radius, shape.radius, COLOR_CIRCLE)
                val geometry = MeasureState.shapeGeometry(mode) ?: return
                if (!geometry.degraded) addShellMarkers(lines, geometry.shell, COLOR_CIRCLE)
            }

            MeasureMode.ELLIPSE -> {
                val (uAxis, vAxis) = MeasureGeometry.planeAxes(centerAnchor.face)
                val origin = centerPoint.add(stepVec(centerAnchor.face))
                val uVec = stepVec(uAxis)
                val vVec = stepVec(vAxis)
                val aVec = uVec.scale(shape.axisU).add(vVec.scale(shape.axisV))
                val bVec = uVec.scale(-shape.axisV).add(vVec.scale(shape.axisU))
                addPlaneCross(lines, origin, aVec, bVec, COLOR_ELLIPSE)
                for (anchor in anchors) {
                    addCross(lines, MeasureGeometry.center(anchor.pos), COLOR_ELLIPSE, 0.1)
                }
                if (!shape.aInitialized) return
                val a = shape.semiA
                val b = shape.semiB
                addLine(lines, origin, origin.add(aVec.scale(a)), COLOR_ELLIPSE, 1.8F)
                addLine(lines, origin, origin.add(bVec.scale(b)), COLOR_ELLIPSE, 1.8F)
                labels.add(
                    Label3(
                        origin.add(aVec.scale(a)).add(0.0, 0.25, 0.0),
                        MeasureLang.axisLabel(MeasureLang.axisName(0).string, MeasureReadouts.fmt2(a)).string,
                        COLOR_LABEL
                    )
                )
                labels.add(
                    Label3(
                        origin.add(bVec.scale(b)).add(0.0, 0.25, 0.0),
                        MeasureLang.axisLabel(MeasureLang.axisName(1).string, MeasureReadouts.fmt2(b)).string,
                        COLOR_LABEL
                    )
                )
                addPlanarLoop(lines, origin, aVec, bVec, a, b, COLOR_ELLIPSE)
                val geometry = MeasureState.shapeGeometry(mode) ?: return
                if (!geometry.degraded) addShellMarkers(lines, geometry.shell, COLOR_ELLIPSE)
            }

            MeasureMode.SPHERE -> {
                addCross(lines, centerPoint, COLOR_SPHERE, 0.25)
                val geometry = MeasureState.shapeGeometry(mode) ?: return
                if (geometry.degraded) addSphereRings(lines, centerPoint, shape.radius)
                else addShellMarkers(lines, geometry.shell, COLOR_SPHERE)
            }

            else -> Unit
        }
    }

    private fun stepVec(direction: Direction): Vec3 =
        Vec3(direction.stepX.toDouble(), direction.stepY.toDouble(), direction.stepZ.toDouble())

    private fun addLine(lines: MutableList<Line3>, a: Vec3, b: Vec3, color: Int, width: Float) {
        lines.add(Line3(a, b, color, width))
    }

    private fun addCross(lines: MutableList<Line3>, center: Vec3, color: Int, half: Double) {
        addLine(lines, center.add(-half, 0.0, 0.0), center.add(half, 0.0, 0.0), color, 1.6F)
        addLine(lines, center.add(0.0, -half, 0.0), center.add(0.0, half, 0.0), color, 1.6F)
        addLine(lines, center.add(0.0, 0.0, -half), center.add(0.0, 0.0, half), color, 1.6F)
    }

    private fun addPlaneCross(lines: MutableList<Line3>, origin: Vec3, uVec: Vec3, vVec: Vec3, color: Int) {
        addLine(lines, origin.add(uVec.scale(-0.25)), origin.add(uVec.scale(0.25)), color, 1.6F)
        addLine(lines, origin.add(vVec.scale(-0.25)), origin.add(vVec.scale(0.25)), color, 1.6F)
    }

    private fun addAxisBox(lines: MutableList<Line3>, x0: Double, y0: Double, z0: Double, x1: Double, y1: Double, z1: Double) {
        val width = 2.0F
        addLine(lines, Vec3(x0, y0, z0), Vec3(x1, y0, z0), COLOR_X, width)
        addLine(lines, Vec3(x0, y1, z0), Vec3(x1, y1, z0), COLOR_X, width)
        addLine(lines, Vec3(x0, y0, z1), Vec3(x1, y0, z1), COLOR_X, width)
        addLine(lines, Vec3(x0, y1, z1), Vec3(x1, y1, z1), COLOR_X, width)
        addLine(lines, Vec3(x0, y0, z0), Vec3(x0, y1, z0), COLOR_Y, width)
        addLine(lines, Vec3(x1, y0, z0), Vec3(x1, y1, z0), COLOR_Y, width)
        addLine(lines, Vec3(x0, y0, z1), Vec3(x0, y1, z1), COLOR_Y, width)
        addLine(lines, Vec3(x1, y0, z1), Vec3(x1, y1, z1), COLOR_Y, width)
        addLine(lines, Vec3(x0, y0, z0), Vec3(x0, y0, z1), COLOR_Z, width)
        addLine(lines, Vec3(x1, y0, z0), Vec3(x1, y0, z1), COLOR_Z, width)
        addLine(lines, Vec3(x0, y1, z0), Vec3(x0, y1, z1), COLOR_Z, width)
        addLine(lines, Vec3(x1, y1, z0), Vec3(x1, y1, z1), COLOR_Z, width)
    }

    private fun addBoxDimLabels(
        labels: MutableList<Label3>,
        x0: Double, y0: Double, z0: Double,
        x1: Double, y1: Double, z1: Double,
        spanX: Int, spanY: Int, spanZ: Int
    ) {
        val midX = (x0 + x1) / 2.0
        val midY = (y0 + y1) / 2.0
        val midZ = (z0 + z1) / 2.0
        labels.add(Label3(Vec3(midX, y0 - 0.25, z0), "X $spanX", COLOR_TEXT))
        labels.add(Label3(Vec3(x0 - 0.35, midY, z0), "Y $spanY", COLOR_TEXT))
        labels.add(Label3(Vec3(x0, y0 - 0.25, midZ), "Z $spanZ", COLOR_TEXT))
    }

    private fun addShellMarkers(lines: MutableList<Line3>, shell: List<net.minecraft.core.BlockPos>, color: Int) {
        for (pos in shell) {
            val x0 = pos.x.toDouble()
            val y0 = pos.y.toDouble()
            val z0 = pos.z.toDouble()
            val x1 = x0 + 1.0
            val y1 = y0 + 1.0
            val z1 = z0 + 1.0
            addLine(lines, Vec3(x0, y0, z0), Vec3(x1, y0, z0), color, 1.5F)
            addLine(lines, Vec3(x0, y1, z0), Vec3(x1, y1, z0), color, 1.5F)
            addLine(lines, Vec3(x0, y0, z1), Vec3(x1, y0, z1), color, 1.5F)
            addLine(lines, Vec3(x0, y1, z1), Vec3(x1, y1, z1), color, 1.5F)
            addLine(lines, Vec3(x0, y0, z0), Vec3(x0, y1, z0), color, 1.5F)
            addLine(lines, Vec3(x1, y0, z0), Vec3(x1, y1, z0), color, 1.5F)
            addLine(lines, Vec3(x0, y0, z1), Vec3(x0, y1, z1), color, 1.5F)
            addLine(lines, Vec3(x1, y0, z1), Vec3(x1, y1, z1), color, 1.5F)
            addLine(lines, Vec3(x0, y0, z0), Vec3(x0, y0, z1), color, 1.5F)
            addLine(lines, Vec3(x1, y0, z0), Vec3(x1, y0, z1), color, 1.5F)
            addLine(lines, Vec3(x0, y1, z0), Vec3(x0, y1, z1), color, 1.5F)
            addLine(lines, Vec3(x1, y1, z0), Vec3(x1, y1, z1), color, 1.5F)
        }
    }

    private fun addPlanarLoop(
        lines: MutableList<Line3>,
        origin: Vec3,
        uVec: Vec3,
        vVec: Vec3,
        a: Double,
        b: Double,
        color: Int
    ) {
        val samples = 128
        var prev: Vec3? = null
        for (i in 0..samples) {
            val angle = Math.PI * 2.0 * i / samples
            val point = origin.add(uVec.scale(a * cos(angle))).add(vVec.scale(b * sin(angle)))
            prev?.let { addLine(lines, it, point, color, 2.5F) }
            prev = point
        }
    }

    private fun addSphereRings(lines: MutableList<Line3>, center: Vec3, radius: Double) {
        val samples = 96
        for (plane in 0..2) {
            var prev: Vec3? = null
            for (i in 0..samples) {
                val t = Math.PI * 2.0 * i / samples
                val c = cos(t) * radius
                val s = sin(t) * radius
                val point = when (plane) {
                    0 -> center.add(c, s, 0.0)
                    1 -> center.add(c, 0.0, s)
                    else -> center.add(0.0, c, s)
                }
                prev?.let { addLine(lines, it, point, COLOR_SPHERE, 2.5F) }
                prev = point
            }
        }
    }

    private fun submitLabel(
        poseStack: PoseStack,
        collector: SubmitNodeCollector,
        camPos: Vec3,
        orientation: Quaternionf,
        label: Label3,
        displayMode: Font.DisplayMode
    ) {
        val font = mc.font
        val sequence = Language.getInstance().getVisualOrder(FormattedText.of(label.text))
        val width = font.width(sequence)
        poseStack.pushPose()
        poseStack.translate(
            (label.pos.x - camPos.x).toFloat(),
            (label.pos.y - camPos.y).toFloat(),
            (label.pos.z - camPos.z).toFloat()
        )
        poseStack.rotate(orientation)
        poseStack.scale(LABEL_SCALE, -LABEL_SCALE, LABEL_SCALE)
        collector.submitText(
            poseStack,
            -width / 2.0F,
            -font.lineHeight / 2.0F,
            sequence,
            true,
            displayMode,
            FULL_BRIGHT,
            label.color,
            COLOR_LABEL_BACKGROUND,
            0
        )
        poseStack.popPose()
    }
}
