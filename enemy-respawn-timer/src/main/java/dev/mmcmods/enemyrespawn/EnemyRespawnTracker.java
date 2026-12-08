package dev.mmcmods.enemyrespawn;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tracks Minemen Club Fireball Fight matches (1v1, 2v2, 3v3, 4v4, Duels,
 * Party Split, Party vs Party, Tournaments, Ranked/Unranked) and enemy
 * death -> 3s respawn -> 3s spawn protection timers.
 */
public class EnemyRespawnTracker {

    public static final class EnemyState {
        public final String name;
        public final long deathTimeMs;

        public EnemyState(String name, long deathTimeMs) {
            this.name = name;
            this.deathTimeMs = deathTimeMs;
        }
    }

    // Verified Minemen Club Fireball Fight death message formats
    private static final Pattern[] DEATH_PATTERNS = new Pattern[] {
            Pattern.compile("^([A-Za-z0-9_]{1,16}) fell into the void[.!]?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) was killed by [A-Za-z0-9_]{1,16}[.!]?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) was hit into the void by [A-Za-z0-9_]{1,16}[.!]?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) was shot by [A-Za-z0-9_]{1,16}(?: from [0-9.]+ blocks)?[.!]?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) died[.!]?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) burned to death[.!]?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) fell to their death(?: thanks to [A-Za-z0-9_]{1,16})?[.!]?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) was (?:blown up|burned|slain|trapped|knocked into the void|knocked off [^!.]*|hit off [^!.]*|pushed into the void|eliminated) by [A-Za-z0-9_]{1,16}[.!]?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) got farmed by [A-Za-z0-9_]{1,16}[.!]?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) blew up[.!]?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) (?:fell from a high place|hit the ground too hard|suffocated in a wall|drowned|tried to swim in lava|went up in flames)[.!]?$")
    };

    private static final Pattern FINAL_KILL_PREFIX = Pattern.compile("^([A-Za-z0-9_]{1,16})\\s+.*FINAL KILL[.!]?$");
    private static final Pattern OPPONENTS_PATTERN = Pattern.compile("^●?\\s*Opponents?:\\s*(.+)$");
    private static final Pattern VALID_USERNAME = Pattern.compile("^[A-Za-z0-9_]{1,16}$");
    private static final Pattern PARENS_SUFFIX = Pattern.compile("\\([^)]*\\)");
    private static final Pattern OPPONENT_SPLIT = Pattern.compile("\\s*(?:,|\\band\\b|&)\\s*", Pattern.CASE_INSENSITIVE);
    private static final Pattern TRUNCATED_OPPONENTS = Pattern.compile("(?:\\.{3}|\\bmore\\b)", Pattern.CASE_INSENSITIVE);

    private boolean inMatch = false;
    private boolean testMode = false;
    private long matchStartMs = 0L;

    private final Set<String> knownOpponents = new HashSet<String>();
    private boolean opponentsListComplete = false;
    private long knownOpponentsMs = 0L;

    private boolean sawFireballBanner = false;
    private long sawFireballBannerMs = 0L;
    private boolean sawMatchStarted = false;
    private long sawMatchStartedMs = 0L;
    private long lastTournamentHostMs = 0L;
    private int lobbyScoreboardTicks = 0;

    private final Map<String, EnemyState> activeEnemies = new LinkedHashMap<String, EnemyState>();

    public synchronized void startTest() {
        testMode = true;
        activeEnemies.clear();
        activeEnemies.put("ilymayo", new EnemyState("ilymayo", System.currentTimeMillis()));
    }

    public synchronized void reset() {
        inMatch = false;
        testMode = false;
        matchStartMs = 0L;
        knownOpponents.clear();
        opponentsListComplete = false;
        knownOpponentsMs = 0L;
        sawFireballBanner = false;
        sawFireballBannerMs = 0L;
        sawMatchStarted = false;
        sawMatchStartedMs = 0L;
        lastTournamentHostMs = 0L;
        lobbyScoreboardTicks = 0;
        activeEnemies.clear();
    }

    private synchronized void resetForWorldChange() {
        long now = System.currentTimeMillis();
        boolean keepPreMatch = !inMatch
                && ((knownOpponentsMs > 0L && (now - knownOpponentsMs) <= 10000L)
                || (sawFireballBanner && (now - sawFireballBannerMs) <= 10000L));
        if (keepPreMatch) {
            activeEnemies.clear();
            lobbyScoreboardTicks = 0;
            return;
        }
        reset();
    }

