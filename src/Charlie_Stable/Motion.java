package Charlie_Stable;

import Charlie.G;
import Charlie.Micro;
import Charlie.ZRandom;
import battlecode.common.*;

public class Motion {
    public static final boolean ENABLE_MICRO_INDICATORS = false;

    public enum BugMode {
        NONE, TOWARDS, AWAY, AROUND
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

    public static void moveRandomly() throws GameActionException {
        moveRandomly(defaultMicro);
    }

    public static void moveRandomly(Charlie.Micro m) throws GameActionException {
        if (Charlie.G.rc.isMovementReady()) {
            boolean stuck = true;
            for (int i = 8; --i >= 0;) {
                if (Charlie.G.rc.canMove(Charlie.G.DIRECTIONS[i])) {
                    stuck = false;
                }
            }
            if (stuck) {
                return;
            }
            // move in a random direction but minimize making useless moves back to where
            // you came from
            Direction direction = Charlie.G.DIRECTIONS[ZRandom.rand() & 7];
            if (direction == lastRandomDir.opposite() && Charlie.G.rc.canMove(direction.opposite())) {
                direction = direction.opposite();
            }
            if (microMove(m, direction, Charlie.G.rc.adjacentLocation(direction))) {
                lastRandomDir = direction;
            }
        }
    }

    public static void spreadRandomly() throws GameActionException {
        spreadRandomly(defaultMicro);
    }

    public static void spreadRandomly(Charlie.Micro m) throws GameActionException {
        boolean stuck = true;
        for (int i = Charlie.G.DIRECTIONS.length; --i >= 0;) {
            if (Charlie.G.rc.canMove(Charlie.G.DIRECTIONS[i])) {
                stuck = false;
            }
        }
        if (stuck) {
            return;
        }
        if (Charlie.G.rc.isMovementReady()) {
            MapLocation target = Charlie.G.me;
            for (RobotInfo bot : Charlie.G.allyRobots) {
                target = target.subtract(Charlie.G.me.directionTo(bot.getLocation()));
            }
            for (int i = 8; --i >= 0;) {
                if (!Charlie.G.rc.canMove(Charlie.G.DIRECTIONS[i])) {
                    target = target.subtract(Charlie.G.DIRECTIONS[i]);
                }
            }
            if (target.equals(Charlie.G.me)) {
                // just keep moving in the same direction as before if there's no robots nearby
                if (Charlie.G.round % 3 == 0 || lastRandomSpread == null) {
                    moveRandomly(); // occasionally move randomly to avoid getting stuck
                } else if (ZRandom.rand() % 20 == 0) {
                    // don't get stuck in corners
                    lastRandomSpread = Charlie.G.rc.adjacentLocation(Charlie.G.DIRECTIONS[ZRandom.rand() & 7]);
                    moveRandomly();
                } else {
                    Direction direction = bug2Helper(Charlie.G.me, lastRandomSpread, BugMode.TOWARDS, 0, 0);
                    // Direction direction = G.me.directionTo(target); // i have no idea what this accomplishes
                    if (microMove(m, direction, target)) {
                        lastRandomSpread = lastRandomSpread.add(direction);
                        lastRandomDir = direction;
                    } else {
                        moveRandomly();
                    }
                }
            } else {
                Direction direction = bug2Helper(Charlie.G.me, target, BugMode.TOWARDS, 0, 0);
                if (microMove(m, direction, target)) {
                    lastRandomSpread = target;
                    lastRandomDir = direction;
                }
            }
        }
    }

    // IMPORTANT: bugnav takes around 1100 bytecode

    /**
     * Allows the bot to dig when asked to move onto a dirt tile.<br>
     * Does not affect movement micro (micro will penalize digging)
     */
    public static boolean allowDigging = false;
    /**
     * Makes bugnav treat dirt the same as air - <b>however does NOT allow the bot to dig!</b><br>
     * In movement micro, penalties for dirt are decreased.
     */
    public static boolean treatDirtAsPassable = false;

    public static void bugnavTowards(MapLocation dest) throws GameActionException {
        bugnavTowards(dest, defaultMicro);
    }

