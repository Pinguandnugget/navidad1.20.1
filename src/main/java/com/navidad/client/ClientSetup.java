package com.navidad.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.navidad.GiftEntity;
import com.navidad.Krampus;
import com.navidad.NavidadMod;
import com.navidad.NpcEntity;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.model.data.ModelData;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = NavidadMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public class ClientSetup {
    private static final ModelLayerLocation LAYER =
            new ModelLayerLocation(new ResourceLocation(NavidadMod.ID, "krampus"), "main");

    @SubscribeEvent
    public static void layers(EntityRenderersEvent.RegisterLayerDefinitions e) {
        e.registerLayerDefinition(LAYER, KrampusModel::createBodyLayer);
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerEntityRenderer(NavidadMod.GIFT.get(), GiftRenderer::new);
        e.registerEntityRenderer(NavidadMod.KRAMPUS.get(), KrampusRenderer::new);
        // apariencias provisionales hasta tener los bbmodel
        e.registerEntityRenderer(NavidadMod.DUENDE_MALO.get(), ZombieRenderer::new);
        e.registerEntityRenderer(NavidadMod.DUENDE_BUENO.get(), ctx -> new NpcRenderer(ctx, 0.6F));
        e.registerEntityRenderer(NavidadMod.MERCADER.get(), ctx -> new NpcRenderer(ctx, 1.0F));
    }

    private static class NpcRenderer extends MobRenderer<NpcEntity, VillagerModel<NpcEntity>> {
        private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/villager/villager.png");
        private final float size;

        NpcRenderer(EntityRendererProvider.Context ctx, float size) {
            super(ctx, new VillagerModel<>(ctx.bakeLayer(ModelLayers.VILLAGER)), 0.4F);
            this.size = size;
        }

        @Override
        protected void scale(NpcEntity e, PoseStack pose, float partial) {
            pose.scale(size, size, size);
        }

        @Override
        public ResourceLocation getTextureLocation(NpcEntity e) {
            return TEXTURE;
        }
    }

    private static class GiftRenderer extends EntityRenderer<GiftEntity> {
        GiftRenderer(EntityRendererProvider.Context ctx) {
            super(ctx);
            shadowRadius = 0.5F;
        }

        @Override
        public void render(GiftEntity e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            pose.pushPose();
            if (!e.onGround()) pose.mulPose(Axis.ZP.rotationDegrees((float) Math.sin((e.tickCount + partial) * 0.1) * 8));
            pose.translate(-0.5, 0, -0.5);
            Minecraft.getInstance().getBlockRenderer().renderSingleBlock(
                    NavidadMod.GIFT_BLOCKS.get(e.getVariant()).get().defaultBlockState(),
                    pose, buffers, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, null);
            pose.popPose();
            super.render(e, yaw, partial, pose, buffers, light);
        }

        @Override
        public ResourceLocation getTextureLocation(GiftEntity e) {
            return InventoryMenu.BLOCK_ATLAS;
        }
    }

    private static class KrampusRenderer extends MobRenderer<Krampus, KrampusModel> {
        private static final ResourceLocation TEXTURE = new ResourceLocation(NavidadMod.ID, "textures/entity/krampus.png");
        private static final RenderType EYES = RenderType.eyes(new ResourceLocation(NavidadMod.ID, "textures/entity/krampus_eyes.png"));

        KrampusRenderer(EntityRendererProvider.Context ctx) {
            super(ctx, new KrampusModel(ctx.bakeLayer(LAYER)), 1.0F);
            addLayer(new EyesLayer<Krampus, KrampusModel>(this) {
                @Override
                public RenderType renderType() {
                    return EYES;
                }
            });
        }

        @Override
        protected void scale(Krampus e, PoseStack pose, float partial) {
            pose.scale(1.6F, 1.6F, 1.6F);
        }

        @Override
        public ResourceLocation getTextureLocation(Krampus e) {
            return TEXTURE;
        }
    }
}
