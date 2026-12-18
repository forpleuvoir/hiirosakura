package moe.forpleuvoir.hiirosakura.functional.gameplay

import moe.forpleuvoir.ibukigourd.config.item.configEnum
import moe.forpleuvoir.ibukigourd.config.item.configKeybind
import moe.forpleuvoir.ibukigourd.config.item.configToggleKeybind
import moe.forpleuvoir.ibukigourd.input.Keybind
import moe.forpleuvoir.ibukigourd.input.MouseButton
import moe.forpleuvoir.ibukigourd.util.mc
import moe.forpleuvoir.nebula.config.ConfigGroup
import moe.forpleuvoir.nebula.config.item.configFloat
import moe.forpleuvoir.nebula.serialization.codec.Codec
import moe.forpleuvoir.nebula.serialization.codec.enum
import net.minecraft.client.player.LocalPlayer
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.network.protocol.Packet
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket
import net.minecraft.util.Mth
import net.minecraft.world.InteractionHand
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.block.*
import net.minecraft.world.level.block.piston.MovingPistonBlock
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3

/**
 * 放置方向覆盖。
 *
 * 覆盖的目标是一个 [PlacementChoice]:它同时决定命中面、yRot 与 xRot,三者都换成锁定值后,
 * 原版 `Block#getStateForPlacement` 会算出锁定的那个状态。
 *
 * 锁定按方块记录,只有手持方块匹配时才生效:
 * - 临时锁定:设置后切换手持方块即清空;
 * - 全局锁定:按方块记住,切走再切回该方块仍然生效。
 *
 * 服务端 yHeadRot 只在实体刻(`Player#aiStep`)由 yRot 同步,收包不会立即改写,
 * 因此锁定期间所有出站移动包的朝向都被改写为锁定朝向。
 * 命中格锚定在原版放置目标格,因此放置位置与原版一致。
 * 会被方块交互消耗的右键(门、箱子、按钮等)不改写命中面。
 */
object PlacementDirection : ConfigGroup("placement_direction") {

    val enable by configToggleKeybind("enable", true)

    val ghostOpacity by configFloat("ghost_opacity", 0.5F, 0F, 1F)

    val temporaryButton by configEnum("temporary_button", MouseButton.LEFT, Codec.enum<MouseButton>())

    val globalButton by configEnum("global_button", MouseButton.MIDDLE, Codec.enum<MouseButton>())

    val openWheel by configKeybind("open_wheel", Keybind { openPlacementDirectionMenu() })

    /**
     * 临时锁定,切换手持方块即清空。
     */
    @JvmStatic
    var temporary: PlacementChoice? = null
        private set

    private val globals = LinkedHashMap<Block, PlacementChoice>()

    /**
     * 轮盘当前悬停的候选,供世界预览显示。
     */
    @JvmStatic
    var hovered: PlacementChoice? = null
        private set

    /**
     * 覆盖期间为 true,标记客户端朝向字段已被伪造、需要在交互结束时恢复。
     */
    private var spoofing = false

    private var yRotBefore = 0F
    private var yRotOBefore = 0F
    private var yHeadRotBefore = 0F
    private var yHeadRotOBefore = 0F
    private var xRotBefore = 0F
    private var xRotOBefore = 0F

    /**
     * 手持方块对应的全局锁定项。
     */
    @JvmStatic
    fun globalFor(block: Block): PlacementChoice? = globals[block]

    /**
     * 当前实际生效的锁定项:全局锁定优先,其次是与手持方块匹配的临时锁定。
     */
    @JvmStatic
    fun activeChoice(): PlacementChoice? {
        if (!enable.enabled) return null
        val block = heldBlock() ?: return null
        globals[block]?.let { return it }
        return temporary?.takeIf { it.state.block === block }
    }

    private var menuOpen = false

    /**
     * 正在为推进可调属性而模拟交互:期间的命中改写与朝向伪造不生效。
     */
    private var applyingState = false

    private var pendingAdjust: PendingAdjust? = null

    @JvmStatic
    fun setMenuOpen(open: Boolean) {
        menuOpen = open
        if (!open) hovered = null
    }

    @JvmStatic
    fun setHovered(target: PlacementChoice?) {
        hovered = if (menuOpen) target else null
    }

    /**
     * 菜单是否处于打开状态。
     */
    @JvmStatic
    fun isMenuOpen(): Boolean = menuOpen

