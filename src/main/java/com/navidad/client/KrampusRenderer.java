package com.navidad.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.navidad.Krampus;
import com.navidad.NavidadMod;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class KrampusRenderer extends MobRenderer<Krampus, KrampusModel> {
    private static final ResourceLocation TEXTURE = new ResourceLocation(NavidadMod.ID, "textures/entity/krampus.png");
    private static final RenderType EYES =
            RenderType.eyes(new ResourceLocation(NavidadMod.ID, "textures/entity/krampus_eyes.png"));

    public KrampusRenderer(EntityRendererProvider.Context ctx) {
        super(ctx, new KrampusModel(), 1.2F);
        addLayer(new EyesLayer<Krampus, KrampusModel>(this) {
            @Override
            public RenderType renderType() {
                return EYES;
            }
        });
    }

    @Override
    public void render(Krampus e, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        super.render(e, yaw, partial, pose, buffers, light);
        if (e.action() != Krampus.CHARGE || e.deathTime > 0) return;
        float age = e.actionAge() + partial;
        if (age < Krampus.CHARGE_FROM || age > Krampus.CHARGE_BOOM + 6) return;
        // crece mientras carga y estalla al soltar
        float power = Math.min(1, (age - Krampus.CHARGE_FROM) / (Krampus.CHARGE_TO - Krampus.CHARGE_FROM));
        float size = 0.8F + 2.2F * power + (age >= Krampus.CHARGE_BOOM ? 4F : 0);
        float body = Mth.rotLerp(partial, e.yBodyRotO, e.yBodyRot);
        Vec3 tip = Krampus.STAFF_TIP.yRot((float) Math.toRadians(180 - body));
        pose.pushPose();
        pose.translate(tip.x, tip.y, tip.z);
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        for (int i = 0; i < 28; i++) {
            pose.pushPose();
            pose.mulPose(Axis.YP.rotationDegrees(i * 137.5F + age * 3));
            pose.mulPose(Axis.XP.rotationDegrees(i * 61.8F + age * 2));
            float length = size * (0.6F + 0.4F * Mth.sin(i * 7 + age * 0.4F));
            ray(out, pose.last().pose(), length, length * 0.12F, (int) (120 + 100 * power));
            pose.popPose();
        }
        pose.popPose();
    }

    /** Un rayo que sale del centro y se desvanece. Se dibuja por las dos caras. */
    private static void ray(VertexConsumer out, Matrix4f m, float length, float width, int alpha) {
        for (int side = -1; side <= 1; side += 2) {
            out.vertex(m, 0, 0, 0).color(255, 235, 225, alpha).endVertex();
            out.vertex(m, -width * side, length, 0).color(255, 20, 10, 0).endVertex();
            out.vertex(m, 0, length * 1.15F, 0).color(255, 20, 10, 0).endVertex();
            out.vertex(m, width * side, length, 0).color(255, 20, 10, 0).endVertex();
        }
    }

    @Override
    protected float getFlipDegrees(Krampus e) {
        return 0.0F; // la caida al morir la hace su propia animacion
    }

    @Override
    public ResourceLocation getTextureLocation(Krampus e) {
        return TEXTURE;
    }
}
