package moe.forpleuvoir.hiirosakura.functional.gameplay

import moe.forpleuvoir.hiirosakura.functional.gameplay.chaindoors.ChainDoors
import moe.forpleuvoir.ibukigourd.config.item.configToggleKeybind
import moe.forpleuvoir.nebula.config.ConfigGroup

object GamePlay : ConfigGroup("gameplay") {

    val autoRebirth by configToggleKeybind("auto_rebirth", false)

    //TODO 槽位锁定物品:优先把指定物品移动到指定槽位;不匹配的物品默认不占用指定槽位,
    //不到物品栏已满时不占用,可由开关强制不占用,多余物品直接丢出
    //TODO 方块放置辅助,tweakeroo已有的功能,仅提供快捷访问的方式
    //TODO 方块破坏辅助,tweakeroo已有的功能,仅提供快捷访问的方式
    //TODO 添加槽位切换功能,预期按下快捷键切换槽位.长按快捷键鼠标滚轮选择槽位.并且提供配置选择可以启用的槽位,以及添加物品匹配器过滤不想切换的物品.
    //TODO 自动丢弃物品
    //TODO 附近实体查看器
    //TODO 过滤没有本地化的声音事件在字幕中显示(或者是过滤指定的或者非指定声音字幕)
    //TODO 对于tweakeroo已有的功能,或许考虑提供脚本访问的修改的方法,允许脚本修改tweakeroo的配置

    init {
        addConfig(ChainDoors)
        addConfig(ItemUseIntercept)
        addConfig(ItemDropIntercept)
        addConfig(BlockBreakProtection)
        addConfig(Gliding)
        addConfig(AutoSwitchElytra)
        addConfig(AutoReplant)
        addConfig(CameraSwitcher)
        addConfig(PlacementDirection)
        addConfig(SoundEventFilter)
    }

}