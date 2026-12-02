package com.marfy;

import net.fabricmc.loader.api.FabricLoader;

import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/** Settings, saved in config/marfy.properties. */
public final class MarfyConfig {
    private MarfyConfig() {}

    public static final int[] REFRESH_CHOICES = {5, 10, 15, 30, 60};

    public static boolean widget = true;
    /** Dark box behind the widget. */
    public static boolean background = true;
    public static Slayer slayer = Slayer.INFERNO;
    /** How many people above you the widget lists (1-10). */
    public static int above = 5;
    public static boolean onlyHypixel = true;
    /** Minutes between leaderboard updates (at least 5, to go easy on the Elite API). */
    public static int refreshMinutes = 10;

    public static int hudX = 6, hudY = 40;
    public static float hudScale = 1.0F;

    private static Path file() { return FabricLoader.getInstance().getConfigDir().resolve("marfy.properties"); }

    public static void load() {
        Properties p = new Properties();
        Path f = file();
        if (Files.exists(f)) {
            try (Reader r = Files.newBufferedReader(f, StandardCharsets.UTF_8)) { p.load(r); } catch (Exception e) { Marfy.LOG.warn("Could not read marfy.properties", e); }
        }
        widget = bool(p, "widget", true);
        background = bool(p, "background", true);
        Slayer s = Slayer.byKey(p.getProperty("slayer", "blaze"));
        slayer = s != null ? s : Slayer.INFERNO;
        above = clamp(integer(p, "above", 5), 1, 10);
        onlyHypixel = bool(p, "onlyHypixel", true);
        refreshMinutes = clamp(integer(p, "refreshMinutes", 10), 5, 1440);
        hudX = integer(p, "hudX", 6);
        hudY = integer(p, "hudY", 40);
        try { hudScale = Math.max(0.3F, Math.min(4F, Float.parseFloat(p.getProperty("hudScale", "1.0")))); } catch (Exception e) { hudScale = 1.0F; }
    }

    public static void save() {
        Properties p = new Properties();
        p.setProperty("widget", String.valueOf(widget));
        p.setProperty("background", String.valueOf(background));
        p.setProperty("slayer", slayer.eliteId);
        p.setProperty("above", String.valueOf(above));
        p.setProperty("onlyHypixel", String.valueOf(onlyHypixel));
        p.setProperty("refreshMinutes", String.valueOf(refreshMinutes));
        p.setProperty("hudX", String.valueOf(hudX));
        p.setProperty("hudY", String.valueOf(hudY));
        p.setProperty("hudScale", String.valueOf(hudScale));
        try (Writer w = Files.newBufferedWriter(file(), StandardCharsets.UTF_8)) {
            p.store(w, "Marfy settings");
        } catch (Exception e) { Marfy.LOG.warn("Could not save marfy.properties", e); }
    }

    private static boolean bool(Properties p, String k, boolean def) {
        String v = p.getProperty(k);
        return v == null ? def : Boolean.parseBoolean(v.trim());
    }

    private static int integer(Properties p, String k, int def) {
        try { return Integer.parseInt(p.getProperty(k, String.valueOf(def)).trim()); } catch (Exception e) { return def; }
    }

    static int clamp(int v, int lo, int hi) { return Math.max(lo, Math.min(hi, v)); }
}
