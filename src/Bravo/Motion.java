package Bravo;

import battlecode.common.*;

public class Motion {
    public static final boolean ENABLE_MICRO_INDICATORS = false;

    public enum BugMode {
        NONE, TOWARDS, AWAY, AROUND
    }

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

    public static boolean isMovingOutOfMap(Direction dir) {
        MapLocation loc = G.me;
        for (int i = 4; --i >= 0;) {
            loc = loc.add(dir);
            if (!G.rc.onTheMap(loc)) {
                return true;
            }
        }
        return false;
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

    public static boolean isAdjacentDirection(Direction target, Direction dir) {
        return target == dir || target == dir.rotateLeft() || target == dir.rotateRight();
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

    // history tracking, this is used by movement micro

    public static Direction lastMoveDir = Direction.CENTER;
    // each location is length 8, divide the distance from the end by 8 to get number of movements ago
    private static final StringBuilder lastVisitedLocs = new StringBuilder();
    // each length is always 1 since it's the direction ordinal
    private static final StringBuilder lastLookingDirs = new StringBuilder();

    // basic random movement

    private static Direction lastRandomDir = Direction.CENTER;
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
            if (microMove(m, direction, G.rc.adjacentLocation(direction))) {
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
                    lastRandomSpread = G.rc.adjacentLocation(G.DIRECTIONS[ZRandom.rand() & 7]);
                    moveRandomly();
                } else {
                    Direction direction = bug2Helper(G.me, lastRandomSpread, BugMode.TOWARDS, 0, 0);
                    // Direction direction = G.me.directionTo(target); // i have no idea what this accomplishes
                    if (microMove(m, direction, target)) {
                        lastRandomSpread = lastRandomSpread.add(direction);
                        lastRandomDir = direction;
                    } else {
                        moveRandomly();
                    }
                }
            } else {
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

        // break out of wall following if we're making progress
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

        // break out of wall following if there's no more obstacle
        if (currentObstacle != null && canMove(G.me.directionTo(currentObstacle))) {
            bug2Reset();
        }
        // hey we've been here before!!!
        if (visitedList.indexOf("" + getBugState()) != -1) {
            bug2Reset();
        }
        visitedList.append("" + getBugState());

        // what people think of when someone says "bug2"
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
        for (int i = 8; --i >= 0 && !canMoveSolidBots(left); left = left.rotateLeft());

        Direction right = forward.rotateRight();
        for (int i = 8; --i >= 0 && !canMoveSolidBots(right); right = right.rotateRight());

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
        // this actually moves currentObstacle to just ahead of the bot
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

            if (G.rc.onTheMap(location) && !G.rc.canMove(direction)) {
                currentObstacle = location;
            }
        }
        return Direction.CENTER;
    }

    public static char getBugState() {
        Direction direction = G.me.directionTo(currentObstacle != null ? currentObstacle : bugnavTarget);
        int rotation = obstacleOnRight ? 1 : 0;

        return (char) ((((G.me.x << 6) | G.me.y) << 4) | (direction.ordinal() << 1) | rotation);
    }

    // default micro, literally just move towards bugnav and target

    public static final int MICRO_BUG_DIR_WEIGHT = 25; // OPTNET_PARAM
    public static final int MICRO_BUG_SIM_DIR_WEIGHT = 15; // OPTNET_PARAM
    public static final int MICRO_DEST_DIR_WEIGHT = 5; // OPTNET_PARAM
    public static final int MICRO_DEST_SIM_DIR_WEIGHT = 1; // OPTNET_PARAM
    public static final int MICRO_REVISIT_PENALTY = 8; // OPTNET_PARAM
    public static final int MICRO_REVISIT_SEARCH_SIZE = 6; // OPTNET_PARAM

