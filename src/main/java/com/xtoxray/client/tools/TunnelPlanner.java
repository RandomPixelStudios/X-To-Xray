package com.xtoxray.client.tools;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.Vec3;

/** Plans a two blocks high tunnel from the player through the best veins nearby that never touches lava (and water, if wanted). */
final class TunnelPlanner {
    private static final int REPLAN_TICKS = 20;
    private static final int MAX_NODES = 4000;
    private static final double FORBIDDEN = Double.MAX_VALUE;

    /** What the player chose in the settings. */
    record Plan(int range, int count, int minSize, boolean avoidWater, Set<Ore> ores) {
        boolean wants(OreMap.Vein vein) {
            return ores.contains(vein.ore()) && vein.blocks().size() >= minSize;
        }
    }

    private record Node(BlockPos pos, double cost, double estimate, Node previous) {
    }

    private List<OreMap.Vein> targets = List.of();
    private List<List<Vec3>> legs = List.of();
    // The plan that is being made, one leg per tick.
    private List<OreMap.Vein> newTargets;
    private final List<List<Vec3>> newLegs = new ArrayList<>();
    private final Set<BlockPos> unreachable = new HashSet<>();
    // What the current plan was made for; nothing has to be done until one of these changes.
    private BlockPos lastStart;
    private List<OreMap.Vein> lastVeins;
    private Plan lastPlan;
    private BlockPos position;
    private int index;
    private int wait;

    void reset() {
        targets = List.of();
        legs = List.of();
        newTargets = null;
        unreachable.clear();
        lastStart = null;
        lastVeins = null;
        wait = 0;
    }

    /** In the order in which the tunnel reaches them. */
    List<OreMap.Vein> targets() {
        return targets;
    }

    List<List<Vec3>> legs() {
        return legs;
    }

    void tick(ClientLevel level, LocalPlayer player, List<OreMap.Vein> veins, Plan plan) {
        if (newTargets == null) {
            if (--wait > 0) return;
            boolean same = player.blockPosition().equals(lastStart) && veins == lastVeins && plan.equals(lastPlan);
            if (same && targets.stream().allMatch(v -> v.exists(level))) {
                wait = REPLAN_TICKS;
                return;
            }
            lastStart = player.blockPosition();
            lastVeins = veins;
            if (!plan.equals(lastPlan)) unreachable.clear();
            lastPlan = plan;
            Vec3 from = player.position();
            // Keep the chosen veins, or the plan would jump around with every step.
            List<OreMap.Vein> chosen = new ArrayList<>(targets.stream()
                .filter(v -> v.exists(level) && plan.wants(v) && v.distance(from) <= plan.range() + 8).limit(plan.count()).toList());
            veins.stream()
                .filter(v -> plan.wants(v) && v.distance(from) <= plan.range() && !unreachable.contains(v.blocks().getFirst()))
                .filter(v -> chosen.stream().noneMatch(c -> c.center().distanceTo(v.center()) < 1) && v.exists(level))
                .sorted(Comparator.comparingDouble(v -> -v.ore().value * Math.sqrt(v.blocks().size()) / (v.distance(from) + 6)))
                .limit(Math.max(0, plan.count() - chosen.size())).forEach(chosen::add);
            newTargets = shortestOrder(from, chosen);
            newLegs.clear();
            position = player.blockPosition();
            index = 0;
        }
        if (index < newTargets.size()) {
            OreMap.Vein vein = newTargets.get(index);
            List<BlockPos> path = findPath(level, position, vein, plan.avoidWater());
            if (path == null) {
                unreachable.add(vein.blocks().getFirst());
                newTargets.remove(index);
            } else {
                newLegs.add(path.stream().map(p -> Vec3.atBottomCenterOf(p).add(0, 0.4, 0)).toList());
                position = path.getLast();
                index++;
            }
            return;
        }
        targets = List.copyOf(newTargets);
        legs = List.copyOf(newLegs);
        newTargets = null;
        wait = REPLAN_TICKS;
        if (unreachable.size() > 50) unreachable.clear();
    }

    /** Tries every order; there are at most six veins. */
    private static List<OreMap.Vein> shortestOrder(Vec3 from, List<OreMap.Vein> veins) {
        List<OreMap.Vein> best = new ArrayList<>();
        permute(from, new ArrayList<>(veins), new ArrayList<>(), 0, new double[] {Double.MAX_VALUE}, best);
        return best;
    }

    private static void permute(Vec3 from, List<OreMap.Vein> left, List<OreMap.Vein> order, double length, double[] shortest, List<OreMap.Vein> best) {
        if (length >= shortest[0]) return;
        if (left.isEmpty()) {
            shortest[0] = length;
            best.clear();
            best.addAll(order);
            return;
        }
        for (int i = 0; i < left.size(); i++) {
            OreMap.Vein vein = left.remove(i);
            order.add(vein);
            permute(vein.center(), left, order, length + vein.distance(from), shortest, best);
            order.removeLast();
            left.add(i, vein);
        }
    }

    /** A* over the positions of the player's feet. @return null if there is no safe way, or none was found in time */
    private static List<BlockPos> findPath(ClientLevel level, BlockPos start, OreMap.Vein vein, boolean avoidWater) {
        BlockPos goal = vein.blocks().stream().min(Comparator.comparingDouble(b -> b.distSqr(start))).orElseThrow();
        Map<BlockPos, Double> digging = new HashMap<>();
        Map<BlockPos, Double> best = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingDouble(Node::estimate));
        open.add(new Node(start, 0, start.distManhattan(goal), null));
        best.put(start, 0.0);
        for (int visited = 0; visited < MAX_NODES && !open.isEmpty(); visited++) {
            Node node = open.poll();
            if (node.cost() > best.get(node.pos())) continue;
            if (node.pos().distManhattan(goal) <= 1 || node.pos().above().distManhattan(goal) <= 1) {
                List<BlockPos> path = new ArrayList<>();
                for (Node n = node; n != null; n = n.previous()) path.addFirst(n.pos());
                return path;
            }
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos to = node.pos().relative(direction).above(dy);
                    double dig = digging.computeIfAbsent(to, p -> digCost(level, p, avoidWater));
                    if (dig == FORBIDDEN) continue;
                    double cost = node.cost() + 1 + Math.abs(dy) + dig;
                    if (cost >= best.getOrDefault(to, Double.MAX_VALUE)) continue;
                    best.put(to, cost);
                    open.add(new Node(to, cost, cost + to.distManhattan(goal), node));
                }
            }
        }
        return null;
    }

    private static double digCost(ClientLevel level, BlockPos feet, boolean avoidWater) {
        double cost = 0;
        for (BlockPos pos : new BlockPos[] {feet, feet.above()}) {
            BlockState state = level.getBlockState(pos);
            if (state.getDestroySpeed(level, pos) < 0) return FORBIDDEN;
            if (state.getFluidState().is(FluidTags.LAVA)) return FORBIDDEN;
            // Digging next to lava lets it flow into the tunnel.
            for (Direction direction : Direction.values()) {
                FluidState near = level.getFluidState(pos.relative(direction));
                if (near.is(FluidTags.LAVA) || avoidWater && !near.isEmpty()) return FORBIDDEN;
            }
            if (!state.getFluidState().isEmpty()) cost += 3;
            else if (!state.getCollisionShape(level, pos).isEmpty()) cost += 1;
        }
        if (level.getBlockState(feet.below()).getCollisionShape(level, feet.below()).isEmpty()) cost += 1.5; // needs a bridge
        return cost;
    }
}
