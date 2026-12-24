package com.navidad.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.navidad.DuendeMalo;
import com.navidad.GiftEntity;
import com.navidad.Krampus;
import com.navidad.NavidadMod;
import com.navidad.NpcEntity;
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
import net.minecraft.world.entity.Mob;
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
        e.registerEntityRenderer(NavidadMod.DUENDE_MALO.get(), ctx -> new ElfRenderer<DuendeMalo>(ctx, "elfo_krampus"));
        e.registerEntityRenderer(NavidadMod.DUENDE_BUENO.get(), ctx -> new ElfRenderer<NpcEntity>(ctx, "elfo_ayudante_santa"));
        e.registerEntityRenderer(NavidadMod.MERCADER.get(), ctx -> new ElfRenderer<NpcEntity>(ctx, "elfo_mercado"));
    }

    private static class ElfRenderer<T extends Mob> extends MobRenderer<T, ElfModel<T>> {
        private final ResourceLocation texture;

        ElfRenderer(EntityRendererProvider.Context ctx, String name) {
            super(ctx, new ElfModel<>(name), 0.35F);
            texture = new ResourceLocation(NavidadMod.ID, "textures/entity/" + name + ".png");
        }

        @Override
        protected void scale(T e, PoseStack pose, float partial) {
            pose.scale(1.15F, 1.15F, 1.15F);
        }

        @Override
        protected float getFlipDegrees(T e) {
            return 0.0F; // la caida al morir la hace su propia animacion
        }

        @Override
        public ResourceLocation getTextureLocation(T e) {
            return texture;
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