    private synchronized void startMatch(long startTs) {
        long now = System.currentTimeMillis();
        if (inMatch && !testMode && (now - matchStartMs) <= 4000L) {
            return;
        }
        testMode = false;
        inMatch = true;
        matchStartMs = startTs;
        lobbyScoreboardTicks = 0;
        activeEnemies.clear();
        // Drop stale opponent list if it came from an older match (> 30s ago)
        if (knownOpponentsMs > 0L && (now - knownOpponentsMs) > 30000L) {
            knownOpponents.clear();
            opponentsListComplete = false;
            knownOpponentsMs = 0L;
        }
    }

    public synchronized boolean hasActiveDisplay() {
        if (!testMode && (!inMatch || !isOnMinemenClub())) {
            return false;
        }
        pruneExpired();
        return !activeEnemies.isEmpty();
    }

    public synchronized List<EnemyState> getActiveStates() {
        pruneExpired();
        return new ArrayList<EnemyState>(activeEnemies.values());
    }

    public long getRespawnDurationMs() {
        EnemyRespawnConfig cfg = EnemyRespawnTimerMod.config;
        float sec = (cfg != null) ? cfg.respawnSeconds : 3.0f;
        return Math.max(500L, Math.round(sec * 1000.0f));
    }

    public long getSpawnProtDurationMs() {
        EnemyRespawnConfig cfg = EnemyRespawnTimerMod.config;
        if (cfg != null && !cfg.showSpawnProt) return 0L;
        float sec = (cfg != null) ? cfg.spawnProtSeconds : 3.0f;
        return Math.max(0L, Math.round(sec * 1000.0f));
    }

    private void pruneExpired() {
        long now = System.currentTimeMillis();
        long totalMs = getRespawnDurationMs() + getSpawnProtDurationMs();
        Iterator<Map.Entry<String, EnemyState>> it = activeEnemies.entrySet().iterator();
        while (it.hasNext()) {
            EnemyState st = it.next().getValue();
            if (now - st.deathTimeMs >= totalMs) {
                it.remove();
            }
        }
        if (testMode && activeEnemies.isEmpty()) {
            testMode = false;
        }
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if (event.type == 2) return;
        if (event.message == null) return;
        if (!isOnMinemenClub()) return;

        String formatted = event.message.getFormattedText();
        String raw = event.message.getUnformattedText();
        if (raw == null) return;
        String clean = EnumChatFormatting.getTextWithoutFormattingCodes(raw);
        if (clean == null) return;

        long now = System.currentTimeMillis();
        String[] cleanLines = clean.split("\\r?\\n");
        String[] fmtLines = (formatted != null) ? formatted.split("\\r?\\n") : null;
        for (int i = 0; i < cleanLines.length; i++) {
            String trimmed = cleanLines[i].trim();
            if (trimmed.isEmpty()) continue;
            String fmtLine = (fmtLines != null && i < fmtLines.length) ? fmtLines[i] : null;
            handleChatLine(trimmed, fmtLine, now);
        }
    }

    private void handleChatLine(String trimmed, String formattedLine, long now) {
        if (isPlayerChat(trimmed)) return;

        // Track global tournament lobby announcements (they always include "● Host:")
        if (trimmed.startsWith("● Host:") || trimmed.startsWith("Host:")) {
            lastTournamentHostMs = now;
            return;
        }

        // Parse 1v1 / 2v2 / 3v3 / 4v4 / Tournament / Duel / Party Split opponent names
        Matcher oppM = OPPONENTS_PATTERN.matcher(trimmed);
        if (oppM.matches()) {
            parseOpponents(oppM.group(1), now);
            return;
        }

        // Pre-match Fireball Fight indicators (ignore global tournament lobby ads)
        String lower = trimmed.toLowerCase(Locale.ROOT);
        boolean isGlobalTourneyAd = (now - lastTournamentHostMs) <= 2000L;
        if (lower.equals("fireball fight duel")
                || (lower.startsWith("fireball fight") && lower.contains("duel"))
                || lower.equals("fireball fight")
                || (!isGlobalTourneyAd && (lower.startsWith("● mode: fireball fight")
                        || lower.startsWith("mode: fireball fight")))) {
            sawFireballBanner = true;
            sawFireballBannerMs = now;
        }

        if (trimmed.contains("Fireball jump to the other team and destroy their bed")) {
            long startTs = (sawMatchStarted && (now - sawMatchStartedMs) <= 3000L) ? sawMatchStartedMs : now;
            startMatch(startTs);
            sawMatchStarted = false;
            sawFireballBanner = false;
            return;
        }

        if (trimmed.equals("Match started!")) {
            sawMatchStarted = true;
            sawMatchStartedMs = now;
            if (sawFireballBanner && (now - sawFireballBannerMs) <= 20000L) {
                startMatch(now);
                sawFireballBanner = false;
            }
            return;
        }

        // Fallback: "Fireball cooldown:" only occurs inside an active Fireball Fight match
        if (!inMatch && !testMode && trimmed.startsWith("Fireball cooldown:")) {
            if (sawMatchStarted && (now - sawMatchStartedMs) <= 120000L) {
                startMatch(sawMatchStartedMs);
                sawMatchStarted = false;
            } else if (!isScoreboardLobby(Minecraft.getMinecraft())) {
                startMatch(now);
            }
            return;
        }

        if (!inMatch) return;

        // Match end or leave
        if (trimmed.startsWith("Match Results")
                || trimmed.startsWith("Winner:")
                || trimmed.startsWith("Winners:")
                || trimmed.equals("(PLAY AGAIN)")
                || trimmed.startsWith("You left the match")
                || trimmed.startsWith("Searching for match")
                || trimmed.startsWith("Sending you to")) {
            reset();
            return;
        }

        // FINAL KILL -> player does NOT respawn, cancel any existing timer for them
        if (trimmed.contains("FINAL KILL")) {
            Matcher fk = FINAL_KILL_PREFIX.matcher(trimmed);
            if (fk.matches()) {
                synchronized (this) {
                    activeEnemies.remove(fk.group(1).toLowerCase(Locale.ROOT));
                }
            }
            return;
        }

        // Match normal death messages
        for (Pattern p : DEATH_PATTERNS) {
            Matcher m = p.matcher(trimmed);
            if (m.matches()) {
                String victim = m.group(1);
                if (isEnemyPlayer(victim, formattedLine)) {
                    synchronized (this) {
                        activeEnemies.put(victim.toLowerCase(Locale.ROOT), new EnemyState(victim, now));
                    }
                }
                return;
            }
        }
    }

