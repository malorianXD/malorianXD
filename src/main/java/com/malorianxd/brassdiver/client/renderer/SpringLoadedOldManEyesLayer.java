package com.malorianxd.brassdiver.client.renderer;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.client.model.SpringLoadedOldManModel;
import com.malorianxd.brassdiver.entity.SpringLoadedOldManEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;

/** Full-bright orange visor; every non-visor texel is transparent. */
public final class SpringLoadedOldManEyesLayer extends EyesLayer<SpringLoadedOldManEntity, SpringLoadedOldManModel<SpringLoadedOldManEntity>> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            BrassDiverMod.MOD_ID, "textures/entity/spring_loaded_old_man_eyes.png");
    private static final RenderType VISOR_GLOW = RenderType.eyes(TEXTURE);

    public SpringLoadedOldManEyesLayer(RenderLayerParent<SpringLoadedOldManEntity, SpringLoadedOldManModel<SpringLoadedOldManEntity>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       SpringLoadedOldManEntity entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        VertexConsumer consumer = buffer.getBuffer(this.renderType());
        this.getParentModel().renderToBuffer(poseStack, consumer, 15728640,
                OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, entity.getVisorAlpha(ageInTicks));
    }

    @Override
    public RenderType renderType() {
        return VISOR_GLOW;
    }
}
