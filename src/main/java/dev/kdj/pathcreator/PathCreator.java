package dev.kdj.pathcreator;

import com.mojang.brigadier.Command;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.creativetab.v1.CreativeModeTabEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackBlockCallback;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.Permissions;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public final class PathCreator implements ModInitializer {
    private static final Map<UUID, Session> SESSIONS = new HashMap<>();
    private static final ResourceKey<Item> WAND_KEY =
            ResourceKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("pathcreator", "path_wand"));
    public static Item WAND;
    private int ticks;

    public static Session session(ServerPlayer p) {
        return SESSIONS.computeIfAbsent(p.getUUID(), id -> new Session());
    }

    public static boolean allowed(ServerPlayer p) {
        return p.isCreative() && p.permissions().hasPermission(Permissions.COMMANDS_GAMEMASTER);
    }

    public static void deny(ServerPlayer p) {
        p.sendSystemMessage(Component.literal("PathCreator needs creative mode and cheats or operator rights."));
    }

    @Override
    public void onInitialize() {
        WAND = Registry.register(BuiltInRegistries.ITEM, WAND_KEY,
                new WandItem(new Item.Properties().setId(WAND_KEY).stacksTo(1)));
        CreativeModeTabEvents.modifyOutputEvent(CreativeModeTabs.TOOLS_AND_UTILITIES).register(tab -> tab.accept(WAND));

        AttackBlockCallback.EVENT.register((player, level, hand, pos, direction) -> {
            if (hand != InteractionHand.MAIN_HAND || !player.getMainHandItem().is(WAND)) return InteractionResult.PASS;
            if (player instanceof ServerPlayer p && allowed(p)) session(p).remove(p, pos);
            return InteractionResult.SUCCESS; // the wand never breaks blocks
        });

        ServerTickEvents.END_SERVER_TICK.register(server -> {
            ticks++;
            for (ServerPlayer p : server.getPlayerList().getPlayers()) {
                Session s = SESSIONS.get(p.getUUID());
                if (s != null) s.tick(p, ticks);
            }
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SESSIONS.clear());

        CommandRegistrationCallback.EVENT.register((dispatcher, registry, environment) -> dispatcher.register(
                Commands.literal("pathmaker")
                        .executes(c -> run(c.getSource(), (p, s) -> p.getInventory().add(new ItemStack(WAND))))
                        .then(Commands.literal("menu").executes(c -> run(c.getSource(), (p, s) -> PathMenu.open(p, s))))
                        .then(Commands.literal("build").executes(c -> run(c.getSource(), (p, s) -> s.build(p))))
                        .then(Commands.literal("undo").executes(c -> run(c.getSource(), (p, s) -> s.undo(p))))
                        .then(Commands.literal("clear").executes(c -> run(c.getSource(), (p, s) -> s.clear(p))))));
    }

    private static int run(CommandSourceStack source, BiConsumer<ServerPlayer, Session> action)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer p = source.getPlayerOrException();
        if (!allowed(p)) {
            deny(p);
            return 0;
        }
        action.accept(p, session(p));
        return Command.SINGLE_SUCCESS;
    }
}