    /**
     * Default movement micro. Penalizes backtracking and not moving and weights moving in a similar
     * direction to bugnav and moving towards the destination higher. Also will spin if the bot is not
     * moving for better vision.
     */
    public static Micro defaultMicro = (Direction d, MapLocation dest) -> {
        int[] scores = new int[19];
        // favor bugnav (with spread since bugnav can treat impassable as passable)
        scores[d.ordinal()] += MICRO_BUG_DIR_WEIGHT;
        if (d != Direction.CENTER) {
            scores[d.rotateLeft().ordinal()] += MICRO_BUG_SIM_DIR_WEIGHT;
            scores[d.rotateRight().ordinal()] += MICRO_BUG_SIM_DIR_WEIGHT;
        }
        // slight nudge toward destination
        Direction destDir = G.me.directionTo(dest);
        scores[destDir.ordinal()] += MICRO_DEST_DIR_WEIGHT;
        if (destDir != Direction.CENTER) {
            scores[destDir.rotateLeft().ordinal()] += MICRO_DEST_SIM_DIR_WEIGHT;
            scores[destDir.rotateRight().ordinal()] += MICRO_DEST_SIM_DIR_WEIGHT;
        }
        // special spinning behavior if not moving
        int best = 8;
        for (int i = 9; --i >= 0;) {
            if (!canMoveSolidBots(G.ALL_DIRECTIONS[i]) && i != 8) {
                scores[i] = -1000;
            } else {
                // cownav (don't revisit locations)
                int index = lastVisitedLocs.lastIndexOf(G.rc.adjacentLocation(G.ALL_DIRECTIONS[i]).toString());
                // divide by 8 to get turns
                if (index != -1 && (lastVisitedLocs.length() - index) / 8 < MICRO_REVISIT_SEARCH_SIZE) {
                    scores[i] -= MICRO_REVISIT_PENALTY;
                }
            }
            // default micro just faces in the direction of movement
            scores[i + 9] = i;
            // if center is "a" best we knock it down, moving is better than sitting
            if (scores[i] > scores[best]) {
                best = i;
            } else if (best == 8 && scores[i] == scores[best]) {
                scores[best]--;
                best = i;
            }
        }
        // spinny center go weee
        if (best == 8) {
            scores[17] = G.facing.rotateRight().rotateRight().ordinal();
        }
        scores[18] = 0;
        return scores;
    };

    // lookback (zigzag) micro

    // move
    public static final int MICRO_LB_M_FACING_WEIGHT = 20; // OPTNET_PARAM
    public static final int MICRO_LB_M_FACING_DEST_DIR_BONUS = 5; // OPTNET_PARAM
    public static final int MICRO_LB_M_FACING_BUG_DIR_BONUS = 5; // OPTNET_PARAM
    // turn
    public static final int MICRO_LB_T_BUG_DIR_WEIGHT = 2; // OPTNET_PARAM
    public static final int MICRO_LB_T_BUG_AWAY_DIR_WEIGHT = 6; // OPTNET_PARAM
    public static final int MICRO_LB_T_BACKWARD_WEIGHT = 2; // OPTNET_PARAM
    public static final int MICRO_LB_T_ORTHOGANAL_WEIGHT = 10; // OPTNET_PARAM
    public static final int MICRO_LB_T_PRIORITY_DIR_WEIGHT = 4; // OPTNET_PARAM
    public static final int MICRO_LB_T_CURR_SAME_PENALTY = 12; // OPTNET_PARAM
    public static final int MICRO_LB_T_CURR_OVERLAP_PENALTY = 5; // OPTNET_PARAM
    public static final int MICRO_LB_T_HIST_OVERLAP_PENALTY = 6; // OPTNET_PARAM
    public static final int MICRO_LB_T_HIST_OVERLAP_SEARCH_SIZE = 4; // OPTNET_PARAM

