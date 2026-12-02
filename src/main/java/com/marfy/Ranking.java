package com.marfy;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Global slayer leaderboards from the Elite API (https://eliteskyblock.com/, the same rankings SkyHelper's
 * /leaderboard shows). No API key needed.
 *
 *   GET /profiles/{uuid}                                        -> your selected SkyBlock profile id
 *   GET /leaderboard/{id}/{uuid}/{profileId}?includeUpcoming=true&upcoming=10
 *                                                               -> your rank + XP + the 10 players right above you
 *   GET /leaderboard/{id}?offset=0&limit=10                     -> top 10 (only while the menu is open)
 *
 * Elite API terms (https://eliteskyblock.com/apiterms): free/non-commercial, credit eliteskyblock.com where the data is
 * shown, requests only for the user themself (no looping over players), respect the rate limit. So Marfy only ever
 * asks for YOUR rank (+ the people right above you) and, while the menu is open, the top 10. At most one request every
 * 1.5 s, results reused for {@link MarfyConfig#refreshMinutes}, nothing is stored on disk.
 */
public final class Ranking {
    private Ranking() {}

    private static final String BASE = "https://api.eliteskyblock.com";
    private static final String USER_AGENT = "Marfy/1.0.0 (+https://eliteskyblock.com/; personal client mod)";
    private static final long TOP_MAX_AGE = 10 * 60_000L, PROFILE_MAX_AGE = 30 * 60_000L, RETRY_AFTER_FAIL = 60_000L;

    public record Entry(int rank, String ign, String profile, long amount) {}

    /** Your standing. rank &lt;= 0 = not on the leaderboard. above = players above you, nearest first. */
    public record Result(Slayer slayer, int rank, long amount, long minAmount, int previousRank, List<Entry> above, long fetched) {}

    public record Top(Slayer slayer, List<Entry> entries, int maxEntries, long fetched) {}

    private static final Map<Slayer, Result> results = new ConcurrentHashMap<>();
    private static final Map<Slayer, Top> tops = new ConcurrentHashMap<>();
    private static final Map<String, Long> failedAt = new ConcurrentHashMap<>();
    private static final Set<String> queued = ConcurrentHashMap.newKeySet();

    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15))
        .followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final ExecutorService WORKER = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Marfy-API");
        t.setDaemon(true);
        return t;
    });

    public static volatile String status = "Waiting...";
    public static volatile String profileName;
    private static volatile String profileId, profileOwner;
    private static volatile long profileFetched;
    private static volatile long lastCall, blockedUntil;

    // ------------------------------------------------------------ public

    public static Result result(Slayer s) { return results.get(s); }

    public static Top top(Slayer s) { return tops.get(s); }

    public static boolean isBusy() { return !queued.isEmpty(); }

    /** Every tick: keeps the selected slayer's rank fresh while the widget is on. */
    public static void tick(Minecraft mc) {
        if (mc.player == null) return;
        if (MarfyConfig.widget && (!MarfyConfig.onlyHypixel || RankHud.onHypixel(mc))) requestRank(MarfyConfig.slayer, false);
    }

    /** Fetch your rank for this slayer if it's older than the refresh interval (or force). */
    public static void requestRank(Slayer s, boolean force) {
        Result r = results.get(s);
        boolean fresh = r != null && System.currentTimeMillis() - r.fetched() < MarfyConfig.refreshMinutes * 60_000L;
        if (!force && fresh) return;
        submit("rank:" + s.eliteId, force, () -> fetchRank(s));
    }

    /** Top 10 of a leaderboard, for the menu. */
    public static void requestTop(Slayer s, boolean force) {
        Top t = tops.get(s);
        if (!force && t != null && System.currentTimeMillis() - t.fetched() < TOP_MAX_AGE) return;
        submit("top:" + s.eliteId, force, () -> fetchTop(s));
    }

    // ------------------------------------------------------------ background work

    private interface Job { void run() throws Exception; }

    private static void submit(String key, boolean force, Job job) {
        Long failed = failedAt.get(key);
        if (!force && failed != null && System.currentTimeMillis() - failed < RETRY_AFTER_FAIL) return;
        if (!queued.add(key)) return; // already waiting
        WORKER.submit(() -> {
            try {
                job.run();
                failedAt.remove(key);
            } catch (Exception e) {
                failedAt.put(key, System.currentTimeMillis());
                status = "§c" + e.getMessage();
                Marfy.LOG.warn("Marfy: {} failed: {}", key, e.toString());
            } finally {
                queued.remove(key);
            }
        });
    }

    private static String selfUuid() throws Exception {
        Minecraft mc = Minecraft.getInstance();
        if (mc.getUser() == null || mc.getUser().getProfileId() == null) throw new Exception("Not logged in");
        return mc.getUser().getProfileId().toString().replace("-", "");
    }

    /** Your selected SkyBlock profile (Elite ranks per profile, like SkyHelper). */
    private static String selectedProfile(String uuid) throws Exception {
        if (profileId != null && uuid.equals(profileOwner) && System.currentTimeMillis() - profileFetched < PROFILE_MAX_AGE) return profileId;
        status = "Finding your profile...";
        JsonElement root = get("/profiles/" + uuid);
        if (root == null || !root.isJsonArray() || root.getAsJsonArray().isEmpty()) {
            throw new Exception("Elite has no SkyBlock profile for you yet");
        }
        JsonObject chosen = null;
        for (JsonElement e : root.getAsJsonArray()) {
            if (!e.isJsonObject()) continue;
            JsonObject p = e.getAsJsonObject();
            if (chosen == null) chosen = p;
            if (p.has("selected") && p.get("selected").getAsBoolean()) { chosen = p; break; }
        }
        if (chosen == null || !chosen.has("profileId")) throw new Exception("Elite has no SkyBlock profile for you yet");
        profileId = chosen.get("profileId").getAsString().replace("-", "");
        profileName = chosen.has("profileName") && !chosen.get("profileName").isJsonNull() ? chosen.get("profileName").getAsString() : null;
        profileOwner = uuid;
        profileFetched = System.currentTimeMillis();
        return profileId;
    }

    private static void fetchRank(Slayer s) throws Exception {
        String uuid = selfUuid();
        String profile = selectedProfile(uuid);
        status = "Loading " + s.shortName + " rank...";
        JsonElement el = get("/leaderboard/" + s.eliteId + "/" + uuid + "/" + profile + "?includeUpcoming=true&upcoming=10");
        if (el == null || !el.isJsonObject()) throw new Exception("No leaderboard data");
        JsonObject o = el.getAsJsonObject();
        List<Entry> above = new ArrayList<>();
        if (o.has("upcomingPlayers") && o.get("upcomingPlayers").isJsonArray()) {
            for (JsonElement e : o.getAsJsonArray("upcomingPlayers")) above.add(entry(e.getAsJsonObject(), -1));
        }
        results.put(s, new Result(s, integer(o, "rank", -1), longVal(o, "amount"), longVal(o, "minAmount"),
            integer(o, "previousRank", -1), List.copyOf(above), System.currentTimeMillis()));
        status = "Up to date";
    }

    private static void fetchTop(Slayer s) throws Exception {
        status = "Loading " + s.shortName + " top 10...";
        JsonElement el = get("/leaderboard/" + s.eliteId + "?offset=0&limit=10");
        if (el == null || !el.isJsonObject()) throw new Exception("No leaderboard data");
        JsonObject o = el.getAsJsonObject();
        List<Entry> list = new ArrayList<>();
        int offset = integer(o, "offset", 0);
        if (o.has("entries") && o.get("entries").isJsonArray()) {
            JsonArray arr = o.getAsJsonArray("entries");
            for (int i = 0; i < arr.size(); i++) list.add(entry(arr.get(i).getAsJsonObject(), offset + i + 1));
        }
        tops.put(s, new Top(s, List.copyOf(list), integer(o, "maxEntries", list.size()), System.currentTimeMillis()));
        status = "Up to date";
    }

    private static Entry entry(JsonObject o, int fallbackRank) {
        return new Entry(integer(o, "rank", fallbackRank), str(o, "ign"), str(o, "profile"), longVal(o, "amount"));
    }

    // ------------------------------------------------------------ HTTP

    /** GET on the Elite API, one request at a time, at least 1.5 s apart; stops while rate limited. */
    private static JsonElement get(String path) throws Exception {
        long now = System.currentTimeMillis();
        if (now < blockedUntil) throw new Exception("Rate limited, retrying in " + ((blockedUntil - now) / 1000 + 1) + "s");
        long wait = lastCall + 1500 - now;
        if (wait > 0) Thread.sleep(wait);
        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + path))
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .timeout(Duration.ofSeconds(20))
            .GET().build();
        HttpResponse<String> res = HTTP.send(req, HttpResponse.BodyHandlers.ofString());
        lastCall = System.currentTimeMillis();
        int code = res.statusCode();
        if (code == 429) {
            long reset = res.headers().firstValue("x-ratelimit-reset").map(Ranking::parseLong).orElse(0L) * 1000L;
            blockedUntil = reset > lastCall && reset - lastCall < 10 * 60_000L ? reset : lastCall + 60_000L;
            throw new Exception("Rate limited by the Elite API, waiting");
        }
        if (code == 404) throw new Exception("Elite doesn't know this player/profile yet");
        if (code != 200) throw new Exception("Elite API returned " + code);
        return JsonParser.parseString(res.body());
    }

    private static long parseLong(String s) {
        try { return Long.parseLong(s.trim()); } catch (Exception e) { return 0; }
    }

    private static int integer(JsonObject o, String k, int def) {
        try { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsInt() : def; } catch (Exception e) { return def; }
    }

    private static long longVal(JsonObject o, String k) {
        try { return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsLong() : 0; } catch (Exception e) { return 0; }
    }

    private static String str(JsonObject o, String k) {
        return o.has(k) && !o.get(k).isJsonNull() ? o.get(k).getAsString() : "?";
    }

    // ------------------------------------------------------------ formatting

    public static String commas(long v) { return String.format(java.util.Locale.US, "%,d", v); }

    public static String shortNum(long v) {
        if (v >= 1_000_000_000L) return trim(v / 1_000_000_000.0) + "B";
        if (v >= 1_000_000L) return trim(v / 1_000_000.0) + "M";
        if (v >= 10_000L) return trim(v / 1_000.0) + "k";
        return commas(v);
    }

    private static String trim(double d) {
        String s = String.format(java.util.Locale.US, d >= 100 ? "%.1f" : "%.2f", d);
        return s.contains(".") ? s.replaceAll("0+$", "").replaceAll("\\.$", "") : s;
    }

    /** "3m ago" style age. */
    public static String age(long fetched) {
        long s = (System.currentTimeMillis() - fetched) / 1000;
        if (s < 60) return "just now";
        if (s < 3600) return (s / 60) + "m ago";
        return (s / 3600) + "h ago";
    }
}
