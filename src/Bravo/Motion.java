package Bravo;

import battlecode.common.*;

public class Motion {
    public static final boolean ENABLE_MICRO_INDICATORS = true;

    public enum BugMode {
        NONE, TOWARDS, AWAY, AROUND
    }

    // stuff used by everything

    public static Direction lastDir = Direction.CENTER;
    public static Direction lastRandomDir = Direction.CENTER;

    // simple utilities

    public static MapLocation translateByStepsCount(MapLocation src, Direction dir, int count) {
        return new MapLocation(src.x + dir.dx * count, src.y + dir.dy * count);
    }

    public static int getManhattanDistance(MapLocation a, MapLocation b) {
        return Math.abs(a.x - b.x) + Math.abs(a.y - b.y);
    }

    public static int getChebyshevDistance(MapLocation a, MapLocation b) {
        return Math.max(Math.abs(a.x - b.x), Math.abs(a.y - b.y));
    }

    public static MapLocation getClosest(MapLocation[] a) throws Exception {
        return getClosest(a, G.me);
    }

    public static MapLocation getClosest(MapLocation[] a, MapLocation me) throws Exception {
        /* Get closest MapLocation to me (Euclidean) */
        MapLocation closest = a[0];
        int distance = me.distanceSquaredTo(a[0]);
        for (int i = a.length; --i >= 0;) {
            MapLocation loc = a[i];
            if (me.distanceSquaredTo(loc) < distance) {
                closest = loc;
                distance = me.distanceSquaredTo(loc);
            }
        }
        return closest;
    }

    public static MapLocation getClosestPair(MapLocation[] a, MapLocation[] b) throws Exception {
        /* Get closest pair (Euclidean) */
        MapLocation closest = a[0];
        int distance = b[0].distanceSquaredTo(a[0]);
        for (int i = a.length; --i >= 0;) {
            MapLocation loc = a[i];
            for (int j = b.length; --j >= 0;) {
                MapLocation loc2 = b[i];
                if (loc2.distanceSquaredTo(loc) < distance) {
                    closest = loc;
                    distance = loc2.distanceSquaredTo(loc);
                    break;
                }
            }
        }
        return closest;
    }

    public static MapLocation getFarthest(MapLocation[] a) throws Exception {
        /* Get farthest MapLocation to this robot (Euclidean) */
        return getFarthest(a, G.me);
    }

    public static MapLocation getFarthest(MapLocation[] a, MapLocation me) throws Exception {
        /* Get farthest MapLocation to me (Euclidean) */
        MapLocation closest = a[0];
        int distance = me.distanceSquaredTo(a[0]);
        for (int i = a.length; --i >= 0;) {
            MapLocation loc = a[i];
            if (me.distanceSquaredTo(loc) > distance) {
                closest = loc;
                distance = me.distanceSquaredTo(loc);
            }
        }
        return closest;
    }

    // basic random movement

    private static MapLocation lastRandomSpread;

    public static void moveRandomly() throws Exception {
        moveRandomly(defaultMicro);
    }

    public static void moveRandomly(Micro m) throws Exception {
        if (G.rc.isMovementReady()) {
            boolean stuck = true;
            for (int i = 8; --i >= 0;) {
                if (G.rc.canMove(G.DIRECTIONS[i])) {
                    stuck = false;
                }
            }
            if (stuck) {
                return;
            }
            // move in a random direction but minimize making useless moves back to where
            // you came from
            Direction direction = G.DIRECTIONS[ZRandom.rand() & 7];
            if (direction == lastRandomDir.opposite() && G.rc.canMove(direction.opposite())) {
                direction = direction.opposite();
            }
            if (microMove(m, direction, G.me.add(direction))) {
                lastRandomDir = direction;
            }
        }
    }

    public static void spreadRandomly() throws Exception {
        spreadRandomly(defaultMicro);
    }