    /** Alternates move-turn and turn-move - when true, do not modify micro weights or directions */
    public static boolean lookbackStep = false;
    /** Setting this makes lookback prioritize looking toward this location */
    public static MapLocation lookbackPriorityTarget = null;
    /**
     * Lookback micro to increase viewing range. Returns turning instructions, and chaining should be
     * done carefully. May behave weird for small nav, it's meant for big movements.<br>
     * <b>To chain: Ensure </b><code>Motion.lookbackStep</code><b> is false - it's OK to edit turning
     * directions and movement weights on a non-lookback step.</b>
     */
    public static Micro lookbackMicro = (Direction d, MapLocation dest) -> {
        int[] scores = defaultMicro.micro(d, dest);
        lookbackStep = !lookbackStep; // set current
        // general zigzag micro
        // always will move in the direction facing when it comes to moving!! avoid strafe
        // - alternate move-turn and turn-move
        // - possibly penalize strafing in a move-turn round
        // need to deal with when bugnav says to go in a different direction than last move
        // - weight moving foward highly in move-turn steps to avoid cooldown
        // - bonuses for moving foward in move-turn steps if agreewing with bugnav/destination
        // - reset to turn-move when direction changes?
        // picking a good lookback direction
        // - preferably straight behind where we are now
        // - or bugnav target (probably want to see that) or away from target
        // - towards bugnav target also decreases chances of being forced to strafe or wasting turns
        // - reduce weights for directions we've looked in before
        // - reduce weights for directions that overlap current direction
        if (lookbackStep) {
            // move-turn round
            Direction dirDest = G.me.directionTo(dest);
            int facingDirOrdinal = G.facing.ordinal();

            // if micro won't move foward then we must reset to turn-move
            int moveForwardWeight = scores[facingDirOrdinal] + MICRO_LB_M_FACING_WEIGHT;
            for (int i = 9; --i >= 0;) {
                if (scores[i] >= moveForwardWeight && i != facingDirOrdinal) {
                    // TODO: see if allowing occasional strafing is better
                    lookbackStep = false;
                    if (ENABLE_MICRO_INDICATORS) {
                        G.indicatorString.append("LB_MICRO_RESET ");
                    }
                    return scores;
                }
            }

            // try to move in our current facing direction
            scores[facingDirOrdinal] += MICRO_LB_M_FACING_WEIGHT;
            if (lastMoveDir == d) {
                scores[facingDirOrdinal] += MICRO_LB_M_FACING_BUG_DIR_BONUS;
            }
            if (lastMoveDir == dirDest) {
                scores[facingDirOrdinal] += MICRO_LB_M_FACING_DEST_DIR_BONUS;
            }

            // turning scores done entirely in here
            int[] turnScores = new int[8];

            // prefer facing toward or away from bug direction (toward is a bit useless tho)
            if (d != Direction.CENTER) {
                turnScores[d.ordinal()] += MICRO_LB_T_BUG_DIR_WEIGHT;
                turnScores[d.opposite().ordinal()] += MICRO_LB_T_BUG_AWAY_DIR_WEIGHT;
            }
            // prefer facing toward priority location, if set
            if (lookbackPriorityTarget != null) {
                Direction priorityDir = G.me.directionTo(lookbackPriorityTarget);
                turnScores[priorityDir.ordinal()] += MICRO_LB_T_PRIORITY_DIR_WEIGHT;
                if (priorityDir != Direction.CENTER) {
                    turnScores[priorityDir.rotateLeft().ordinal()] += MICRO_LB_T_PRIORITY_DIR_WEIGHT;
                    turnScores[priorityDir.rotateRight().ordinal()] += MICRO_LB_T_PRIORITY_DIR_WEIGHT;
                }
            }

            // penalize overlap with current facing
            turnScores[facingDirOrdinal] -= MICRO_LB_T_CURR_SAME_PENALTY;
            turnScores[G.facing.rotateLeft().ordinal()] -= MICRO_LB_T_CURR_OVERLAP_PENALTY;
            turnScores[G.facing.rotateRight().ordinal()] -= MICRO_LB_T_CURR_OVERLAP_PENALTY;
            // penalize overlap with previously seen directions
            for (int i = 8; --i >= 0;) {
                int index = lastLookingDirs.lastIndexOf("" + i);
                if (index != -1 && lastLookingDirs.length() - index < MICRO_LB_T_HIST_OVERLAP_SEARCH_SIZE) {
                    scores[i] -= MICRO_LB_T_HIST_OVERLAP_PENALTY;
                }
            }

            // get current best turn (optimization to avoid extra loop below)
            int bestTurn = 0;
            int numBest = 1;
            for (int i = 8; --i >= 0;) {
                if (turnScores[i] > turnScores[bestTurn]) {
                    bestTurn = i;
                    numBest = 1;
                } else if (turnScores[i] == turnScores[bestTurn] && ZRandom.rand() % ++numBest == 0) {
                    // multiple best directions
                    bestTurn = i;
                }
            }
            int bestTurnScore = turnScores[bestTurn];

            if (ENABLE_MICRO_INDICATORS) {
                G.indicatorString.append("LB_MICRO={[");
                for (int i = 8; --i >= 0;) {
                    G.indicatorString.append(turnScores[i]).append(",");
                }
                G.indicatorString.append(bestTurn).append("]} ");
            }

            // assign turn directions for each move direction
            for (int i = 8; --i >= 0;) {
                // each movement direction puts its weights differently
                int backward = (i + 4) % 8;
                int ortho1 = (i + 2) % 8;
                int ortho2 = (i + 6) % 8;
                int backwardScore = scores[backward] + MICRO_LB_T_BACKWARD_WEIGHT;
                int ortho1Score = scores[ortho1] + MICRO_LB_T_ORTHOGANAL_WEIGHT;
                int ortho2Score = scores[ortho2] + MICRO_LB_T_ORTHOGANAL_WEIGHT;
                // oh no spaghetti
                int thisBestTurnScore = bestTurnScore;
                int thisBestTurn = bestTurn;
                int thisNumBest = numBest;
                if (ortho1Score > thisBestTurnScore) {
                    thisBestTurnScore = ortho1Score;
                    thisBestTurn = ortho1;
                    thisNumBest = 1;
                } else if (ortho1Score == thisBestTurnScore && ZRandom.rand() % (++thisNumBest) == 0) {
                    thisBestTurn = ortho1;
                }
                if (ortho2Score > thisBestTurnScore) {
                    thisBestTurnScore = ortho2Score;
                    thisBestTurn = ortho2;
                    thisNumBest = 1;
                } else if (ortho2Score == thisBestTurnScore && ZRandom.rand() % (++thisNumBest) == 0) {
                    thisBestTurn = ortho2;
                }
                if (backwardScore > thisBestTurnScore) {
                    thisBestTurnScore = backwardScore;
                    thisBestTurn = backward;
                    thisNumBest = 1;
                } else if (backwardScore == thisBestTurnScore && ZRandom.rand() % (++thisNumBest) == 0) {
                    thisBestTurn = backward;
                }
                if (thisBestTurnScore > bestTurnScore || thisBestTurnScore == bestTurnScore && ZRandom.rand() % (++thisNumBest) == 0) {
                    scores[i + 9] = thisBestTurn;
                } else {
                    scores[i + 9] = bestTurn;
                }
            }
            // center is just face anywhere
            scores[8] = bestTurn;

            // turn instruction!!!
            scores[18] = 1;
        }
        // turn-move round just uses default micro (so can be chained without borks)
        return scores;
    };

