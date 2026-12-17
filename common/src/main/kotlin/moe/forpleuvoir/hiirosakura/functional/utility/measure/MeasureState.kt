package moe.forpleuvoir.hiirosakura.functional.utility.measure

import androidx.compose.runtime.mutableIntStateOf
import moe.forpleuvoir.hiirosakura.lang.MeasureLang
import moe.forpleuvoir.ibukigourd.util.mc
import net.minecraft.client.multiplayer.ClientLevel
import net.minecraft.world.item.ItemStack
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.HitResult
import java.util.EnumMap
import java.util.EnumSet

/**
 * 各测量工具互不共享的运行时状态:激活态、激活物品、锚点、形状尺寸与轮盘临时赋予的物品能力。
 *
 * 所有方法在客户端主线程调用;切换所在世界或维度时清空全部运行时状态。
 */
object MeasureState {

    const val DEFAULT_RADIUS = 4.0
    const val MIN_RADIUS = 0.5
    const val HARD_MAX_RADIUS = 512.0
    const val MAX_DISTANCE_POINTS = 64

    private val activeModes = EnumSet.noneOf(MeasureMode::class.java)

    /**
     * 每个已激活工具当前绑定的物品栈;仅由轮盘赋予时更新,仅当前会话有效。
     */
    private val activeStacks = EnumMap<MeasureMode, ItemStack>(MeasureMode::class.java)

    private val anchorsByMode = EnumMap<MeasureMode, MutableList<MeasureAnchor>>(MeasureMode::class.java)
    private val shapeStates = EnumMap<MeasureMode, ShapeState>(MeasureMode::class.java)

    private var lastLevel: ClientLevel? = null
    private val hudRevisionState = mutableIntStateOf(0)

    /**
     * HUD 与轮盘内容的响应式版本号,任一影响显示的状态变化时递增。
     */
    val hudRevision: Int get() = hudRevisionState.intValue

    private fun bumpHud() {
        hudRevisionState.intValue++
    }

    private fun notify(text: String) = MeasureNotices.toast(text)

    fun shapeState(mode: MeasureMode): ShapeState = shapeStates.getOrPut(mode) { ShapeState() }

    private fun mutableAnchors(mode: MeasureMode): MutableList<MeasureAnchor> =
        anchorsByMode.getOrPut(mode) { mutableListOf() }

    fun anchors(mode: MeasureMode): List<MeasureAnchor> = anchorsByMode[mode] ?: emptyList()

    fun isActive(mode: MeasureMode): Boolean = activeModes.contains(mode)

    fun activeModes(): List<MeasureMode> = MeasureMode.entries.filter { activeModes.contains(it) }

    fun isShapeMode(mode: MeasureMode): Boolean =
        mode == MeasureMode.CIRCLE || mode == MeasureMode.ELLIPSE || mode == MeasureMode.SPHERE

    /**
     * 当前手持物品解析出的已激活工具模式(仅来自轮盘赋予的绑定物品栈)。
     */
    fun heldTool(): MeasureMode? = MeasureItemTrigger.resolveHeldTool()

    /**
     * 当前手持物品解析出的已激活工具;否则弹出提示并返回 null。
     */
    fun activeHeldMode(): MeasureMode? {
        val mode = heldTool()
        if (mode == null) {
            notify(MeasureLang.hintNoTool().string)
            return null
        }
        return mode
    }

    /**
     * 已激活工具中轮盘绑定物品栈与给定物品栈哈希相同的模式;不存在时返回 null。
     */
    fun modeForStack(stack: ItemStack): MeasureMode? {
        if (stack.isEmpty) return null
        val hash = stackHash(stack)
        return activeModes.firstOrNull { mode ->
            activeStacks[mode]?.let { !it.isEmpty && stackHash(it) == hash } == true
        }
    }

    private fun stackHash(stack: ItemStack): Int = ItemStack.hashItemAndComponents(stack)

    /**
     * 轮盘展示用:已激活工具当前绑定的物品栈;未激活或空手绑定时为 null。
     */
    fun wheelBoundStack(mode: MeasureMode): ItemStack? =
        if (activeModes.contains(mode)) activeStacks[mode] else null

    /**
     * 轮盘选中模式:把当前手持物品栈绑定到该工具并立即激活,同时清空该工具自己的旧锚点与形状尺寸。
     * 若手持物品栈已经是该工具当前绑定物品(哈希相同),则改为关闭该工具。
     */
    fun selectFromWheel(mode: MeasureMode) {
        val player = mc.player
        val held = player?.mainHandItem?.takeIf { !it.isEmpty } ?: player?.offhandItem?.takeIf { !it.isEmpty }
        val hash = held?.let(::stackHash)
        if (hash != null) {
            for (other in activeModes.toList()) {
                val otherHash = activeStacks[other]?.takeIf { !it.isEmpty }?.let(::stackHash)
                if (other != mode && otherHash == hash) {
                    activeModes.remove(other)
                    activeStacks.remove(other)
                    resetMode(other)
                }
            }
        }
        val modeHash = activeStacks[mode]?.takeIf { !it.isEmpty }?.let(::stackHash)
        if (activeModes.contains(mode) && hash != null && modeHash == hash) {
            deactivateMode(mode)
        } else {
            resetMode(mode)
            activeModes.add(mode)
            if (held != null) activeStacks[mode] = held.copy() else activeStacks.remove(mode)
            bumpHud()
        }
    }

