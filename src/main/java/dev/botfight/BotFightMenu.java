package dev.botfight;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.command.CommandSource;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.component.type.LoreComponent;
import net.minecraft.inventory.SimpleInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.SimpleNamedScreenHandlerFactory;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.command.CommandManager;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Bot Fight Menu - addon for VexBot (1.21.11, Fabric).
 * /botfight opens a menu; each button spawns bots through VexBot's public API.
 */
public class BotFightMenu implements ModInitializer {
    public static final Logger LOG = LoggerFactory.getLogger("botfightmenu");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public static MinecraftServer SERVER;
    public static List<Preset> presets = new ArrayList<>();
    public static String difficultyCommand = "vexbot difficulty preset %difficulty%";

    // ---------- config model ----------

    public static class BotCfg {
        public String name = "Bot";
        public String kitId = "";
        public boolean randomGear = false;

        public BotCfg() {}
        BotCfg(String name, String kitId, boolean randomGear) {
            this.name = name; this.kitId = kitId; this.randomGear = randomGear;
        }
    }

    public static class Preset {
        public String id = "";
        public String name = "";
        public String icon = "minecraft:iron_sword";
        public String description = "";
        public String action = "fight";   // "fight" or "clear"
        public String difficulty = "";    // easy, normal, hard, expert, professional, perfect (or blank)
        public List<BotCfg> bots = new ArrayList<>();
        public List<String> commands = new ArrayList<>();

        public Preset() {}
        Preset(String id, String name, String icon, String description, String difficulty, BotCfg... bots) {
            this.id = id; this.name = name; this.icon = icon;
            this.description = description; this.difficulty = difficulty;
            this.bots = new ArrayList<>(List.of(bots));
        }
    }

    public static class Config {
        public String _readme =
                "Each preset is one menu button. 'bots' = bots spawned in front of you (name max 16 chars). "
                + "Give a bot a 'kitId' (get one in game with /vexbot getkitid <kit>) or set randomGear true. "
                + "'difficulty' runs 'difficultyCommand' first - note VexBot's difficulty preset is GLOBAL, "
                + "so it affects all bots. 'commands' are extra console commands (%player% = you). "
                + "action 'clear' removes all bots.";
        public String difficultyCommand = "vexbot difficulty preset %difficulty%";
        public List<Preset> presets = new ArrayList<>();
    }

    private static Config defaults() {
        Config c = new Config();
        c.presets.add(new Preset("rookie", "Rookie Bot", "minecraft:wooden_sword", "Easy. Good for warming up.", "easy",
                new BotCfg("Rookie", "", true)));
        c.presets.add(new Preset("duelist", "Duelist", "minecraft:iron_sword", "Normal difficulty.", "normal",
                new BotCfg("Duelist", "", true)));
        c.presets.add(new Preset("veteran", "Veteran", "minecraft:diamond_sword", "Hard.", "hard",
                new BotCfg("Veteran", "", true)));
        c.presets.add(new Preset("expert", "Expert", "minecraft:netherite_sword", "Expert difficulty.", "expert",
                new BotCfg("Expert", "", true)));
        c.presets.add(new Preset("pro", "Professional", "minecraft:netherite_axe", "Professional difficulty.", "professional",
                new BotCfg("Pro", "", true)));
        c.presets.add(new Preset("perfect", "Perfect Bot", "minecraft:mace", "Maximum difficulty. Good luck.", "perfect",
                new BotCfg("Perfect", "", true)));
        c.presets.add(new Preset("squad", "Bot Squad (3)", "minecraft:iron_helmet", "Three hard bots at once.", "hard",
                new BotCfg("Squad_1", "", true), new BotCfg("Squad_2", "", true), new BotCfg("Squad_3", "", true)));
        Preset clear = new Preset("clear", "Remove All Bots", "minecraft:barrier", "Despawns every VexBot.", "");
        clear.action = "clear";
        c.presets.add(clear);
        return c;
    }

