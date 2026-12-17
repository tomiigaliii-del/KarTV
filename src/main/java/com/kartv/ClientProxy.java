package com.kartv;

import net.minecraft.client.Minecraft;

public class ClientProxy {
    public static void openKartScreen() {
        Minecraft.getInstance().setScreen(new KartScreen());
    }
}
