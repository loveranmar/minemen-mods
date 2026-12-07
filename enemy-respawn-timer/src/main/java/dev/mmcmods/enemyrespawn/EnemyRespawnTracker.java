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
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Tracks Minemen Club Fireball Fight matches and enemy death -> 3s respawn -> 3s spawn protection timers.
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
            Pattern.compile("^([A-Za-z0-9_]{1,16}) fell into the void!?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) was killed by [A-Za-z0-9_]{1,16}!?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) was hit into the void by [A-Za-z0-9_]{1,16}!?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) was shot by [A-Za-z0-9_]{1,16}(?: from [0-9.]+ blocks)?!?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) died!?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) burned to death!?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) fell to their death(?: thanks to [A-Za-z0-9_]{1,16})?!?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) was (?:blown up|burned|slain|trapped|knocked into the void) by [A-Za-z0-9_]{1,16}!?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) got farmed by [A-Za-z0-9_]{1,16}!?$"),
            Pattern.compile("^([A-Za-z0-9_]{1,16}) blew up!?$")
    };

    private static final Pattern FINAL_KILL_PREFIX = Pattern.compile("^([A-Za-z0-9_]{1,16})\\s+.*FINAL KILL!?$");
    private static final Pattern OPPONENT_PATTERN = Pattern.compile("^●?\\s*Opponent:\\s*([A-Za-z0-9_]{1,16})\\b.*$");

    private boolean inMatch = false;
    private boolean testMode = false;
    private long matchStartMs = 0L;
    private String knownOpponent = null;

    private boolean sawFireballBanner = false;
    private long sawFireballBannerMs = 0L;
    private boolean sawMatchStarted = false;
    private long sawMatchStartedMs = 0L;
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
        knownOpponent = null;
        sawFireballBanner = false;
        sawFireballBannerMs = 0L;
        sawMatchStarted = false;
        sawMatchStartedMs = 0L;
        lobbyScoreboardTicks = 0;
        activeEnemies.clear();
    }

    private synchronized void startMatch(long startTs) {
        testMode = false;
        inMatch = true;
        matchStartMs = startTs;
        lobbyScoreboardTicks = 0;
        activeEnemies.clear();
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

        String raw = event.message.getUnformattedText();
        if (raw == null) return;
        String clean = EnumChatFormatting.getTextWithoutFormattingCodes(raw);
        if (clean == null) return;

        long now = System.currentTimeMillis();
        String[] lines = clean.split("\\r?\\n");
        for (String line : lines) {
            String trimmed = line.trim();
            if (trimmed.isEmpty()) continue;
            handleChatLine(trimmed, now);
        }
    }

    private void handleChatLine(String trimmed, long now) {
        if (isPlayerChat(trimmed)) return;

        // Track 1v1 opponent name from pre-match banner
        Matcher oppM = OPPONENT_PATTERN.matcher(trimmed);
        if (oppM.matches()) {
            knownOpponent = oppM.group(1);
            return;
        }

        // Pre-match Fireball Fight indicators
        if (trimmed.equalsIgnoreCase("Fireball Fight Duel")
                || trimmed.startsWith("● Mode: Fireball Fight")
                || trimmed.startsWith("Mode: Fireball Fight")
                || trimmed.equalsIgnoreCase("Fireball Fight")) {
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

        if (!inMatch) return;

        // Match end or leave
        if (trimmed.startsWith("Match Results")
                || trimmed.startsWith("Winner:")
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
                if (isEnemyPlayer(victim)) {
                    synchronized (this) {
                        activeEnemies.put(victim.toLowerCase(Locale.ROOT), new EnemyState(victim, now));
                    }
                }
                return;
            }
        }
    }

    private boolean isEnemyPlayer(String playerName) {
        if (playerName == null || playerName.isEmpty()) return false;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.thePlayer == null) return false;

        String selfName = mc.thePlayer.getName();
        if (selfName != null && selfName.equalsIgnoreCase(playerName)) {
            return false; // Never trigger on yourself
        }

        // In 1v1, if we parsed the opponent name and this matches, definitely an enemy
        if (knownOpponent != null && knownOpponent.equalsIgnoreCase(playerName)) {
            return true;
        }

        // In 2v2 / team modes, filter out teammates using Minecraft scoreboard teams
        if (mc.theWorld != null && selfName != null) {
            Scoreboard sb = mc.theWorld.getScoreboard();
            if (sb != null) {
                ScorePlayerTeam selfTeam = sb.getPlayersTeam(selfName);
                ScorePlayerTeam victimTeam = sb.getPlayersTeam(playerName);
                if (selfTeam != null && victimTeam != null) {
                    if (selfTeam.getRegisteredName().equals(victimTeam.getRegisteredName())) {
                        return false; // Same scoreboard team = teammate
                    }
                    String selfColor = extractLeadingColor(selfTeam.getColorPrefix());
                    String victimColor = extractLeadingColor(victimTeam.getColorPrefix());
                    if (selfColor != null && selfColor.equals(victimColor)) {
                        return false; // Same team color prefix = teammate
                    }
                }
            }
        }

        return true;
    }

    private static String extractLeadingColor(String prefix) {
        if (prefix == null) return null;
        for (int i = 0; i < prefix.length() - 1; i++) {
            if (prefix.charAt(i) == '\u00a7') {
                char c = Character.toLowerCase(prefix.charAt(i + 1));
                if ((c >= '0' && c <= '9') || (c >= 'a' && c <= 'f')) {
                    return "\u00a7" + c;
                }
            }
        }
        return null;
    }

    private boolean isPlayerChat(String trimmed) {
        if (trimmed.startsWith("Party »") || trimmed.startsWith("(From ") || trimmed.startsWith("(To ")) {
            return true;
        }
        int colon = trimmed.indexOf(": ");
        if (colon > 0 && colon < 60) {
            if (trimmed.startsWith("Winner:")
                    || trimmed.startsWith("● Mode:")
                    || trimmed.startsWith("Mode:")
                    || trimmed.startsWith("● Map:")
                    || trimmed.startsWith("● Opponent:")
                    || trimmed.startsWith("Opponent:")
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
        if (!testMode) reset();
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
        if (mc.theWorld == null) return false;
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
            if (clean.contains("In Fights:") || clean.contains("In Queues:") || clean.contains("Online:")) {
                return true;
            }
        }
        return false;
    }
}