    private fun deactivateMode(mode: MeasureMode) {
        activeModes.remove(mode)
        activeStacks.remove(mode)
        resetMode(mode)
        bumpHud()
        notify(MeasureLang.hintClosedMode(MeasureLang.modeName(mode).string).string)
    }

    private fun clampRadius(value: Double): Double =
        value.coerceIn(MIN_RADIUS, Measurement.maxRadius.coerceIn(1, HARD_MAX_RADIUS.toInt()).toDouble())

    fun addAnchor(mode: MeasureMode, hit: BlockHitResult) {
        val list = mutableAnchors(mode)
        val pos = hit.blockPos.immutable()
        if (list.lastOrNull()?.pos == pos) {
            notify(MeasureLang.hintDuplicate().string)
            return
        }
        when (mode) {
            MeasureMode.DISTANCE -> {
                if (list.size >= MAX_DISTANCE_POINTS) {
                    notify(MeasureLang.hintFull().string)
                    return
                }
                list.add(MeasureAnchor(pos, hit.direction))
                bumpHud()
            }

            MeasureMode.ANGLE -> {
                if (list.size >= 3) {
                    notify(MeasureLang.hintFull().string)
                    return
                }
                list.add(MeasureAnchor(pos, hit.direction))
                bumpHud()
            }

            MeasureMode.AREA_VOLUME -> {
                if (list.size >= 2) {
                    notify(MeasureLang.hintFull().string)
                    return
                }
                list.add(MeasureAnchor(pos, hit.direction))
                bumpHud()
            }

            MeasureMode.CIRCLE, MeasureMode.SPHERE -> {
                val shape = shapeState(mode)
                when (list.size) {
                    0 -> {
                        list.add(MeasureAnchor(pos, hit.direction))
                        shape.resetCircleLike()
                        bumpHud()
                    }

                    1 -> {
                        val center = list[0]
                        val radius = if (mode == MeasureMode.CIRCLE)
                            MeasureGeometry.inPlaneRadius(center.pos, pos, center.face)
                        else MeasureGeometry.spatialDistance(center.pos, pos)
                        list.add(MeasureAnchor(pos, hit.direction))
                        shape.radius = clampRadius(radius)
                        shape.radiusInitialized = true
                        bumpHud()
                    }

                    else -> notify(MeasureLang.hintFull().string)
                }
            }

            MeasureMode.ELLIPSE -> {
                val shape = shapeState(mode)
                when (list.size) {
                    0 -> {
                        list.add(MeasureAnchor(pos, hit.direction))
                        shape.resetEllipse()
                        bumpHud()
                    }

                    1 -> {
                        val center = list[0]
                        val (du, dv) = MeasureGeometry.inPlaneComponents(center.pos, pos, center.face)
                        val distance = MeasureGeometry.inPlaneDistance(center.pos, pos, center.face)
                        list.add(MeasureAnchor(pos, hit.direction))
                        shape.semiA = clampRadius(distance)
                        shape.semiB = shape.semiA
                        shape.aInitialized = true
                        shape.bInitialized = true
                        shape.activeAxis = 1
                        if (distance > 1e-9) {
                            shape.axisU = du / distance
                            shape.axisV = dv / distance
                        } else {
                            shape.axisU = 1.0
                            shape.axisV = 0.0
                        }
                        bumpHud()
                    }

                    2 -> {
                        val center = list[0]
                        list.add(MeasureAnchor(pos, hit.direction))
                        shape.semiB = clampRadius(MeasureGeometry.inPlaneDistance(center.pos, pos, center.face))
                        shape.bInitialized = true
                        shape.activeAxis = 1
                        bumpHud()
                    }

                    else -> notify(MeasureLang.hintFull().string)
                }
            }
        }
    }

    /**
     * 清除准星指向方块上的锚点(鼠标目标点),覆盖所有已激活工具;返回是否有锚点被移除。
     */
    fun clearTargetAnchor(): Boolean {
        val hit = mc.hitResult as? BlockHitResult
        if (hit == null || hit.type != HitResult.Type.BLOCK) return false
        val pos = hit.blockPos
        var removed = false
        for (mode in MeasureMode.entries) {
            if (!activeModes.contains(mode)) continue
            val list = anchorsByMode[mode] ?: continue
            val index = list.indexOfFirst { it.pos == pos }
            if (index < 0) continue
            if (isShapeMode(mode) && index == 0) {
                list.clear()
                resetShape(mode)
            } else {
                list.removeAt(index)
                if (list.isEmpty()) resetShape(mode)
            }
            removed = true
        }
        if (removed) {
            bumpHud()
            notify(MeasureLang.hintTargetCleared().string)
        }
        return removed
    }

