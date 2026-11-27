package dev.botfight;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.Vec3d;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/** Spawns a preset's bots in front of the player, then kits them and sets them on the player. */
final class FightRunner {
    private static final int GIVE_UP_TICKS = 100;   // wait up to 5s for a bot to appear
    private static final int SETTLE_TICKS = 10;     // let it finish joining before kitting

    private static final class Job {
        String botName;
        BotFightMenu.BotCfg cfg;
        String playerName;
        int waited = 0;
        int settle = -1;
    }

    private static final List<Job> JOBS = new ArrayList<>();

    private FightRunner() {}

    static void start(ServerPlayerEntity player, String dimensionId, BotFightMenu.Preset preset) {
        MinecraftServer server = BotFightMenu.SERVER;
        if (server == null) return;
        if (!VexApi.available()) {
            player.sendMessage(Text.literal("VexBot is not installed on this server."), false);
            return;
        }

        if ("clear".equalsIgnoreCase(preset.action)) {
            int n = 0;
            for (String name : VexApi.listBots()) {
                if (VexApi.despawn(server, name)) n++;
            }
            JOBS.clear();
            player.sendMessage(Text.literal("Removed " + n + " bot(s)."), false);
            return;
        }

        String playerName = player.getName().getString();

        // Optional: set VexBot's (global) difficulty preset first.
        if (preset.difficulty != null && !preset.difficulty.isBlank()) {
            run(server, BotFightMenu.difficultyCommand
                    .replace("%difficulty%", preset.difficulty)
                    .replace("%player%", playerName));
        }
        for (String c : preset.commands) run(server, c.replace("%player%", playerName));

        double yaw = Math.toRadians(player.getYaw());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw);   // forward
        double rx = -Math.cos(yaw), rz = -Math.sin(yaw);  // right
        int count = preset.bots.size();

        for (int i = 0; i < count; i++) {
            BotFightMenu.BotCfg cfg = preset.bots.get(i);
            String name = sanitize(cfg.name);

            JOBS.removeIf(j -> j.botName.equals(name));
            if (VexApi.isBot(server, name)) VexApi.despawn(server, name);

            double lateral = (i - (count - 1) / 2.0) * 2.0;
            Vec3d pos = new Vec3d(
                    player.getX() + fx * 5 + rx * lateral,
                    player.getY(),
                    player.getZ() + fz * 5 + rz * lateral);
            float botYaw = player.getYaw() + 180f;

            if (!VexApi.spawn(server, name, pos, botYaw, dimensionId)) {
                player.sendMessage(Text.literal("VexBot could not spawn '" + name
                        + "' here (check /vexbot output in the console)."), false);
                continue;
            }
            Job job = new Job();
            job.botName = name;
            job.cfg = cfg;
            job.playerName = playerName;
            JOBS.add(job);
        }
    }

    static void tick(MinecraftServer server) {
        if (JOBS.isEmpty()) return;
        Iterator<Job> it = JOBS.iterator();
        while (it.hasNext()) {
            Job j = it.next();
            ServerPlayerEntity bot = VexApi.resolve(server, j.botName);
            if (bot == null) {
                if (++j.waited > GIVE_UP_TICKS) {
                    BotFightMenu.LOG.warn("Bot '{}' never appeared; giving up.", j.botName);
                    it.remove();
                }
                continue;
            }
            if (j.settle < 0) j.settle = SETTLE_TICKS;
            if (--j.settle > 0) continue;

            if (j.cfg.kitId != null && !j.cfg.kitId.isBlank()) {
                if (!VexApi.applyKit(server, bot, j.cfg.kitId)) {
                    BotFightMenu.LOG.warn("Kit id for '{}' was rejected by VexBot.", j.botName);
                }
            } else if (j.cfg.randomGear) {
                VexApi.randomGear(bot);
            }
            VexApi.hunt(j.botName, j.playerName);
            it.remove();
        }
    }

    private static void run(MinecraftServer server, String raw) {
        String cmd = raw.startsWith("/") ? raw.substring(1) : raw;
        server.getCommandManager().executeWithPrefix(server.getCommandSource(), cmd);
    }

    private static String sanitize(String raw) {
        String s = (raw == null || raw.isBlank() ? "Bot" : raw).replaceAll("[^A-Za-z0-9_]", "_");
        return s.length() > 16 ? s.substring(0, 16) : s;
    }
}