    // ---------- lifecycle ----------

    @Override
    public void onInitialize() {
        loadConfig();

        ServerLifecycleEvents.SERVER_STARTING.register(s -> SERVER = s);
        ServerLifecycleEvents.SERVER_STOPPED.register(s -> SERVER = null);
        ServerTickEvents.END_SERVER_TICK.register(FightRunner::tick);

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(CommandManager.literal("botfight")
                        .executes(ctx -> {
                            ServerPlayerEntity p = ctx.getSource().getPlayerOrThrow();
                            openMenu(p, dimensionOf(ctx.getSource().getWorld()));
                            return 1;
                        })
                        .then(CommandManager.literal("reload")
                                .executes(ctx -> {
                                    loadConfig();
                                    ctx.getSource().sendFeedback(
                                            () -> Text.literal("Loaded " + presets.size() + " bot presets."), false);
                                    return 1;
                                }))
                        .then(CommandManager.argument("id", StringArgumentType.word())
                                .suggests((c, b) -> CommandSource.suggestMatching(
                                        presets.stream().map(p -> p.id).toList(), b))
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    ServerPlayerEntity player = ctx.getSource().getPlayerOrThrow();
                                    for (Preset p : presets) {
                                        if (p.id.equalsIgnoreCase(id)) {
                                            FightRunner.start(player, dimensionOf(ctx.getSource().getWorld()), p);
                                            return 1;
                                        }
                                    }
                                    ctx.getSource().sendError(Text.literal("No bot preset with id '" + id + "'."));
                                    return 0;
                                }))));
    }

    private static String dimensionOf(net.minecraft.server.world.ServerWorld world) {
        return world.getRegistryKey().getValue().toString();
    }

    public static void loadConfig() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("botfightmenu.json");
        try {
            if (!Files.exists(file)) {
                Files.writeString(file, GSON.toJson(defaults()));
            }
            Config c = GSON.fromJson(Files.readString(file), Config.class);
            if (c == null) return;
            if (c.difficultyCommand != null && !c.difficultyCommand.isBlank()) difficultyCommand = c.difficultyCommand;
            presets = c.presets != null ? c.presets : new ArrayList<>();
            if (presets.size() > 54) presets = new ArrayList<>(presets.subList(0, 54));
        } catch (Exception e) {
            LOG.error("Could not read botfightmenu.json", e);
        }
    }

    // ---------- menu ----------

    public static void openMenu(ServerPlayerEntity player, String dimensionId) {
        int rows = Math.max(1, Math.min(6, (presets.size() + 8) / 9));
        SimpleInventory inv = new SimpleInventory(rows * 9);
        for (int i = 0; i < presets.size() && i < rows * 9; i++) {
            inv.setStack(i, iconFor(presets.get(i)));
        }
        player.openHandledScreen(new SimpleNamedScreenHandlerFactory(
                (syncId, playerInv, p) -> new MenuHandler(syncId, playerInv, inv, rows, dimensionId),
                Text.literal("Fight a Bot")));
    }

    private static ItemStack iconFor(Preset p) {
        Identifier id = Identifier.tryParse(p.icon);
        ItemStack stack = new ItemStack(id == null ? Items.PAPER : Registries.ITEM.get(id));
        stack.set(DataComponentTypes.CUSTOM_NAME,
                Text.literal(p.name).styled(s -> s.withItalic(false).withColor(Formatting.GOLD)));
        List<Text> lore = new ArrayList<>();
        if (p.description != null && !p.description.isEmpty()) {
            lore.add(Text.literal(p.description).styled(s -> s.withItalic(false).withColor(Formatting.GRAY)));
        }
        lore.add(Text.literal("clear".equalsIgnoreCase(p.action) ? "Click to remove" : "Click to fight!")
                .styled(s -> s.withItalic(false).withColor(Formatting.GREEN)));
        stack.set(DataComponentTypes.LORE, new LoreComponent(lore));
        return stack;
    }
}