    /**
     * 菜单打开且没有可放置目标时,沿视线方向找到的第一个可替换格,用于临时展示预览。
     *
     * 从眼睛起以 0.25 格步进,起点 [TEMPORARY_PREVIEW_NEAR] 格、最远 [TEMPORARY_PREVIEW_FAR] 格;
     * 找不到可替换格时返回 null。
     */
    @JvmStatic
    fun temporaryPreviewPos(player: LocalPlayer): BlockPos? {
        val level = player.level()
        val eye = player.eyePosition
        val view = player.getViewVector(1F)
        var distance = TEMPORARY_PREVIEW_NEAR
        while (distance <= TEMPORARY_PREVIEW_FAR) {
            val pos = BlockPos.containing(eye.x + view.x * distance, eye.y + view.y * distance, eye.z + view.z * distance)
            if (!level.isOutsideBuildHeight(pos) && level.getBlockState(pos).canBeReplaced()) return pos
            distance += 0.25
        }
        return null
    }

    /** 临时预览格沿视线搜索的起始距离(格)。 */
    private const val TEMPORARY_PREVIEW_NEAR = 2.5

    /** 临时预览格沿视线搜索的最大距离(格)。 */
    private const val TEMPORARY_PREVIEW_FAR = 4.5

    /**
     * 世界预览实际使用的锁定项:轮盘打开时优先悬停项,否则为当前生效的锁定项。
     */
    @JvmStatic
    fun previewChoice(): PlacementChoice? = if (menuOpen) hovered ?: activeChoice() else activeChoice()

    @JvmStatic
    fun setTemporary(target: PlacementChoice?) {
        temporary = target
        if (target != null) globals.remove(target.state.block)
        syncServerRotation()
    }

    @JvmStatic
    fun setGlobal(target: PlacementChoice) {
        globals[target.state.block] = target
        temporary = null
        syncServerRotation()
    }

    @JvmStatic
    fun globalCount(): Int = globals.size

    @JvmStatic
    fun clearAll() {
        temporary = null
        globals.clear()
        hovered = null
        syncServerRotation()
    }

    /**
     * 每客户端刻维护锁定状态:推进待处理的可调属性,关闭开关清空临时锁定,手持方块变化清空临时锁定。
     */
    @JvmStatic
    fun tick() {
        tickPendingAdjust()
        val current = temporary ?: return
        if (!enable.enabled) {
            setTemporary(null)
            return
        }
        if (current.state.block !== heldBlock()) setTemporary(null)
    }

    /**
     * 把命中面改写为 [face] 对应的命中:命中格取原版放置目标格,命中点保留原点击偏移。
     */
    @JvmStatic
    fun forgeHit(hitResult: BlockHitResult, face: Direction): BlockHitResult {
        if (hitResult.direction == face) return hitResult
        val targetPos = targetPos(hitResult)
        val offset = hitResult.location.subtract(Vec3.atCenterOf(hitResult.blockPos))
        val hitVec = Vec3(
            targetPos.x + 0.5 + Mth.clamp(offset.x, -0.4999, 0.4999),
            targetPos.y + 0.5 + Mth.clamp(offset.y, -0.4999, 0.4999),
            targetPos.z + 0.5 + Mth.clamp(offset.z, -0.4999, 0.4999),
        )
        return BlockHitResult(hitVec, face, targetPos, false)
    }

    /**
     * 本次放置的原版目标格:点击格可替换时为点击格本身,否则为其命中面外侧相邻格。
     */
    @JvmStatic
    fun targetPos(hitResult: BlockHitResult): BlockPos {
        val level = mc.level ?: return hitResult.blockPos
        return if (level.getBlockState(hitResult.blockPos).canBeReplaced()) {
            hitResult.blockPos
        } else {
            hitResult.blockPos.relative(hitResult.direction)
        }
    }

    /**
     * 供 `MultiPlayerGameMode#useItemOn` 改写命中面。手持方块且命中方块不会消耗交互时才改写。
     */
    @JvmStatic
    fun adjustPendingHitResult(hitResult: BlockHitResult): BlockHitResult {
        if (applyingState) return hitResult
        val target = activeChoice() ?: return hitResult
        if (consumesInteraction(hitResult)) return hitResult
        return forgeHit(hitResult, target.face)
    }

    /**
     * 在保存/恢复玩家朝向字段的前提下执行 [block]。
     */
    internal fun <T> withRotation(player: LocalPlayer, block: () -> T): T {
        val yRot = player.yRot
        val yRotO = player.yRotO
        val yHeadRot = player.yHeadRot
        val yHeadRotO = player.yHeadRotO
        val xRot = player.xRot
        val xRotO = player.xRotO
        try {
            return block()
        } finally {
            player.yRot = yRot
            player.yRotO = yRotO
            player.yHeadRot = yHeadRot
            player.yHeadRotO = yHeadRotO
            player.xRot = xRot
            player.xRotO = xRotO
        }
    }

