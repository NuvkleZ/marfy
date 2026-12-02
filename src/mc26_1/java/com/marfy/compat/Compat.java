package com.marfy.compat;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;

/** Minecraft 26.1.x version of the calls that differ between Minecraft versions (same methods in src/mc26_2). */
public final class Compat {
    private Compat() {}

    public static Screen screen(Minecraft mc) { return mc.screen; }

    public static void setScreen(Minecraft mc, Screen screen) { mc.setScreen(screen); }

    /** F1: HUD hidden. */
    public static boolean hudHidden(Minecraft mc) { return mc.options.hideGui; }
}
