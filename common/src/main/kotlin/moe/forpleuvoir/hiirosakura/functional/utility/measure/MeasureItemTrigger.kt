package moe.forpleuvoir.hiirosakura.functional.utility.measure

import moe.forpleuvoir.ibukigourd.input.InputHandler
import moe.forpleuvoir.ibukigourd.util.mc
import net.minecraft.world.item.ItemStack

/**
 * 测量工具的鼠标交互:
 * - 无修饰键右键:手持已激活工具的绑定物品时在准星命中方块上锚定一点并取消原版右键。
 * - 测量修饰键 + 右键:清除准星指向方块上的锚点(鼠标目标点),存在激活工具时取消原版右键。
 * - 测量修饰键 + 左键:清除所有已激活工具的全部锚点,存在激活工具时取消原版左键与持续破坏。
 * - 测量修饰键 + 滚轮:上滚增大、下滚减小当前手持形状工具的半径或当前半轴,并取消原版快捷栏切换。
 * - 测量修饰键 + 鼠标中键:切换椭圆当前调整的半轴,并取消原版中键选取方块。
 * - 解析到未激活工具的物品不拦截原版操作。
 */
object MeasureItemTrigger {

    private var useHandled = false

    @JvmStatic
    fun tick() {
        if (!mc.options.keyUse.isDown) useHandled = false
    }

    /**
     * @return true 表示本次右键应由测量工具消费并取消原版行为
     */
    @JvmStatic
    fun tryTrigger(mainHand: ItemStack, offHand: ItemStack): Boolean {
        if (isModifierHeldWithActiveTool()) {
            if (!useHandled) {
                useHandled = true
                MeasureState.clearTargetAnchor()
            }
            return true
        }
        val matched = matchStack(mainHand) ?: matchStack(offHand) ?: return false
        if (!MeasureState.isActive(matched.first)) return false
        if (!useHandled) {
            useHandled = true
            MeasureTargeting.anchorAtCrosshair(matched.first)
        }
        return true
    }

    /**
     * 测量修饰键按住时,根据滚轮方向调整当前手持已激活形状工具的半径或当前半轴。
     *
     * @return true 表示本次滚轮事件已被测量工具消费并取消原版快捷栏切换
     */
    @JvmStatic
    fun tryModifierScroll(yoffset: Double): Boolean {
        if (yoffset == 0.0 || !InputHandler.wasKeyPressed(Measurement.modifier)) return false
        val mode = resolveHeldTool() ?: return false
        if (!MeasureState.isActive(mode) || !MeasureState.isShapeMode(mode)) return false
        MeasureState.adjustRadius(if (yoffset > 0.0) 1 else -1)
        return true
    }

    /**
     * 测量修饰键按住时,鼠标中键切换当前手持已激活椭圆工具的调整半轴。
     *
     * @return true 表示本次中键按下已被测量工具消费并取消原版选取方块
     */
    @JvmStatic
    fun tryModifierMiddleClick(): Boolean {
        if (!InputHandler.wasKeyPressed(Measurement.modifier)) return false
        val mode = resolveHeldTool() ?: return false
        if (mode != MeasureMode.ELLIPSE || !MeasureState.isActive(mode)) return false
        MeasureState.switchEllipseAxis()
        return true
    }

    /**
     * @return true 表示本次左键应由清除组合消费并取消原版攻击
     */
    @JvmStatic
    fun tryModifierLeftClick(): Boolean {
        if (!isModifierHeldWithActiveTool()) return false
        MeasureState.clearAllAnchors()
        return true
    }

    /**
     * 是否处于"测量修饰键按住且存在已激活工具"状态;此时取消原版左键攻击与持续破坏。
     */
    @JvmStatic
    fun isModifierHeldWithActiveTool(): Boolean =
        MeasureState.activeModes().isNotEmpty() && InputHandler.wasKeyPressed(Measurement.modifier)

    private fun matchStack(stack: ItemStack): Pair<MeasureMode, ItemStack>? {
        val mode = resolveStack(stack) ?: return null
        return mode to stack
    }

    /**
     * 当前手持物品解析出的工具模式,主手优先、副手其次。
     */
    @JvmStatic
    fun resolveHeldTool(): MeasureMode? {
        val player = mc.player ?: return null
        return resolveStack(player.mainHandItem) ?: resolveStack(player.offhandItem)
    }

    /**
     * 单个物品堆解析出的已激活工具模式;仅由轮盘赋予的物品栈哈希绑定决定。
     */
    @JvmStatic
    fun resolveStack(stack: ItemStack): MeasureMode? {
        if (stack.isEmpty) return null
        return MeasureState.modeForStack(stack)
    }
}