    public static void spreadRandomly(Micro m) throws Exception {
        boolean stuck = true;
        for (int i = G.DIRECTIONS.length; --i >= 0;) {
            if (G.rc.canMove(G.DIRECTIONS[i])) {
                stuck = false;
            }
        }
        if (stuck) {
            return;
        }
        if (G.rc.isMovementReady()) {
            MapLocation target = G.me;
            for (RobotInfo bot : G.allyRobots) {
                target = target.subtract(G.me.directionTo(bot.getLocation()));
            }
            for (int i = 8; --i >= 0;) {
                if (!G.rc.canMove(G.DIRECTIONS[i])) {
                    target = target.subtract(G.DIRECTIONS[i]);
                }
            }
            if (target.equals(G.me)) {
                // just keep moving in the same direction as before if there's no robots nearby
                if (G.round % 3 == 0 || lastRandomSpread == null) {
                    moveRandomly(); // occasionally move randomly to avoid getting stuck
                } else if (ZRandom.rand() % 20 == 0) {
                    // don't get stuck in corners
                    lastRandomSpread = G.me.add(G.DIRECTIONS[ZRandom.rand() & 7]);
                    moveRandomly();
                } else {
                    // Direction direction = bug2Helper(me, lastRandomSpread, TOWARDS, 0, 0);
                    Direction direction = G.me.directionTo(target);
                    if (microMove(m, direction, target)) {
                        lastRandomSpread = lastRandomSpread.add(direction);
                        lastRandomDir = direction;
                    } else {
                        moveRandomly();
                    }
                }
                lastDir = Direction.CENTER;
            } else {
                if (lastDir == G.me.directionTo(target)) {
                    lastDir = Direction.CENTER;
                }
                Direction direction = bug2Helper(G.me, target, BugMode.TOWARDS, 0, 0);
                if (microMove(m, direction, target)) {
                    lastRandomSpread = target;
                    lastRandomDir = direction;
                }
            }
        }
    }

    // scuffed exploring

    public static MapLocation exploreLoc;

    public static void exploreRandomly() throws Exception {
        exploreRandomly(defaultMicro);
    }

    public static void exploreRandomly(Micro m) throws Exception {
        // exploreLoc = exploreRandomlyLoc();
        throw new Exception("bnuh not implemented dont use");
        // if (G.rc.isMovementReady()) {
        // bugnavTowards(exploreLoc, m);
        // if (ENABLE_EXPLORE_INDICATORS) {
        // G.rc.setIndicatorLine(G.me, exploreLoc, 0, 255, 0);
        // }
    }

    // IMPORTANT: bugnav takes around 1100 bytecode
    // public static int bugBytecodeTotal = 0;
    // public static int bugExecutionsTotal = 0;

    private static int circleDirection = 1; // positive adds positive angle or something

    public static boolean treatDirtAsPassable = false;

    public static void bugnavTowards(MapLocation dest) throws Exception {
        // int a = Clock.getBytecodeNum();
        bugnavTowards(dest, defaultMicro);
        // bugBytecodeTotal += Clock.getBytecodeNum() - a;
        // bugExecutionsTotal++;
        // G.indicatorString.append("BUG-BT=").append(bugBytecodeTotal / bugExecutionsTotal).append(" ");
    }

    public static void bugnavTowards(MapLocation dest, Micro m) throws Exception {
        if (G.rc.isMovementReady()) {
            Direction d = bug2Helper(G.me, dest, BugMode.TOWARDS, 0, 0);
            microMove(m, d, dest);
        }
    }

    public static void bugnavAway(MapLocation dest) throws Exception {
        bugnavAway(dest, defaultMicro);
    }

    public static void bugnavAway(MapLocation dest, Micro m) throws Exception {
        if (G.rc.isMovementReady()) {
            Direction d = bug2Helper(G.me, dest, BugMode.AWAY, 0, 0);
            microMove(m, d, dest);
        }
    }

    public static void bugnavAround(MapLocation dest, int minRadiusSquared, int maxRadiusSquared) throws Exception {
        // int a = Clock.getBytecodeNum();
        bugnavAround(dest, minRadiusSquared, maxRadiusSquared, defaultMicro);
        // bugBytecodeTotal += Clock.getBytecodeNum() - a;
        // bugExecutionsTotal++;
        // G.indicatorString.append("BUG-BT=").append(bugBytecodeTotal / bugExecutionsTotal).append(" ");
    }

    public static void bugnavAround(MapLocation dest, int minRadiusSquared, int maxRadiusSquared, Micro m) throws Exception {
        if (G.rc.isMovementReady()) {
            Direction d = bug2Helper(G.me, dest, BugMode.AROUND, minRadiusSquared, maxRadiusSquared);
            microMove(m, d, dest);
        }
    }

    // this will be embedded into microMove and a separate micro will be made so it can be reused

    // the actual bugnav itself
    private static MapLocation bugnavTarget;
    private static BugMode bugnavMode = BugMode.TOWARDS;

    private static int minDistanceToTarget;
    private static int maxDistanceFromTarget;
    private static int minCircleDistance;
    private static int maxCircleDistance;
    private static boolean obstacleOnRight;
    private static MapLocation currentObstacle;
    private static StringBuilder visitedList = new StringBuilder();