    private synchronized void parseOpponents(String rawList, long now) {
        if (rawList == null) return;
        String stripped = PARENS_SUFFIX.matcher(rawList).replaceAll("").trim();
        boolean truncated = TRUNCATED_OPPONENTS.matcher(stripped).find();

        Minecraft mc = Minecraft.getMinecraft();
        String selfName = (mc != null && mc.thePlayer != null) ? mc.thePlayer.getName() : null;

        Set<String> parsed = new HashSet<String>();
        String[] parts = OPPONENT_SPLIT.split(stripped);
        for (String part : parts) {
            String tok = part.trim();
            if (tok.isEmpty()) continue;
            // Take first word if extra trailing text remains
            int sp = tok.indexOf(' ');
            if (sp > 0) {
                tok = tok.substring(0, sp).trim();
            }
            if (VALID_USERNAME.matcher(tok).matches()) {
                if (selfName == null || !selfName.equalsIgnoreCase(tok)) {
                    parsed.add(tok.toLowerCase(Locale.ROOT));
                }
            }
        }

        if (!parsed.isEmpty()) {
            knownOpponents.clear();
            knownOpponents.addAll(parsed);
            opponentsListComplete = !truncated;
            knownOpponentsMs = now;
        }
    }

    private boolean isEnemyPlayer(String playerName, String formattedLine) {
        if (playerName == null || playerName.isEmpty()) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return false;

        String selfName = mc.thePlayer.getName();
        if (selfName != null && selfName.equalsIgnoreCase(playerName)) {
            return false; // Never trigger on yourself
        }

        String lowerVictim = playerName.toLowerCase(Locale.ROOT);

        // Layer 1 (authoritative): pre-match Opponent / Opponents list
        synchronized (this) {
            if (!knownOpponents.isEmpty()) {
                if (knownOpponents.contains(lowerVictim)) {
                    return true;
                }
                if (opponentsListComplete) {
                    return false; // Complete opponent list excludes teammates
                }
            }
        }

        // Layer 2: scoreboard team / team color fallback (for FFA or truncated lists)
        if (mc.theWorld != null && selfName != null) {
            Scoreboard sb = mc.theWorld.getScoreboard();
            if (sb != null) {
                ScorePlayerTeam selfTeam = sb.getPlayersTeam(selfName);
                ScorePlayerTeam victimTeam = sb.getPlayersTeam(playerName);
                String selfColor = (selfTeam != null) ? extractLastTeamColor(selfTeam.getColorPrefix()) : null;
                String victimColor = (victimTeam != null) ? extractLastTeamColor(victimTeam.getColorPrefix()) : null;
                if (victimColor == null && formattedLine != null) {
                    victimColor = extractColorBeforeName(formattedLine, playerName);
                }
                if (selfColor != null && victimColor != null) {
                    return !selfColor.equals(victimColor);
                }
                if (selfTeam != null && victimTeam != null
                        && selfTeam.getRegisteredName() != null
                        && !selfTeam.getRegisteredName().isEmpty()
                        && selfTeam.getRegisteredName().equals(victimTeam.getRegisteredName())) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Extracts the LAST real team color code (§0-§9, §a-§f, excluding neutral §7/§8/§f/§0)
     * from a scoreboard prefix so bracket colors like §7[§cR§7] don't collide across teams.
     */
    private static String extractLastTeamColor(String prefix) {
        if (prefix == null) return null;
        String last = null;
        for (int i = 0; i < prefix.length() - 1; i++) {
            if (prefix.charAt(i) == '\u00a7') {
                char c = Character.toLowerCase(prefix.charAt(i + 1));
                if (isTeamColorCode(c)) {
                    last = "\u00a7" + c;
                }
            }
        }
        return last;
    }

    private static String extractColorBeforeName(String formattedLine, String name) {
        if (formattedLine == null || name == null) return null;
        int idx = formattedLine.indexOf(name);
        if (idx <= 0) return null;
        return extractLastTeamColor(formattedLine.substring(0, idx));
    }

    private static boolean isTeamColorCode(char c) {
        return c == '1' || c == '2' || c == '3' || c == '4' || c == '5' || c == '6'
                || c == '9' || c == 'a' || c == 'b' || c == 'c' || c == 'd' || c == 'e';
    }

    private boolean isPlayerChat(String trimmed) {
        if (trimmed.startsWith("Party »") || trimmed.startsWith("(From ") || trimmed.startsWith("(To ")) {
            return true;
        }
        int colon = trimmed.indexOf(": ");
        if (colon > 0 && colon < 60) {
            if (trimmed.startsWith("Winner:")
                    || trimmed.startsWith("Winners:")
                    || trimmed.startsWith("Losers:")
                    || trimmed.startsWith("● Mode:")
                    || trimmed.startsWith("Mode:")
                    || trimmed.startsWith("● Map:")
                    || trimmed.startsWith("Map:")
                    || trimmed.startsWith("● Opponent:")
                    || trimmed.startsWith("Opponent:")
                    || trimmed.startsWith("● Opponents:")
                    || trimmed.startsWith("Opponents:")
                    || trimmed.startsWith("● Host:")
                    || trimmed.startsWith("Host:")
                    || trimmed.startsWith("● Ping:")
                    || trimmed.startsWith("● Rating:")
                    || trimmed.startsWith("● Duration:")
                    || trimmed.startsWith("Fireball cooldown:")) {
                return false;
            }
            return true;
        }
        return false;
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) {
            if (inMatch && !testMode) reset();
            return;
        }

        if (!testMode && inMatch) {
            if (!isOnMinemenClub()) {
                reset();
                return;
            }
            long now = System.currentTimeMillis();
            if ((now - matchStartMs) > 4000L) {
                if (isScoreboardLobby(mc)) {
                    lobbyScoreboardTicks++;
                    if (lobbyScoreboardTicks >= 15) {
                        reset();
                        return;
                    }
                } else {
                    lobbyScoreboardTicks = 0;
                }
            }
        }

        synchronized (this) {
            pruneExpired();
        }
    }

    @SubscribeEvent
    public void onWorldUnload(WorldEvent.Unload event) {
        if (!testMode) resetForWorldChange();
    }

    @SubscribeEvent
    public void onDisconnect(FMLNetworkEvent.ClientDisconnectionFromServerEvent event) {
        reset();
    }

    public static boolean isOnMinemenClub() {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.isSingleplayer()) return false;
        ServerData data = mc.getCurrentServerData();
        if (data == null || data.serverIP == null) return false;
        return data.serverIP.toLowerCase(Locale.ROOT).contains("minemen.club");
    }

    private static boolean isScoreboardLobby(Minecraft mc) {
        if (mc == null || mc.theWorld == null) return false;
        Scoreboard sb = mc.theWorld.getScoreboard();
        if (sb == null) return false;
        ScoreObjective obj = sb.getObjectiveInDisplaySlot(1);
        if (obj == null) return false;
        Collection<Score> scores = sb.getSortedScores(obj);
        if (scores == null) return false;
        for (Score s : scores) {
            String playerName = s.getPlayerName();
            if (playerName == null || playerName.startsWith("#")) continue;
            ScorePlayerTeam team = sb.getPlayersTeam(playerName);
            String line = ScorePlayerTeam.formatPlayerName(team, playerName);
            String clean = EnumChatFormatting.getTextWithoutFormattingCodes(line);
            if (clean == null) continue;
            if (clean.contains("In Fights:") || clean.contains("In Queues:")) {
                return true;
            }
        }
        return false;
    }
}
