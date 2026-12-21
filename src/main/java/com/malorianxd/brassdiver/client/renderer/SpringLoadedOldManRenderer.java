package com.malorianxd.brassdiver.client.renderer;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.client.model.SpringLoadedOldManModel;
import com.malorianxd.brassdiver.entity.SpringLoadedOldManEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** Client renderer for the hand-built spring-loaded frame. */
public final class SpringLoadedOldManRenderer extends MobRenderer<SpringLoadedOldManEntity, SpringLoadedOldManModel<SpringLoadedOldManEntity>> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            BrassDiverMod.MOD_ID, "textures/entity/spring_loaded_old_man.png");

    public SpringLoadedOldManRenderer(EntityRendererProvider.Context context) {
        super(context, new SpringLoadedOldManModel<>(
                context.bakeLayer(SpringLoadedOldManModel.LAYER_LOCATION)), 0.72F);
        this.addLayer(new SpringLoadedOldManEyesLayer(this));
    }

    @Override
    public ResourceLocation getTextureLocation(SpringLoadedOldManEntity entity) {
        return TEXTURE;
    }
}
