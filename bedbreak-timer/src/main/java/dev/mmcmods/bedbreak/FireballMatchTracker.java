package dev.mmcmods.bedbreak;

import net.minecraft.client.Minecraft;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;
import net.minecraft.scoreboard.Scoreboard;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.event.world.WorldEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import net.minecraftforge.fml.common.network.FMLNetworkEvent;

import java.util.Collection;
import java.util.Locale;

/**
 * Tracks Minemen Club Fireball Fight matches (1v1, 2v2, 3v3, 4v4, Duels,
 * Party Split, Party vs Party, Tournaments, Ranked/Unranked) and drives
 * the 10:00 bedbreak countdown (with red warning + pling + flash on 5, 3, 2, 1)
 * followed by a count-up from 10:00 until the match ends or the player leaves.
 */
public class FireballMatchTracker {

    public static final long BEDBREAK_MS = 10L * 60L * 1000L; // 10:00

    private static final ResourceLocation SOUND_PLING = new ResourceLocation("note.pling");
    private static final ResourceLocation SOUND_ORB = new ResourceLocation("random.orb");
    private static final ResourceLocation SOUND_BREAK = new ResourceLocation("random.levelup");

    private boolean inMatch = false;
    private boolean testMode = false;
    private boolean bedsBroken = false;
    private long matchStartMs = 0L;
    private long bedsBrokenAtMs = 0L;

    // Pre-match detection window
    private boolean sawFireballBanner = false;
    private long sawFireballBannerMs = 0L;
    private boolean sawMatchStarted = false;
    private long sawMatchStartedMs = 0L;
    private long lastTournamentHostMs = 0L;

    // Alert deduplication & flash timestamp
    private int lastAlertSecond = -1;
    private boolean playedBedBreakSound = false;
    private long lastFlashMs = 0L;
    private int lobbyScoreboardTicks = 0;

    public boolean isActive() {
        if (testMode) return true;
        if (!inMatch) return false;
        return isOnMinemenClub();
    }

    public boolean isTestMode() {
        return testMode;
    }

    public boolean isBedsBroken() {
        return bedsBroken;
    }

    /** Start a short 6-second test countdown (so user can preview 5, 4, 3, 2, 1, 10:00+ in lobby). */
    public void startTest() {
        long now = System.currentTimeMillis();
        testMode = true;
        inMatch = true;
        bedsBroken = false;
        matchStartMs = now - (BEDBREAK_MS - 6500L);
        bedsBrokenAtMs = 0L;
        lastAlertSecond = -1;
        playedBedBreakSound = false;
        lastFlashMs = 0L;
    }

    public void stopTest() {
        if (testMode) {
            reset();
        }
    }

    public void reset() {
        inMatch = false;
        testMode = false;
        bedsBroken = false;
        matchStartMs = 0L;
        bedsBrokenAtMs = 0L;
        sawFireballBanner = false;
        sawFireballBannerMs = 0L;
        sawMatchStarted = false;
        sawMatchStartedMs = 0L;
        lastTournamentHostMs = 0L;
        lastAlertSecond = -1;
        playedBedBreakSound = false;
        lastFlashMs = 0L;
        lobbyScoreboardTicks = 0;
    }

    private void resetForWorldChange() {
        long now = System.currentTimeMillis();
        if (!inMatch && sawFireballBanner && (now - sawFireballBannerMs) <= 10000L) {
            lobbyScoreboardTicks = 0;
            return;
        }
        reset();
    }

    private void startMatch(long startTimeMs) {
        long now = System.currentTimeMillis();
        if (inMatch && !testMode && (now - matchStartMs) <= 4000L) {
            return;
        }
        testMode = false;
        inMatch = true;
        bedsBroken = false;
        matchStartMs = startTimeMs;
        bedsBrokenAtMs = 0L;
        lastAlertSecond = -1;
        playedBedBreakSound = false;
        lastFlashMs = 0L;
        lobbyScoreboardTicks = 0;
    }

    public long getRemainingMs() {
        if (!isActive() || bedsBroken) return 0L;
        long elapsed = System.currentTimeMillis() - matchStartMs;
        long rem = BEDBREAK_MS - elapsed;
        return rem > 0L ? rem : 0L;
    }

    /** Elapsed match time in ms, guaranteed >= 10:00 once beds are broken. */
    public long getCountUpMs() {
        if (!isActive()) return BEDBREAK_MS;
        long now = System.currentTimeMillis();
        if (bedsBrokenAtMs > 0L) {
            return BEDBREAK_MS + Math.max(0L, now - bedsBrokenAtMs);
        }
        return Math.max(BEDBREAK_MS, now - matchStartMs);
    }

    /** Returns true while countdown is in the final 5 seconds (<= 5s remaining and not yet broken). */
    public boolean isWarningRed() {
        if (!isActive() || bedsBroken) return false;
        return getRemainingMs() <= 5000L;
    }

    /** Flash intensity 0.0..1.0 right after a flash trigger (at 5, 3, 2, 1, 0). */
    public float getFlashIntensity() {
        if (lastFlashMs <= 0L) return 0f;
        long age = System.currentTimeMillis() - lastFlashMs;
        if (age < 0L || age > 420L) return 0f;
        // Fast bright flash pulse
        float norm = 1.0f - (age / 420.0f);
        return norm * norm;
    }