    // cow nav (don't sit still)
    private static StringBuilder lastVisitedLocations = new StringBuilder();

    public static Direction bug2Helper(MapLocation me, MapLocation target, BugMode mode, int minCircleDistance1, int maxCircleDistance1) throws Exception {
        boolean stuck = true;
        for (int i = 8; --i >= 0;) {
            if (G.rc.canMove(G.DIRECTIONS[i])) {
                stuck = false;
                break;
            }
        }
        if (stuck) {
            return Direction.CENTER;
        }

        if (bugnavTarget == null || !bugnavTarget.equals(target) || bugnavMode != mode) {
            bug2Reset();
        }
        bugnavTarget = target;
        bugnavMode = mode;
        minCircleDistance = minCircleDistance1;
        maxCircleDistance = maxCircleDistance1;

        int distanceToTarget = getChebyshevDistance(G.me, target);
        switch (bugnavMode) {
            case BugMode.TOWARDS:
                if (distanceToTarget < minDistanceToTarget) {
                    bug2Reset();
                    minDistanceToTarget = distanceToTarget;
                }
                break;
            case BugMode.AWAY:
                if (distanceToTarget > maxDistanceFromTarget) {
                    bug2Reset();
                    maxDistanceFromTarget = distanceToTarget;
                }
                break;
            case BugMode.AROUND:
                // kind of approximation
                // probably wont circle around something with very large radius?
                int dist = G.me.distanceSquaredTo(bugnavTarget);
                if (dist < minCircleDistance) {
                    if (distanceToTarget > maxDistanceFromTarget) {
                        bug2Reset();
                        maxDistanceFromTarget = distanceToTarget;
                    }
                } else if (dist > maxCircleDistance) {
                    if (distanceToTarget < minDistanceToTarget) {
                        bug2Reset();
                        minDistanceToTarget = distanceToTarget;
                    }
                }
                break;
            default:
                // how
        }

        if (currentObstacle != null) {
            if (G.rc.canSenseLocation(currentObstacle) && G.rc.sensePassability(currentObstacle) && !G.rc.canSenseRobotAtLocation(currentObstacle)) {
                bug2Reset();
            }
        }
        if (currentObstacle != null && G.rc.canSenseLocation(currentObstacle) && G.rc.sensePassability(currentObstacle) && !G.rc.canSenseRobotAtLocation(currentObstacle)) {
            bug2Reset();
        }
        if (visitedList.indexOf("" + getState()) != -1) {
            bug2Reset();
        }
        visitedList.append("" + getState());

        Direction targetDirection = bug2GetTargetDirection();
        if (currentObstacle == null) {
            if (canMove(targetDirection)) {
                return targetDirection;
            }
            bug2SetInitialWallFollow(targetDirection);
        }

        return bug2FollowWall(true);
    }

    public static void bug2Reset() {
        minDistanceToTarget = Integer.MAX_VALUE;
        maxDistanceFromTarget = 0;
        obstacleOnRight = true;
        currentObstacle = null;
        visitedList = new StringBuilder();
    }

    public static Direction bug2GetTargetDirection() throws Exception {
        if (G.me.equals(bugnavTarget)) {
            if (bugnavMode == BugMode.AROUND) {
                return Direction.EAST;
            } else {
                return Direction.CENTER;
            }
        }
        switch (bugnavMode) {
            case BugMode.AWAY:
                return bugnavTarget.directionTo(G.me);
            case BugMode.AROUND:
                Direction direction = G.me.directionTo(bugnavTarget);
                int dist = G.me.distanceSquaredTo(bugnavTarget);
                if (dist < minCircleDistance) {
                    direction = direction.opposite();
                } else if (dist <= maxCircleDistance) {
                    direction = direction.rotateLeft().rotateLeft();
                    if (circleDirection > 0) {
                        direction = direction.opposite();
                    }

                    if (!canMove(direction)) {
                        direction = direction.opposite();
                        circleDirection *= -1;
                    }
                }
                return direction;
            default:
                return G.me.directionTo(bugnavTarget);
        }
    }

