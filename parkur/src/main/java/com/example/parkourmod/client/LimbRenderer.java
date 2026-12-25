package com.example.parkourmod.client;

import com.example.parkourmod.ParkourMod;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderHandEvent;

@EventBusSubscriber(modid = ParkourMod.MODID, value = Dist.CLIENT)
public class LimbRenderer {
    @SubscribeEvent
    public static void render(RenderHandEvent e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || p.isInvisible()) return;
        if (!(mc.getEntityRenderDispatcher().getRenderer(p) instanceof PlayerRenderer renderer)) return;
        PlayerModel<AbstractClientPlayer> m = renderer.getModel();
        float pt = e.getPartialTick();

        // Залезание: прячем обычные руки и рисуем две свои
        if (ParkourClient.climb > 0) {
            e.setCanceled(true);
            if (e.getHand() != InteractionHand.MAIN_HAND) return;
            float pull = Mth.clamp((12 - ParkourClient.climb + pt) / 12f, 0, 1);
            for (int side = -1; side <= 1; side += 2) {
                ModelPart arm = side > 0 ? m.rightArm : m.leftArm;
                draw(e, p, arm, side * 0.4f, -0.3f - pull * 0.45f, -0.35f, -70f);
            }
            return;
        }

        if (e.getHand() != InteractionHand.MAIN_HAND) return;

        if (ParkourClient.kick > 0) {
            float t = Mth.clamp((ParkourClient.KICK_TIME - ParkourClient.kick + pt) / ParkourClient.KICK_TIME, 0, 1);
            float s = Mth.sin(t * Mth.PI); // выпад и возврат
            draw(e, p, m.rightLeg, 0.3f - 0.15f * s, -0.95f + 0.45f * s, -0.1f - 0.5f * s, -75f);
        } else if (ParkourClient.slide > 0) {
            draw(e, p, m.rightLeg, 0.18f, -0.65f, -0.45f, -82f);
            draw(e, p, m.leftLeg, -0.18f, -0.75f, -0.35f, -78f);
        }
    }

    private static void draw(RenderHandEvent e, LocalPlayer p, ModelPart part,
                             float x, float y, float z, float angle) {
        PartPose old = part.storePose();
        boolean visible = part.visible;
        part.setPos(0, 0, 0);
        part.setRotation(0, 0, 0);
        part.visible = true;

        PoseStack pose = e.getPoseStack();
        pose.pushPose();
        pose.translate(x, y, z);
        pose.mulPose(Axis.XP.rotationDegrees(angle));
        part.render(pose, e.getMultiBufferSource().getBuffer(RenderType.entityTranslucent(p.getSkin().texture())),
                e.getPackedLight(), OverlayTexture.NO_OVERLAY);
        pose.popPose();

        part.loadPose(old);
        part.visible = visible;
    }
}
