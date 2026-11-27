package dev.botfight;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.util.math.Vec3d;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Thin reflection wrapper around VexBot's public API class (vexbot.api.VexBotApi).
 * Reflection means this addon needs no VexBot jar to compile and survives
 * VexBot updates as long as the method names/arity stay the same.
 */
final class VexApi {
    private static Class<?> api;

    private VexApi() {}

    static boolean available() {
        if (api != null) return true;
        try {
            api = Class.forName("vexbot.api.VexBotApi");
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private static Object call(String name, Object... args) throws Exception {
        for (Method m : api.getMethods()) {
            if (m.getName().equals(name) && m.getParameterCount() == args.length
                    && Modifier.isStatic(m.getModifiers())) {
                return m.invoke(null, args);
            }
        }
        throw new NoSuchMethodException("VexBotApi." + name + "/" + args.length);
    }

    static boolean spawn(MinecraftServer server, String name, Vec3d pos, float yaw, String dimensionId) {
        try { return (boolean) call("spawnBot", server, name, pos, yaw, dimensionId); }
        catch (Exception e) { BotFightMenu.LOG.error("spawnBot failed", e); return false; }
    }

    static boolean despawn(MinecraftServer server, String name) {
        try { return (boolean) call("despawnBot", server, name); }
        catch (Exception e) { BotFightMenu.LOG.error("despawnBot failed", e); return false; }
    }

    static boolean isBot(MinecraftServer server, String name) {
        try { return (boolean) call("isBot", server, name); }
        catch (Exception e) { return false; }
    }

    static ServerPlayerEntity resolve(MinecraftServer server, String name) {
        try { return (ServerPlayerEntity) call("resolveBot", server, name); }
        catch (Exception e) { return null; }
    }

    static boolean applyKit(MinecraftServer server, ServerPlayerEntity bot, String kitId) {
        try { return (boolean) call("applyKitId", server, bot, kitId); }
        catch (Exception e) { BotFightMenu.LOG.error("applyKitId failed", e); return false; }
    }

    static void randomGear(ServerPlayerEntity bot) {
        try { call("giveRandomGear", bot); }
        catch (Exception e) { BotFightMenu.LOG.error("giveRandomGear failed", e); }
    }

    static boolean hunt(String botName, String targetName) {
        try { return (boolean) call("hunt", botName, targetName); }
        catch (Exception e) { BotFightMenu.LOG.error("hunt failed", e); return false; }
    }

    @SuppressWarnings("unchecked")
    static List<String> listBots() {
        try { return new ArrayList<>((List<String>) call("listBots")); }
        catch (Exception e) { return new ArrayList<>(); }
    }
}