    /**
     * 清除所有已激活工具的锚点与形状尺寸;返回是否有锚点被移除。
     */
    fun clearAllAnchors(): Boolean {
        val hadAny = activeModes.any { (anchorsByMode[it]?.isNotEmpty() == true) }
        anchorsByMode.clear()
        shapeStates.clear()
        if (hadAny) {
            bumpHud()
            notify(MeasureLang.hintAnchorsCleared().string)
        }
        return hadAny
    }

    /**
     * 按配置步长调整当前手持工具解析出的工具的数值半径或椭圆当前半轴。
     */
    fun adjustRadius(direction: Int) {
        val mode = activeHeldMode() ?: return
        if (!isShapeMode(mode)) return
        if (mutableAnchors(mode).isEmpty()) {
            notify(MeasureLang.hintNoCenter().string)
            return
        }
        val delta = Measurement.radiusStep.coerceAtLeast(1).toDouble() * direction
        val shape = shapeState(mode)
        when (mode) {
            MeasureMode.CIRCLE, MeasureMode.SPHERE -> {
                shape.radius = clampRadius(shape.radius + delta)
                shape.radiusInitialized = true
            }

            MeasureMode.ELLIPSE -> {
                if (shape.activeAxis == 0) {
                    shape.semiA = clampRadius(shape.semiA + delta)
                    shape.aInitialized = true
                } else {
                    shape.semiB = clampRadius(shape.semiB + delta)
                    shape.bInitialized = true
                }
            }

            else -> Unit
        }
        bumpHud()
    }

    fun switchEllipseAxis() {
        val mode = activeHeldMode() ?: return
        if (mode != MeasureMode.ELLIPSE) return
        val shape = shapeState(MeasureMode.ELLIPSE)
        shape.activeAxis = 1 - shape.activeAxis
        bumpHud()
        notify(MeasureLang.hintAxis(MeasureLang.axisName(shape.activeAxis).string).string)
    }

    private fun resetShape(mode: MeasureMode) {
        if (!isShapeMode(mode)) return
        val shape = shapeState(mode)
        if (mode == MeasureMode.ELLIPSE) shape.resetEllipse() else shape.resetCircleLike()
    }

    /**
     * 清空指定模式自己的锚点与形状尺寸,其它模式保持不变。
     */
    private fun resetMode(mode: MeasureMode) {
        anchorsByMode.remove(mode)
        shapeStates.remove(mode)
    }

    /**
     * 指定模式已初始化完成的形状壳格集合;未锚定首点或尺寸尚未确定时为 null。
     */
    fun shapeGeometry(mode: MeasureMode): MeasureGeometry.ShapeGeometry? {
        if (!isShapeMode(mode)) return null
        val list = anchorsByMode[mode] ?: return null
        val center = list.firstOrNull()?.pos ?: return null
        val face = list[0].face
        val shape = shapeState(mode)
        val maxMarkers = Measurement.maxShapeMarkers
        return when (mode) {
            MeasureMode.CIRCLE ->
                if (!shape.radiusInitialized) null
                else MeasureShapeCache.geometry(mode, center, face, shape.radius, 0.0, 0.0, maxMarkers)

            MeasureMode.ELLIPSE ->
                if (!(shape.aInitialized && shape.bInitialized)) null
                else MeasureShapeCache.geometry(
                    mode,
                    center,
                    face,
                    0.0,
                    shape.semiA,
                    shape.semiB,
                    maxMarkers,
                    shape.axisU,
                    shape.axisV,
                )

            MeasureMode.SPHERE ->
                if (!shape.radiusInitialized) null
                else MeasureShapeCache.geometry(mode, center, face, shape.radius, 0.0, 0.0, maxMarkers)

            else -> null
        }
    }

    /**
     * 每客户端刻调用:所在世界或维度变化时清空全部锚点、激活态与临时赋予。
     */
    @JvmStatic
    fun tick() {
        val level = mc.level
        if (level !== lastLevel) {
            lastLevel = level
            resetAll()
        }
        MeasureItemTrigger.tick()
    }

    private fun resetAll() {
        activeModes.clear()
        activeStacks.clear()
        anchorsByMode.clear()
        shapeStates.clear()
        bumpHud()
    }
}

/**
 * 圆形、椭圆、球形的数值尺寸状态。
 */
class ShapeState {
    var radius = MeasureState.DEFAULT_RADIUS
    var radiusInitialized = false
    var semiA = MeasureState.DEFAULT_RADIUS
    var semiB = MeasureState.DEFAULT_RADIUS
    var aInitialized = false
    var bInitialized = false
    var activeAxis = 0
    var axisU = 1.0
    var axisV = 0.0

    fun resetCircleLike() {
        radius = MeasureState.DEFAULT_RADIUS
        radiusInitialized = false
    }

    fun resetEllipse() {
        semiA = MeasureState.DEFAULT_RADIUS
        semiB = MeasureState.DEFAULT_RADIUS
        aInitialized = false
        bInitialized = false
        activeAxis = 0
        axisU = 1.0
        axisV = 0.0
    }
}
