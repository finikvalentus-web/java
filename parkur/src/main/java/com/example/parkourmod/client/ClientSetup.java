package com.example.parkourmod.client;

import com.example.parkourmod.ParkourMod;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = ParkourMod.MODID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public class ClientSetup {
    public static final KeyMapping KICK = new KeyMapping("key.parkourmod.kick",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_R, "key.categories.parkourmod");

    @SubscribeEvent
    public static void keys(RegisterKeyMappingsEvent e) {
        e.register(KICK);
    }
}
