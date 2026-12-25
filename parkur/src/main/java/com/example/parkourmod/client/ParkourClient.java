package com.example.parkourmod.client;

import com.example.parkourmod.ParkourMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.network.PacketDistributor;

@EventBusSubscriber(modid = ParkourMod.MODID, value = Dist.CLIENT)
public class ParkourClient {
    static final int KICK_TIME = 10, ROLL_TIME = 12;
    static int kick, slide, climb, roll, wallTicks, wallSide;
    static float tilt, oldTilt;
    private static boolean jumpWas, sneakWas, sprintWas;
    private static double fallSpeed;
    private static LocalPlayer last;

    private static void send(int id) {
        PacketDistributor.sendToServer(new ParkourMod.Action(id));
    }

    private static boolean free(LocalPlayer p, Vec3 offset) {
        return p.level().noCollision(p, p.getBoundingBox().deflate(0.001).move(offset));
    }

    @SubscribeEvent
    public static void tick(ClientTickEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.isPaused()) return;
        if (p != last) { // новый мир или возрождение
            last = p;
            kick = slide = climb = roll = wallTicks = wallSide = 0;
            fallSpeed = 0;
        }

        boolean jump = mc.screen == null && mc.options.keyJump.isDown();
        boolean sneak = mc.screen == null && mc.options.keyShift.isDown();
        boolean forward = mc.screen == null && mc.options.keyUp.isDown();
        boolean normal = !p.getAbilities().flying && !p.isInWater() && !p.onClimbable()
                && !p.isPassenger() && !p.isFallFlying() && !p.isSpectator();

        if (kick > 0) kick--;
        if (roll > 0) roll--;
        while (ClientSetup.KICK.consumeClick()) {
            if (kick == 0) { kick = KICK_TIME; send(ParkourMod.KICK); }
        }

        Vec3 f = Vec3.directionFromRotation(0, p.getYRot());
        Vec3 right = new Vec3(-f.z, 0, f.x);
        Vec3 v = p.getDeltaMovement();

        // Подкат
        if (slide == 0 && normal && sneak && !sneakWas && sprintWas && p.onGround()) {
            slide = 16;
            p.setForcedPose(Pose.SWIMMING);
            send(ParkourMod.SLIDE_START);
        }
        if (slide > 0) {
            double speed = 0.25 + slide * 0.02;
            p.setDeltaMovement(f.x * speed, v.y, f.z * speed);
            AABB standing = p.getDimensions(Pose.STANDING).makeBoundingBox(p.position()).deflate(0.001);
            if (slide > 1) slide--;
            else if (p.level().noCollision(p, standing)) slide = 0;
            if (!normal || (jump && !jumpWas && p.level().noCollision(p, standing))) slide = 0;
            if (slide == 0) { p.setForcedPose(null); send(ParkourMod.SLIDE_END); }
        }

        // Залезание на уступ
        if (climb == 0 && slide == 0 && normal && !p.onGround() && forward
                && p.horizontalCollision && v.y < 0.15) {
            for (double h = 0.5; h <= 1.6; h += 0.1) {
                if (free(p, new Vec3(0, h, 0)) && free(p, f.scale(0.4).add(0, h, 0))) {
                    climb = 12;
                    break;
                }
            }
        }
        if (climb > 0) {
            climb--;
            if (!free(p, f.scale(0.3))) p.setDeltaMovement(f.x * 0.1, 0.25, f.z * 0.1);
            else { p.setDeltaMovement(f.x * 0.25, 0.15, f.z * 0.25); climb = 0; }
            send(ParkourMod.RESET_FALL);
        }

        // Бег по стене и отскок
        if (p.onGround()) wallTicks = 0;
        wallSide = 0;
        if (normal && climb == 0 && !p.onGround() && forward) {
            if (!free(p, right.scale(0.2))) wallSide = 1;
            else if (!free(p, right.scale(-0.2))) wallSide = -1;
        }
        if (wallSide != 0 && wallTicks < 35 && v.y < 0.2) {
            wallTicks++;
            if (jump && !jumpWas) {
                Vec3 away = right.scale(-wallSide * 0.45).add(f.scale(0.35));
                p.setDeltaMovement(away.x, 0.48, away.z);
                wallTicks = 0;
            } else {
                p.setDeltaMovement(f.x * 0.3, Math.max(v.y, -0.04), f.z * 0.3);
            }
            send(ParkourMod.RESET_FALL);
        } else {
            wallSide = 0;
        }

        // Кувырок
        if (p.onGround()) {
            if (fallSpeed < -0.7 && sneak && normal) roll = ROLL_TIME;
            fallSpeed = 0;
        } else {
            fallSpeed = p.getDeltaMovement().y;
        }

        oldTilt = tilt;
        float goal = wallSide != 0 ? wallSide * -12f : slide > 0 ? 6f : 0f;
        tilt = Mth.lerp(0.3f, tilt, goal);

        jumpWas = jump;
        sneakWas = sneak;
        sprintWas = p.isSprinting();
    }

    @SubscribeEvent
    public static void camera(ViewportEvent.ComputeCameraAngles e) {
        float pt = (float) e.getPartialTick();
        e.setRoll(e.getRoll() + Mth.lerp(pt, oldTilt, tilt));
        if (roll > 0) {
            float t = Mth.clamp((ROLL_TIME - roll + pt) / ROLL_TIME, 0, 1);
            e.setPitch(e.getPitch() + 360f * t * t * (3 - 2 * t));
        }
    }
}