    private fun heldBlock(): Block? = (placementStack()?.item as? BlockItem)?.block

    private fun placementStack(): ItemStack? {
        val player = mc.player ?: return null
        val mainHand = player.mainHandItem
        if (mainHand.item is BlockItem) return mainHand
        val offHand = player.offhandItem
        return if (offHand.item is BlockItem) offHand else null
    }

    private fun consumesInteraction(hitResult: BlockHitResult): Boolean {
        val level = mc.level ?: return true
        val state = level.getBlockState(hitResult.blockPos)
        if (state.getMenuProvider(level, hitResult.blockPos) != null) return true
        return state.block.hasUseInteraction()
    }

    /**
     * 会通过 `useItemOn`/`useWithoutItem` 消耗右键的方块,对应 26.3 源码中覆写这两个方法的本方块类。
     */
    private fun Block.hasUseInteraction(): Boolean =
        this is AbstractBedBlock || this is AbstractCauldronBlock || this is AbstractFurnaceBlock ||
        this is AnvilBlock || this is BarrelBlock || this is BeaconBlock || this is BeehiveBlock ||
        this is BellBlock || this is BrewingStandBlock || this is ButtonBlock || this is CakeBlock ||
        this is CampfireBlock || this is CandleBlock || this is CandleCakeBlock ||
        this is CartographyTableBlock || this is CaveVinesBlock || this is CaveVinesPlantBlock ||
        this is CeilingHangingSignBlock || this is ChestBlock || this is ChiseledBookShelfBlock ||
        this is CommandBlock || this is ComparatorBlock || this is ComposterBlock ||
        this is CopperGolemStatueBlock || this is CraftingTableBlock || this is CrafterBlock ||
        this is DaylightDetectorBlock || this is DecoratedPotBlock || this is DispenserBlock ||
        this is DoorBlock || this is DragonEggBlock || this is EnchantingTableBlock ||
        this is EnderChestBlock || this is FenceBlock || this is FenceGateBlock || this is FlowerPotBlock ||
        this is GrindstoneBlock || this is HopperBlock || this is JigsawBlock || this is JukeboxBlock ||
        this is LecternBlock || this is LeverBlock || this is LightBlock || this is LoomBlock ||
        this is MovingPistonBlock || this is NoteBlock || this is PumpkinBlock || this is RedStoneOreBlock ||
        this is RedstoneWireBlock || this is RepeaterBlock || this is RespawnAnchorBlock ||
        this is ShelfBlock || this is ShulkerBoxBlock || this is SignBlock || this is SmithingTableBlock ||
        this is StonecutterBlock || this is StructureBlock || this is SweetBerryBushBlock ||
        this is TestBlock || this is TestInstanceBlock || this is TntBlock || this is TrapDoorBlock ||
        this is VaultBlock || this is WallHangingSignBlock || this is WeatheringCopperGolemStatueBlock

    /**
     * 把出站移动包中的朝向换成锁定朝向,无朝向字段的包原样返回。
     */
    @JvmStatic
    fun rewriteMovePacket(packet: Packet<*>): Packet<*> {
        val target = activeChoice() ?: return packet
        if (packet !is ServerboundMovePlayerPacket || !packet.hasRotation()) return packet
        return when (packet) {
            is ServerboundMovePlayerPacket.PosRot -> ServerboundMovePlayerPacket.PosRot(
                packet.getX(0.0), packet.getY(0.0), packet.getZ(0.0),
                target.yRot, target.xRot, packet.isOnGround(), packet.horizontalCollision(),
            )

            is ServerboundMovePlayerPacket.Rot -> ServerboundMovePlayerPacket.Rot(
                target.yRot, target.xRot, packet.isOnGround(), packet.horizontalCollision(),
            )

            else -> packet
        }
    }

    @JvmStatic
    fun begin(player: LocalPlayer, hand: InteractionHand, hitResult: BlockHitResult) {
        if (applyingState) return
        val target = activeChoice() ?: return
        val item = player.getItemInHand(hand).item
        if (item !is BlockItem) return
        saveRotations(player)
        applySpoof(player, target)
        spoofing = true
        player.connection.send(lockedRotationPacket(player, target))
        if (!consumesInteraction(hitResult)) pendingAdjust = PendingAdjust(targetPos(hitResult), target.state, hand, item)
    }

