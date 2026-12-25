package com.example.parkourmod;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

@Mod(ParkourMod.MODID)
public class ParkourMod {
    public static final String MODID = "parkourmod";
    public static final int KICK = 0, SLIDE_START = 1, SLIDE_END = 2, RESET_FALL = 3;

    public record Action(int id) implements CustomPacketPayload {
        public static final Type<Action> TYPE =
                new Type<>(ResourceLocation.fromNamespaceAndPath(MODID, "action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Action> CODEC =
                StreamCodec.composite(ByteBufCodecs.VAR_INT, Action::id, Action::new);

        @Override
        public Type<Action> type() { return TYPE; }
    }

    public ParkourMod(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) ->
                e.registrar("1").playToServer(Action.TYPE, Action.CODEC, ParkourMod::handle));
        NeoForge.EVENT_BUS.addListener(ParkourMod::onFall);
    }

    private static void handle(Action action, IPayloadContext ctx) {
        if (!(ctx.player() instanceof ServerPlayer player)) return;
        switch (action.id()) {
            case KICK -> kick(player);
            case SLIDE_START -> player.setForcedPose(Pose.SWIMMING);
            case SLIDE_END -> player.setForcedPose(null);
            case RESET_FALL -> player.resetFallDistance();
        }
    }

    private static void kick(ServerPlayer player) {
        if (player.isSpectator()) return;
        long now = player.level().getGameTime();
        if (now - player.getPersistentData().getLong("pk_kick") < 12) return;
        player.getPersistentData().putLong("pk_kick", now);

        boolean sliding = player.getForcedPose() == Pose.SWIMMING;
        boolean jumping = !player.onGround() && !sliding;
        float damage = sliding || jumping ? 6f : 4f;
        double push = sliding || jumping ? 1.2 : 0.7;
        Vec3 look = Vec3.directionFromRotation(0, player.getYRot());

        for (LivingEntity target : player.level().getEntitiesOfClass(LivingEntity.class,
                player.getBoundingBox().inflate(3), t -> t != player && t.isAlive())) {
            Vec3 to = target.position().subtract(player.position());
            Vec3 flat = new Vec3(to.x, 0, to.z);
            if (flat.length() > 3 || flat.normalize().dot(look) < 0.6 || !player.hasLineOfSight(target)) continue;
            if (target.hurt(player.damageSources().playerAttack(player), damage)) {
                target.knockback(push, -look.x, -look.z);
                target.hurtMarked = true;
            }
        }
    }

    /** Кувырок: Shift при приземлении снижает урон. */
    private static void onFall(LivingFallEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.isShiftKeyDown() && e.getDistance() < 12) {
            e.setDamageMultiplier(e.getDamageMultiplier() * 0.3f);
        }
    }
}