    public static void bug2SetInitialWallFollow(Direction forward) throws Exception {
        Direction left = forward.rotateLeft();
        for (int i = 8; --i >= 0;) {
            MapLocation location = G.rc.adjacentLocation(left);
            if (G.rc.canSenseLocation(location) && G.rc.sensePassability(location) && !G.rc.canSenseRobotAtLocation(location)) {
                break;
            }
            left = left.rotateLeft();
        }

        Direction right = forward.rotateRight();
        for (int i = 8; --i >= 0;) {
            MapLocation location = G.rc.adjacentLocation(right);
            if (G.rc.canSenseLocation(location) && G.rc.sensePassability(location) && !G.rc.canSenseRobotAtLocation(location)) {
                break;
            }
            right = right.rotateRight();
        }

        MapLocation leftLocation = G.rc.adjacentLocation(left);
        MapLocation rightLocation = G.rc.adjacentLocation(right);

        int leftDistance = getChebyshevDistance(leftLocation, bugnavTarget);
        int rightDistance = getChebyshevDistance(rightLocation, bugnavTarget);

        if (leftDistance == rightDistance) {
            obstacleOnRight = (ZRandom.rand() % 2) == 0;
        } else if (leftDistance < rightDistance) {
            obstacleOnRight = true;
        } else if (rightDistance < leftDistance) {
            obstacleOnRight = false;
        } else {
            obstacleOnRight = G.me.distanceSquaredTo(leftLocation) < G.me.distanceSquaredTo(rightLocation);
        }

        if (obstacleOnRight) {
            currentObstacle = G.rc.adjacentLocation(left.rotateRight());
        } else {
            currentObstacle = G.rc.adjacentLocation(right.rotateLeft());
        }
    }

    public static Direction bug2FollowWall(boolean canRotate) throws Exception {
        Direction direction = G.me.directionTo(currentObstacle);
        for (int i = 8; --i >= 0;) {
            direction = obstacleOnRight ? direction.rotateLeft() : direction.rotateRight();
            if (canMove(direction)) {
                return direction;
            }

            MapLocation location = G.rc.adjacentLocation(direction);
            if (canRotate && !G.rc.onTheMap(location)) {
                obstacleOnRight = !obstacleOnRight;
                return bug2FollowWall(false);
            }

            if (G.rc.canSenseLocation(location) && (!G.rc.sensePassability(location) || G.rc.canSenseRobotAtLocation(location))) {
                currentObstacle = location;
            }
        }
        return Direction.CENTER;
    }

    public static char getState() {
        Direction direction = G.me.directionTo(currentObstacle != null ? currentObstacle : bugnavTarget);
        int rotation = obstacleOnRight ? 1 : 0;

        return (char) ((((G.me.x << 6) | G.me.y) << 4) | (direction.ordinal() << 1) | rotation);
    }

    // default micro and lookback/zigzag micro

    public static final int MICRO_BACKTRACK_WEIGHT = -2; // OPTNET_PARAM
    public static final int MICRO_BUG_DIR_WEIGHT = 20; // OPTNET_PARAM
    public static final int MICRO_BUG_SIM_DIR_WEIGHT = 15; // OPTNET_PARAM
    public static final int MICRO_DEST_DIR_WEIGHT = 3; // OPTNET_PARAM
    public static final int MICRO_DEST_SIM_DIR_WEIGHT = 1; // OPTNET_PARAM

    /**
     * Default movement micro. Penalizes backtracking and not moving and weights moving in a similar
     * direction to bugnav higher
     */
    public static Micro defaultMicro = (Direction d, MapLocation dest) -> {
        int[] scores = new int[11];
        scores[d.ordinal()] += MICRO_BUG_DIR_WEIGHT;
        if (d != Direction.CENTER) {
            scores[d.rotateLeft().ordinal()] += MICRO_BUG_SIM_DIR_WEIGHT;
            scores[d.rotateRight().ordinal()] += MICRO_BUG_SIM_DIR_WEIGHT;
        }
        Direction destDir = G.me.directionTo(dest);
        scores[destDir.ordinal()] += MICRO_DEST_DIR_WEIGHT;
        if (destDir != Direction.CENTER) {
            scores[destDir.rotateLeft().ordinal()] += MICRO_DEST_SIM_DIR_WEIGHT;
            scores[destDir.rotateRight().ordinal()] += MICRO_DEST_SIM_DIR_WEIGHT;
        }
        for (int i = 8; --i >= 0;) {
            if (!G.rc.canMove(G.ALL_DIRECTIONS[i])) {
                scores[i] = -1000;
            } else {
                int index = Motion.lastVisitedLocations.lastIndexOf(G.me.add(G.ALL_DIRECTIONS[i]).toString());
                if (index != -1) {
                    // penalizes sitting still (turns visited ago < 5)
                    if ((Motion.lastVisitedLocations.length() - index) / 8 < 5) {
                        scores[i] += MICRO_BACKTRACK_WEIGHT;
                    }
                }
            }
        }
        // default micro just faces in the direction of movement
        scores[10] = 2;
        return scores;
    };