    /**
     * 放置后把方块推进到锁定形态:只按可调属性比较实际状态与锁定状态,
     * 逐刻模拟一次对已放置方块的使用交互;每次交互后等待世界状态反映出这次交互再继续,
     * 直到可调属性一致、等待超时或超出次数上限。
     */
    private fun tickPendingAdjust() {
        val job = pendingAdjust ?: return
        val player = mc.player ?: return
        val level = mc.level ?: run {
            pendingAdjust = null
            return
        }
        val actual = level.getBlockState(job.pos)
        if (actual.block !== job.desired.block) {
            if (++job.waited > MAX_ADJUST_WAIT_TICKS) pendingAdjust = null
            return
        }
        if (player.getItemInHand(job.hand).item !== job.item) {
            pendingAdjust = null
            return
        }
        val steps = PlacementAdjustableStates.clickCount(actual, job.desired)
        if (steps == null || steps == 0) {
            pendingAdjust = null
            return
        }
        if (job.settle < ADJUST_SETTLE_TICKS) {
            job.settle++
            return
        }
        if (job.awaiting > 0) {
            if (actual != job.lastSeen) {
                job.awaiting = 0
            } else {
                if (++job.awaiting > MAX_ADJUST_AWAIT_TICKS) pendingAdjust = null
                return
            }
        }
        if (job.clicks >= MAX_ADJUST_CLICKS) {
            pendingAdjust = null
            return
        }
        job.lastSeen = actual
        job.awaiting = 1
        job.clicks++
        applyingState = true
        try {
            mc.gameMode?.useItemOn(player, job.hand, BlockHitResult(Vec3.atCenterOf(job.pos), Direction.UP, job.pos, false))
        } finally {
            applyingState = false
        }
    }

    /**
     * 一次放置后待推进的可调属性任务。
     *
     * @property pos 被放置的方块格
     * @property desired 锁定形态
     * @property hand 放置所用交互手
     * @property item 放置时手持的物品,手持变化即放弃
     */
    private class PendingAdjust(
        val pos: BlockPos,
        val desired: BlockState,
        val hand: InteractionHand,
        val item: Item,
    ) {
        var waited = 0
        var settle = 0
        var awaiting = 0
        var clicks = 0
        var lastSeen: BlockState? = null
    }

    /** 等待方块出现在世界中的最长刻数。 */
    private const val MAX_ADJUST_WAIT_TICKS = 40

    /** 方块出现后到开始交互前等待的刻数,避开服务端放置同步覆盖客户端状态。 */
    private const val ADJUST_SETTLE_TICKS = 2

    /** 一次交互后等待世界状态变化的最长刻数。 */
    private const val MAX_ADJUST_AWAIT_TICKS = 20

    /** 推进可调属性的最大交互次数,覆盖音符盒的 24 档。 */
    private const val MAX_ADJUST_CLICKS = 40

    @JvmStatic
    fun end(player: LocalPlayer) {
        if (!spoofing) return
        spoofing = false
        restoreRotations(player)
    }

    private fun applySpoof(player: LocalPlayer, target: PlacementChoice) {
        player.yRot = target.yRot
        player.yHeadRot = target.yRot
        player.xRot = target.xRot
        player.yRotO = player.yRot
        player.yHeadRotO = player.yHeadRot
        player.xRotO = player.xRot
    }

    private fun lockedRotationPacket(player: LocalPlayer, target: PlacementChoice) =
        ServerboundMovePlayerPacket.Rot(target.yRot, target.xRot, player.onGround(), player.horizontalCollision)

    private fun saveRotations(player: LocalPlayer) {
        yRotBefore = player.yRot
        yRotOBefore = player.yRotO
        yHeadRotBefore = player.yHeadRot
        yHeadRotOBefore = player.yHeadRotO
        xRotBefore = player.xRot
        xRotOBefore = player.xRotO
    }

    private fun restoreRotations(player: LocalPlayer) {
        player.yRot = yRotBefore
        player.yRotO = yRotOBefore
        player.yHeadRot = yHeadRotBefore
        player.yHeadRotO = yHeadRotOBefore
        player.xRot = xRotBefore
        player.xRotO = xRotOBefore
    }

    private fun syncServerRotation() {
        val player = mc.player ?: return
        val target = activeChoice()
        player.connection.send(
            if (target == null) {
                ServerboundMovePlayerPacket.Rot(player.yRot, player.xRot, player.onGround(), player.horizontalCollision)
            } else {
                lockedRotationPacket(player, target)
            },
        )
    }

}
