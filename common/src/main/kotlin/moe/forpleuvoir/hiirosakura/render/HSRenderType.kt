package moe.forpleuvoir.hiirosakura.render

import net.minecraft.client.renderer.rendertype.RenderSetup
import net.minecraft.client.renderer.rendertype.RenderType
import net.minecraft.resources.Identifier
import net.minecraft.util.Util
import java.util.function.Function

object HSRenderType {

    val POSITION_TEX_COLOR: Function<Identifier, RenderType> = Util.memoize<Identifier, RenderType> { texture ->
        val state = RenderSetup.builder(HSRenderPipeline.TEXTURE)
            .affectsCrumbling()
            .withTexture("Sampler0", texture)
            .createRenderSetup()
        RenderType.create("position_text_color", state)
    }

    /** 测量叠层的穿墙线条渲染类型,与 [HSRenderPipeline.LINES_SEE_THROUGH] 对应。 */
    val MEASURE_LINES_SEE_THROUGH: RenderType = RenderType.create(
        "measure_lines_see_through",
        RenderSetup.builder(HSRenderPipeline.LINES_SEE_THROUGH).createRenderSetup()
    )
}
