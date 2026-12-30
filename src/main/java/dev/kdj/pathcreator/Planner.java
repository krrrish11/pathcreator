package dev.kdj.pathcreator;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** Turns control points into a map of block changes. Reads the world, never writes it. */
public final class Planner {
    public static final double MAX_LENGTH = 2000;

    /** Only these (and plants, snow, leaves) may be replaced, so builds are left alone. */
    private static final Set<String> NATURAL = Set.of(("grass_block dirt coarse_dirt rooted_dirt podzol mycelium dirt_path farmland "
            + "moss_block pale_moss_block mud sand red_sand gravel clay sandstone red_sandstone stone granite diorite andesite "
            + "deepslate tuff calcite basalt smooth_basalt blackstone netherrack soul_sand soul_soil end_stone terracotta "
            + "white_terracotta orange_terracotta yellow_terracotta brown_terracotta red_terracotta light_gray_terracotta "
            + "snow_block snow powder_snow ice packed_ice blue_ice coal_ore iron_ore copper_ore moss_carpet leaf_litter pink_petals").split(" "));

    private final ServerLevel level;
    private final Settings cfg;
    private final Style style;
    private final Map<BlockPos, BlockState> out = new LinkedHashMap<>();
    private final Set<Long> pathCells = new HashSet<>();

    private Planner(ServerLevel level, Settings cfg) {
        this.level = level;
        this.cfg = cfg;
        this.style = Style.ALL.get(cfg.style);
    }

    public static Map<BlockPos, BlockState> plan(ServerLevel level, List<Spline.Point> points, Settings cfg) {
        if (points.size() < 2) return Map.of();
        List<Spline.Sample> line = Spline.sample(points, cfg.curve / 2.0, 0.5);
        if (Spline.length(line) > MAX_LENGTH) return Map.of();
        Planner p = new Planner(level, cfg);
        p.run(line);
        return p.out;
    }

    public static Block block(String id) {
        return BuiltInRegistries.BLOCK.getOptional(Identifier.withDefaultNamespace(id)).orElse(Blocks.COBBLESTONE);
    }

    private static String id(BlockState s) {
        return BuiltInRegistries.BLOCK.getKey(s.getBlock()).getPath();
    }

    private static boolean isLog(BlockState s) {
        String n = id(s);
        return (n.endsWith("_log") || n.endsWith("_stem")) && !n.startsWith("stripped_") && !n.contains("mushroom_stem");
    }

    private static boolean soft(BlockState s) { // plants, air, leaves, thin snow
        return s.isAir() || id(s).endsWith("_leaves") || (s.canBeReplaced() && s.getFluidState().isEmpty());
    }

    private static boolean natural(BlockState s) { return soft(s) || NATURAL.contains(id(s)); }

    private static boolean water(BlockState s) { return !s.getFluidState().isEmpty(); }

