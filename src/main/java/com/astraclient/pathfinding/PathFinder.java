package com.astraclient.pathfinding;

import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.FenceBlock;
import net.minecraft.block.WallBlock;
import net.minecraft.block.FenceGateBlock;
import net.minecraft.block.DoorBlock;
import net.minecraft.block.TrapdoorBlock;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

import java.util.*;

public final class PathFinder {
    private static final int MAX_SEARCH = 10000;

    private static final int[][] DIRS_H = {{0, -1}, {0, 1}, {-1, 0}, {1, 0}};
    private static final int[][] DIRS_DIAG = {{-1, -1}, {-1, 1}, {1, -1}, {1, 1}};

    private static final Set<Block> DANGEROUS = Set.of(
        Blocks.LAVA, Blocks.FIRE, Blocks.CACTUS, Blocks.MAGMA_BLOCK,
        Blocks.CAMPFIRE, Blocks.SOUL_CAMPFIRE, Blocks.SWEET_BERRY_BUSH,
        Blocks.WITHER_ROSE, Blocks.POWDER_SNOW, Blocks.COBWEB
    );

    private static boolean avoidHazards = true;

    public static List<BlockPos> findPath(ClientWorld world, BlockPos start, BlockPos goal, int maxNodes) {
        return findPath(world, start, goal, maxNodes, 1, true);
    }

    public static List<BlockPos> findPath(ClientWorld world, BlockPos start, BlockPos goal, int maxNodes, int jumpHeight) {
        return findPath(world, start, goal, maxNodes, jumpHeight, true);
    }

    public static List<BlockPos> findPath(ClientWorld world, BlockPos start, BlockPos goal, int maxNodes, int jumpHeight, boolean avoidDangers) {
        PathFinder.avoidHazards = avoidDangers;
        if (start.equals(goal)) return List.of(start);

        BlockPos startNode = findStandable(world, start);
        if (startNode == null) return Collections.emptyList();

        Node startNd = new Node(startNode, 0, heuristic(startNode, goal), null);
        Map<BlockPos, Node> openMap = new HashMap<>();
        Set<BlockPos> closed = new HashSet<>();
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingInt(n -> n.f));
        open.add(startNd);
        openMap.put(startNode, startNd);
        int searched = 0;
        long deadline = System.nanoTime() + 10_000_000L;

        while (!open.isEmpty() && searched < maxNodes) {
            if (System.nanoTime() > deadline) break;

            Node current = open.poll();
            if (closed.contains(current.pos)) continue;
            closed.add(current.pos);
            searched++;

            if (isAtGoal(current.pos, goal)) {
                return buildPath(current);
            }

            for (int[] dir : DIRS_H) {
                tryNode(world, current, goal, dir[0], 0, dir[1], open, openMap, closed, jumpHeight, 10);
            }
            for (int[] dir : DIRS_DIAG) {
                tryNode(world, current, goal, dir[0], 0, dir[1], open, openMap, closed, jumpHeight, 14);
            }
        }

