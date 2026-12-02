package com.marfy;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Marfy: Hypixel SkyBlock global slayer leaderboard widget (data from eliteskyblock.com).
 *   /marfy                 open the menu
 *   /marfy refresh         reload your rank now
 *   /marfy slayer <name>   zombie/spider/wolf/enderman/blaze/vampire/total (or revenant, sven, inferno...)
 *   /marfy above <1-10>    how many people above you the widget shows
 *   /marfy toggle          widget on/off
 */
public class Marfy implements ClientModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("marfy");
    public static final String PREFIX = "§d[Marfy] §7";
    private static boolean openMenuNextTick;

    @Override
    public void onInitializeClient() {
        MarfyConfig.load();

        HudElementRegistry.attachElementBefore(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath("marfy", "rank_widget"),
            (g, tick) -> {
                try { RankHud.render(g); } catch (Exception e) { LOG.warn("Marfy widget error", e); }
            });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            // Opened a tick later, otherwise closing the chat screen right after the command would close it again
            if (openMenuNextTick) { openMenuNextTick = false; com.marfy.compat.Compat.setScreen(client, new MarfyScreen()); }
            try { Ranking.tick(client); } catch (Exception e) { LOG.warn("Marfy tick error", e); }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(
            ClientCommands.literal("marfy")
                .executes(c -> { openMenuNextTick = true; return 1; })
                .then(ClientCommands.literal("refresh").executes(c -> {
                    Ranking.requestRank(MarfyConfig.slayer, true);
                    c.getSource().sendFeedback(msg("Reloading your " + MarfyConfig.slayer.shortName + " rank..."));
                    return 1;
                }))
                .then(ClientCommands.literal("toggle").executes(c -> {
                    MarfyConfig.widget = !MarfyConfig.widget;
                    MarfyConfig.save();
                    c.getSource().sendFeedback(msg("Widget " + (MarfyConfig.widget ? "§aON" : "§cOFF")));
                    return 1;
                }))
                .then(ClientCommands.literal("slayer").then(ClientCommands.argument("name", StringArgumentType.word()).executes(c -> {
                    Slayer s = Slayer.byKey(StringArgumentType.getString(c, "name"));
                    if (s == null) { c.getSource().sendFeedback(msg("§cUnknown slayer. Use zombie, spider, wolf, enderman, blaze, vampire or total.")); return 0; }
                    MarfyConfig.slayer = s;
                    MarfyConfig.save();
                    c.getSource().sendFeedback(msg("Showing " + s.color + s.bossName));
                    return 1;
                })))
                .then(ClientCommands.literal("above").then(ClientCommands.argument("count", IntegerArgumentType.integer(1, 10)).executes(c -> {
                    MarfyConfig.above = IntegerArgumentType.getInteger(c, "count");
                    MarfyConfig.save();
                    c.getSource().sendFeedback(msg("Showing §f" + MarfyConfig.above + " §7people above you"));
                    return 1;
                })))
        ));
    }

    static Component msg(String text) { return Component.literal(PREFIX + text); }
}