    public static void bugnavTowards(MapLocation dest, Charlie.Micro m) throws GameActionException {
        if (Charlie.G.rc.isMovementReady()) {
            Direction d = bug2Helper(Charlie.G.me, dest, BugMode.TOWARDS, 0, 0);
            microMove(m, d, dest);
        }
    }

    public static void bugnavAway(MapLocation dest) throws GameActionException {
        bugnavAway(dest, defaultMicro);
    }

    public static void bugnavAway(MapLocation dest, Charlie.Micro m) throws GameActionException {
        if (Charlie.G.rc.isMovementReady()) {
            Direction d = bug2Helper(Charlie.G.me, dest, BugMode.AWAY, 0, 0);
            microMove(m, d, dest);
        }
    }

    public static void bugnavAround(MapLocation dest, int minRadiusSquared, int maxRadiusSquared) throws GameActionException {
        // int a = Clock.getBytecodeNum();
        bugnavAround(dest, minRadiusSquared, maxRadiusSquared, defaultMicro);
        // bugBytecodeTotal += Clock.getBytecodeNum() - a;
        // bugExecutionsTotal++;
        // G.indicatorString.append("BUG-BT=").append(bugBytecodeTotal / bugExecutionsTotal).append(" ");
    }

    public static void bugnavAround(MapLocation dest, int minRadiusSquared, int maxRadiusSquared, Charlie.Micro m) throws GameActionException {
        if (Charlie.G.rc.isMovementReady()) {
            Direction d = bug2Helper(Charlie.G.me, dest, BugMode.AROUND, minRadiusSquared, maxRadiusSquared);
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
    private static int circleDirection = 1; // positive adds positive angle or something
    private static boolean obstacleOnRight;
    private static MapLocation currentObstacle;
    private static StringBuilder visitedList = new StringBuilder();

    public static Direction bug2Helper(MapLocation me, MapLocation target, BugMode mode, int minCircleDistance1, int maxCircleDistance1) throws GameActionException {
        boolean stuck = true;
        for (int i = 8; --i >= 0;) {
            if (Charlie.G.rc.canMove(Charlie.G.DIRECTIONS[i])) {
                stuck = false;
                break;
            }
        }
        if (stuck) {
            Charlie.G.indicatorString.append("BUG_STUCK ");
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
        int distanceToTarget = Charlie.G.getChebyshevDistance(Charlie.G.me, target);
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
                int dist = Charlie.G.me.distanceSquaredTo(bugnavTarget);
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
        if (currentObstacle != null && canMove(Charlie.G.me.directionTo(currentObstacle))) {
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

    public static Direction bug2GetTargetDirection() throws GameActionException {
        if (Charlie.G.me.equals(bugnavTarget)) {
            if (bugnavMode == BugMode.AROUND) {
                return Direction.EAST;
            } else {
                return Direction.CENTER;
            }
        }
        switch (bugnavMode) {
            case BugMode.AWAY:
                return bugnavTarget.directionTo(Charlie.G.me);
            case BugMode.AROUND:
                Direction direction = Charlie.G.me.directionTo(bugnavTarget);
                int dist = Charlie.G.me.distanceSquaredTo(bugnavTarget);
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
                return Charlie.G.me.directionTo(bugnavTarget);
        }
    }

    public static void bug2SetInitialWallFollow(Direction forward) throws GameActionException {
        Direction left = forward.rotateLeft();
        for (int i = 8; --i >= 0 && !canMoveSolidBots(left); left = left.rotateLeft());

        Direction right = forward.rotateRight();
        for (int i = 8; --i >= 0 && !canMoveSolidBots(right); right = right.rotateRight());

        MapLocation leftLocation = Charlie.G.rc.adjacentLocation(left);
        MapLocation rightLocation = Charlie.G.rc.adjacentLocation(right);

        int leftDistance = Charlie.G.getChebyshevDistance(leftLocation, bugnavTarget);
        int rightDistance = Charlie.G.getChebyshevDistance(rightLocation, bugnavTarget);

        if (leftDistance == rightDistance) {
            obstacleOnRight = (ZRandom.rand() % 2) == 0;
        } else if (leftDistance < rightDistance) {
            obstacleOnRight = true;
        } else if (rightDistance < leftDistance) {
            obstacleOnRight = false;
        } else {
            obstacleOnRight = Charlie.G.me.distanceSquaredTo(leftLocation) < Charlie.G.me.distanceSquaredTo(rightLocation);
        }

        if (obstacleOnRight) {
            currentObstacle = Charlie.G.rc.adjacentLocation(left.rotateRight());
        } else {
            currentObstacle = Charlie.G.rc.adjacentLocation(right.rotateLeft());
        }
    }

    public static Direction bug2FollowWall(boolean canRotate) throws GameActionException {
        // this actually moves currentObstacle to just ahead of the bot
        Direction direction = Charlie.G.me.directionTo(currentObstacle);
        for (int i = 8; --i >= 0;) {
            direction = obstacleOnRight ? direction.rotateLeft() : direction.rotateRight();
            if (canMove(direction)) {
                return direction;
            }

            MapLocation location = Charlie.G.rc.adjacentLocation(direction);
            if (canRotate && !Charlie.G.rc.onTheMap(location)) {
                obstacleOnRight = !obstacleOnRight;
                return bug2FollowWall(false);
            }

            if (Charlie.G.rc.onTheMap(location) && !Charlie.G.rc.canMove(direction)) {
                currentObstacle = location;
            }
        }
        return Direction.CENTER;
    }

    public static char getBugState() {
        Direction direction = Charlie.G.me.directionTo(currentObstacle != null ? currentObstacle : bugnavTarget);
        int rotation = obstacleOnRight ? 1 : 0;

        return (char) ((((Charlie.G.me.x << 6) | Charlie.G.me.y) << 4) | (direction.ordinal() << 1) | rotation);
    }

    // default micro, literally just move towards bugnav and target

    private static final int MICRO_BUG_DIR_WEIGHT = 25; // OPTNET_PARAM
    private static final int MICRO_BUG_SIM_DIR_WEIGHT = 15; // OPTNET_PARAM
    private static final int MICRO_DEST_DIR_WEIGHT = 5; // OPTNET_PARAM
    private static final int MICRO_DEST_SIM_DIR_WEIGHT = 1; // OPTNET_PARAM
    private static final int MICRO_REVISIT_PENALTY = 8; // OPTNET_PARAM
    private static final int MICRO_REVISIT_SEARCH_SIZE = 6; // OPTNET_PARAM
    private static final int MICRO_DIRT_PENALTY = 20; // OPTNET_PARAM

    /**
     * Default movement micro. Penalizes backtracking and not moving and weights moving in a similar
     * direction to bugnav and moving towards the destination higher. Also will spin if the bot is not
     * moving for better vision.
     */
    public static final Charlie.Micro defaultMicro = (Direction d, MapLocation dest) -> {
        int[] scores = new int[19];
        // favor bugnav (with spread since bugnav can treat impassable as passable)
        scores[d.ordinal()] += MICRO_BUG_DIR_WEIGHT;
        if (d != Direction.CENTER) {
            scores[d.rotateLeft().ordinal()] += MICRO_BUG_SIM_DIR_WEIGHT;
            scores[d.rotateRight().ordinal()] += MICRO_BUG_SIM_DIR_WEIGHT;
        }
        // slight nudge toward destination
        Direction destDir = Charlie.G.me.directionTo(dest);
        scores[destDir.ordinal()] += MICRO_DEST_DIR_WEIGHT;
        if (destDir != Direction.CENTER) {
            scores[destDir.rotateLeft().ordinal()] += MICRO_DEST_SIM_DIR_WEIGHT;
            scores[destDir.rotateRight().ordinal()] += MICRO_DEST_SIM_DIR_WEIGHT;
        }
        int best = 8;
        MapInfo info;
        for (int i = 9; --i >= 0;) {
            if (!canMoveSolidBots(Charlie.G.ALL_DIRECTIONS[i]) && i != 8) {
                scores[i] = -1000;
            } else {
                // cownav (don't revisit locations)
                int index = lastVisitedLocs.lastIndexOf(Charlie.G.rc.adjacentLocation(Charlie.G.ALL_DIRECTIONS[i]).toString());
                // divide by 8 to get turns
                if (index != -1 && (lastVisitedLocs.length() - index) / 8 < MICRO_REVISIT_SEARCH_SIZE) {
                    scores[i] -= MICRO_REVISIT_PENALTY;
                }
                // discourage digging, move to a clear tile in a similar direction to save cheese
                // dirt penalty should be large enough to lower this weight to basically nothing
                if ((info = Charlie.G.getMapDataRelative(Charlie.G.ALL_DIRECTIONS[i])) != null && info.isDirt()) {
                    // no off-the-map guard, must be able to move to this spot to get here
                    scores[i] -= MICRO_DIRT_PENALTY;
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
        // special spinning behavior if not moving
        if (best == 8) {
            scores[17] = Charlie.G.facing.rotateRight().rotateRight().ordinal();
        }
        scores[18] = 0;
        return scores;
    };

    // lookback (zigzag) micro

    // move
    private static final int MICRO_LB_M_FACING_WEIGHT = 12; // OPTNET_PARAM
    private static final int MICRO_LB_M_FACING_DEST_DIR_BONUS = 5; // OPTNET_PARAM
    // turn
    private static final int MICRO_LB_T_BUG_DIR_WEIGHT = 2; // OPTNET_PARAM
    private static final int MICRO_LB_T_BUG_AWAY_DIR_WEIGHT = 6; // OPTNET_PARAM
    private static final int MICRO_LB_T_ORTHOGANAL_WEIGHT = 10; // OPTNET_PARAM
    private static final int MICRO_LB_T_BACKWARD_WEIGHT = 2; // OPTNET_PARAM
    private static final int MICRO_LB_T_PRIORITY_DIR_WEIGHT = 4; // OPTNET_PARAM
    private static final int MICRO_LB_T_CURR_SAME_PENALTY = 12; // OPTNET_PARAM
    private static final int MICRO_LB_T_CURR_OVERLAP_PENALTY = 5; // OPTNET_PARAM
    private static final int MICRO_LB_T_HIST_OVERLAP_PENALTY = 6; // OPTNET_PARAM
    private static final int MICRO_LB_T_HIST_OVERLAP_SEARCH_SIZE = 4; // OPTNET_PARAM

    /** Alternates move-turn and turn-move - when true, do not modify micro weights or directions */
    public static boolean lookbackStep = false;
    /** Setting this makes lookback prioritize looking toward this location */
    public static MapLocation lookbackPriorityTarget = null;
    /** Setting this makes lookback ALWAYS look toward this location */
    public static MapLocation lookbackRequiredTarget = null;
    /**
     * Lookback micro to increase viewing range. Returns turning instructions, and chaining should be
     * done carefully. May behave weird for small nav, it's meant for big movements.<br>
     * <b>To chain: Ensure </b><code>Motion.lookbackStep</code><b> is false - it's OK to edit turning
     * directions and movement weights on a non-lookback step.</b>
     */
    public static final Charlie.Micro lookbackMicro = (Direction d, MapLocation dest) -> {
        int[] scores = defaultMicro.micro(d, dest);
        lookbackStep = !lookbackStep; // set current
        if (lookbackStep) {
            // move-turn round
            Direction dirDest = Charlie.G.me.directionTo(dest);
            int facingDirOrdinal = Charlie.G.facing.ordinal();

            // try to move in our current facing direction
            scores[facingDirOrdinal] += MICRO_LB_M_FACING_WEIGHT;
            if (lastMoveDir == dirDest) {
                scores[facingDirOrdinal] += MICRO_LB_M_FACING_DEST_DIR_BONUS;
            }

            // if micro won't move foward then we must reset to turn-move
            int moveForwardWeight = scores[facingDirOrdinal] + MICRO_LB_M_FACING_WEIGHT;
            for (int i = 9; --i >= 0;) {
                if (scores[i] >= moveForwardWeight && i != facingDirOrdinal) {
                    // TODO: see if allowing occasional strafing is better
                    lookbackStep = false;
                    if (ENABLE_MICRO_INDICATORS) {
                        Charlie.G.indicatorString.append("LB_MICRO_RESET ");
                    }
                    return scores;
                }
            }

            int turnDir;

            // optional override for lookback target
            if (lookbackRequiredTarget != null) {
                turnDir = Charlie.G.me.directionTo(lookbackRequiredTarget).ordinal();

                if (ENABLE_MICRO_INDICATORS) {
                    Charlie.G.indicatorString.append("LB_MICRO={[OVERRIDE:").append(turnDir).append("]} ");
                }
            } else {
                // turning scores done entirely in here
                int[] turnScores = new int[8];

                // prefer facing sideways or backwards
                turnScores[(facingDirOrdinal + 2) % 8] += MICRO_LB_T_ORTHOGANAL_WEIGHT;
                turnScores[(facingDirOrdinal + 6) % 8] += MICRO_LB_T_ORTHOGANAL_WEIGHT;
                turnScores[Charlie.G.facing.opposite().ordinal()] += MICRO_LB_T_BACKWARD_WEIGHT;

                // prefer facing toward or away from bug direction (toward is a bit useless tho)
                if (d != Direction.CENTER) {
                    turnScores[d.ordinal()] += MICRO_LB_T_BUG_DIR_WEIGHT;
                    turnScores[d.opposite().ordinal()] += MICRO_LB_T_BUG_AWAY_DIR_WEIGHT;
                }
                // prefer facing toward priority location, if set
                if (lookbackPriorityTarget != null) {
                    Direction priorityDir = Charlie.G.me.directionTo(lookbackPriorityTarget);
                    if (priorityDir != Direction.CENTER) {
                        turnScores[priorityDir.ordinal()] += MICRO_LB_T_PRIORITY_DIR_WEIGHT;
                        turnScores[priorityDir.rotateLeft().ordinal()] += MICRO_LB_T_PRIORITY_DIR_WEIGHT;
                        turnScores[priorityDir.rotateRight().ordinal()] += MICRO_LB_T_PRIORITY_DIR_WEIGHT;
                    }
                }

                // penalize overlap with current facing
                turnScores[facingDirOrdinal] -= MICRO_LB_T_CURR_SAME_PENALTY;
                turnScores[Charlie.G.facing.rotateLeft().ordinal()] -= MICRO_LB_T_CURR_OVERLAP_PENALTY;
                turnScores[Charlie.G.facing.rotateRight().ordinal()] -= MICRO_LB_T_CURR_OVERLAP_PENALTY;
                // penalize overlap with previously seen directions
                for (int i = 8; --i >= 0;) {
                    int index = lastLookingDirs.lastIndexOf("" + i);
                    if (index != -1 && lastLookingDirs.length() - index < MICRO_LB_T_HIST_OVERLAP_SEARCH_SIZE) {
                        scores[i] -= MICRO_LB_T_HIST_OVERLAP_PENALTY;
                    }
                }

                // get best turn
                turnDir = 0;
                int numBest = 1;
                for (int i = 8; --i >= 0;) {
                    if (turnScores[i] > turnScores[turnDir]) {
                        turnDir = i;
                        numBest = 1;
                    } else if (turnScores[i] == turnScores[turnDir] && ZRandom.rand() % ++numBest == 0) {
                        // multiple best directions
                        turnDir = i;
                    }
                }

                if (ENABLE_MICRO_INDICATORS) {
                    Charlie.G.indicatorString.append("LB_MICRO={[");
                    for (int i = 8; --i >= 0;) {
                        Charlie.G.indicatorString.append(turnScores[i]).append(",");
                    }
                    Charlie.G.indicatorString.append(":").append(turnDir).append("]} ");
                }
            }

            // move-turn step will never move any direction other than forward
            scores[facingDirOrdinal + 9] = turnDir;

            // turn instruction!!!
            scores[18] = 1;
        }
        // turn-move round just uses default micro (so can be chained without borks)
        return scores;
    };

    // movement - ALWAYS use these to ensure globals are updated

    public static final int MICRO_CANMOVE_BOT_PASS_RATIO = 10; // OPTNET_PARAM

    public static boolean canMove(Direction dir) throws GameActionException {
        if (Charlie.G.rc.canMove(dir)) {
            return true;
        }
        MapLocation loc = Charlie.G.rc.adjacentLocation(dir);
        // previous years this would ease congestion by adding some randomness to the micro
        // bots would try to move through each other since micro weighting would fix the invalid movement
        // interaction is pretty complex but it worked
        if (Charlie.G.rc.canSenseRobotAtLocation(loc) && Charlie.G.rc.getType() != UnitType.RAT_KING && ZRandom.rand() % MICRO_CANMOVE_BOT_PASS_RATIO == 0) {
            return true;
        }
        if ((treatDirtAsPassable || allowDigging) && Charlie.G.rc.onTheMap(loc)) {
            MapInfo info = Charlie.G.getMapData(loc);
            if (info != null && info.isDirt()) {
                return true;
            }
        }
        return false;
    }

    public static boolean canMoveSolidBots(Direction dir) throws GameActionException {
        if (Charlie.G.rc.canMove(dir)) {
            return true;
        }
        if ((treatDirtAsPassable || allowDigging) && Charlie.G.rc.onTheMap(Charlie.G.rc.adjacentLocation(dir))) {
            MapInfo info = Charlie.G.getMapDataRelative(dir);
            if (info != null && info.isDirt()) {
                return true;
            }
        }
        return false;
    }

    public static boolean microMove(Micro m, Direction d, MapLocation dest) throws GameActionException {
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
            Charlie.G.rc.setIndicatorDot(Charlie.G.me, 50, 50, 50);
            MapLocation loc = Charlie.G.me.add(Charlie.G.me.directionTo(dest));
            if (Charlie.G.rc.onTheMap(loc)) {
                Charlie.G.rc.setIndicatorLine(Charlie.G.me, loc, 50, 50, 50);
            }
            loc = Charlie.G.me.add(d);
            if (Charlie.G.rc.onTheMap(loc)) {
                Charlie.G.rc.setIndicatorLine(Charlie.G.me, loc, 100, 100, 100);
            }
            loc = Charlie.G.me.add(Charlie.G.ALL_DIRECTIONS[best]);
            if (Charlie.G.rc.onTheMap(loc)) {
                Charlie.G.rc.setIndicatorLine(Charlie.G.me, loc, 180, 180, 180);
            }
            Charlie.G.indicatorString.append("MICRO={[").append(d.ordinal()).append(":").append(dest.x).append(",").append(dest.y).append("]-[");
            for (int i = 9; --i >= 0;) {
                Charlie.G.indicatorString.append(scores[i]).append(",");
            }
            Charlie.G.indicatorString.append("][");
            for (int i = 18; --i >= 9;) {
                Charlie.G.indicatorString.append(scores[i]).append(",");
            }
            Charlie.G.indicatorString.append(":").append(scores[18]).append("][").append(best).append("]} ");
        }
        // TODO: this runs updateInfos twice and uses a lot of bytecode: is it worth it?
        switch (scores[18]) {
            case 0 -> {
                turn(Charlie.G.ALL_DIRECTIONS[scores[best + 9]]);
                return move(Charlie.G.ALL_DIRECTIONS[best]);
            }
            case 1 -> {
                boolean ret = move(Charlie.G.ALL_DIRECTIONS[best]);
                turn(Charlie.G.ALL_DIRECTIONS[scores[best + 9]]);
                return ret;
            }
        }
        System.err.println("Invalid turn instruction!");
        return false;
    }

    public static boolean move(Direction dir) throws GameActionException {
        if (!Charlie.G.rc.canMove(dir) && allowDigging) {
            MapLocation dirtRemoveLoc = Charlie.G.rc.adjacentLocation(dir);
            if (Charlie.G.rc.canRemoveDirt(dirtRemoveLoc)) {
                Charlie.G.rc.removeDirt(dirtRemoveLoc);
            } else {
                return false;
            }
        }
        if (Charlie.G.rc.canMove(dir) && dir != Direction.CENTER) {
            Charlie.G.rc.move(dir);
            lastMoveDir = dir;
            Charlie.G.updateInfos();
            lastVisitedLocs.append(Charlie.G.me.toString());
            switch (lastVisitedLocs.length() % 8) {
                case 6 -> lastVisitedLocs.append("  ");
                case 7 -> lastVisitedLocs.append(" ");
            }
            return true;
        }
        return false;
    }

    public static boolean turn(Direction dir) throws GameActionException {
        if (Charlie.G.rc.canTurn(dir)) {
            Charlie.G.rc.turn(dir);
            if (dir != Charlie.G.facing) {
                G.updateInfos();
            }
            lastLookingDirs.append(dir.ordinal());
            return true;
        }
        return false;
    }
}