        if (searched > 0) {
            Node best = currentBest(openMap, closed, goal);
            if (best != null) return buildPath(best);
        }
        return Collections.emptyList();
    }

    private static Node currentBest(Map<BlockPos, Node> openMap, Set<BlockPos> closed, BlockPos goal) {
        Node best = null;
        int bestH = Integer.MAX_VALUE;
        for (Node n : openMap.values()) {
            int dy = Math.abs(n.pos.getY() - goal.getY());
            int h = heuristic(n.pos, goal);
            if (dy > 2) h += dy * 50;
            if (h < bestH) {
                bestH = h;
                best = n;
            }
        }
        return best;
    }

    public static int getJumpBlockHeight(PlayerEntity player) {
        var effect = player.getStatusEffect(StatusEffects.JUMP_BOOST);
        if (effect == null) return 1;
        int level = effect.getAmplifier() + 1;
        return Math.min(level + 1, 5);
    }

    private static void tryNode(ClientWorld world, Node current, BlockPos goal,
                                 int dx, int dy, int dz,
                                 PriorityQueue<Node> open, Map<BlockPos, Node> openMap,
                                 Set<BlockPos> closed) {
        tryNode(world, current, goal, dx, dy, dz, open, openMap, closed, 1, 10);
    }

    private static void tryNode(ClientWorld world, Node current, BlockPos goal,
                                 int dx, int dy, int dz,
                                 PriorityQueue<Node> open, Map<BlockPos, Node> openMap,
                                 Set<BlockPos> closed, int jumpHeight, int baseCost) {
        int nx = current.pos.getX() + dx;
        int nz = current.pos.getZ() + dz;
        int cy = current.pos.getY();

        // 1. Walkable at same level or one step up
        BlockPos sameLevel = new BlockPos(nx, cy, nz);
        if (isWalkable(world, sameLevel)) {
            processNode(world, current, sameLevel, goal, open, openMap, closed, baseCost);
        } else if (canStepUp(world, current.pos, sameLevel)) {
            BlockPos stepUp = sameLevel.up();
            if (isWalkable(world, stepUp)) {
                processNode(world, current, stepUp, goal, open, openMap, closed, baseCost);
            }
        }

        // 2. Find ground below (covers holes, cliffs, descending paths)
        BlockPos groundBelow = findGroundAt(world, nx, cy - 1, nz, 10);
        if (groundBelow != null) {
            int dropY = cy - groundBelow.getY();
            if (dropY >= 1 && isVerticalPathClear(world, cy, groundBelow.getY(), nx, nz)) {
                int dropCost = baseCost + dropY * 3;
                processNode(world, current, groundBelow, goal, open, openMap, closed, dropCost);
            }
        }

        // 3. Jump up (head clearance already enforced by isWalkable)
        for (int yOff = 1; yOff <= jumpHeight; yOff++) {
            int ny = cy + yOff;
            boolean headClear = true;
            for (int checkY = cy + 1; checkY < ny; checkY++) {
                BlockPos check = new BlockPos(nx, checkY, nz);
                BlockState state = world.getBlockState(check);
                if (!state.isAir() && !state.isReplaceable()) {
                    headClear = false;
                    break;
                }
            }
            if (!headClear) continue;

            BlockPos next = new BlockPos(nx, ny, nz);
            if (isWalkable(world, next)) {
                int jumpCost = baseCost + yOff * 6;
                processNode(world, current, next, goal, open, openMap, closed, jumpCost);
            }
        }

        // 4. Gap / parkour
        if (isGap(world, new BlockPos(nx, cy, nz)) || (groundBelow != null && cy - groundBelow.getY() >= 2)) {
            for (int gapBlocks = 1; gapBlocks <= 3; gapBlocks++) {
                int landX = current.pos.getX() + dx * (gapBlocks + 1);
                int landZ = current.pos.getZ() + dz * (gapBlocks + 1);
                BlockPos landPos = findGroundAt(world, landX, cy, landZ, 3);
                if (landPos != null) {
                    boolean clear = true;
                    for (int check = 1; check <= gapBlocks; check++) {
                        int cx = current.pos.getX() + dx * (check + 1);
                        int cz = current.pos.getZ() + dz * (check + 1);
                        BlockPos gapCheck = new BlockPos(cx, cy, cz);
                        if (!world.getBlockState(gapCheck).isAir() && !world.getBlockState(gapCheck).isReplaceable()) {
                            clear = false;
                            break;
                        }
                    }
                    if (clear) {
                        int parkourCost = baseCost * 2 + gapBlocks * 4;
                        processNode(world, current, landPos, goal, open, openMap, closed, parkourCost);
                    }
                }
            }
        }
    }

    private static BlockPos findGroundAt(ClientWorld world, int x, int fromY, int z, int maxDrop) {
        int minY = Math.max(world.getBottomY() + 1, fromY - maxDrop);
        for (int y = fromY; y >= minY; y--) {
            BlockPos pos = new BlockPos(x, y, z);
            if (isWalkable(world, pos)) return pos;
        }
        return null;
    }

    private static boolean isVerticalPathClear(ClientWorld world, int fromY, int toY, int x, int z) {
        int top = Math.max(fromY, toY);
        int bottom = Math.min(fromY, toY);
        // Check body-level blocks the player falls/jumps through (exclusive of both endpoints)
        // The landing feet block (bottom) is already validated by isWalkable, and
        // the starting block (top) is either the previous stand position or open air.
        for (int y = bottom + 1; y < top; y++) {
            BlockPos check = new BlockPos(x, y, z);
            if (isSolidObstacle(world.getBlockState(check))) return false;
        }
        return true;
    }

    private static void processNode(ClientWorld world, Node current, BlockPos next, BlockPos goal,
                                     PriorityQueue<Node> open, Map<BlockPos, Node> openMap,
                                     Set<BlockPos> closed) {
        processNode(world, current, next, goal, open, openMap, closed, 1);
    }

    private static void processNode(ClientWorld world, Node current, BlockPos next, BlockPos goal,
                                     PriorityQueue<Node> open, Map<BlockPos, Node> openMap,
                                     Set<BlockPos> closed, int stepCost) {
        if (closed.contains(next)) return;
        if (!isWalkable(world, next)) return;
        if (!isStepClear(world, current.pos, next)) return;

        int g = current.g + stepCost;
        int h = heuristic(next, goal);
        int f = g + h;

        Node exist = openMap.get(next);
        if (exist != null && exist.g <= g) return;

        Node node = new Node(next, g, f, current);
        open.add(node);
        openMap.put(next, node);
    }

    public static boolean isWalkable(ClientWorld world, BlockPos pos) {
        BlockPos feetBlock = pos;
        BlockState standOn = world.getBlockState(feetBlock.down());
        if (standOn.isAir() || standOn.isLiquid()) return false;
        if (standOn.getCollisionShape(world, feetBlock.down()).isEmpty()) return false;
        if (isDangerous(standOn)) return false;
        if (isClimbable(standOn)) return true;

        if (avoidHazards) {
            if (isDangerous(world.getBlockState(feetBlock))) return false;
            if (isDangerous(world.getBlockState(feetBlock.up()))) return false;
        }

        BlockState body = world.getBlockState(feetBlock);
        if (!body.isAir() && !body.isReplaceable()) return false;

        BlockState head = world.getBlockState(feetBlock.up());
        if (!head.isAir() && !head.isReplaceable()) return false;

        Box playerBox = new Box(0, 0, 0, 0.6, 1.8, 0.6)
            .offset(pos.getX() + 0.2, pos.getY(), pos.getZ() + 0.2);
        return world.isSpaceEmpty(playerBox);
    }

    public static boolean isSolidObstacle(BlockState state) {
        Block b = state.getBlock();
        if (b instanceof FenceBlock || b instanceof WallBlock || b instanceof FenceGateBlock) return true;
        if (b instanceof DoorBlock || b instanceof TrapdoorBlock) return true;
        if (state.isSolid() || state.isSolidBlock(null, null)) return true;
        return !state.isAir() && !state.isReplaceable();
    }

    public static boolean hasSolidNeighbor(ClientWorld world, BlockPos pos, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if (dx == 0 && dz == 0) continue;
                BlockPos check = new BlockPos(pos.getX() + dx, pos.getY(), pos.getZ() + dz);
                BlockState state = world.getBlockState(check);
                if (isSolidObstacle(state)) return true;
            }
        }
        return false;
    }

    public static Vec3d getWallPushOffset(ClientWorld world, Vec3d pos, double buffer) {
        int px = (int) Math.floor(pos.x);
        int py = (int) Math.floor(pos.y);
        int pz = (int) Math.floor(pos.z);
        double pushX = 0, pushZ = 0;

        for (int[] dir : DIRS_H) {
            BlockPos check = new BlockPos(px + dir[0], py, pz + dir[1]);
            BlockState state = world.getBlockState(check);
            if (isSolidObstacle(state)) {
                pushX -= dir[0] * buffer;
                pushZ -= dir[1] * buffer;
            }
        }
        if (pushX != 0 || pushZ != 0) {
            double len = Math.sqrt(pushX * pushX + pushZ * pushZ);
            if (len > buffer) {
                pushX = pushX / len * buffer;
                pushZ = pushZ / len * buffer;
            }
            return new Vec3d(pushX, 0, pushZ);
        }
        return Vec3d.ZERO;
    }

    private static boolean canStepUp(ClientWorld world, BlockPos from, BlockPos to) {
        BlockPos stepPos = new BlockPos(to.getX(), from.getY(), to.getZ());
        BlockState stepBlock = world.getBlockState(stepPos);
        if (stepBlock.isAir() || stepBlock.isReplaceable()) return false;
        var shape = stepBlock.getCollisionShape(world, stepPos);
        if (shape.isEmpty()) return false;
        Box shapeBox = shape.getBoundingBox();
        return shapeBox.maxY <= 1.0;
    }

    public static boolean isStepClear(ClientWorld world, BlockPos from, BlockPos to) {
        int yDiff = to.getY() - from.getY();
        BlockPos wallBlock = new BlockPos(to.getX(), from.getY(), to.getZ());
        BlockState wallState = world.getBlockState(wallBlock);
        boolean wallSolid = !wallState.isAir() && !wallState.isReplaceable();

        if (yDiff > 0) {
            for (int y = from.getY() + 1; y <= to.getY(); y++) {
                BlockPos check = new BlockPos(to.getX(), y, to.getZ());
                BlockState state = world.getBlockState(check);
                if (!state.isAir() && !state.isReplaceable()) return false;
            }
            return true;
        }

        if (wallSolid) return false;

        int dx = to.getX() - from.getX();
        int dz = to.getZ() - from.getZ();
        if (dx != 0 && dz != 0) {
            BlockPos corner1 = new BlockPos(from.getX() + dx, from.getY(), from.getZ());
            BlockPos corner2 = new BlockPos(from.getX(), from.getY(), from.getZ() + dz);
            BlockState c1 = world.getBlockState(corner1);
            BlockState c2 = world.getBlockState(corner2);
            if ((!c1.isAir() && !c1.isReplaceable()) || (!c2.isAir() && !c2.isReplaceable())) {
                return false;
            }
        }

        return true;
    }

    private static boolean isGap(ClientWorld world, BlockPos pos) {
        BlockState ground = world.getBlockState(pos.down());
        return ground.isAir() || ground.isLiquid();
    }

    public static boolean isGapAhead(ClientWorld world, Vec3d playerPos, float yaw) {
        double rad = Math.toRadians(yaw);
        int dx = (int) Math.round(-Math.sin(rad));
        int dz = (int) Math.round(Math.cos(rad));
        BlockPos current = BlockPos.ofFloored(playerPos.x, playerPos.y, playerPos.z);
        BlockPos ahead = new BlockPos(current.getX() + dx, current.getY(), current.getZ() + dz);
        BlockState ground = world.getBlockState(ahead.down());
        if ((ground.isAir() || ground.isLiquid()) && !world.getBlockState(ahead).isLiquid()) {
            for (int dist = 1; dist <= 3; dist++) {
                BlockPos land = new BlockPos(current.getX() + dx * (dist + 1), current.getY(), current.getZ() + dz * (dist + 1));
                BlockState landGround = world.getBlockState(land.down());
                BlockState landBody = world.getBlockState(land);
                if (!landGround.isAir() && !landGround.isLiquid() && !isDangerous(landGround)
                    && (landBody.isAir() || landBody.isReplaceable())) {
                    return true;
                }
                BlockPos landBelow = new BlockPos(current.getX() + dx * (dist + 1), current.getY() - 1, current.getZ() + dz * (dist + 1));
                BlockState bg = world.getBlockState(landBelow.down());
                BlockState bb = world.getBlockState(landBelow);
                if (!bg.isAir() && !bg.isLiquid() && !isDangerous(bg)
                    && (bb.isAir() || bb.isReplaceable())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static boolean isAtGoal(BlockPos pos, BlockPos goal) {
        if (pos.equals(goal)) return true;
        int dx = Math.abs(pos.getX() - goal.getX());
        int dz = Math.abs(pos.getZ() - goal.getZ());
        int dy = Math.abs(pos.getY() - goal.getY());
        return dx <= 2 && dz <= 2 && dy <= 3;
    }

    public static boolean isWithinArrival(Vec3d playerPos, BlockPos goal, double radius) {
        double dx = Math.abs(playerPos.x - (goal.getX() + 0.5));
        double dz = Math.abs(playerPos.z - (goal.getZ() + 0.5));
        double dy = Math.abs(playerPos.y - goal.getY());
        return dx <= radius && dz <= radius && dy <= radius + 0.5;
    }

    public static BlockPos findStandable(ClientWorld world, BlockPos pos) {
        for (int y = pos.getY(); y > world.getBottomY() + 1; y--) {
            BlockPos candidate = new BlockPos(pos.getX(), y, pos.getZ());
            if (isWalkable(world, candidate)) return candidate;
        }
        return null;
    }

    public static BlockPos findGoalWalkable(ClientWorld world, BlockPos pos, double searchRadius) {
        int radius = (int) Math.ceil(searchRadius);
        int targetY = pos.getY();
        for (int r = 0; r <= radius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.abs(dx) != r && Math.abs(dz) != r) continue;
                    for (int yOff = 0; yOff >= -2; yOff--) {
                        BlockPos candidate = new BlockPos(pos.getX() + dx, targetY + yOff, pos.getZ() + dz);
                        if (isWalkable(world, candidate)) return candidate;
                    }
                    for (int yOff = 1; yOff <= 2; yOff++) {
                        BlockPos candidate = new BlockPos(pos.getX() + dx, targetY + yOff, pos.getZ() + dz);
                        if (isWalkable(world, candidate)) return candidate;
                    }
                }
            }
        }
        return null;
    }

    public static int getSurfaceY(ClientWorld world, int x, int z, int fromY) {
        int startY = Math.min(fromY + 3, world.getTopY(net.minecraft.world.Heightmap.Type.MOTION_BLOCKING, x, z) - 1);
        for (int y = startY; y > world.getBottomY() + 1; y--) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = world.getBlockState(pos);
            if (!state.isAir() && !state.isLiquid() && !isDangerous(state)) {
                return y;
            }
        }
        return fromY;
    }

    public static boolean isDangerous(BlockState state) {
        return DANGEROUS.contains(state.getBlock());
    }

    private static boolean isClimbable(BlockState state) {
        Block b = state.getBlock();
        return b == Blocks.LADDER || b == Blocks.VINE || b == Blocks.TWISTING_VINES
            || b == Blocks.TWISTING_VINES_PLANT || b == Blocks.WEEPING_VINES
            || b == Blocks.WEEPING_VINES_PLANT || b == Blocks.SCAFFOLDING;
    }

    private static int heuristic(BlockPos a, BlockPos b) {
        int dx = Math.abs(a.getX() - b.getX());
        int dz = Math.abs(a.getZ() - b.getZ());
        int dy = Math.abs(a.getY() - b.getY());
        int straight = Math.min(dx, dz);
        int diagonal = Math.abs(dx - dz);
        return straight * 14 + diagonal * 10 + dy * 10;
    }

    private static List<BlockPos> buildPath(Node end) {
        List<BlockPos> path = new ArrayList<>();
        Node current = end;
        while (current != null) {
            path.add(current.pos);
            current = current.parent;
        }
        Collections.reverse(path);
        return simplifyPath(path);
    }

    private static List<BlockPos> simplifyPath(List<BlockPos> path) {
        if (path.size() <= 2) return path;
        List<BlockPos> result = new ArrayList<>();
        result.add(path.get(0));
        for (int i = 1; i < path.size() - 1; i++) {
            BlockPos prev = result.get(result.size() - 1);
            BlockPos curr = path.get(i);
            BlockPos next = path.get(i + 1);
            int dx1 = curr.getX() - prev.getX();
            int dz1 = curr.getZ() - prev.getZ();
            int dx2 = next.getX() - curr.getX();
            int dz2 = next.getZ() - curr.getZ();
            if (dx1 != dx2 || dz1 != dz2 || curr.getY() != prev.getY() || next.getY() != curr.getY()) {
                if (result.size() >= 2) {
                    BlockPos pprev = result.get(result.size() - 2);
                    int dxp = curr.getX() - pprev.getX();
                    int dzp = curr.getZ() - pprev.getZ();
                    if ((dx1 == dxp || dx1 == -dxp) && (dz1 == dzp || dz1 == -dzp)
                        && curr.getY() == prev.getY() && curr.getY() == pprev.getY()
                        && Math.abs(dx1) <= 1 && Math.abs(dz1) <= 1) {
                        result.remove(result.size() - 1);
                    }
                }
                result.add(curr);
            }
        }
        result.add(path.get(path.size() - 1));
        return result;
    }

    private static int wallAdjacentCount(ClientWorld world, BlockPos pos) {
        int count = 0;
        for (int[] dir : DIRS_H) {
            BlockPos check = new BlockPos(pos.getX() + dir[0], pos.getY(), pos.getZ() + dir[1]);
            BlockState state = world.getBlockState(check);
            if (isSolidObstacle(state)) count++;
        }
        return count;
    }

    private record Node(BlockPos pos, int g, int f, Node parent) {}
}
