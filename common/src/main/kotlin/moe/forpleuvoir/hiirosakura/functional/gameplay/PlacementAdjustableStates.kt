package moe.forpleuvoir.hiirosakura.functional.gameplay

import net.minecraft.util.StringRepresentable
import net.minecraft.world.level.block.BarrelBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.level.block.state.properties.BlockStateProperties
import net.minecraft.world.level.block.state.properties.Property

/**
 * 放置后可经使用交互逐档改写、因而可随锁定形态一并预选的方块属性。
 *
 * 只登记原版交互确实会循环的属性:中继器 `delay`、比较器 `mode`、音符盒 `note`、
 * 门/活板门/栅栏门 `open`、阳光探测器 `inverted`。
 * 界面把它们作为与方向分离的独立选择区,放置后按实际状态逐档点击推进到锁定取值。
 */
internal object PlacementAdjustableStates {

    private val PROPERTIES: Set<Property<*>> = setOf(
        BlockStateProperties.DELAY,
        BlockStateProperties.MODE_COMPARATOR,
        BlockStateProperties.NOTE,
        BlockStateProperties.OPEN,
        BlockStateProperties.INVERTED,
    )

    /**
     * [state] 上属于可调属性的项,按状态定义中的顺序。
     * 木桶的 `open` 由方块实体维护、交互是打开界面,不参与预选。
     */
    fun propertiesOf(state: BlockState): List<Property<*>> {
        val properties = state.properties.filter { it in PROPERTIES }
        if (state.block !is BarrelBlock) return properties
        return properties.filter { it !== BlockStateProperties.OPEN }
    }

    /**
     * [state] 在可调属性上的当前取值。
     */
    fun defaults(state: BlockState): Map<Property<*>, Any> {
        val result = LinkedHashMap<Property<*>, Any>()
        for (property in propertiesOf(state)) result[property] = state.getValue(property)
        return result
    }

    /**
     * [state] 上 [property] 的当前取值;该状态没有此属性时为 null。
     */
    fun valueOf(state: BlockState, property: Property<*>): Any? =
        if (property in state.properties) state.getValue(property) else null

    /**
     * [property] 的候选取值,按原版定义顺序。
     */
    fun valuesOf(property: Property<*>): List<Any> {
        val result = ArrayList<Any>()
        for (value in property.possibleValues) result.add(value)
        return result
    }

    /**
     * 把 [adjustments] 写回 [state];不在状态定义里的属性与非候选取值被忽略。
     */
    fun apply(state: BlockState, adjustments: Map<Property<*>, Any>): BlockState {
        var result = state
        for ((property, value) in adjustments) {
            if (property !in result.properties) continue
            result = assign(result, property, value)
        }
        return result
    }

    /**
     * 属性的界面标签:取属性自身的名称。
     */
    fun label(property: Property<*>): String = property.name

    /**
     * 属性取值的界面文本:数值直接显示,可序列化枚举取序列化名,其余回落到 toString。
     */
    fun valueText(value: Any): String = when (value) {
        is Int                 -> value.toString()
        is StringRepresentable -> value.serializedName
        else                   -> value.toString()
    }

    /**
     * 从 [from] 经使用交互推进到 [to] 在可调属性上的取值还需要的交互次数。
     *
     * 全部可调属性已一致时为 0;[from] 上没有可调属性,或取值沿 [BlockState.cycle] 不可达时为 null。
     */
    fun clickCount(from: BlockState, to: BlockState): Int? {
        if (from.block !== to.block) return null
        val properties = propertiesOf(from)
        if (properties.isEmpty()) return null
        var steps = 0
        for (property in properties) {
            if (from.getValue(property) == to.getValue(property)) continue
            var state = from
            var found = -1
            for (step in 1..property.possibleValues.size) {
                state = state.cycle(property)
                if (state.getValue(property) == to.getValue(property)) {
                    found = step
                    break
                }
            }
            if (found < 0) return null
            steps += found
        }
        return steps
    }

    private fun assign(state: BlockState, property: Property<*>, value: Any): BlockState =
        assignTyped(state, property, value)

    private fun <T : Comparable<T>> assignTyped(state: BlockState, property: Property<T>, value: Any): BlockState {
        val target = property.possibleValues.firstOrNull { it == value } ?: return state
        return state.setValue(property, target)
    }

}
