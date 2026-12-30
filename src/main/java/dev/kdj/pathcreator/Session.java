package dev.kdj.pathcreator;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetHeldSlotPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** One player's points, preview and undo history. */
public final class Session {
    private record Change(BlockPos pos, BlockState before, BlockState after) {}
    private record Built(ServerLevel level, List<Change> changes) {}

    public final Settings cfg = new Settings();
    private final List<Spline.Point> points = new ArrayList<>();
    private final Deque<Built> history = new ArrayDeque<>();
    private Map<BlockPos, BlockState> plan = Map.of();
    private final Set<BlockPos> shown = new HashSet<>();
    private ServerLevel level;
    private int drag = -1, grabSegment = -1;
    private BlockPos grabStart;
    private int lastSlot = -1;
    private boolean dirty;

    private void enter(ServerPlayer p) {
        if (level != p.level()) {
            level = p.level();
            points.clear();
            shown.clear();
            plan = Map.of();
            drag = grabSegment = -1;
        }
    }

    private static BlockPos target(ServerPlayer p) {
        HitResult hit = p.pick(64, 1f, false);
        return hit instanceof BlockHitResult b && hit.getType() == HitResult.Type.BLOCK ? b.getBlockPos() : null;
    }

    private int pointAt(BlockPos t) {
        for (int i = 0; i < points.size(); i++) {
            Spline.Point q = points.get(i);
            if (Math.hypot(q.x - t.getX() - 0.5, q.z - t.getZ() - 0.5) <= 1.5) return i;
        }
        return -1;
    }

    private int segmentAt(BlockPos t) {
        for (Spline.Sample s : Spline.sample(points, cfg.curve / 2.0, 0.5))
            if (Math.hypot(s.x() - t.getX() - 0.5, s.z() - t.getZ() - 0.5) <= Math.max(1, cfg.width / 2.0)) return s.segment();
        return -1;
    }

    private static Spline.Point point(BlockPos t) {
        return new Spline.Point(t.getX() + 0.5, t.getY(), t.getZ() + 0.5);
    }

    public void press(ServerPlayer p) {
        enter(p);
        BlockPos t = target(p);
        if (t == null) return;
        drag = pointAt(t);
        grabSegment = -1;
        grabStart = t;
        if (drag >= 0) return;
        if (points.size() > 1 && (grabSegment = segmentAt(t)) >= 0) return;
        points.add(point(t));
        dirty = true;
    }

    public void remove(ServerPlayer p, BlockPos clicked) {
        enter(p);
        BlockPos t = target(p);
        int i = pointAt(t != null ? t : clicked);
        if (i < 0) return;
        points.remove(i);
        drag = -1;
        dirty = true;
    }

    public void tick(ServerPlayer p, int ticks) {
        boolean holding = p.getMainHandItem().is(PathCreator.WAND);
        int slot = p.getInventory().getSelectedSlot();
        if (level != null && level != p.level()) enter(p);

        // Scrolling while aiming at a point changes its bend instead of the hotbar slot.
        if (!holding && lastSlot >= 0 && slot != lastSlot && !points.isEmpty() && PathCreator.allowed(p)) {
            int delta = Math.floorMod(slot - lastSlot, 9);
            BlockPos t = target(p);
            int i = t == null ? -1 : pointAt(t);
            if (i >= 0 && (delta == 1 || delta == 8)) {
                Spline.Point q = points.get(i);
                q.round = Math.max(0, Math.min(2, q.round + (delta == 8 ? 0.25 : -0.25)));
                p.getInventory().setSelectedSlot(lastSlot);
                p.connection.send(new ClientboundSetHeldSlotPacket(lastSlot));
                p.sendOverlayMessage(Component.literal("Bend: " + q.round));
                dirty = true;
                return;
            }
        }
        lastSlot = holding ? slot : -1;

        if (!holding || !PathCreator.allowed(p)) {
            hidePreview(p);
            return;
        }
        enter(p);
        if (!p.isUsingItem()) drag = grabSegment = -1;
        else if (ticks % 2 == 0) {
            BlockPos t = target(p);
            if (t != null) {
                if (grabSegment >= 0 && t.distManhattan(grabStart) > 1) {
                    drag = grabSegment + 1;
                    points.add(drag, point(t));
                    grabSegment = -1;
                    dirty = true;
                }
                if (drag >= 0 && drag < points.size()) {
                    Spline.Point q = points.get(drag);
                    if (q.x != t.getX() + 0.5 || q.z != t.getZ() + 0.5) {
                        q.x = t.getX() + 0.5;
                        q.y = t.getY();
                        q.z = t.getZ() + 0.5;
                        dirty = true;
                    }
                }
            }
        }
        if (dirty && ticks % 4 == 0) refresh(p);
        else if (ticks % 20 == 0) showPreview(p);
        if (ticks % 10 == 0) hint(p);
    }

