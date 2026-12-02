package com.marfy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * The ranking widget (global leaderboard from eliteskyblock.com):
 *   Inferno Demonlord Leaderboard
 *   Rank #9 ▲2 · Lvl 9 · 58.66M XP
 *   #6 Arout · 74.95M +16,282,558
 *   #7 DivansDye · 67.82M +9,157,274
 *   #8 LuckyOwl11535 · 62.95M +4,284,980
 *   #9 You · 58.66M
 *   Data: eliteskyblock.com · 2m ago
 */
public final class RankHud {
    private RankHud() {}

    private static final int PAD = 4, LINE = 10;

    public static void render(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (!MarfyConfig.widget || mc.player == null || mc.gui.hud.isHidden()) return;
        if (mc.gui.screen() instanceof MoveScreen) return; // the move screen draws its own copy
        if (MarfyConfig.onlyHypixel && !onHypixel(mc)) return;
        g.pose().pushMatrix();
        g.pose().translate(MarfyConfig.hudX, MarfyConfig.hudY);
        g.pose().scale(MarfyConfig.hudScale, MarfyConfig.hudScale);
        draw(g, mc.font, lines());
        g.pose().popMatrix();
    }

    static boolean onHypixel(Minecraft mc) {
        ServerData server = mc.getCurrentServer();
        return server != null && server.ip != null && server.ip.toLowerCase(Locale.ROOT).contains("hypixel.net");
    }

    public static List<Component> lines() {
        List<Component> out = new ArrayList<>();
        Slayer s = MarfyConfig.slayer;
        out.add(Component.literal(s.color + "§l" + s.bossName + " §7Leaderboard"));
        Ranking.Result r = Ranking.result(s);
        if (r == null) {
            out.add(Component.literal("§7" + Ranking.status));
            out.add(Component.literal("§8Data: eliteskyblock.com"));
            return out;
        }
        if (r.rank() <= 0) {
            out.add(Component.literal("§7Not on the leaderboard yet"));
            out.add(Component.literal("§8(needs " + Ranking.commas(r.minAmount()) + " XP)"));
            out.add(Component.literal("§8Data: eliteskyblock.com"));
            return out;
        }
        out.add(Component.literal("§7Rank §e#" + Ranking.commas(r.rank()) + change(r) + levelText(s, r.amount())
            + " §8· §f" + Ranking.shortNum(r.amount()) + " XP"));

        if (r.rank() == 1) {
            out.add(Component.literal("§a§lYou're #1!"));
        } else {
            int n = Math.min(MarfyConfig.above, r.above().size());
            for (int i = n - 1; i >= 0; i--) { // farthest first, so it reads like the leaderboard
                Ranking.Entry e = r.above().get(i);
                out.add(Component.literal("§7#" + Ranking.commas(e.rank()) + " §f" + e.ign() + " §8· §7" + Ranking.shortNum(e.amount())
                    + " §c+" + Ranking.commas(Math.max(0, e.amount() - r.amount()))));
            }
            String me = Minecraft.getInstance().getUser() != null ? Minecraft.getInstance().getUser().getName() : "You";
            out.add(Component.literal("§a#" + Ranking.commas(r.rank()) + " " + me + " §8· §7" + Ranking.shortNum(r.amount())));
        }
        out.add(Component.literal("§8Data: eliteskyblock.com · " + Ranking.age(r.fetched())));
        return out;
    }

    /** ▲/▼ since Elite's last rank snapshot. */
    static String change(Ranking.Result r) {
        if (r.previousRank() <= 0 || r.previousRank() == r.rank()) return "";
        int d = r.previousRank() - r.rank();
        return d > 0 ? " §a▲" + d : " §c▼" + (-d);
    }

    static String levelText(Slayer s, long xp) {
        int lvl = s.level(xp);
        return lvl < 0 ? "" : " §8· §bLvl " + lvl;
    }

    /** Width and height of the widget (unscaled). */
    public static int[] size(Font font, List<Component> lines) {
        int w = 0;
        for (Component c : lines) w = Math.max(w, font.width(c));
        return new int[]{w + PAD * 2, lines.size() * LINE + PAD * 2 - 1};
    }

    public static void draw(GuiGraphicsExtractor g, Font font, List<Component> lines) {
        int[] s = size(font, lines);
        g.fill(0, 0, s[0], s[1], 0x80000000);
        g.fill(0, 0, 1, s[1], 0xFFB060E0); // accent bar
        int y = PAD;
        for (Component c : lines) {
            g.text(font, c, PAD, y, 0xFFFFFFFF, true);
            y += LINE;
        }
    }
}
