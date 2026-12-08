package moe.forpleuvoir.hiirosakura.ui.widget

import androidx.compose.animation.*
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import moe.forpleuvoir.compose_minecraft.platform.ui.draw.minecraftBlock
import moe.forpleuvoir.compose_minecraft.platform.ui.thenIf
import moe.forpleuvoir.hiirosakura.ui.util.rememberAdaptiveGridSpan
import moe.forpleuvoir.hiirosakura.util.ItemRegistryHelper
import moe.forpleuvoir.hiirosakura.util.key
import moe.forpleuvoir.hiirosakura.util.name
import moe.forpleuvoir.ibukigourd.lang.IGLang
import moe.forpleuvoir.ibukigourd.text.plainText
import moe.forpleuvoir.ibukigourd.ui.item.ItemIcon
import moe.forpleuvoir.ibukigourd.ui.sokitsu.*
import moe.forpleuvoir.ibukigourd.ui.sokitsu.theme.SokitsuTheme
import moe.forpleuvoir.ibukigourd.ui.sokitsu.tooltip.tooltip
import moe.forpleuvoir.ibukigourd.ui.util.FabVisibilityState
import moe.forpleuvoir.ibukigourd.ui.util.fabScrollVisibility
import moe.forpleuvoir.ibukigourd.ui.util.rememberFabScrollVisibility
import moe.forpleuvoir.ibukigourd.ui.util.rememberHideActionState
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.resources.ResourceKey
import net.minecraft.world.item.*
import net.minecraft.world.level.ItemLike
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.state.BlockState
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun ItemSelector(
    value: Item,
    onValueChange: (Item) -> Unit,
    showTooltip: Boolean = true,
    scaleOnHover: Float = 1f,
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }
    ItemIconButton(
        value,
        true,
        scaleOnHover,
        itemIconSize = LocalItemIconVanillaSize.current,
        modifier = modifier.pointerHoverIcon(PointerIcon.Hand),
        showTooltip = showTooltip
    ) {
        showDialog = true
    }

    if (showDialog) {
        FlexibleDialog(
            onDismissRequest = { showDialog = false },
            onConfirmRequest = { true },
            content = {
                ItemBrowser(
                    itemDisplay = {
                        ItemIconButton(it) { selected ->
                            onValueChange(selected.asItem())
                            showDialog = false
                        }
                    },
                    modifier = Modifier.size(680.dp, 520.dp)
                )
            },
            confirmButton = {},
            dismissButton = {}
        )
    }
}

@Composable
fun BlockSelector(
    value: Block,
    onValueChange: (Block) -> Unit,
    showTooltip: Boolean = true,
    modifier: Modifier = Modifier,
) {
    var showDialog by remember { mutableStateOf(false) }
    ItemIconButton(
        value,
        true,
        1f,
        itemIconSize = LocalItemIconVanillaSize.current,
        modifier = modifier.pointerHoverIcon(PointerIcon.Hand),
        showTooltip = showTooltip
    ) {
        showDialog = true
    }

    if (showDialog) {
        FlexibleDialog(
            onDismissRequest = { showDialog = false },
            onConfirmRequest = { true },
            content = {
                ItemBrowser(
                    itemDisplay = {
                        ItemIconButton(it) { selected ->
                            if (selected is BlockItem) {
                                onValueChange(selected.block)
                            } else if (selected is Block) {
                                onValueChange(selected)
                            }
                            showDialog = false
                        }
                    },
                    filter = {
                        it is BlockItem || it is Block
                    },
                    searchItems = ItemRegistryHelper.allBlock.toList(),
                    modifier = Modifier.size(680.dp, 520.dp)
                )
            },
            confirmButton = {},
            dismissButton = {}
        )
    }
}