    public static boolean lookbackStep = false; // alternates move-turn and turn-move
    public static Micro lookbackMicro = (Direction d, MapLocation dest) -> {
        int[] scores = defaultMicro.micro(d, dest);
        // general zigzag micro
        // always will move in the direction facing when it comes to moving!! avoid strafe
        // - alternate move-turn and turn-move
        // need to deal with when bugnav says to go in a different direction than last move
        // - weight continuing in the same direction a little when doing the move-turn step
        // - when continuing in the same direction is similar to direction to destination, add more weight
        // - when continuing in the same direction is similar to bugnav direction, add more weight
        // - reset to turn-move when direction changes?
        // picking a good lookback direction
        // - preferably straight behind or towards bugnav target (we probably want to see that)
        // - towards bugnav target also decreases chances of being forced to strafe or wasting turns
        // - reduce weights for directions we've looked in before
        return scores;
    };

    // movement - ALWAYS use these to ensure globals are updated

    public static boolean canMove(Direction dir) throws Exception {
        return canMove(dir, treatDirtAsPassable);
    }

    public static boolean canMove(Direction dir, boolean treatDirtAsPassable) throws Exception {
        if (G.rc.canMove(dir)) {
            return true;
        }
        // previous years this would ease congestion by adding some randomness to the micro
        // bots would try to move through each other since micro weighting would fix the invalid movement
        // interaction is pretty complex but it worked
        if (G.rc.canSenseRobotAtLocation(G.me.add(dir)) && ZRandom.rand() % 10 == 0) {
            return true;
        }
        return false;
    }

    public static boolean microMove(Micro m, Direction d, MapLocation dest) throws Exception {
        int[] scores = m.micro(d, dest);
        int best = 0;
        int numBest = 1;
        for (int i = 9; --i >= 0;) {
            if (scores[i] > scores[best]) {
                best = i;
                numBest = 1;
            } else if (scores[i] == best && ZRandom.rand() % ++numBest == 0) {
                // if there's multiple best directions, choose from them evenly (fraction math moment)
                best = i;
            }
        }
        // micro indicators before moving for accurate locations
        if (ENABLE_MICRO_INDICATORS) {
            G.rc.setIndicatorDot(G.me, 50, 50, 50);
            MapLocation loc = G.me.add(G.me.directionTo(dest));
            if (G.rc.onTheMap(loc)) {
                G.rc.setIndicatorLine(G.me, loc, 50, 50, 50);
            }
            loc = G.me.add(d);
            if (G.rc.onTheMap(loc)) {
                G.rc.setIndicatorLine(G.me, loc, 100, 100, 100);
            }
            loc = G.me.add(G.ALL_DIRECTIONS[best]);
            if (G.rc.onTheMap(loc)) {
                G.rc.setIndicatorLine(G.me, loc, 180, 180, 180);
            }
            G.indicatorString.append("MICRO=[");
            for (int i = 9; --i >= 0;) {
                G.indicatorString.append(scores[i]).append(",");
            }
            G.indicatorString.append(":").append(scores[9]).append(",").append(scores[10]).append(":").append(best).append("] ");
        }
        // TODO: this runs updateInfos twice and uses a lot of bytecode: is it worth it?
        switch (scores[10]) {
            case 0 -> {
                turn(G.ALL_DIRECTIONS[scores[9]]);
                return move(G.ALL_DIRECTIONS[best]);
            }
            case 1 -> {
                boolean ret = move(G.ALL_DIRECTIONS[best]);
                turn(G.ALL_DIRECTIONS[scores[9]]);
                return ret;
            }
            case 2 -> {
                Direction moveDir = G.ALL_DIRECTIONS[best];
                turn(moveDir);
                return move(moveDir);
            }
        }
        System.err.println("Invalid turn instruction!");
        return false;
    }

    public static boolean move(Direction dir) throws Exception {
        if (G.rc.canMove(dir) && dir != Direction.CENTER) {
            G.rc.move(dir);
            lastDir = dir;
            G.updateInfos();
            lastVisitedLocations.append(G.me.toString());
            switch (lastVisitedLocations.length() % 8) {
                case 6 -> lastVisitedLocations.append("  ");
                case 7 -> lastVisitedLocations.append(" ");
            }
            return true;
        }
        return false;
    }

    public static boolean turn(Direction dir) throws Exception {
        if (G.rc.canTurn(dir)) {
            G.rc.turn(dir);
            G.updateInfos();
            return true;
        }
        return false;
    }
}