    private void hint(ServerPlayer p) {
        BlockPos t = target(p);
        String text;
        if (t != null && pointAt(t) >= 0) text = "Hold right: drag | Left: remove | Scroll: bend";
        else if (t != null && points.size() > 1 && segmentAt(t) >= 0) text = "Hold right and pull: curve";
        else text = "Right: add point" + (points.size() > 1 ? " | Sneak+right: menu" : "");
        p.sendOverlayMessage(Component.literal(text));
    }

    public void refresh(ServerPlayer p) {
        enter(p);
        dirty = false;
        hidePreview(p);
        plan = Planner.plan(level, points, cfg);
        if (plan.isEmpty() && points.size() > 1) p.sendSystemMessage(Component.literal("Path is longer than 2,000 blocks."));
        showPreview(p);
    }

    /** Ghost blocks: sent to this player only, the world is not touched. */
    private void showPreview(ServerPlayer p) {
        for (Map.Entry<BlockPos, BlockState> e : plan.entrySet()) {
            if (e.getKey().distSqr(p.blockPosition()) > 96 * 96) continue;
            p.connection.send(new ClientboundBlockUpdatePacket(e.getKey(), e.getValue()));
            shown.add(e.getKey());
        }
        for (Spline.Point q : points) { // markers
            BlockPos m = BlockPos.containing(q.x, q.y + 2, q.z);
            p.connection.send(new ClientboundBlockUpdatePacket(m, Planner.block("lime_stained_glass").defaultBlockState()));
            shown.add(m);
        }
    }

    private void hidePreview(ServerPlayer p) {
        if (shown.isEmpty()) return;
        if (level == p.level()) for (BlockPos pos : shown) p.connection.send(new ClientboundBlockUpdatePacket(level, pos));
        shown.clear();
        dirty = !points.isEmpty();
    }

    public void build(ServerPlayer p) {
        enter(p);
        hidePreview(p);
        Map<BlockPos, BlockState> fresh = Planner.plan(level, points, cfg);
        if (fresh.isEmpty()) {
            p.sendSystemMessage(Component.literal("Set at least two points (max length 2,000)."));
            return;
        }
        List<Change> changes = new ArrayList<>();
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        fresh.forEach((pos, state) -> {
            BlockState before = level.getBlockState(pos);
            if (before != state && level.setBlock(pos, state, flags)) changes.add(new Change(pos, before, state));
        });
        // connect fences, walls and stairs now that neighbours exist
        for (int i = 0; i < changes.size(); i++) {
            Change c = changes.get(i);
            if (c.after.isAir() || !level.getBlockState(c.pos).is(c.after.getBlock())) continue;
            BlockState joined = Block.updateFromNeighbourShapes(c.after, level, c.pos);
            if (!joined.isAir() && joined != c.after) level.setBlock(c.pos, joined, flags);
        }
        history.push(new Built(level, changes));
        while (history.size() > 10) history.removeLast();
        points.clear();
        plan = Map.of();
        dirty = false;
        p.sendSystemMessage(Component.literal("Built " + changes.size() + " block changes. /pathmaker undo to revert."));
    }

    public void undo(ServerPlayer p) {
        Built b = history.poll();
        if (b == null) {
            p.sendSystemMessage(Component.literal("Nothing to undo."));
            return;
        }
        for (int i = b.changes.size() - 1; i >= 0; i--) {
            Change c = b.changes.get(i);
            // skip blocks someone has changed since
            if (b.level.getBlockState(c.pos).is(c.after.getBlock()))
                b.level.setBlock(c.pos, c.before, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
        }
        p.sendSystemMessage(Component.literal("Path removed."));
    }

    public void clear(ServerPlayer p) {
        hidePreview(p);
        points.clear();
        plan = Map.of();
        dirty = false;
    }
}