    /** Y of the highest ground (or water) block near the guessed height. */
    private int ground(int x, int z, int guess) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(x, guess + 12, z);
        int bottom = Math.max(level.getMinY(), guess - 40);
        while (m.getY() > bottom) {
            BlockState s = level.getBlockState(m);
            if (water(s) || (!soft(s) && !isLog(s))) return m.getY();
            m.move(Direction.DOWN);
        }
        return bottom;
    }

    private boolean trunkAt(double x, double z, int y) {
        int r = (cfg.width + 1) / 2;
        for (int dx = -r; dx <= r; dx++)
            for (int dz = -r; dz <= r; dz++)
                for (int dy = 0; dy <= 3; dy++)
                    if (isLog(level.getBlockState(BlockPos.containing(x + dx, y + dy, z + dz)))) return true;
        return false;
    }

    private void run(List<Spline.Sample> line) {
        int n = line.size();
        double[] x = new double[n], z = new double[n], nx = new double[n], nz = new double[n], off = new double[n];
        int[] gy = new int[n];
        for (int i = 0; i < n; i++) {
            Spline.Sample a = line.get(Math.max(0, i - 1)), b = line.get(Math.min(n - 1, i + 1)), s = line.get(i);
            double len = Math.max(1e-6, Math.hypot(b.x() - a.x(), b.z() - a.z()));
            nx[i] = -(b.z() - a.z()) / len;
            nz[i] = (b.x() - a.x()) / len;
            x[i] = s.x();
            z[i] = s.z();
            gy[i] = ground((int) Math.floor(x[i]), (int) Math.floor(z[i]), (int) Math.floor(s.y()));
        }
        if (cfg.avoidTrees) {
            for (int i = 1; i < n - 1; i++) {
                if (!trunkAt(x[i], z[i], gy[i] + 1)) continue;
                for (int d = 1; d <= cfg.width + 4; d++) {
                    if (!trunkAt(x[i] + nx[i] * d, z[i] + nz[i] * d, gy[i] + 1)) { off[i] = d; break; }
                    if (!trunkAt(x[i] - nx[i] * d, z[i] - nz[i] * d, gy[i] + 1)) { off[i] = -d; break; }
                }
            }
            // ease into and out of each detour
            double[] eased = off.clone();
            for (int i = 0; i < n; i++)
                for (int k = -8; k <= 8; k++) {
                    int j = i + k;
                    if (j < 0 || j >= n) continue;
                    double v = off[j] * (1 - Math.abs(k) / 9.0);
                    if (Math.abs(v) > Math.abs(eased[i])) eased[i] = v;
                }
            for (int i = 1; i < n - 1; i++) {
                x[i] += nx[i] * eased[i];
                z[i] += nz[i] * eased[i];
                gy[i] = ground((int) Math.floor(x[i]), (int) Math.floor(z[i]), gy[i]);
            }
        }

        // find stretches over water or a drop
        boolean[] gap = new boolean[n], wet = new boolean[n];
        for (int i = 0; i < n; i++) {
            wet[i] = water(level.getBlockState(BlockPos.containing(x[i], gy[i], z[i])));
            gap[i] = wet[i];
        }
        for (int i = 1; i < n; i++) { // a sharp drop that climbs back up is a ravine
            if (gap[i] || gap[i - 1] || gy[i - 1] - gy[i] < 4) continue;
            for (int j = i; j < Math.min(n, i + 120); j++)
                if (gy[j] >= gy[i - 1] - 2) { Arrays.fill(gap, i, j, true); i = j; break; }
        }

        int[] h = new int[n]; // surface height in half blocks
        for (int i = 0; i < n; i++) {
            double sum = 0; int c = 0;
            for (int j = Math.max(0, i - 4); j <= Math.min(n - 1, i + 4); j++)
                if (!gap[j]) { sum += gy[j] + 1; c++; }
            h[i] = c == 0 ? (gy[i] + 1) * 2 : (int) Math.round(sum / c * 2);
        }
        Spline.limitSlope(h, 1);

        Settings.Crossing[] type = new Settings.Crossing[n];
        for (int i = 0; i < n; i++) {
            if (!gap[i]) continue;
            int end = i;
            while (end < n && gap[end]) end++;
            int from = h[Math.max(0, i - 1)], to = h[Math.min(n - 1, end)], len = end - i;
            boolean overWater = wet[i + len / 2];
            Settings.Crossing c = cfg.crossing;
            if (c == Settings.Crossing.AUTO) {
                if (!overWater) c = Settings.Crossing.GARDEN_BRIDGE;
                else if (len <= 10) c = Settings.Crossing.PLANKS;
                else if (depth(x[i + len / 2], gy[i + len / 2], z[i + len / 2]) <= 1) c = Settings.Crossing.STEPPING_STONES;
                else c = len <= 60 ? Settings.Crossing.ARCHED_BRIDGE : Settings.Crossing.DOCK;
            }
            if (!overWater && (c == Settings.Crossing.STEPPING_STONES || c == Settings.Crossing.DOCK)) c = Settings.Crossing.PLANKS;
            double arch = c == Settings.Crossing.ARCHED_BRIDGE ? Math.min(3, len * 0.5 / (2 * Math.PI)) : 0;
            for (int k = i; k < end; k++) {
                double t = (k - i + 1.0) / (len + 1);
                type[k] = c;
                h[k] = (int) Math.round(from + (to - from) * t + 2 * arch * Math.sin(Math.PI * t));
                if (c == Settings.Crossing.STEPPING_STONES) h[k] = (gy[k] + 1) * 2;
                if (c == Settings.Crossing.DOCK) h[k] = (gy[k] + 2) * 2;
            }
            i = end - 1;
        }

        // one height per column, taken from the nearest sample
        Map<Long, double[]> cells = new LinkedHashMap<>(); // key -> {distance, sample}
        double half = cfg.width / 2.0;
        for (int i = 0; i < n; i++) {
            Random r = rand((long) (x[i] * 2), (long) (z[i] * 2));
            double rough = cfg.width > 1 ? (r.nextDouble() - 0.5) * cfg.edges * 0.35 : 0;
            double reach = Math.max(0.5, half + rough);
            for (int bx = (int) Math.floor(x[i] - reach); bx <= x[i] + reach; bx++)
                for (int bz = (int) Math.floor(z[i] - reach); bz <= z[i] + reach; bz++) {
                    double d = Math.hypot(bx + 0.5 - x[i], bz + 0.5 - z[i]);
                    if (d > Math.max(reach, 0.71)) continue;
                    long key = BlockPos.asLong(bx, 0, bz);
                    double[] old = cells.get(key);
                    if (old == null || d < old[0]) cells.put(key, new double[] {d, i});
                }
        }
        pathCells.addAll(cells.keySet());
        for (Map.Entry<Long, double[]> e : cells.entrySet()) {
            int bx = BlockPos.getX(e.getKey()), bz = BlockPos.getZ(e.getKey()), i = (int) e.getValue()[1];
            boolean rim = cfg.width > 2 && e.getValue()[0] > half - 0.8;
            Direction uphill = null;
            int ahead = Math.min(n - 1, i + 2), behind = Math.max(0, i - 2);
            if (type[i] == null && Math.abs(h[ahead] - h[behind]) >= 2) {
                double dx = x[ahead] - x[behind], dz = z[ahead] - z[behind];
                int sign = h[ahead] > h[behind] ? 1 : -1;
                uphill = Math.abs(dx) > Math.abs(dz)
                        ? (dx * sign > 0 ? Direction.EAST : Direction.WEST)
                        : (dz * sign > 0 ? Direction.SOUTH : Direction.NORTH);
            }
            column(bx, bz, h[i], type[i], rim, uphill, i);
        }
        decorate(x, z, nx, nz, h, type);
    }

    private int depth(double x, int y, double z) {
        int d = 0;
        while (d < 8 && water(level.getBlockState(BlockPos.containing(x, y - d, z)))) d++;
        return d;
    }

    private Random rand(long a, long b) {
        return new Random(cfg.seed * 341873128712L ^ a * 132897987541L ^ b * 42317861L);
    }

    private void column(int x, int z, int half, Settings.Crossing type, boolean rim, Direction uphill, int i) {
        Random r = rand(x, z);
        boolean slab = Math.floorMod(half, 2) == 1;
        int y = slab ? (half - 1) / 2 : half / 2 - 1; // y of the top block we place
        BlockPos top = new BlockPos(x, y, z);
        if (!level.isLoaded(top)) return;

        if (type == Settings.Crossing.STEPPING_STONES) {
            if ((i / 4) % 2 != 0) return;
            if (water(level.getBlockState(top))) out.put(top, block(style.rock().endsWith("leaves") ? "stone" : style.rock()).defaultBlockState());
            return;
        }
        // leave the column alone if a build is in the way
        for (int dy = 0; dy <= 3; dy++) {
            BlockState s = level.getBlockState(top.above(dy));
            if (!natural(s) && !water(s) && !(isLog(s) && !cfg.avoidTrees)) return;
        }

        if (type != null) { // bridge or dock deck
            out.put(top, block(slab ? "oak_slab" : "oak_planks").defaultBlockState());
            if (type != Settings.Crossing.PLANKS && i % 8 == 0 && rim) {
                for (int d = 1; d <= 16; d++) {
                    BlockState s = level.getBlockState(top.below(d));
                    if (!s.isAir() && !water(s)) break;
                    out.put(top.below(d), block("oak_log").defaultBlockState());
                }
            }
        } else {
            BlockState s;
            if (slab) s = block(style.slab()).defaultBlockState();
            else if (uphill != null) {
                s = block(style.stairs()).defaultBlockState();
                if (s.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) s = s.setValue(BlockStateProperties.HORIZONTAL_FACING, uphill);
            } else s = block(Style.pick(rim && cfg.edges > 0 && r.nextInt(5) < cfg.edges ? style.edge() : style.mix(), r)).defaultBlockState();
            out.put(top, s);
            // support under slabs, stairs and raised ground
            for (int d = 1; d <= 6; d++) {
                BlockState below = level.getBlockState(top.below(d));
                if (!soft(below)) break;
                out.put(top.below(d), Blocks.DIRT.defaultBlockState());
            }
        }
        for (int dy = 1; dy <= 3; dy++) { // headroom
            BlockState s = level.getBlockState(top.above(dy));
            if (!s.isAir() && !water(s)) out.put(top.above(dy), Blocks.AIR.defaultBlockState());
        }
    }

    private void decorate(double[] x, double[] z, double[] nx, double[] nz, int[] h, Settings.Crossing[] type) {
        double side = cfg.width / 2.0 + 1.1;
        for (int i = 0; i < x.length; i++) {
            for (int dir = -1; dir <= 1; dir += 2) {
                int bx = (int) Math.floor(x[i] + nx[i] * side * dir), bz = (int) Math.floor(z[i] + nz[i] * side * dir);
                if (pathCells.contains(BlockPos.asLong(bx, 0, bz))) continue;
                Random r = rand(bx * 31L + 7, bz);
                boolean lamp = cfg.lights > 0 && dir == 1 && i % (48 / cfg.lights) == 4;
                if (type[i] != null) { // rails on bridges
                    if (type[i] == Settings.Crossing.PLANKS || type[i] == Settings.Crossing.STEPPING_STONES) continue;
                    BlockPos deck = new BlockPos(bx, Math.floorDiv(h[i] - 1, 2), bz);
                    if (!natural(level.getBlockState(deck)) && !water(level.getBlockState(deck))) continue;
                    out.put(deck, block("oak_planks").defaultBlockState());
                    if (type[i] != Settings.Crossing.DOCK) {
                        out.put(deck.above(), block("oak_fence").defaultBlockState());
                        if (lamp) out.put(deck.above(2), block(style.light()).defaultBlockState());
                    }
                    continue;
                }
                int y = ground(bx, bz, Math.floorDiv(h[i], 2) - 1);
                BlockPos base = new BlockPos(bx, y, bz), at = base.above();
                BlockState under = level.getBlockState(base), here = level.getBlockState(at);
                if (!level.isLoaded(at) || water(under) || !NATURAL.contains(id(under)) || water(here) || !soft(here) || out.containsKey(at)) continue;
                if (lamp) {
                    out.put(at, block(style.fence()).defaultBlockState());
                    if (soft(level.getBlockState(at.above()))) out.put(at.above(), block(style.light()).defaultBlockState());
                } else if (r.nextInt(40) < cfg.decoration * 3) {
                    int kind = r.nextInt(10);
                    if (kind == 0) out.put(at, block(style.rock()).defaultBlockState());
                    else if (kind == 1) out.put(at, block(style.fence()).defaultBlockState());
                    else if (kind == 2) out.put(at, persistent(block("azalea_leaves").defaultBlockState()));
                    else {
                        BlockState plant = persistent(block(Style.pick(style.plants(), r)).defaultBlockState());
                        if (plant.canSurvive(level, at)) out.put(at, plant);
                    }
                }
            }
        }
        out.replaceAll((pos, s) -> persistent(s));
    }

    private static BlockState persistent(BlockState s) {
        return s.hasProperty(BlockStateProperties.PERSISTENT) ? s.setValue(BlockStateProperties.PERSISTENT, true) : s;
    }
}
