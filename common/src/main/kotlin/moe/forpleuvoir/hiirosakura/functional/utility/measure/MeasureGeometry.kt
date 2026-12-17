package moe.forpleuvoir.hiirosakura.functional.utility.measure

import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.world.phys.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * 测量工具的纯计算部分:距离、角度、面积体积指标与形状壳格集合。
 *
 * 锚点均为方块格坐标,长度单位为格。
 */
object MeasureGeometry {

    data class SegmentMetrics(val dx: Int, val dy: Int, val dz: Int) {
        val cellsX: Int get() = abs(dx) + 1
        val cellsY: Int get() = abs(dy) + 1
        val cellsZ: Int get() = abs(dz) + 1
        val horizontal: Double get() = hypot(dx.toDouble(), dz.toDouble())
        val spatial: Double get() = sqrt(dx.toDouble() * dx + dy.toDouble() * dy + dz.toDouble() * dz)
    }

    data class BoxMetrics(val w: Int, val h: Int, val d: Int) {
        val baseArea: Long get() = w.toLong() * d
        val volume: Long get() = w.toLong() * h * d
        val surfaceArea: Long get() = 2L * (w.toLong() * d + w.toLong() * h + h.toLong() * d)
    }

    data class AngleMetrics(val degrees: Double, val arm1: Double, val arm2: Double)

    data class ShapeGeometry(val shell: List<BlockPos>, val shellCount: Int, val degraded: Boolean)

    fun center(pos: BlockPos): Vec3 = Vec3(pos.x + 0.5, pos.y + 0.5, pos.z + 0.5)

    fun segment(a: BlockPos, b: BlockPos): SegmentMetrics =
        SegmentMetrics(b.x - a.x, b.y - a.y, b.z - a.z)

    fun box(a: BlockPos, b: BlockPos): BoxMetrics =
        BoxMetrics(abs(b.x - a.x) + 1, abs(b.y - a.y) + 1, abs(b.z - a.z) + 1)

    fun spatialDistance(a: BlockPos, b: BlockPos): Double {
        val dx = (b.x - a.x).toDouble()
        val dy = (b.y - a.y).toDouble()
        val dz = (b.z - a.z).toDouble()
        return sqrt(dx * dx + dy * dy + dz * dz)
    }

    fun angle(vertex: BlockPos, p1: BlockPos, p2: BlockPos): AngleMetrics? {
        val ax = (p1.x - vertex.x).toDouble()
        val ay = (p1.y - vertex.y).toDouble()
        val az = (p1.z - vertex.z).toDouble()
        val bx = (p2.x - vertex.x).toDouble()
        val by = (p2.y - vertex.y).toDouble()
        val bz = (p2.z - vertex.z).toDouble()
        val arm1 = sqrt(ax * ax + ay * ay + az * az)
        val arm2 = sqrt(bx * bx + by * by + bz * bz)
        if (arm1 <= 0.0 || arm2 <= 0.0) return null
        val cosine = ((ax * bx + ay * by + az * bz) / (arm1 * arm2)).coerceIn(-1.0, 1.0)
        return AngleMetrics(Math.toDegrees(acos(cosine)), arm1, arm2)
    }

    /**
     * 形状平面内的两个正交网格轴,按命中面法线所在轴选取。
     */
    fun planeAxes(face: Direction): Pair<Direction, Direction> = when (face.axis) {
        Direction.Axis.Y -> Direction.EAST to Direction.SOUTH
        Direction.Axis.X -> Direction.SOUTH to Direction.UP
        else -> Direction.EAST to Direction.UP
    }

    fun inPlaneComponents(center: BlockPos, rim: BlockPos, face: Direction): Pair<Int, Int> {
        val (uAxis, vAxis) = planeAxes(face)
        val dx = rim.x - center.x
        val dy = rim.y - center.y
        val dz = rim.z - center.z
        val u = dx * uAxis.stepX + dy * uAxis.stepY + dz * uAxis.stepZ
        val v = dx * vAxis.stepX + dy * vAxis.stepY + dz * vAxis.stepZ
        return u to v
    }

    fun inPlaneRadius(center: BlockPos, rim: BlockPos, face: Direction): Double {
        val (u, v) = inPlaneComponents(center, rim, face)
        return hypot(u.toDouble(), v.toDouble())
    }

    fun inPlaneDistance(center: BlockPos, rim: BlockPos, face: Direction): Double =
        inPlaneRadius(center, rim, face)

    fun computeShape(
        mode: MeasureMode,
        center: BlockPos,
        face: Direction,
        radius: Double,
        a: Double,
        b: Double,
        maxMarkers: Int,
        axisU: Double = 1.0,
        axisV: Double = 0.0
    ): ShapeGeometry = when (mode) {
        MeasureMode.CIRCLE -> planarShell(center, face, radius, radius, maxMarkers, 1.0, 0.0)
        MeasureMode.ELLIPSE -> planarShell(center, face, a, b, maxMarkers, axisU, axisV)
        MeasureMode.SPHERE -> sphereShell(center, radius, maxMarkers)
        else -> ShapeGeometry(emptyList(), 0, false)
    }

