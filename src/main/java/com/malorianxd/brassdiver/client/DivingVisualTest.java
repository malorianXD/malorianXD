package com.malorianxd.brassdiver.client;

import com.malorianxd.brassdiver.BrassDiverMod;
import com.malorianxd.brassdiver.client.model.DivingArmorModel;
import com.malorianxd.brassdiver.menu.DivingTankMenu;
import com.malorianxd.brassdiver.registry.ModItems;
import com.malorianxd.brassdiver.util.DivingArmorData;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Vector3f;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/**
 * Opt-in render smoke for CI. It is deliberately inert unless
 * -Dbrassdiver.visualTest=true is present on the client JVM.
 */
@Mod.EventBusSubscriber(modid = BrassDiverMod.MOD_ID, value = Dist.CLIENT,
        bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class DivingVisualTest {
    private static final boolean ENABLED = Boolean.getBoolean("brassdiver.visualTest");
    private static final ResourceLocation LAYER_1 = new ResourceLocation(
            BrassDiverMod.MOD_ID, "textures/models/armor/diving_suit_layer_1.png");
    private static final ResourceLocation LAYER_2 = new ResourceLocation(
            BrassDiverMod.MOD_ID, "textures/models/armor/diving_suit_layer_2.png");
    private static final String[] NAMES = {"armor", "sonar", "tank-menu", "tank-tooltip"};

    private static Screen activeScreen;
    private static int stage;
    private static int stageTicks;
    private static boolean captured;
    private static boolean finished;

    private DivingVisualTest() {
    }

    @SubscribeEvent
    public static void clientTick(TickEvent.ClientTickEvent event) {
        if (!ENABLED || finished || event.phase != TickEvent.Phase.END) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        try {
            if (activeScreen == null) {
                if (minecraft.font != null && minecraft.getWindow() != null) {
                    showStage(minecraft, 0);
                }
                return;
            }
            if (minecraft.screen != activeScreen) {
                minecraft.setScreen(activeScreen);
                return;
            }
            stageTicks++;
            if (captured && stageTicks > 8) {
                if (stage + 1 < NAMES.length) {
                    showStage(minecraft, stage + 1);
                } else {
                    finish(minecraft, null);
                }
            }
        } catch (Throwable throwable) {
            finish(minecraft, throwable);
        }
    }

    @SubscribeEvent
    public static void afterScreenRender(ScreenEvent.Render.Post event) {
        if (!ENABLED || finished || captured || activeScreen == null
                || event.getScreen() != activeScreen || stageTicks < 3) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        try {
            capture(minecraft, NAMES[stage]);
            captured = true;
            System.out.println("BRASSDIVER_VISUAL_CAPTURED " + NAMES[stage]);
        } catch (Throwable throwable) {
            finish(minecraft, throwable);
        }
    }

    private static void showStage(Minecraft minecraft, int newStage) {
        stage = newStage;
        stageTicks = 0;
        captured = false;
        activeScreen = switch (newStage) {
            case 0 -> new ArmorScreen();
            case 1 -> new SonarScreen();
            case 2 -> createTankScreen();
            case 3 -> new TooltipScreen();
            default -> throw new IllegalArgumentException("Unknown visual stage " + newStage);
        };
        minecraft.setScreen(activeScreen);
        System.out.println("BRASSDIVER_VISUAL_STAGE " + NAMES[stage]);
    }

    private static Screen createTankScreen() {
        Inventory inventory = new Inventory(null);
        ItemStack chest = new ItemStack(ModItems.DIVING_CHESTPLATE.get());
        ItemStack full = new ItemStack(ModItems.AIR_TANK.get());
        ItemStack partial = new ItemStack(ModItems.AIR_TANK.get());
        DivingArmorData.setAir(full, DivingArmorData.TANK_CAPACITY_TICKS);
        DivingArmorData.setAir(partial, DivingArmorData.TANK_CAPACITY_TICKS / 4);
        DivingArmorData.setTank(chest, 0, full);
        DivingArmorData.setTank(chest, 1, partial);
        inventory.setItem(9, new ItemStack(ModItems.AIR_TANK.get()));
        inventory.setItem(10, new ItemStack(Items.COPPER_INGOT));
        DivingTankMenu menu = new DivingTankMenu(1, inventory, chest);
        return new TankHostScreen(menu, inventory);
    }

    /** Delegates rendering to the production screen without ticking it without a player. */
    private static final class TankHostScreen extends Screen {
        private final DivingTankScreen delegate;
        private boolean initialized;

        private TankHostScreen(DivingTankMenu menu, Inventory inventory) {
            super(Component.translatable("container.brassdiver.diving_tanks"));
            this.delegate = new DivingTankScreen(menu, inventory, this.title);
        }

        @Override
        public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            if (!this.initialized) {
                this.delegate.init(Minecraft.getInstance(), this.width, this.height);
                this.initialized = true;
            }
            this.delegate.render(poseStack, mouseX, mouseY, partialTick);
        }
    }

    private static void capture(Minecraft minecraft, String name) throws IOException {
        File directory = new File(minecraft.gameDirectory, "visual-test");
        Files.createDirectories(directory.toPath());
        RenderTarget target = minecraft.getMainRenderTarget();
        NativeImage image = Screenshot.takeScreenshot(target);
        try {
            image.writeToFile(new File(directory, name + ".png"));
        } finally {
            image.close();
        }
    }

    private static void finish(Minecraft minecraft, Throwable throwable) {
        if (finished) {
            return;
        }
        finished = true;
        File directory = new File(minecraft.gameDirectory, "visual-test");
        try {
            Files.createDirectories(directory.toPath());
            if (throwable == null) {
                Files.writeString(new File(directory, "success.txt").toPath(),
                        String.join("\n", NAMES) + "\n");
                System.out.println("BRASSDIVER_VISUAL_SUCCESS");
            } else {
                Files.writeString(new File(directory, "failure.txt").toPath(), throwable.toString());
                System.out.println("BRASSDIVER_VISUAL_FAILURE " + throwable);
                throwable.printStackTrace(System.out);
            }
        } catch (IOException exception) {
            System.out.println("BRASSDIVER_VISUAL_FAILURE " + exception);
        }
        minecraft.stop();
    }

    private static final class ArmorScreen extends Screen {
        private final HumanoidModel<LivingEntity> helmet =
                new HumanoidModel<>(DivingArmorModel.createOuterLayer().bakeRoot());
        private final HumanoidModel<LivingEntity> chest =
                new HumanoidModel<>(DivingArmorModel.createOuterLayer().bakeRoot());
        private final HumanoidModel<LivingEntity> leggings =
                new HumanoidModel<>(DivingArmorModel.createInnerLayer().bakeRoot());
        private final HumanoidModel<LivingEntity> boots =
                new HumanoidModel<>(DivingArmorModel.createBootsLayer().bakeRoot());

        private ArmorScreen() {
            super(Component.literal("Brass Diver armor render smoke"));
            this.helmet.setAllVisible(false);
            this.helmet.head.visible = true;
            this.helmet.hat.visible = true;
            this.chest.setAllVisible(false);
            this.chest.body.visible = true;
            this.chest.rightArm.visible = true;
            this.chest.leftArm.visible = true;
            this.leggings.setAllVisible(false);
            this.leggings.body.visible = true;
            this.leggings.rightLeg.visible = true;
            this.leggings.leftLeg.visible = true;
            this.boots.setAllVisible(false);
            this.boots.rightLeg.visible = true;
            this.boots.leftLeg.visible = true;
        }

        @Override
        public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            this.renderBackground(poseStack);
            this.font.draw(poseStack, "Brass Diver armor - actual baked models", 20, 18, 0xE7C66A);
            int y = this.height / 2 + 45;
            int scale = Math.max(25, Math.min(48, this.height / 10));
            drawModel(this.helmet, LAYER_1, this.width / 8, y, scale);
            drawModel(this.chest, LAYER_1, this.width * 3 / 8, y, scale);
            drawModel(this.leggings, LAYER_2, this.width * 5 / 8, y, scale);
            drawModel(this.boots, LAYER_1, this.width * 7 / 8, y, scale);
            this.font.draw(poseStack, "Helmet", this.width / 8 - 20, y + 75, 0xFFFFFF);
            this.font.draw(poseStack, "Chest", this.width * 3 / 8 - 16, y + 75, 0xFFFFFF);
            this.font.draw(poseStack, "Leggings", this.width * 5 / 8 - 22, y + 75, 0xFFFFFF);
            this.font.draw(poseStack, "Boots", this.width * 7 / 8 - 15, y + 75, 0xFFFFFF);
            super.render(poseStack, mouseX, mouseY, partialTick);
        }

        private static void drawModel(HumanoidModel<LivingEntity> model, ResourceLocation texture,
                                      int x, int y, int scale) {
            Minecraft minecraft = Minecraft.getInstance();
            PoseStack modelView = RenderSystem.getModelViewStack();
            modelView.pushPose();
            modelView.translate(x, y, 1050.0D);
            modelView.scale(1.0F, 1.0F, -1.0F);
            RenderSystem.applyModelViewMatrix();
            PoseStack modelPose = new PoseStack();
            modelPose.translate(0.0D, 0.0D, 1000.0D);
            modelPose.scale(scale, scale, scale);
            modelPose.mulPose(Vector3f.ZP.rotationDegrees(180.0F));
            modelPose.mulPose(Vector3f.YP.rotationDegrees(180.0F));
            modelPose.mulPose(Vector3f.XP.rotationDegrees(12.0F));
            Lighting.setupForEntityInInventory();
            MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
            model.renderToBuffer(modelPose, buffers.getBuffer(RenderType.armorCutoutNoCull(texture)),
                    0x00F000F0, OverlayTexture.NO_OVERLAY, 1.0F, 1.0F, 1.0F, 1.0F);
            buffers.endBatch();
            modelView.popPose();
            RenderSystem.applyModelViewMatrix();
            Lighting.setupFor3DItems();
        }
    }

    private static final class SonarScreen extends Screen {
        private final ItemStack sonar = new ItemStack(ModItems.SONAR.get());

        private SonarScreen() {
            super(Component.literal("Brass Diver impulse sonar render smoke"));
        }

        @Override
        public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            this.renderBackground(poseStack);
            this.font.draw(poseStack, "Sonar - actual 3D item model and atlas", 20, 18, 0xE7C66A);
            Minecraft minecraft = Minecraft.getInstance();
            int x = this.width / 2 - 8;
            int y = this.height / 2 - 8;
            minecraft.getItemRenderer().renderAndDecorateFakeItem(this.sonar, x, y);
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(this.sonar.getHoverName());
            this.sonar.getItem().appendHoverText(this.sonar, null, tooltip, TooltipFlag.Default.NORMAL);
            this.renderComponentTooltip(poseStack, tooltip, x + 28, y - 12);
            super.render(poseStack, mouseX, mouseY, partialTick);
        }
    }

    private static final class TooltipScreen extends Screen {
        private final ItemStack emptyTank = new ItemStack(ModItems.AIR_TANK.get());
        private final ItemStack fullTank = new ItemStack(ModItems.AIR_TANK.get());

        private TooltipScreen() {
            super(Component.literal("Brass Diver tank tooltip smoke"));
            DivingArmorData.setAir(this.fullTank, DivingArmorData.TANK_CAPACITY_TICKS);
        }

        @Override
        public void render(PoseStack poseStack, int mouseX, int mouseY, float partialTick) {
            this.renderBackground(poseStack);
            this.font.draw(poseStack, "Air tank charge and refill tooltip", 20, 18, 0xE7C66A);
            Minecraft minecraft = Minecraft.getInstance();
            int x = this.width / 2 - 80;
            int y = this.height / 2 - 20;
            minecraft.getItemRenderer().renderAndDecorateFakeItem(this.emptyTank, x, y);
            minecraft.getItemRenderer().renderAndDecorateFakeItem(this.fullTank, x + 60, y);
            minecraft.getItemRenderer().renderAndDecorateFakeItem(new ItemStack(Items.WATER_BUCKET), x + 120, y);
            this.font.draw(poseStack, "Empty", x - 2, y + 25, 0xFFFFFF);
            this.font.draw(poseStack, "Full", x + 60, y + 25, 0xFFFFFF);
            this.font.draw(poseStack, "Water bucket", x + 105, y + 25, 0xFFFFFF);
            List<Component> tooltip = new ArrayList<>();
            tooltip.add(this.fullTank.getHoverName());
            this.fullTank.getItem().appendHoverText(this.fullTank, null, tooltip, TooltipFlag.Default.NORMAL);
            this.renderComponentTooltip(poseStack, tooltip, x + 75, y - 10);
            super.render(poseStack, mouseX, mouseY, partialTick);
        }
    }
}
