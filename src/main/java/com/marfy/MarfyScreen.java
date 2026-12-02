package com.marfy;

import com.marfy.compat.Compat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;

import java.net.URI;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Supplier;

/**
 * /marfy menu. Left: settings. Right: the global top 10 and the players right above you for the selected slayer
 * (data from eliteskyblock.com).
 */
public class MarfyScreen extends Screen {
    private static final int ACCENT = 0xFFB060E0, PANEL = 0xF0121018, SIDE = 0xF00C0A10, LINE_COL = 0x30FFFFFF,
        SELF_BG = 0x4055FF55, TEXT = 0xFFFFFFFF;
    private static final int ROW = 24, LABEL_W = 92, LIST_LINE = 11;

    private int px, py, pw, ph, leftX, leftW, ctrlX, ctrlW, rightX, rightW;
    private boolean needsRebuild;
    private final java.util.List<Object[]> labels = new java.util.ArrayList<>(); // text, y
    private int aboveLabelY;

    public MarfyScreen() { super(Component.literal("Marfy")); }

    @Override
    protected void init() {
        px = 10; py = 10; pw = this.width - 20; ph = this.height - 20;
        leftX = px + 10;
        leftW = Math.max(220, Math.min(280, pw / 2 - 20));
        ctrlX = leftX + LABEL_W;
        ctrlW = leftW - LABEL_W;
        rightX = leftX + leftW + 16;
        rightW = px + pw - 10 - rightX;
        // Opening the menu is a user action: load the top 10 + your rank for the shown slayer
        Ranking.requestTop(MarfyConfig.slayer, false);
        Ranking.requestRank(MarfyConfig.slayer, false);
        build();
    }