    /**
     * 圆/椭圆壳格:位于首锚点命中面外侧一层,格中心满足椭圆不等式且在集合内、至少一个四邻域格不在集合内。
     */
    private fun planarShell(
        center: BlockPos,
        face: Direction,
        a: Double,
        b: Double,
        maxMarkers: Int,
        axisU: Double,
        axisV: Double
    ): ShapeGeometry {
        val (uAxis, vAxis) = planeAxes(face)
        val ux = uAxis.stepX
        val uy = uAxis.stepY
        val uz = uAxis.stepZ
        val vx = vAxis.stepX
        val vy = vAxis.stepY
        val vz = vAxis.stepZ
        val fx = face.stepX
        val fy = face.stepY
        val fz = face.stepZ
        val a2 = a * a
        val b2 = b * b
        val perpU = -axisV
        val perpV = axisU
        val maxU = ceil(hypot(a * axisU, b * perpU)).toInt().coerceAtLeast(0)
        val maxV = ceil(hypot(a * axisV, b * perpV)).toInt().coerceAtLeast(0)
        fun inside(u: Int, v: Int): Boolean {
            val x = u * axisU + v * axisV
            val y = u * perpU + v * perpV
            return (x * x) / a2 + (y * y) / b2 <= 1.0 + 1e-9
        }
        val shell = ArrayList<BlockPos>()
        for (u in -maxU..maxU) {
            for (v in -maxV..maxV) {
                if (!inside(u, v)) continue
                if (inside(u + 1, v) && inside(u - 1, v) && inside(u, v + 1) && inside(u, v - 1)) continue
                shell.add(
                    BlockPos(
                        center.x + u * ux + v * vx + fx,
                        center.y + u * uy + v * vy + fy,
                        center.z + u * uz + v * vz + fz,
                    )
                )
            }
        }
        return if (shell.size > maxMarkers) ShapeGeometry(emptyList(), shell.size, true)
        else ShapeGeometry(shell, shell.size, false)
    }

    /**
     * 球壳格:相对球心的整数格偏移满足球不等式且至少一个六邻域格不在集合内。
     * 估算壳格数超过上限时不枚举,直接返回降级结果。
     */
    private fun sphereShell(center: BlockPos, radius: Double, maxMarkers: Int): ShapeGeometry {
        if (4.0 * PI * radius * radius > maxMarkers) return ShapeGeometry(emptyList(), 0, true)
        val r2 = radius * radius
        val lim = ceil(radius).toInt().coerceAtLeast(0)
        fun inside(u: Int, v: Int, w: Int): Boolean =
            u.toDouble() * u + v.toDouble() * v + w.toDouble() * w <= r2 + 1e-9
        val shell = ArrayList<BlockPos>()
        for (u in -lim..lim) {
            for (v in -lim..lim) {
                for (w in -lim..lim) {
                    if (!inside(u, v, w)) continue
                    if (inside(u + 1, v, w) && inside(u - 1, v, w) && inside(u, v + 1, w) &&
                        inside(u, v - 1, w) && inside(u, v, w + 1) && inside(u, v, w - 1)
                    ) continue
                    shell.add(BlockPos(center.x + u, center.y + v, center.z + w))
                }
            }
        }
        return if (shell.size > maxMarkers) ShapeGeometry(emptyList(), shell.size, true)
        else ShapeGeometry(shell, shell.size, false)
    }
}

/**
 * 按形状参数缓存最近一次计算的壳格集合。
 */
object MeasureShapeCache {

    private data class Key(
        val mode: MeasureMode,
        val center: BlockPos,
        val face: Direction,
        val radius: Double,
        val a: Double,
        val b: Double,
        val maxMarkers: Int,
        val axisU: Double,
        val axisV: Double,
    )

    private var key: Key? = null
    private var cached: MeasureGeometry.ShapeGeometry? = null

    fun geometry(
        mode: MeasureMode,
        center: BlockPos,
        face: Direction,
        radius: Double,
        a: Double,
        b: Double,
        maxMarkers: Int,
        axisU: Double = 1.0,
        axisV: Double = 0.0
    ): MeasureGeometry.ShapeGeometry {
        val next = Key(mode, center, face, radius, a, b, maxMarkers, axisU, axisV)
        if (next == key) cached?.let { return it }
        val computed = MeasureGeometry.computeShape(mode, center, face, radius, a, b, maxMarkers, axisU, axisV)
        key = next
        cached = computed
        return computed
    }
}