@Composable
fun ItemBrowser(
    itemGroups: List<ResourceKey<CreativeModeTab>>? = null,
    itemDisplay: @Composable (ItemLike) -> Unit = ::ItemIconButton,
    filter: (ItemLike) -> Boolean = { true },
    searchItems: List<ItemLike>? = null,
    // 格子按图标尺寸定(内边距不计入 minSize,否则会被 Adaptive 拉伸得比图标大);间距交给网格的 arrangement。
    gridCellSize: Dp = ItemBrowserDefaults.gridCellSize(contentPadding = PaddingValues(0.dp)),
    modifier: Modifier = Modifier
) {
    // 两个默认值开销大(`getAllTabs()` 会重建分类内容、`allItem.toList()` 复制整个物品注册表),
    // 而 ItemBrowser 会随对话框状态反复重组,故只在入参变化时求值。
    val groups = remember(itemGroups) { itemGroups ?: ItemRegistryHelper.getAllTabs() }
    val searchPool = remember(searchItems) { searchItems ?: ItemRegistryHelper.allItem.toList() }

    val tabList = remember(groups) {
        listOf(ItemStack(Items.COMPASS) to IGLang.Misc.search.string) +
                groups.map {
                    val tab = BuiltInRegistries.CREATIVE_MODE_TAB.getValueOrThrow(it)
                    tab.iconItem to tab.displayName.string
                }
    }

    var selectedTabIndex by remember { mutableStateOf(if (tabList.size > 1) 1 else 0) }

    // 切分类从顶部开始:按分类各记一个网格状态(协程里写滚动状态会撞测量/快照锁)。
    val gridState = remember(selectedTabIndex) { LazyGridState() }
    // 滚动显隐的嵌套滚动回调必须挂在滚动容器的祖先上;搜索框是它的兄弟节点,挂在搜索框上收不到位移
    val fabVisibility = rememberFabScrollVisibility(gridState)

    val textFieldState = rememberTextFieldState()
    var searchQuery by remember { mutableStateOf("") }
    // 输入经 snapshotFlow 收敛:组合期直接读 textFieldState.text 会让每次按键重组整个浏览器。
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }
            .distinctUntilChanged()
            .collect { searchQuery = it }
    }

    // 当前页签的物品清单:只在页签/入参变化时重算
    val tabItems = remember(selectedTabIndex, groups, searchPool, filter) {
        if (selectedTabIndex != 0)
            ItemRegistryHelper.getItemsByTab(groups[selectedTabIndex - 1])
                .filter { filter(it.item) }
                .map { it.item }
                .distinctBy { it.key }
        else searchPool.filter { filter(it) }.distinctBy {
            when (it) {
                is Item  -> it.key
                is Block -> it.key
                else     -> it
            }
        }
    }

    val displayItems = remember(tabItems, searchQuery) {
        if (searchQuery.isBlank()) tabItems
        else tabItems.filter {
            when (it) {
                is Item  -> it.name.plainText.contains(searchQuery, ignoreCase = true)
                        || it.key.toString().contains(searchQuery, ignoreCase = true)

                is Block -> it.name.plainText.contains(searchQuery, ignoreCase = true)
                        || it.key.toString().contains(searchQuery, ignoreCase = true)

                else     -> false
            }
        }
    }

    Column(
        modifier = modifier.fillMaxSize()
    ) {
        // 分类条用 IG 的 TabRow + Tab(等宽):外层横向滚动 + 内层给足内容宽度,
        // 滚轮与拖动都能到达超出一屏的分类。
        val tabDensity = LocalDensity.current
        val tabScroll = rememberScrollState()
        val tabContentWidth = CategoryTabWidth * tabList.size + TabRowDefaults.tabGap * (tabList.size - 1).coerceAtLeast(0)
        // 选中页签自动滚进视野:超出可视区的分类否则点不到。
        LaunchedEffect(selectedTabIndex) {
            val maxScroll = snapshotFlow { tabScroll.maxValue }.first { it in 1 until Int.MAX_VALUE }
            val density = tabDensity
            val tabWidthPx = with(density) { CategoryTabWidth.roundToPx() }
            val tabGapPx = with(density) { TabRowDefaults.tabGap.roundToPx() }
            val tabStridePx = tabWidthPx + tabGapPx
            val totalWidthPx = with(density) { tabContentWidth.roundToPx() }
            val visibleWidth = totalWidthPx - maxScroll
            val tabLeft = selectedTabIndex * tabStridePx
            val centered = tabLeft - (visibleWidth / 2 - tabWidthPx / 2)
            val available = (totalWidthPx - visibleWidth).coerceAtLeast(0)
            tabScroll.animateScrollTo(
                value = centered.coerceIn(0, available),
                animationSpec = tween(TabRowDefaults.IndicatorAnimationDurationMillis),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(tabScroll),
        ) {
            TabRow(
                selectedTabIndex = selectedTabIndex,
                containerColor = Color.Transparent,
                modifier = Modifier.width(tabContentWidth),
                tabs = {
                    tabList.forEachIndexed { index, tabKey ->
                        Tab(
                            selected = selectedTabIndex == index,
                            onClick = { selectedTabIndex = index },
                            modifier = Modifier.tooltip { Text(tabKey.second) },
                            text = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    ItemIcon(
                                        tabKey.first,
                                        size = DpSize(32.dp, 32.dp),
                                        showTooltip = false,
                                        scaleOnHover = 1f,
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text(tabKey.second, maxLines = 1)
                                }
                            },
                        )
                    }
                },
            )
        }
        Spacer(Modifier.height(8.dp))
        // 切换过渡:进度在组合期读(只在绘制期读的状态在本渲染栈推进不到)
        val panelSlide = remember { Animatable(1f) }
        var previousTab by remember { mutableIntStateOf(selectedTabIndex) }
        LaunchedEffect(selectedTabIndex) {
            if (previousTab != selectedTabIndex) {
                panelSlide.snapTo(0f)
                panelSlide.animateTo(1f, tween(180))
                previousTab = selectedTabIndex
            }
        }
        // 列表**一次给全**(滚动条长度因此稳定),只是每格的**渲染**按帧放开:
        // 每个物品首次出现都要新建一次离屏 PIP 纹理,一帧上百个就是切换卡顿的尖峰。
        // 只需放开首屏那几十格,其余交给 Lazy 按需组合(滚到时才动)。
        var revealedCount by remember(displayItems) { mutableIntStateOf(0) }
        LaunchedEffect(displayItems) {
            revealedCount = 0
            val warmUp = displayItems.size.coerceAtMost(128)
            while (revealedCount < warmUp) {
                delay(12.milliseconds)
                revealedCount = (revealedCount + 6).coerceAtMost(warmUp)
            }
            revealedCount = displayItems.size
        }

        val panelProgress = panelSlide.value
        val slideDirection = if (selectedTabIndex >= previousTab) 1f else -1f
        Spacer(Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .graphicsLayer {
                    translationX = slideDirection * (1f - panelProgress) * 48f
                    alpha = panelProgress
                }
                .fillMaxSize()
                .fabScrollVisibility(fabVisibility)
        ) {
            // 列表与滚动条各占一列
            Row(modifier = Modifier.fillMaxSize()) {
                LazyVerticalGrid(
                    state = gridState,
                    columns = GridCells.Adaptive(gridCellSize),
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    contentPadding = PaddingValues(4.dp)
                ) {
                    // key 用注册名:切页签 / 改搜索词时 Compose 能复用已有条目,而不是整片重建
                    // 未放开的格子先用占位撑住尺寸:列表长度/滚动条不受影响
                    itemsIndexed(displayItems, key = { _, item -> itemKey(item) }) { index, itemStack ->
                        if (index < revealedCount) {
                            itemDisplay(itemStack)
                        } else {
                            Spacer(Modifier.size(gridCellSize))
                        }
                    }
                }

                VerticalFlatScroller(
                    adapter = rememberScrollerAdapter(gridState, rememberAdaptiveGridSpan(gridState))
                )
            }

            if (selectedTabIndex == 0) {
                // 与浮动按钮同一套显隐来源:滚动收起 + 按住隐藏动作键(IGConfig.Gui.hideActionKeyCode)收起
                val hiddenByKey = rememberHideActionState()
                OverlayVisibility(
                    visible = !hiddenByKey && fabVisibility.state == FabVisibilityState.Visible,
                    modifier = Modifier
                        .align(BiasAlignment(0f, 0.85f))
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    enter = fadeIn(tween(250)),
                    exit = fadeOut(tween(250)),
                ) {
                    SearchBar(
                        textFieldState = textFieldState,
                        modifier = Modifier.width(320.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SearchBar(
    textFieldState: TextFieldState,
    modifier: Modifier = Modifier,
) {
    TextField(
        state = textFieldState,
        lineLimits = TextFieldLineLimits.SingleLine,
        modifier = modifier,
        hint = IGLang.Misc.search,
        trailingIcon = if (textFieldState.text.isNotEmpty()) {
            {
                IconButton(
                    onClick = { textFieldState.edit { replace(0, length, "") } },
                    minSize = DpSize(36.dp, 36.dp),
                ) {
                    Icon(Icons.Close)
                }
            }
        } else null
    )
}

/** 物品图标的展示尺寸；新版上游移除了旧 IG 的同名组合本地量，这里按本项目像素风取值。 */
val LocalItemIconVanillaSize = staticCompositionLocalOf { DpSize(48.dp, 48.dp) }

/** 分类条每格的内容宽:够放「16dp 图标 + 间隙 + 完整分类名」(不截断)。 */
private val CategoryTabWidth = 168.dp

/** Lazy 网格的条目 key:用注册名,保证切页签 / 搜索时条目身份稳定。 */
private fun itemKey(item: ItemLike): Any = when (item) {
    is Item  -> item.key
    is Block -> item.key
    else     -> item
}

/**
 * 覆盖层的显隐过渡。
 *
 * 调用点外层的 ColumnScope 存在同名扩展重载;本函数体内没有隐式接收者,裸名解析到顶层重载。
 */
@Composable
private fun OverlayVisibility(
    visible: Boolean,
    modifier: Modifier = Modifier,
    enter: EnterTransition = fadeIn(tween(150)),
    exit: ExitTransition = fadeOut(tween(150)),
    label: String = "overlayVisibility",
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = enter,
        exit = exit,
        label = label,
        content = content,
    )
}

object ItemBrowserDefaults {

    @Composable
    fun gridCellSize(wrapperSize: DpSize = iconWrapperSize(), contentPadding: PaddingValues): Dp =
        (wrapperSize.width + contentPadding.calculateLeftPadding(LayoutDirection.Ltr) + contentPadding.calculateRightPadding(LayoutDirection.Ltr))
            .coerceAtMost(wrapperSize.height + contentPadding.calculateTopPadding() + contentPadding.calculateBottomPadding())

    /** 图标外框尺寸:图标尺寸 + 四周内边距。 */
    @Composable
    fun iconWrapperSize(
        iconSize: DpSize = DpSize(LocalItemIconSize.current, LocalItemIconSize.current),
        padding: PaddingValues = LocalItemWrapperPadding.current,
    ): DpSize = DpSize(
        iconSize.width + padding.calculateLeftPadding(LayoutDirection.Ltr) + padding.calculateRightPadding(LayoutDirection.Ltr),
        iconSize.height + padding.calculateTopPadding() + padding.calculateBottomPadding(),
    )

    val LocalItemIconSize = compositionLocalOf {
        48.dp
    }

    /** 图标外框相对图标的内边距。 */
    val LocalItemWrapperPadding = compositionLocalOf {
        PaddingValues(4.dp)
    }

}

/**
 * 方块图标:按 [state] 经原生方块模型管线绘制,占满 [size]。
 *
 * 没有对应物品的方块(水 / 岩浆 / 活塞头等)不存在物品模型,只能按方块状态渲染;
 * 状态模型保留朝向、半砖、含水等变体,流体方块走流体材质。
 * 悬停放大与外框共用同一 [interactionSource],与物品图标的悬停反馈同步。
 *
 * @param state 要绘制的方块状态
 * @param size 绘制尺寸
 * @param interactionSource 与图标外框共用的交互源
 * @param scaleOnHover 悬停放大倍数,`1f` 为不放大
 * @param color 着色,[Color.White] 为不调制
 */
@Composable
private fun BlockIcon(
    state: BlockState,
    size: DpSize,
    interactionSource: MutableInteractionSource,
    scaleOnHover: Float,
    color: Color,
) {
    val hovered by interactionSource.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (hovered) scaleOnHover else 1f,
        animationSpec = tween(150),
        label = "blockIconScale",
    )
    Box(
        Modifier
            .size(size)
            .thenIf(scaleOnHover != 1f) {
                Modifier.graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
            }
            .minecraftBlock(state, color = color)
    )
}

/**
 * 物品图标按钮:图标按 [itemIconSize] 绘制,外框为「图标尺寸 + [contentPadding]」,
 * 铺满外框的修饰器(悬停高亮)因此比图标大一圈。
 *
 * @param item 要展示的物品或方块;没有对应物品的方块(水 / 岩浆 / 活塞头等)按方块模型渲染
 * @param itemIconSize 图标绘制尺寸
 * @param contentPadding 图标与其外框之间的内边距
 * @param onCLick 点击回调,交出被点的物品
 */
@Composable
fun ItemIconButton(
    item: ItemLike,
    hoverHighlight: Boolean = true,
    scaleOnHover: Float = 1.1f,
    itemIconSize: DpSize = DpSize(
        ItemBrowserDefaults.LocalItemIconSize.current,
        ItemBrowserDefaults.LocalItemIconSize.current
    ),
    contentPadding: PaddingValues = ItemBrowserDefaults.LocalItemWrapperPadding.current,
    modifier: Modifier = Modifier,
    showTooltip: Boolean = true,
    // 物品着色(Color.White 为不调制):走物品绘制着色,不产生 graphicsLayer ——
    // 本平台图层是命令烘焙 + 父链连锁重录,用 Modifier.alpha 表达「半透明」会给每个元素建图层。
    color: Color = Color.White,
    onCLick: (ItemLike) -> Unit = {}
) {
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            // 悬停高亮铺满外框(含内边距),故挂在尺寸与内边距之外
            .thenIf(hoverHighlight) { Modifier.hoverHighlight(interactionSource) }
            .size(ItemBrowserDefaults.iconWrapperSize(itemIconSize, contentPadding))
            .then(modifier)
            .aspectRatio(1f)
            .hoverable(interactionSource)
            .clickable(interactionSource = interactionSource, indication = null) { onCLick(item) }
            .thenIf(showTooltip) {
                Modifier.tooltip {
                    Column {
                        if (item is Item) {
                            Text(item.asItem().name)
                            Spacer(Modifier.height(4.dp))
                            Text(item.asItem().key.toString(), color = SokitsuTheme.colorScheme.onSurfaceVariant)
                        } else if (item is Block) {
                            Text(item.name)
                            Spacer(Modifier.height(4.dp))
                            Text(item.key.toString(), color = SokitsuTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
            .padding(contentPadding),
        contentAlignment = Alignment.Center
    ) {
        // ItemStack / BlockState 构造放进 remember:网格滚动/重绘时不再反复构造。
        val icon = remember(item) { runCatching { ItemStack(item) }.getOrNull() }
        val blockState = remember(item) { (item as? Block)?.defaultBlockState() }
        if (icon != null && icon.item != Items.AIR) {
            ItemIcon(
                icon,
                size = itemIconSize,
                showTooltip = false,
                scaleOnHover = scaleOnHover,
                color = color,
            )
        } else if (blockState != null && !blockState.isAir) {
            BlockIcon(blockState, itemIconSize, interactionSource, scaleOnHover, color)
        } else {
            Canvas(Modifier.size(itemIconSize)) {
                val tileSize = size / 2f
                for (row in 0 until 2) for (col in 0 until 2) {
                    drawRect(
                        color = if ((row + col) % 2 == 0) Color(128, 0, 128) else Color(0XFF000000),
                        topLeft = Offset(col * tileSize.width, row * tileSize.height),
                        size = tileSize
                    )
                }
            }

        }
    }
}
