package com.malorianxd.brassdiver.client;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.menu.DivingTankMenu;
import com.malorianxd.brassdiver.util.DivingArmorData;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Two-slot tank installation screen with live charge readouts. */
public class DivingTankScreen extends AbstractContainerScreen<DivingTankMenu> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(
            BrassDiverMod.MOD_ID, "textures/gui/diving_tanks.png");

    public DivingTankScreen(DivingTankMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        this.imageWidth = 176;
        this.imageHeight = 166;
        this.inventoryLabelY = this.imageHeight - 94;
    }

    @Override
    public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(poseStack);
        super.render(poseStack, mouseX, mouseY, partialTick);
        this.renderTooltip(poseStack, mouseX, mouseY);
    }

    @Override
    protected void renderBg(PoseStack poseStack, float partialTick, int mouseX, int mouseY) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        RenderSystem.setShaderTexture(0, TEXTURE);
        this.blit(poseStack, this.leftPos, this.topPos, 0, 0,
                this.imageWidth, this.imageHeight, this.imageWidth, this.imageHeight);
    }

    @Override
    protected void renderLabels(PoseStack poseStack, int mouseX, int mouseY) {
        this.font.draw(poseStack, this.title, this.titleLabelX, this.titleLabelY, 0xE7C66A);
        this.font.draw(poseStack, this.playerInventoryTitle,
                this.inventoryLabelX, this.inventoryLabelY, 0xD7C9A5);
        for (int slot = 0; slot < DivingArmorData.TANK_SLOTS; slot++) {
            int seconds = (this.menu.getTankAir(slot) + 19) / 20;
            this.font.draw(poseStack, Component.translatable("container.brassdiver.tank_charge",
                    slot + 1, seconds, DivingArmorData.TANK_CAPACITY_TICKS / 20),
                    8, 43 + slot * 12, seconds > 0 ? 0x77E4E8 : 0xD97862);
        }
    }
}