    public String getFormattedTime() {
        if (!isActive()) return "10:00";
        if (!bedsBroken) {
            long remMs = getRemainingMs();
            // Ceiling seconds so 5000..4001 displays 00:05, 1000..1 displays 00:01
            long totalSec = (remMs + 999L) / 1000L;
            if (totalSec > 600L) totalSec = 600L;
            long mins = totalSec / 60L;
            long secs = totalSec % 60L;
            return String.format(Locale.US, "%02d:%02d", mins, secs);
        } else {
            long totalSec = getCountUpMs() / 1000L;
            long mins = totalSec / 60L;
            long secs = totalSec % 60L;
            return String.format(Locale.US, "%02d:%02d", mins, secs);
        }
    }

    @SubscribeEvent
    public void onChat(ClientChatReceivedEvent event) {
        if (event.type == 2) return; // ignore action bar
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
        // Ignore obvious player chat lines
        if (isPlayerChat(trimmed)) return;

        // Track global tournament lobby announcements (they always include "● Host:")
        if (trimmed.startsWith("● Host:") || trimmed.startsWith("Host:")) {
            lastTournamentHostMs = now;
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

        // Exact Fireball Fight start description sent right at Match started!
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

        if (!inMatch || testMode) return;

        // Exact bed break chat message on Minemen Club
        if (trimmed.equals("ALL BEDS HAVE BEEN DESTROYED!")) {
            triggerBedsBroken(now);
            return;
        }

        // Match end or leave messages
        if (trimmed.startsWith("Match Results")
                || trimmed.startsWith("Winner:")
                || trimmed.startsWith("Winners:")
                || trimmed.equals("(PLAY AGAIN)")
                || trimmed.startsWith("You left the match")
                || trimmed.startsWith("Searching for match")
                || trimmed.startsWith("Sending you to")) {
            reset();
        }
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

    private void triggerBedsBroken(long now) {
        if (!bedsBroken) {
            bedsBroken = true;
            bedsBrokenAtMs = now;
            if (!playedBedBreakSound) {
                playedBedBreakSound = true;
                lastFlashMs = now;
                playSound(SOUND_PLING, 2.0f);
                playSound(SOUND_BREAK, 1.0f);
            }
        }
    }

    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.thePlayer == null) {
            if (inMatch && !testMode) reset();
            return;
        }

        if (!testMode && inMatch && !isOnMinemenClub()) {
            reset();
            return;
        }

        if (!isActive()) return;

        long now = System.currentTimeMillis();

        // Auto-stop test mode after counting up to 10:05
        if (testMode && bedsBroken && (now - bedsBrokenAtMs) >= 5000L) {
            reset();
            return;
        }

        // If player left mid-match back to Minemen lobby without seeing Match Results, detect via scoreboard
        if (!testMode && (now - matchStartMs) > 4000L) {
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

        // Handle countdown warnings & transition to count-up at 0:00
        if (!bedsBroken) {
            long remMs = getRemainingMs();
            if (remMs <= 0L) {
                triggerBedsBroken(now);
            } else {
                int secCeil = (int) ((remMs + 999L) / 1000L);
                if (secCeil != lastAlertSecond) {
                    boolean trigger = false;
                    float pitch = 1.0f;
                    boolean extraFx = false;

                    if (secCeil == 5) {
                        trigger = true;
                        pitch = 1.0f;
                    } else if (secCeil == 4 && BedbreakTimerMod.config != null && BedbreakTimerMod.config.alertAtFour) {
                        trigger = true;
                        pitch = 1.1f;
                    } else if (secCeil == 3) {
                        trigger = true;
                        pitch = 1.25f;
                        extraFx = true;
                    } else if (secCeil == 2) {
                        trigger = true;
                        pitch = 1.5f;
                        extraFx = true;
                    } else if (secCeil == 1) {
                        trigger = true;
                        pitch = 1.8f;
                        extraFx = true;
                    }

                    if (trigger) {
                        lastAlertSecond = secCeil;
                        lastFlashMs = now;
                        playSound(SOUND_PLING, pitch);
                        if (extraFx) {
                            playSound(SOUND_ORB, pitch);
                        }
                    }
                }
            }
        }
    }

    private void playSound(ResourceLocation sound, float pitch) {
        BedbreakConfig cfg = BedbreakTimerMod.config;
        if (cfg == null || !cfg.enabled || !cfg.soundEnabled || cfg.soundVolume <= 0.01f) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || mc.getSoundHandler() == null) return;
        float vol = Math.max(0.0f, Math.min(1.0f, cfg.soundVolume));
        mc.getSoundHandler().playSound(new UiSound(sound, vol, pitch));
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

    /** Non-attenuated UI sound with configurable volume and pitch. */
    private static class UiSound extends PositionedSoundRecord {
        UiSound(ResourceLocation sound, float volume, float pitch) {
            super(sound, volume, pitch, 0.0F, 0.0F, 0.0F);
            this.attenuationType = AttenuationType.NONE;
        }
    }
}
