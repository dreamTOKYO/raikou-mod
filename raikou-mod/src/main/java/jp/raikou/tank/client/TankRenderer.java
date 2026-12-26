package jp.raikou.tank.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import jp.raikou.tank.RaikouMod;
import jp.raikou.tank.TankEntity;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

public class TankRenderer extends EntityRenderer<TankEntity> {
    private static final ResourceLocation CAMO = new ResourceLocation(RaikouMod.ID, "textures/entity/camo.png");
    private static final ResourceLocation PLAIN = new ResourceLocation(RaikouMod.ID, "textures/entity/plain.png");

    public TankRenderer(EntityRendererProvider.Context ctx) {
        super(ctx);
        shadowRadius = 2.0F;
    }

    @Override
    public ResourceLocation getTextureLocation(TankEntity tank) {
        return CAMO;
    }

    @Override
    public void render(TankEntity t, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
        TankModel m = TankModel.get(t.kind.id);
        float hull = Mth.rotLerp(partial, t.yRotO, t.getYRot());
        float turret = Mth.rotLerp(partial, t.turretYawO, t.turretYaw);
        float pitch = Mth.lerp(partial, t.gunPitchO, t.gunPitch);

        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(-hull));
        pose.scale(TankEntity.SCALE, TankEntity.SCALE, TankEntity.SCALE);
        draw(m.parts[0], pose, buffers, light);

        float[] tp = m.turretPivot, gp = m.gunPivot;
        pose.translate(tp[0], tp[1], tp[2]);
        pose.mulPose(Axis.YP.rotationDegrees(-Mth.wrapDegrees(turret - hull)));
        pose.translate(-tp[0], -tp[1], -tp[2]);
        draw(m.parts[1], pose, buffers, light);

        pose.translate(gp[0], gp[1], gp[2]);
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.translate(-gp[0], -gp[1], -gp[2]);
        draw(m.parts[2], pose, buffers, light);
        pose.popPose();
        super.render(t, yaw, partial, pose, buffers, light);
    }

    private void draw(TankModel.Mesh[] meshes, PoseStack pose, MultiBufferSource buffers, int light) {
        Matrix4f mat = pose.last().pose();
        Matrix3f nm = pose.last().normal();
        for (int i = 0; i < 2; i++) {
            VertexConsumer vc = buffers.getBuffer(RenderType.entityCutoutNoCull(i == 0 ? CAMO : PLAIN));
            TankModel.Mesh mesh = meshes[i];
            for (int t = 0; t + 2 < mesh.color().length; t += 3) {
                // エンティティ描画は四角形単位なので、3点目を2回送る
                for (int k = 0; k < 4; k++) {
                    int p = t + Math.min(k, 2);
                    int o = p * 5, c = mesh.color()[p];
                    float[] v = mesh.v();
                    vc.vertex(mat, v[o], v[o + 1], v[o + 2])
                            .color(c >> 16 & 255, c >> 8 & 255, c & 255, 255)
                            .uv(v[o + 3], v[o + 4])
                            .overlayCoords(OverlayTexture.NO_OVERLAY)
                            .uv2(light)
                            .normal(nm, mesh.n()[t], mesh.n()[t + 1], mesh.n()[t + 2])
                            .endVertex();
                }
            }
        }
    }
}
