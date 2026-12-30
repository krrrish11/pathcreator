package dev.kdj.pathcreator;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A vanilla chest screen used as the menu, so no client screen code is needed. */
public final class PathMenu extends ChestMenu {
    private final SimpleContainer box;
    private final Session session;

    private PathMenu(int id, Inventory inv, SimpleContainer box, Session session) {
        super(MenuType.GENERIC_9x6, id, inv, box, 6);
        this.box = box;
        this.session = session;
        draw();
    }

    public static void open(ServerPlayer p, Session s) {
        p.openMenu(new SimpleMenuProvider((id, inv, player) -> new PathMenu(id, inv, new SimpleContainer(54), s),
                Component.literal("PathCreator")));
    }

    private void button(int slot, ItemStack stack, String name) {
        stack.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        box.setItem(slot, stack);
    }

    private void draw() {
        Settings c = session.cfg;
        for (int i = 0; i < Style.ALL.size(); i++) {
            Style s = Style.ALL.get(i);
            ItemStack icon = new ItemStack(Planner.block(Style.pick(s.mix(), new java.util.Random(1))).asItem());
            if (icon.isEmpty()) icon = new ItemStack(Items.PAPER);
            button(i, icon, (i == c.style ? "> " : "") + (i + 1) + ". " + s.name());
        }
        button(36, new ItemStack(Items.OAK_SLAB), "Width: " + c.width + " (left +, right -)");
        button(37, new ItemStack(Items.STRING), "Curves: " + c.curve);
        button(38, new ItemStack(Items.POPPY), "Decoration: " + c.decoration);
        button(39, new ItemStack(Items.GRAVEL), "Rough edges: " + c.edges);
        button(40, new ItemStack(Items.LANTERN), "Lights: " + c.lights);
        button(41, new ItemStack(Items.FEATHER), "Shuffle details");
        button(42, new ItemStack(Items.OAK_LOG), "Go around trees: " + (c.avoidTrees ? "on" : "off"));
        button(43, new ItemStack(Items.OAK_FENCE), "Crossing: " + c.crossing.name().toLowerCase().replace('_', ' '));
        button(45, new ItemStack(Items.EMERALD_BLOCK), "Build path");
        button(47, new ItemStack(Items.CLOCK), "Undo last path");
        button(49, new ItemStack(Items.BARRIER), "Clear points");
    }

    private static int cycle(int v, int step, int min, int max) {
        return min + Math.floorMod(v - min + step, max - min + 1);
    }

    @Override
    public void clicked(int slot, int button, ContainerInput input, Player player) {
        // never call super: nothing in this screen can be taken
        if (!(player instanceof ServerPlayer p) || !PathCreator.allowed(p)) return;
        Settings c = session.cfg;
        int step = button == 1 ? -1 : 1;
        if (slot >= 0 && slot < Style.ALL.size()) c.style = slot;
        else if (slot == 36) c.width = cycle(c.width, step, 1, 9);
        else if (slot == 37) c.curve = cycle(c.curve, step, 0, 4);
        else if (slot == 38) c.decoration = cycle(c.decoration, step, 0, 3);
        else if (slot == 39) c.edges = cycle(c.edges, step, 0, 3);
        else if (slot == 40) c.lights = cycle(c.lights, step, 0, 3);
        else if (slot == 41) c.seed++;
        else if (slot == 42) c.avoidTrees = !c.avoidTrees;
        else if (slot == 43) {
            Settings.Crossing[] all = Settings.Crossing.values();
            c.crossing = all[cycle(c.crossing.ordinal(), step, 0, all.length - 1)];
        } else if (slot == 45) { p.closeContainer(); session.build(p); return; }
        else if (slot == 47) session.undo(p);
        else if (slot == 49) session.clear(p);
        session.refresh(p);
        draw();
        broadcastFullState();
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) { return ItemStack.EMPTY; }
}
