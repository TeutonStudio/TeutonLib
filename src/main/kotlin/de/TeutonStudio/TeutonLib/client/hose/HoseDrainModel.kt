package de.TeutonStudio.TeutonLib.client.hose

import de.TeutonStudio.TeutonLib.TeutonLib
import de.TeutonStudio.TeutonLib.integration.HosePulleyCompatibility
import de.TeutonStudio.TeutonLib.integration.hose.HoseDrainConnection
import net.minecraft.client.renderer.RenderType
import net.minecraft.client.renderer.block.model.BakedQuad
import net.minecraft.client.resources.model.BakedModel
import net.minecraft.client.resources.model.ModelResourceLocation
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.resources.ResourceLocation
import net.minecraft.util.RandomSource
import net.minecraft.world.level.BlockAndTintGetter
import net.minecraft.world.level.block.state.BlockState
import net.neoforged.api.distmarker.Dist
import net.neoforged.bus.api.SubscribeEvent
import net.neoforged.fml.common.EventBusSubscriber
import net.neoforged.neoforge.client.ChunkRenderTypeSet
import net.neoforged.neoforge.client.event.ModelEvent
import net.neoforged.neoforge.client.model.BakedModelWrapper
import net.neoforged.neoforge.client.model.data.ModelData
import net.neoforged.neoforge.client.model.data.ModelProperty

/** Keep the installed drain model and swap its stock top face for the recessed grate. */
class HoseDrainModel(original: BakedModel, private val normal: BakedModel, private val locked: BakedModel) : BakedModelWrapper<BakedModel>(original) {
    private fun model(data: ModelData) = if (data.get(LOCKED) == true) locked else normal

    override fun getModelData(level: BlockAndTintGetter, pos: BlockPos, state: BlockState, data: ModelData): ModelData =
        originalModel.getModelData(level, pos, state, data).derive()
            .with(LOCKED, HoseDrainConnection.get(level.getBlockEntity(pos))?.headId != null).build()

    override fun getQuads(state: BlockState?, side: Direction?, random: RandomSource, data: ModelData, renderType: RenderType?): MutableList<BakedQuad> {
        val quads = originalModel.getQuads(state, side, random, data, renderType)
        if (side != null) return quads
        val top = quads.firstOrNull(::isStockTop) ?: return quads
        return quads.toMutableList().apply {
            remove(top)
            addAll(model(data).getQuads(state, null, random, data, renderType))
        }
    }

    private fun isStockTop(quad: BakedQuad): Boolean {
        if (quad.direction != Direction.UP) return false
        val vertices = quad.vertices
        val stride = vertices.size / 4
        var corners = 0
        repeat(4) { vertex ->
            val offset = vertex * stride
            val x = Float.fromBits(vertices[offset])
            val z = Float.fromBits(vertices[offset + 2])
            if (Float.fromBits(vertices[offset + 1]) != 13f / 16f ||
                x != 0f && x != 1f || z != 0f && z != 1f) return false
            val corner = 2 * x.toInt() + z.toInt()
            corners = corners or (1 shl corner)
        }
        return corners == 0b1111
    }

    override fun getRenderTypes(state: BlockState, random: RandomSource, data: ModelData): ChunkRenderTypeSet =
        model(data).getRenderTypes(state, random, data)

    companion object {
        @JvmField val LOCKED = ModelProperty<Boolean>()
    }
}

@EventBusSubscriber(modid = TeutonLib.MOD_ID, value = [Dist.CLIENT], bus = EventBusSubscriber.Bus.MOD)
object HoseDrainModelRegistration {
    private val normal = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(TeutonLib.MOD_ID, "block/item_drain/normal"))
    private val locked = ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(TeutonLib.MOD_ID, "block/item_drain/locked"))

    @SubscribeEvent
    fun register(event: ModelEvent.RegisterAdditional) {
        if (!HosePulleyCompatibility.active()) return
        event.register(normal)
        event.register(locked)
    }

    @SubscribeEvent
    fun bake(event: ModelEvent.ModifyBakingResult) {
        if (!HosePulleyCompatibility.active()) return
        val key = ModelResourceLocation(ResourceLocation.fromNamespaceAndPath("create", "item_drain"), "")
        val original = event.models[key] ?: return
        event.models[key] = HoseDrainModel(original, checkNotNull(event.models[normal]), checkNotNull(event.models[locked]))
    }
}