    // movement - ALWAYS use these to ensure globals are updated

    public static final int CANMOVE_BOT_PASSABLE_RATIO = 10;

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
        if (G.rc.canSenseRobotAtLocation(G.rc.adjacentLocation(dir)) && ZRandom.rand() % CANMOVE_BOT_PASSABLE_RATIO == 0) {
            return true;
        }
        if (treatDirtAsPassable) {
            MapInfo info = G.getMapDataRelative(dir);
            if (info != null && info.isDirt()) {
                return true;
            }
        }
        return false;
    }

    public static boolean canMoveSolidBots(Direction dir) throws Exception {
        if (G.rc.canMove(dir)) {
            return true;
        }
        if (treatDirtAsPassable) {
            MapInfo info = G.getMapDataRelative(dir);
            if (info != null && info.isDirt()) {
                return true;
            }
        }
        return false;
    }

    public static boolean microMove(Micro m, Direction d, MapLocation dest) throws Exception {
        int[] scores = m.micro(d, dest);
        int best = 0;
        int numBest = 1;
        for (int i = 9; --i >= 1;) {
            if (scores[i] > scores[best]) {
                best = i;
                numBest = 1;
            } else if (scores[i] == scores[best] && ZRandom.rand() % ++numBest == 0) {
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
            G.indicatorString.append("MICRO={[").append(d.ordinal()).append(":").append(dest.x).append(",").append(dest.y).append("]-[");
            for (int i = 9; --i >= 0;) {
                G.indicatorString.append(scores[i]).append(",");
            }
            G.indicatorString.append("][");
            for (int i = 18; --i >= 9;) {
                G.indicatorString.append(scores[i]).append(",");
            }
            G.indicatorString.append(":").append(scores[18]).append("][").append(best).append("]} ");
        }
        // TODO: this runs updateInfos twice and uses a lot of bytecode: is it worth it?
        switch (scores[18]) {
            case 0 -> {
                turn(G.ALL_DIRECTIONS[scores[best + 9]]);
                return move(G.ALL_DIRECTIONS[best]);
            }
            case 1 -> {
                boolean ret = move(G.ALL_DIRECTIONS[best]);
                turn(G.ALL_DIRECTIONS[scores[best + 9]]);
                return ret;
            }
        }
        System.err.println("Invalid turn instruction!");
        return false;
    }

    public static boolean move(Direction dir) throws Exception {
        if (!G.rc.canMove(dir) && treatDirtAsPassable) {
            MapLocation dirtRemoveLoc = G.rc.adjacentLocation(dir);
            if (G.rc.canRemoveDirt(dirtRemoveLoc)) {
                G.rc.removeDirt(dirtRemoveLoc);
            } else {
                return false;
            }
        }
        if (G.rc.canMove(dir) && dir != Direction.CENTER) {
            G.rc.move(dir);
            lastMoveDir = dir;
            G.updateInfos();
            lastVisitedLocs.append(G.me.toString());
            switch (lastVisitedLocs.length() % 8) {
                case 6 -> lastVisitedLocs.append("  ");
                case 7 -> lastVisitedLocs.append(" ");
            }
            return true;
        }
        return false;
    }

    public static boolean turn(Direction dir) throws Exception {
        if (G.rc.canTurn(dir)) {
            G.rc.turn(dir);
            G.updateInfos();
            lastLookingDirs.append(dir.ordinal());
            return true;
        }
        return false;
    }
}
