package moe.forpleuvoir.hiirosakura.functional.utility.measure

/**
 * 测量工具的模式。
 *
 * [id] 用作语言键后缀与匹配器配置键前缀。
 */
enum class MeasureMode(val id: String) {
    DISTANCE("distance"),
    ANGLE("angle"),
    CIRCLE("circle"),
    ELLIPSE("ellipse"),
    SPHERE("sphere"),
    AREA_VOLUME("area_volume"),
}
