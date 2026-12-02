package com.marfy;

/**
 * The SkyBlock slayers, plus total slayer XP. {@code eliteId} is the Elite API leaderboard id
 * (https://api.eliteskyblock.com/leaderboard/&lt;eliteId&gt;).
 */
public enum Slayer {
    REVENANT("zombie-slayer", "Revenant Horror", "Revenant", "§c", new long[]{5, 15, 200, 1_000, 5_000, 20_000, 100_000, 400_000, 1_000_000}),
    TARANTULA("spider-slayer", "Tarantula Broodfather", "Tarantula", "§8", new long[]{5, 25, 200, 1_000, 5_000, 20_000, 100_000, 400_000, 1_000_000}),
    SVEN("wolf-slayer", "Sven Packmaster", "Sven", "§f", new long[]{10, 30, 250, 1_500, 5_000, 20_000, 100_000, 400_000, 1_000_000}),
    VOIDGLOOM("enderman-slayer", "Voidgloom Seraph", "Voidgloom", "§5", new long[]{10, 30, 250, 1_500, 5_000, 20_000, 100_000, 400_000, 1_000_000}),
    INFERNO("blaze-slayer", "Inferno Demonlord", "Inferno", "§6", new long[]{10, 30, 250, 1_500, 5_000, 20_000, 100_000, 400_000, 1_000_000}),
    RIFTSTALKER("vampire-slayer", "Riftstalker Bloodfiend", "Riftstalker", "§4", new long[]{20, 75, 240, 840, 2_400}),
    TOTAL("slayer-xp", "Total Slayer XP", "Total", "§e", null);

    public final String eliteId;
    public final String bossName;
    public final String shortName;
    public final String color;
    /** Total XP needed for each level (null = no levels, for the total). */
    private final long[] levels;

    Slayer(String eliteId, String bossName, String shortName, String color, long[] levels) {
        this.eliteId = eliteId;
        this.bossName = bossName;
        this.shortName = shortName;
        this.color = color;
        this.levels = levels;
    }

    /** Slayer level for this XP, or -1 for the total. */
    public int level(long xp) {
        if (levels == null) return -1;
        int lvl = 0;
        for (long need : levels) if (xp >= need) lvl++;
        return lvl;
    }

    /** Accepts zombie/revenant, spider/tarantula, wolf/sven, enderman/voidgloom, blaze/inferno, vampire/riftstalker, total. */
    public static Slayer byKey(String key) {
        String k = key.toLowerCase(java.util.Locale.ROOT);
        for (Slayer s : values()) {
            if (s.name().equalsIgnoreCase(k) || s.shortName.equalsIgnoreCase(k) || s.eliteId.equals(k) || s.eliteId.startsWith(k + "-")) return s;
        }
        return null;
    }
}