    private void build() {
        labels.clear();
        int y = py + 28;

        label("Widget", y);
        toggle(y, () -> MarfyConfig.widget, v -> MarfyConfig.widget = v);
        y += ROW;

        label("Background", y);
        toggle(y, () -> MarfyConfig.background, v -> MarfyConfig.background = v);
        y += ROW;

        // Slayer: 3 per line; the selected one is coloured and disabled
        label("Leaderboard", y);
        int bw = (ctrlW - 4) / 3;
        Slayer[] all = Slayer.values();
        for (int i = 0; i < all.length; i++) {
            Slayer s = all[i];
            boolean sel = s == MarfyConfig.slayer;
            Button b = Button.builder(Component.literal(sel ? s.color + "§l" + s.shortName : "§7" + s.shortName), btn -> {
                MarfyConfig.slayer = s;
                MarfyConfig.save();
                Ranking.requestTop(s, false);
                Ranking.requestRank(s, false);
                needsRebuild = true;
            }).bounds(ctrlX + (i % 3) * (bw + 2), y + (i / 3) * 21, bw, 20).build();
            b.active = !sel;
            this.addRenderableWidget(b);
        }
        y += ROW + 21 * ((all.length - 1) / 3);

        // People above: [-] N [+]
        label("People above", y);
        aboveLabelY = y;
        this.addRenderableWidget(Button.builder(Component.literal("-"), b -> { MarfyConfig.above = Math.max(1, MarfyConfig.above - 1); MarfyConfig.save(); })
            .bounds(ctrlX, y, 20, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("+"), b -> { MarfyConfig.above = Math.min(10, MarfyConfig.above + 1); MarfyConfig.save(); })
            .bounds(ctrlX + ctrlW - 20, y, 20, 20).build());
        y += ROW;

        label("Only Hypixel", y);
        toggle(y, () -> MarfyConfig.onlyHypixel, v -> MarfyConfig.onlyHypixel = v);
        y += ROW;

        label("Refresh every", y);
        cycle(y, () -> "§f" + MarfyConfig.refreshMinutes + " min", () -> {
            int next = MarfyConfig.REFRESH_CHOICES[0];
            for (int c : MarfyConfig.REFRESH_CHOICES) if (c > MarfyConfig.refreshMinutes) { next = c; break; }
            MarfyConfig.refreshMinutes = next;
        });
        y += ROW;

        // Credit (required by the Elite API terms): clickable link
        label("Data from", y);
        this.addRenderableWidget(Button.builder(Component.literal("§beliteskyblock.com"), b -> {
            try { Util.getPlatform().openUri(URI.create("https://eliteskyblock.com/")); } catch (Exception ignored) {}
        }).bounds(ctrlX, y, ctrlW, 20).build());

        // Bottom buttons
        int by = py + ph - 26, w3 = (leftW - 8) / 3;
        this.addRenderableWidget(Button.builder(Component.literal("§bRefresh now"), b -> {
            Ranking.requestRank(MarfyConfig.slayer, true);
            Ranking.requestTop(MarfyConfig.slayer, true);
        }).bounds(leftX, by, w3, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("§dMove widget"), b -> {
            MarfyConfig.save();
            Compat.setScreen(this.minecraft, new MoveScreen(this));
        }).bounds(leftX + w3 + 4, by, w3, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Done"), b -> this.onClose()).bounds(leftX + 2 * (w3 + 4), by, w3, 20).build());
    }

    private void label(String text, int y) { labels.add(new Object[]{text, y}); }

    private void toggle(int y, BooleanSupplier get, Consumer<Boolean> set) {
        this.addRenderableWidget(Button.builder(onOff(get.getAsBoolean()), b -> {
            set.accept(!get.getAsBoolean());
            MarfyConfig.save();
            b.setMessage(onOff(get.getAsBoolean()));
        }).bounds(ctrlX, y, ctrlW, 20).build());
    }

    private void cycle(int y, Supplier<String> text, Runnable next) {
        this.addRenderableWidget(Button.builder(Component.literal(text.get()), b -> {
            next.run();
            MarfyConfig.save();
            b.setMessage(Component.literal(text.get()));
        }).bounds(ctrlX, y, ctrlW, 20).build());
    }

    private static Component onOff(boolean on) { return Component.literal(on ? "§a§lON" : "§c§lOFF"); }

    @Override
    public void tick() {
        super.tick();
        if (needsRebuild) {
            needsRebuild = false;
            this.clearWidgets();
            build();
        }
    }

    // ------------------------------------------------------------ drawing

    @Override
    public void extractRenderState(GuiGraphicsExtractor c, int mx, int my, float d) {
        c.fill(0, 0, this.width, this.height, 0x90000000);
        c.fill(px - 1, py - 1, px + pw + 1, py + ph + 1, ACCENT);
        c.fill(px, py, px + pw, py + ph, PANEL);
        c.fill(px, py, leftX + leftW + 6, py + ph, SIDE);

        c.text(this.font, Component.literal("§d§l✦ Marfy §7· Slayer Leaderboards"), leftX, py + 8, TEXT, true);
        c.fill(leftX, py + 20, px + pw - 10, py + 21, ACCENT);

        for (Object[] l : labels) c.text(this.font, Component.literal((String) l[0]), leftX, (int) l[1] + 6, TEXT, false);
        Component above = Component.literal("§f§l" + MarfyConfig.above + " §7" + (MarfyConfig.above == 1 ? "person" : "people"));
        c.text(this.font, above, ctrlX + ctrlW / 2 - this.font.width(above) / 2, aboveLabelY + 6, TEXT, false);

        drawRight(c);
        super.extractRenderState(c, mx, my, d);
    }

    private void drawRight(GuiGraphicsExtractor c) {
        Slayer s = MarfyConfig.slayer;
        Ranking.Top top = Ranking.top(s);
        Ranking.Result me = Ranking.result(s);
        String myName = Minecraft.getInstance().getUser() != null ? Minecraft.getInstance().getUser().getName() : "You";
        int xpRight = rightX + rightW - 70, gapRight = rightX + rightW;
        int bottom = py + ph - 16;
        int y = py + 28;

        String count = top != null ? " §8(" + Ranking.commas(top.maxEntries()) + " players)" : "";
        c.text(this.font, Component.literal(s.color + "§l" + s.bossName + count), rightX, y, TEXT, true);
        y += 14;

        // Your standing
        if (me == null) {
            c.text(this.font, Component.literal("§7Your rank: " + Ranking.status), rightX, y, TEXT, false);
        } else if (me.rank() <= 0) {
            c.text(this.font, Component.literal("§7You're not on this leaderboard yet §8(needs " + Ranking.commas(me.minAmount()) + " XP)"), rightX, y, TEXT, false);
        } else {
            String profile = Ranking.profileName != null ? " §8(" + Ranking.profileName + ")" : "";
            c.text(this.font, Component.literal("§7Your rank: §e#" + Ranking.commas(me.rank()) + RankHud.change(me) + RankHud.levelText(s, me.amount())
                + " §8· §f" + Ranking.commas(me.amount()) + " XP" + profile), rightX, y, TEXT, false);
        }
        y += 16;

        // Top 10
        y = header(c, "§lTop 10", y, xpRight, gapRight);
        if (top == null) {
            c.text(this.font, Component.literal("§7" + Ranking.status), rightX, y, TEXT, false);
            y += LIST_LINE;
        } else {
            for (Ranking.Entry e : top.entries()) {
                if (y + LIST_LINE > bottom) break;
                boolean self = e.ign().equalsIgnoreCase(myName);
                row(c, e, self, me, y, xpRight, gapRight);
                y += LIST_LINE;
            }
        }
        y += 8;

        // Players right above you (+ you), when you're not in the top 10 already
        if (me != null && me.rank() > 10 && y + 3 * LIST_LINE < bottom) {
            y = header(c, "§lAbove you", y, xpRight, gapRight);
            int room = Math.max(0, (bottom - y) / LIST_LINE - 1);
            int n = Math.min(Math.min(MarfyConfig.above, me.above().size()), room);
            for (int i = n - 1; i >= 0; i--) {
                row(c, me.above().get(i), false, me, y, xpRight, gapRight);
                y += LIST_LINE;
            }
            row(c, new Ranking.Entry(me.rank(), myName, "", me.amount()), true, me, y, xpRight, gapRight);
        }

        String st = (Ranking.isBusy() ? "§e" : "§8") + Ranking.status
            + (me != null ? " §8· updated " + Ranking.age(me.fetched()) : "") + " §8· data: eliteskyblock.com";
        c.text(this.font, Component.literal(st), rightX, py + ph - 12, TEXT, false);
    }

    private int header(GuiGraphicsExtractor c, String title, int y, int xpRight, int gapRight) {
        c.text(this.font, Component.literal("§f" + title), rightX, y, TEXT, false);
        rightText(c, "§8XP", xpRight, y);
        rightText(c, "§8vs you", gapRight, y);
        c.fill(rightX, y + 9, rightX + rightW, y + 10, LINE_COL);
        return y + 12;
    }

    private void row(GuiGraphicsExtractor c, Ranking.Entry e, boolean self, Ranking.Result me, int y, int xpRight, int gapRight) {
        if (self) c.fill(rightX - 2, y - 1, rightX + rightW, y + LIST_LINE - 1, SELF_BG);
        c.text(this.font, Component.literal("§7#" + Ranking.commas(e.rank())), rightX, y, TEXT, false);
        c.text(this.font, Component.literal((self ? "§a" : "§f") + e.ign()), rightX + 40, y, TEXT, false);
        rightText(c, "§f" + Ranking.commas(e.amount()), xpRight, y);
        if (me != null && me.rank() > 0 && !self) {
            long diff = e.amount() - me.amount();
            rightText(c, diff > 0 ? "§c+" + Ranking.shortNum(diff) : diff < 0 ? "§a-" + Ranking.shortNum(-diff) : "§7=", gapRight, y);
        }
    }

    private void rightText(GuiGraphicsExtractor c, String text, int right, int y) {
        Component t = Component.literal(text);
        c.text(this.font, t, right - this.font.width(t), y, TEXT, false);
    }

    @Override
    public void onClose() {
        MarfyConfig.save();
        super.onClose();
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
