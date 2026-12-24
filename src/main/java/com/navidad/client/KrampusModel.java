package com.navidad.client;

import com.navidad.Krampus;
import net.minecraft.client.model.HierarchicalModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.*;
import net.minecraft.util.Mth;

public class KrampusModel extends HierarchicalModel<Krampus> {
    private final ModelPart root, head, rArm, lArm, rLeg, lLeg, tail;

    public KrampusModel(ModelPart root) {
        this.root = root;
        head = root.getChild("head");
        rArm = root.getChild("right_arm");
        lArm = root.getChild("left_arm");
        rLeg = root.getChild("right_leg");
        lLeg = root.getChild("left_leg");
        tail = root.getChild("tail");
    }

    public static LayerDefinition createBodyLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition p_body = root.addOrReplaceChild("body", CubeListBuilder.create().texOffs(66,0).addBox(-6.000F,0.000F,-3.000F,12.000F,7.000F,7.000F).texOffs(24,18).addBox(-5.000F,7.000F,-2.000F,10.000F,7.000F,5.000F).texOffs(84,32).addBox(-6.500F,13.000F,-3.000F,13.000F,2.000F,7.000F).texOffs(12,68).addBox(-2.000F,12.500F,-4.000F,4.000F,3.000F,1.000F).texOffs(18,18).addBox(-1.000F,0.000F,-4.000F,2.000F,12.000F,1.000F).texOffs(54,18).addBox(-7.000F,-1.000F,-4.000F,14.000F,3.000F,9.000F).texOffs(48,32).addBox(-5.500F,15.000F,-3.000F,11.000F,3.000F,7.000F), PartPose.offsetAndRotation(0.000F,-2.000F,0.000F,0.175F,0.000F,0.000F));
        PartDefinition p_sack = p_body.addOrReplaceChild("sack", CubeListBuilder.create().texOffs(0,0).addBox(-5.000F,0.000F,0.000F,10.000F,11.000F,7.000F).texOffs(66,61).addBox(-3.000F,-2.000F,2.000F,6.000F,2.000F,3.000F).texOffs(84,61).addBox(-4.000F,-1.500F,1.500F,8.000F,1.000F,4.000F).texOffs(0,61).addBox(1.000F,-6.000F,3.000F,3.000F,4.000F,3.000F).texOffs(34,61).addBox(-4.000F,-4.000F,2.000F,3.000F,3.000F,3.000F), PartPose.offsetAndRotation(0.000F,2.000F,4.000F,0.140F,0.000F,0.000F));
        PartDefinition p_head = root.addOrReplaceChild("head", CubeListBuilder.create().texOffs(34,0).addBox(-4.000F,-8.000F,-4.000F,8.000F,8.000F,8.000F).texOffs(108,61).addBox(-3.000F,-4.000F,-6.000F,6.000F,3.000F,2.000F).texOffs(52,68).addBox(-4.500F,-6.500F,-4.600F,9.000F,2.000F,1.000F).texOffs(92,68).addBox(-3.000F,-5.000F,-4.300F,2.000F,1.000F,1.000F).texOffs(98,68).addBox(1.000F,-5.000F,-4.300F,2.000F,1.000F,1.000F).texOffs(72,68).addBox(-2.500F,-1.000F,-6.000F,1.000F,2.000F,1.000F).texOffs(76,68).addBox(1.500F,-1.000F,-6.000F,1.000F,2.000F,1.000F).texOffs(12,61).addBox(-1.000F,-1.000F,-6.400F,2.000F,6.000F,1.000F).texOffs(46,61).addBox(-4.000F,0.000F,-4.500F,3.000F,4.000F,2.000F).texOffs(56,61).addBox(1.000F,0.000F,-4.500F,3.000F,4.000F,2.000F).texOffs(80,68).addBox(-6.000F,-5.000F,-1.000F,2.000F,2.000F,1.000F).texOffs(86,68).addBox(4.000F,-5.000F,-1.000F,2.000F,2.000F,1.000F), PartPose.offsetAndRotation(0.000F,-3.000F,-1.000F,0.000F,0.000F,0.000F));
        PartDefinition p_horn_r = p_head.addOrReplaceChild("horn_r", CubeListBuilder.create().texOffs(0,43).addBox(-1.500F,-5.000F,-1.500F,3.000F,6.000F,3.000F), PartPose.offsetAndRotation(-3.000F,-7.000F,-1.000F,-0.175F,0.000F,-0.611F));
        PartDefinition p_horn2_r = p_horn_r.addOrReplaceChild("horn2_r", CubeListBuilder.create().texOffs(12,43).addBox(-1.200F,-5.000F,-1.200F,3.000F,6.000F,3.000F), PartPose.offsetAndRotation(0.000F,-5.000F,0.000F,-0.524F,0.000F,-0.314F));
        PartDefinition p_horn3_r = p_horn2_r.addOrReplaceChild("horn3_r", CubeListBuilder.create().texOffs(18,61).addBox(-0.800F,-4.500F,-0.800F,2.000F,5.000F,2.000F), PartPose.offsetAndRotation(0.000F,-5.000F,0.000F,-0.785F,0.000F,-0.087F));
        PartDefinition p_horn_l = p_head.addOrReplaceChild("horn_l", CubeListBuilder.create().texOffs(24,43).addBox(-1.500F,-5.000F,-1.500F,3.000F,6.000F,3.000F), PartPose.offsetAndRotation(3.000F,-7.000F,-1.000F,-0.175F,0.000F,0.611F));
        PartDefinition p_horn2_l = p_horn_l.addOrReplaceChild("horn2_l", CubeListBuilder.create().texOffs(36,43).addBox(-1.200F,-5.000F,-1.200F,3.000F,6.000F,3.000F), PartPose.offsetAndRotation(0.000F,-5.000F,0.000F,-0.524F,0.000F,0.314F));
        PartDefinition p_horn3_l = p_horn2_l.addOrReplaceChild("horn3_l", CubeListBuilder.create().texOffs(26,61).addBox(-0.800F,-4.500F,-0.800F,2.000F,5.000F,2.000F), PartPose.offsetAndRotation(0.000F,-5.000F,0.000F,-0.785F,0.000F,0.087F));
        PartDefinition p_right_arm = root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(104,0).addBox(-4.000F,-2.000F,-2.500F,4.000F,9.000F,5.000F).texOffs(46,52).addBox(-4.500F,6.000F,-3.000F,5.000F,2.000F,6.000F).texOffs(100,18).addBox(-3.500F,8.000F,-2.000F,3.000F,8.000F,4.000F).texOffs(48,43).addBox(-4.000F,15.000F,-2.500F,4.000F,4.000F,5.000F).texOffs(22,68).addBox(-4.000F,19.000F,-2.500F,1.000F,3.000F,1.000F).texOffs(26,68).addBox(-2.500F,19.000F,-2.500F,1.000F,3.000F,1.000F).texOffs(30,68).addBox(-1.000F,19.000F,-2.500F,1.000F,3.000F,1.000F), PartPose.offsetAndRotation(-7.000F,0.000F,0.000F,-0.140F,0.000F,0.140F));
        PartDefinition p_left_arm = root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(0,18).addBox(0.000F,-2.000F,-2.500F,4.000F,9.000F,5.000F).texOffs(68,52).addBox(-0.500F,6.000F,-3.000F,5.000F,2.000F,6.000F).texOffs(114,18).addBox(0.500F,8.000F,-2.000F,3.000F,8.000F,4.000F).texOffs(66,43).addBox(0.000F,15.000F,-2.500F,4.000F,4.000F,5.000F).texOffs(34,68).addBox(0.000F,19.000F,-2.500F,1.000F,3.000F,1.000F).texOffs(38,68).addBox(1.500F,19.000F,-2.500F,1.000F,3.000F,1.000F).texOffs(42,68).addBox(3.000F,19.000F,-2.500F,1.000F,3.000F,1.000F), PartPose.offsetAndRotation(7.000F,0.000F,0.000F,-0.140F,0.000F,-0.140F));
        PartDefinition p_chain = p_left_arm.addOrReplaceChild("chain", CubeListBuilder.create().texOffs(0,68).addBox(-0.500F,0.000F,-1.000F,1.000F,3.000F,2.000F).texOffs(46,68).addBox(-1.000F,2.500F,-0.500F,2.000F,3.000F,1.000F).texOffs(6,68).addBox(-0.500F,5.000F,-1.000F,1.000F,3.000F,2.000F).texOffs(90,52).addBox(-2.000F,8.000F,-2.000F,4.000F,4.000F,4.000F), PartPose.offsetAndRotation(2.000F,17.000F,0.000F,0.000F,0.000F,-0.070F));
        PartDefinition p_right_leg = root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(0,32).addBox(-2.500F,-1.000F,-3.000F,5.000F,6.000F,5.000F).texOffs(84,43).addBox(-2.000F,4.000F,-1.000F,4.000F,5.000F,4.000F).texOffs(100,43).addBox(-2.500F,8.000F,-3.000F,5.000F,3.000F,6.000F), PartPose.offsetAndRotation(-3.000F,13.000F,1.000F,0.000F,0.000F,0.000F));
        PartDefinition p_left_leg = root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(20,32).addBox(-2.500F,-1.000F,-3.000F,5.000F,6.000F,5.000F).texOffs(0,52).addBox(-2.000F,4.000F,-1.000F,4.000F,5.000F,4.000F).texOffs(16,52).addBox(-2.500F,8.000F,-3.000F,5.000F,3.000F,6.000F), PartPose.offsetAndRotation(3.000F,13.000F,1.000F,0.000F,0.000F,0.000F));
        PartDefinition p_tail = root.addOrReplaceChild("tail", CubeListBuilder.create().texOffs(40,32).addBox(-1.000F,0.000F,0.000F,2.000F,9.000F,2.000F), PartPose.offsetAndRotation(0.000F,11.000F,3.000F,0.785F,0.000F,0.000F));
        PartDefinition p_tail2 = p_tail.addOrReplaceChild("tail2", CubeListBuilder.create().texOffs(38,52).addBox(-0.800F,0.000F,-0.800F,2.000F,7.000F,2.000F).texOffs(106,52).addBox(-2.000F,6.000F,-2.000F,4.000F,4.000F,4.000F), PartPose.offsetAndRotation(0.000F,9.000F,1.000F,0.524F,0.000F,0.000F));
        return LayerDefinition.create(mesh, 128, 128);
    }

    @Override
    public ModelPart root() { return root; }

    @Override
    public void setupAnim(Krampus e, float swing, float amount, float age, float yaw, float pitch) {
        head.yRot = yaw * Mth.DEG_TO_RAD;
        head.xRot = pitch * Mth.DEG_TO_RAD;
        rLeg.xRot = Mth.cos(swing * 0.6F) * amount;
        lLeg.xRot = -rLeg.xRot;
        float hit = Mth.sin(attackTime * Mth.PI);
        rArm.xRot = -0.14F - Mth.cos(swing * 0.6F) * amount * 0.8F - hit * 2.2F;
        lArm.xRot = -0.14F + Mth.cos(swing * 0.6F) * amount * 0.8F;
        rArm.zRot = 0.14F + Mth.sin(age * 0.07F) * 0.04F;
        lArm.zRot = -rArm.zRot;
        tail.zRot = Mth.sin(age * 0.1F) * 0.35F;
    }
}
