package stresstest_rush;

import battlecode.common.Direction;
import battlecode.common.GameConstants;
import battlecode.common.MapInfo;
import battlecode.common.MapLocation;

public class $Motion extends $Global {
    public static final int TOWARDS = 0;
    public static final int AWAY = 1;
    public static final int AROUND = 2;
    public static final int NONE = 0;
    public static final int CLOCKWISE = 1;
    public static final int COUNTER_CLOCKWISE = -1;
    public static Direction lastDir = Direction.CENTER;
    public static Direction optimalDir = Direction.CENTER;
    public static int rotation = NONE;
    public static int circleDirection = CLOCKWISE;
    public static Direction lastRandomDir = Direction.CENTER;
    public static Direction randomDir; // null
    public static MapLocation lastRandomSpread;
    public static MapLocation exploreLocation;
    public static int turnSinceLastExploreLocation = 0;
    public static int lastMove = -1;
    public static int movementCooldown = 0;
    public static MapLocation previousLocation;
    public static int consecutiveTurnsStuck = 0;
    public static int spreadingCounter = 0;
    private static boolean hasSetInitialExploreDir = false;

    public static MapLocation getHSym (MapLocation loc) { return new MapLocation (mapWidth - loc.x - 1, loc.y); }
    public static MapLocation getVSym (MapLocation loc) { return new MapLocation (loc.x, mapHeight - loc.y - 1); }
    public static MapLocation getRSym (MapLocation loc) { return new MapLocation (mapWidth - loc.x - 1, mapHeight - loc.y - 1); }

    public static boolean handleStuck() throws Exception {
        if (spreadingCounter > 0) {
            spreadRandomly();
            spreadingCounter--;
            if (spreadingCounter == 0) {
                forceGenerateExplore();
            }
            previousLocation = me;
            return true; // Turn consumed
        }

        if (me.distanceSquaredTo(previousLocation) <= 1) {
            consecutiveTurnsStuck++;
        } else {
            consecutiveTurnsStuck = 0;
        }

        if (consecutiveTurnsStuck >= 10 * (1 + rc.getRawCheese() / 100)) {
            spreadingCounter = 2;
            spreadRandomly();
            spreadingCounter--;
            consecutiveTurnsStuck = 0;
            previousLocation = me;
            return true;
        }

        previousLocation = me;
        return false; // Turn not consumed
    }

    public static void explore() throws Exception {
        for (MapInfo mapInfo : nearbyMapInfos) {
            if (mapInfo.getCheeseAmount() > 0) {
                if (rc.canPickUpCheese(mapInfo.getMapLocation())) {
                    rc.pickUpCheese(mapInfo.getMapLocation());
                    break; 
                }
            }
        }
        
        if (handleStuck()) {
            return;
        }
        if (exploreLocation == null) {
            forceGenerateExplore();
        }

        boolean isNearEdge = me.x < 3 || me.x >= mapWidth - 3 || me.y < 3 || me.y >= mapHeight - 3;
        if (isNearEdge && !rc.onTheMap(exploreLocation)) {
            forceGenerateExplore();
        }

        if (getChebyshevDistance(me, exploreLocation) <= 3) {
            forceGenerateExplore();
        }

        bugnavTowards(exploreLocation);
//        rc.setIndicatorLine(me, me.add(randomDir), 0, 255, 0);
//        rc.setIndicatorDot(me.add(randomDir), 0, 255, 0);
        if (turnSinceLastExploreLocation > (mapHeight + mapWidth) / 2) {
            forceGenerateExplore();
        }
    }

    public static Direction forceGenerateExplore() throws Exception {
        if (!hasSetInitialExploreDir) {
            MapLocation kingLocation = RatSoldier.getKingLocation();
            if (kingLocation != null && !me.equals(kingLocation)) {
                randomDir = kingLocation.directionTo(me);
            } else {
                randomDir = DIRECTIONS[Random.rand() % DIRECTIONS.length];
            }
            hasSetInitialExploreDir = true;
        } else {
            int rng = Random.rand();
            if (lastRandomDir == Direction.CENTER) {
                randomDir = DIRECTIONS[Random.rand() % DIRECTIONS.length];
            } else if (rng % 5 == 0) {
                randomDir = lastRandomDir.rotateLeft();
            } else if (rng % 5 == 1) {
                randomDir = lastRandomDir.rotateRight();
            } else if (rng % 5 == 2) {
                randomDir = lastRandomDir.rotateLeft().rotateLeft();
            } else if (rng % 5 == 3) {
                randomDir = lastRandomDir.rotateRight().rotateRight();
            } else {
                randomDir = me.directionTo(new MapLocation(mapWidth / 2, mapHeight / 2));
            }
        }

        turnSinceLastExploreLocation = 0;
        exploreLocation = translateByStepsCount(me, randomDir, Random.rand() % (mapHeight + mapWidth) / 2);
        lastRandomDir = randomDir;

        return randomDir;
    }

    public static int getManhattanDistance(MapLocation a, MapLocation b) {
        return Math.abs(a.x - b.x) + Math.abs(a.y - b.y);
    }

    public static int getChebyshevDistance(MapLocation a, MapLocation b) {
        return Math.max(Math.abs(a.x - b.x), Math.abs(a.y - b.y));
    }

    public static MapLocation getClosest(MapLocation[] a) throws Exception {
        return getClosest(a, rc.getLocation());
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
        return getFarthest(a, rc.getLocation());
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
    public static void moveRandomly() throws Exception {
        moveRandomly(defaultMicro);
    }

    public static void moveRandomly(Micro m) throws Exception {
        if (rc.isMovementReady()) {
            boolean stuck = true;
            for (int i = 8; --i >= 0;) {
                if (rc.canMove(DIRECTIONS[i])) {
                    stuck = false;
                }
            }
            if (stuck) {
                return;
            }
            // move in a random direction but minimize making useless moves back to where
            // you came from
            Direction direction = DIRECTIONS[Random.rand() & 7];
            if (direction == lastRandomDir.opposite() && rc.canMove(direction.opposite())) {
                direction = direction.opposite();
            }
            if (microMove(m.micro(direction, me.add(direction)))) {
                lastRandomDir = direction;
            }
        }
    }

    public static void spreadRandomly() throws Exception {
        spreadRandomly(defaultMicro);
    }

    public static void spreadRandomly(Micro m) throws Exception {
        boolean stuck = true;
        for (int i = DIRECTIONS.length; --i >= 0;) {
            if (rc.canMove(DIRECTIONS[i])) {
                stuck = false;
            }
        }
        if (stuck) {
            return;
        }
        if (rc.isMovementReady()) {
            MapLocation target = me;
            for (int i = allyRobots.length; --i >= 0;) {
                // ignore towers
                if (!allyRobots[i].type.isRobotType())
                    target = target.subtract(me.directionTo(allyRobots[i].getLocation()));
            }
            for (int i = 8; --i >= 0;) {
                if (!rc.canMove(DIRECTIONS[i])) {
                    target = target.subtract(DIRECTIONS[i]);
                }
            }
            if (target.equals(me)) {
                // just keep moving in the same direction as before if there's no robots nearby
                if (round % 3 == 0 || lastRandomSpread == null) {
                    moveRandomly(); // occasionally move randomly to avoid getting stuck
                } else if (Random.rand() % 20 == 0) {
                    // don't get stuck in corners
                    lastRandomSpread = me.add(DIRECTIONS[Random.rand() & 7]);
                    moveRandomly();
                } else {
                    // Direction direction = bug2Helper(me, lastRandomSpread, TOWARDS, 0, 0);
                    Direction direction = me.directionTo(target);
                    if (microMove(m.micro(direction, target))) {
                        lastRandomSpread = lastRandomSpread.add(direction);
                        lastRandomDir = direction;
                    } else {
                        moveRandomly();
                    }
                }
                lastDir = Direction.CENTER;
                optimalDir = Direction.CENTER;
            } else {
                if (lastDir == me.directionTo(target)) {
                    lastDir = Direction.CENTER;
                }
                Direction direction = bug2Helper(me, target, TOWARDS, 0, 0);
                if (microMove(m.micro(direction, target))) {
                    lastRandomSpread = target;
                    lastRandomDir = direction;
                }
            }
        }
    }

    // cow nav
    public static StringBuilder lastVisitedLocations = new StringBuilder();

    // bugnav helpers
    public static MapLocation bugnavTarget;
    public static int bugnavMode = -1;

    public static int minDistanceToTarget;
    public static int maxDistanceFromTarget;
    public static int minCircleDistance;
    public static int maxCircleDistance;
    public static boolean obstacleOnRight;
    public static MapLocation currentObstacle;
    public static StringBuilder visitedList = new StringBuilder();

    public static Direction bug2Helper(MapLocation me, MapLocation target, int mode, int minCircleDistance1,
                                       int maxCircleDistance1) throws Exception {
        boolean stuck = true;
        for (int i = 8; --i >= 0;) {
            if (rc.canMove(DIRECTIONS[i])) {
                stuck = false;
                break;
            }
        }

        if (stuck) {
            return Direction.CENTER;
        }

        if (bugnavTarget == null || !bugnavTarget.equals(target) || bugnavMode != mode) {
            reset();
        }
        bugnavTarget = target;
        bugnavMode = mode;
        minCircleDistance = minCircleDistance1;
        maxCircleDistance = maxCircleDistance1;

        int distanceToTarget = getChebyshevDistance(me, target);
        switch (bugnavMode) {
            case TOWARDS:
                if (distanceToTarget < minDistanceToTarget) {
                    reset();
                    minDistanceToTarget = distanceToTarget;
                }
                break;
            case AWAY:
                if (distanceToTarget > maxDistanceFromTarget) {
                    reset();
                    maxDistanceFromTarget = distanceToTarget;
                }
                break;
            case AROUND:
                // kind of approximation
                // probably wont circle around something with very large radius?
                int dist = me.distanceSquaredTo(bugnavTarget);
                if (dist < minCircleDistance) {
                    if (distanceToTarget > maxDistanceFromTarget) {
                        reset();
                        maxDistanceFromTarget = distanceToTarget;
                    }
                } else if (dist > maxCircleDistance) {
                    if (distanceToTarget < minDistanceToTarget) {
                        reset();
                        minDistanceToTarget = distanceToTarget;
                    }
                }
                break;
        }

        if (currentObstacle != null && rc.canSenseLocation(currentObstacle)
                && rc.sensePassability(currentObstacle) && !rc.canSenseRobotAtLocation(currentObstacle)) {
            reset();
        }

        if (visitedList.indexOf("" + getState()) != -1) {
            reset();
        }
        visitedList.append(getState());

        Direction targetDirection = getTargetDirection();

        if (currentObstacle == null) {
            if (canMove(targetDirection)) {
                return targetDirection;
            }

            setInitialDirection(targetDirection);
        }

        return followWall(true);
    }

    public static void reset() {
        minDistanceToTarget = Integer.MAX_VALUE;
        maxDistanceFromTarget = 0;
        obstacleOnRight = true;
        currentObstacle = null;
        visitedList = new StringBuilder();
    }

    public static Direction getTargetDirection() throws Exception {
        if (me.equals(bugnavTarget)) {
            if (bugnavMode == AROUND) {
                return Direction.EAST;
            } else {
                return Direction.CENTER;
            }
        }
        Direction direction = me.directionTo(bugnavTarget);
        switch (bugnavMode) {
            case AWAY:
                direction = direction.opposite();
                break;
            case AROUND:
                int dist = me.distanceSquaredTo(bugnavTarget);
                if (dist < minCircleDistance) {
                    direction = direction.opposite();
                } else if (dist <= maxCircleDistance) {
                    direction = direction.rotateLeft().rotateLeft();
                    if (circleDirection == COUNTER_CLOCKWISE) {
                        direction = direction.opposite();
                    }

                    if (!canMove(direction)) {
                        direction = direction.opposite();
                        circleDirection *= -1;
                    }
                }
                break;
        }
        return direction;
    }

    public static void setInitialDirection(Direction forward) throws Exception {
        Direction left = forward.rotateLeft();
        for (int i = 8; --i >= 0;) {
            MapLocation location = rc.adjacentLocation(left);
            if (rc.onTheMap(location) && rc.canSenseLocation(location) && rc.sensePassability(location) && !rc.canSenseRobotAtLocation(location)) {
                break;
            }

            left = left.rotateLeft();
        }

        Direction right = forward.rotateRight();
        for (int i = 8; --i >= 0;) {
            MapLocation location = rc.adjacentLocation(right);
            if (rc.onTheMap(location) && rc.canSenseLocation(location) && rc.sensePassability(location) && !rc.canSenseRobotAtLocation(location)) {
                break;
            }

            right = right.rotateRight();
        }

        // TODO: add paint weightings

        MapLocation leftLocation = rc.adjacentLocation(left);
        MapLocation rightLocation = rc.adjacentLocation(right);

        int leftDistance = getChebyshevDistance(leftLocation, bugnavTarget);
        int rightDistance = getChebyshevDistance(rightLocation, bugnavTarget);

        if (leftDistance == rightDistance) {
            obstacleOnRight = (Random.rand() % 2) == 0;
        } else obstacleOnRight = leftDistance < rightDistance;

        if (obstacleOnRight) {
            currentObstacle = rc.adjacentLocation(left.rotateRight());
        } else {
            currentObstacle = rc.adjacentLocation(right.rotateLeft());
        }
    }

    public static Direction followWall(boolean canRotate) throws Exception {
        Direction direction = rc.getLocation().directionTo(currentObstacle);

        for (int i = 8; --i >= 0;) {
            direction = obstacleOnRight ? direction.rotateLeft() : direction.rotateRight();
            if (canMove(direction)) {
                return direction;
            }

            MapLocation location = rc.adjacentLocation(direction);
            if (canRotate && !rc.onTheMap(location)) {
                obstacleOnRight = !obstacleOnRight;
                return followWall(false);
            }

            if (rc.onTheMap(location)
                    && rc.canSenseLocation(location) && (!rc.sensePassability(location) || rc.canSenseRobotAtLocation(location))) {
                currentObstacle = location;
            }
        }
        return Direction.CENTER;
    }

    public static char getState() {
        Direction direction = me.directionTo(currentObstacle != null ? currentObstacle : bugnavTarget);
        int rotation = obstacleOnRight ? 1 : 0;

        return (char) ((((me.x << 6) | me.y) << 4) | (direction.ordinal() << 1) |
                rotation);
    }

    public static int[] simulateMovement(MapLocation me, MapLocation dest) throws Exception {
        MapLocation clockwiseLoc = rc.getLocation();
        Direction clockwiseLastDir = lastDir;
        int clockwiseStuck = 0;
        MapLocation counterClockwiseLoc = rc.getLocation();
        Direction counterClockwiseLastDir = lastDir;
        int counterClockwiseStuck = 0;
        search: for (int t = 0; t < 10; t++) {
            // search: for (int t = 0; t < 2; t++) {
            if (clockwiseLoc.equals(dest)) {
                break;
            }
            if (counterClockwiseLoc.equals(dest)) {
                break;
            }
            Direction clockwiseDir = clockwiseLoc.directionTo(dest);
            {
                for (int i = 9; --i >= 0;) {
                    MapLocation loc = clockwiseLoc.add(clockwiseDir);
                    if (rc.onTheMap(loc)) {
                        if (!rc.canSenseLocation(loc)) {
                            break search;
                        }
                        if (clockwiseDir != clockwiseLastDir.opposite() && rc.senseMapInfo(loc).isPassable()
                                && rc.senseRobotAtLocation(loc) == null) {
                            clockwiseLastDir = clockwiseDir;
                            break;
                        }
                    }
                    clockwiseDir = clockwiseDir.rotateRight();
                    if (i == 7) {
                        clockwiseStuck = 1;
                        break search;
                    }
                }
            }
            Direction counterClockwiseDir = counterClockwiseLoc.directionTo(dest);
            {
                for (int i = 9; --i >= 0;) {
                    MapLocation loc = counterClockwiseLoc.add(counterClockwiseDir);
                    if (rc.onTheMap(loc)) {
                        if (!rc.canSenseLocation(loc)) {
                            break search;
                        }
                        if (counterClockwiseDir != counterClockwiseLastDir.opposite()
                                && rc.senseMapInfo(loc).isPassable() && rc.senseRobotAtLocation(loc) == null) {
                            counterClockwiseLastDir = counterClockwiseDir;
                            break;
                        }
                    }
                    counterClockwiseDir = counterClockwiseDir.rotateLeft();
                    if (i == 7) {
                        counterClockwiseStuck = 1;
                        break search;
                    }
                }
            }
            clockwiseLoc = clockwiseLoc.add(clockwiseDir);
            counterClockwiseLoc = counterClockwiseLoc.add(counterClockwiseDir);
        }

        int clockwiseDist = clockwiseLoc.distanceSquaredTo(dest);
        int counterClockwiseDist = counterClockwiseLoc.distanceSquaredTo(dest);

        return new int[] { clockwiseDist, clockwiseStuck, counterClockwiseDist, counterClockwiseStuck };
    }

    public static Direction bug2Helper(MapLocation me, MapLocation me2, MapLocation dest, int mode,
                                       int minRadiusSquared, int maxRadiusSquared) throws Exception {
        Direction direction = me.directionTo(dest);
        if (me.equals(dest)) {
            if (mode == AROUND) {
                direction = Direction.EAST;
            } else {
                return Direction.CENTER;
            }
        }
        if (mode == AWAY) {
            direction = direction.opposite();
        } else if (mode == AROUND) {
            if (me.distanceSquaredTo(dest) < minRadiusSquared) {
                direction = direction.opposite();
            } else if (me.distanceSquaredTo(dest) <= maxRadiusSquared) {
                direction = direction.rotateLeft().rotateLeft();
                if (circleDirection == COUNTER_CLOCKWISE) {
                    direction = direction.opposite();
                }
            }
            lastDir = Direction.CENTER;
        }

        boolean stuck = true;
        for (int i = 4; --i >= 0;) {
            String m = me + " " + i + " ";
            if (visitedList.indexOf(m) == -1) {
                visitedList.append(m);
                stuck = false;
                break;
            }
        }
        if (stuck) {
            moveRandomly();
            visitedList = new StringBuilder();
            return Direction.CENTER;
        }

        // indicatorString.append("DIR=" + direction + " ");
        if (optimalDir != Direction.CENTER && mode != AROUND) {
            if (canMove(optimalDir) && lastDir != optimalDir.opposite()) {
                optimalDir = Direction.CENTER;
                rotation = NONE;
                visitedList = new StringBuilder();
            } else {
                direction = optimalDir;
            }
        }
        // indicatorString.append("OPTIMAL=" + optimalDir + " ");

        // indicatorString.append("CIRCLE: " + circleDirection + " ");
        // indicatorString.append("DIR: " + direction + " ");
        // indicatorString.append("OFF: " + rc.onTheMap(me.add(direction)) + " ");

        if (lastDir != direction.opposite()) {
            if (canMove(direction)) {
                // if (!lastBlocked) {
                // rotation = NONE;
                // }
                // lastBlocked = false;
                // boolean touchingTheWallBefore = false;
                // for (int i = DIRECTIONS.length; --i>=0;) {
                // MapLocation translatedMapLocation = me.add(d);
                // if (rc.onTheMap(translatedMapLocation)) {
                // if (!rc.senseMapInfo(translatedMapLocation).isPassable()) {
                // touchingTheWallBefore = true;
                // break;
                // }
                // }
                // }
                // if (touchingTheWallBefore) {
                // rotation = NONE;
                // }
                return direction;
            }
        } else if (canMove(direction)) {
            Direction dir;
            if (rotation == CLOCKWISE) {
                dir = direction.rotateRight();
            } else {
                dir = direction.rotateLeft();
            }
            if (!rc.onTheMap(me.add(dir))) {
                // boolean touchingTheWallBefore = false;
                // for (int i = DIRECTIONS.length; --i>=0;) {
                // MapLocation translatedMapLocation = me.add(d);
                // if (rc.onTheMap(translatedMapLocation)) {
                // if (!rc.senseMapInfo(translatedMapLocation).isPassable()) {
                // touchingTheWallBefore = true;
                // break;
                // }
                // }
                // }
                // if (touchingTheWallBefore) {
                // rotation = NONE;
                // }
                rotation *= -1;
                return direction;
            }
        }
        if (!rc.onTheMap(me.add(direction))) {
            if (mode == AROUND) {
                circleDirection *= -1;
                direction = direction.opposite();
                // indicatorString.append("FLIPPED ");
            } else {
                direction = me.directionTo(dest);
            }
            if (canMove(direction)) {
                return direction;
            }
        }

        if (optimalDir == Direction.CENTER) {
            optimalDir = direction;
        }

        // indicatorString.append("ROTATION=" + rotation + " ");
        if (rotation == NONE) {
            // if (rng.nextInt(2) == 0) {
            // rotation = CLOCKWISE;
            // } else {
            // rotation = COUNTER_CLOCKWISE;
            // }
            int[] simulated = simulateMovement(me, dest);

            int clockwiseDist = simulated[0];
            int counterClockwiseDist = simulated[2];
            boolean clockwiseStuck = simulated[1] == 1;
            boolean counterClockwiseStuck = simulated[3] == 1;

            // indicatorString.append("DIST=" + clockwiseDist + " " +
            // counterClockwiseDist
            // + " ");
            int tempMode = mode;
            if (mode == AROUND) {
                if (clockwiseDist < minRadiusSquared) {
                    if (counterClockwiseDist < minRadiusSquared) {
                        tempMode = AWAY;
                    } else {
                        tempMode = AWAY;
                    }
                } else {
                    if (counterClockwiseDist < minRadiusSquared) {
                        tempMode = AWAY;
                    } else {
                        tempMode = TOWARDS;
                    }
                }
            }
            if (clockwiseStuck) {
                rotation = COUNTER_CLOCKWISE;
            } else if (counterClockwiseStuck) {
                rotation = CLOCKWISE;
            } else if (tempMode == TOWARDS) {
                if (clockwiseDist < counterClockwiseDist) {
                    rotation = CLOCKWISE;
                } else {
                    rotation = COUNTER_CLOCKWISE;
                }
            } else if (tempMode == AWAY) {
                if (clockwiseDist < counterClockwiseDist) {
                    rotation = COUNTER_CLOCKWISE;
                } else {
                    rotation = CLOCKWISE;
                }
            }
        }

        boolean flip = false;
        for (int i = 8; --i >= 0;) {
            if (rotation == CLOCKWISE) {
                direction = direction.rotateRight();
            } else {
                direction = direction.rotateLeft();
            }
            if (!rc.onTheMap(me.add(direction))) {
                flip = true;
            }
            // if (rc.onTheMap(me.add(direction)) &&
            // rc.senseMapInfo(me.add(direction)).isPassable() && lastDir !=
            // direction.opposite()) {
            // if (canMove(direction)) {
            // return direction;
            // }
            // return Direction.CENTER;
            // }
            if (canMove(direction) && lastDir != direction.opposite()) {
                if (flip) {
                    rotation *= -1;
                }
                if (canMove(direction)) {
                    return direction;
                }
                return Direction.CENTER;
            }
        }
        if (flip) {
            rotation *= -1;
        }
        if (canMove(lastDir.opposite())) {
            return lastDir.opposite();
        }
        return Direction.CENTER;
    }

    // static int total = 0;
    static int turns = 0;

    // IMPORTANT: bugnav takes around 1100 bytecode

    public static void bugnavTowards(MapLocation dest) throws Exception {
        // int a = Clock.getBytecodeNum();
        bugnavTowards(dest, defaultMicro);
        // total += Clock.getBytecodeNum() - a;
        turns++;
        // indicatorString.append("BUG-BT" + (total / turns) + " ");
        // indicatorString.append("BUG-BT" + (Clock.getBytecodeNum() - a) + " ");
    }

    public static void bugnavTowards(MapLocation dest, Micro m) throws Exception {
        if (rc.isMovementReady()) {
            Direction d = bug2Helper(rc.getLocation(), dest, TOWARDS, 0, 0);
            // Direction d = bug2Helper(dest, TOWARDS, 0, 0);
            // what is purpose of this v
            if (d == Direction.CENTER) {
                d = rc.getLocation().directionTo(dest);
            }
            microMove(m.micro(d, dest));
        }
    }

    public static void bugnavAway(MapLocation dest) throws Exception {
        bugnavAway(dest, defaultMicro);
    }

    public static void bugnavAway(MapLocation dest, Micro m) throws Exception {
        if (rc.isMovementReady()) {
            Direction d = bug2Helper(me, dest, AWAY, 0, 0);
            if (d == Direction.CENTER) {
                d = rc.getLocation().directionTo(dest);
            }
            microMove(m.micro(d, dest));
        }
    }

    public static void bugnavAround(MapLocation dest, int minRadiusSquared, int maxRadiusSquared) throws Exception {
        bugnavAround(dest, minRadiusSquared, maxRadiusSquared, defaultMicro);
    }

    public static void bugnavAround(MapLocation dest, int minRadiusSquared, int maxRadiusSquared, Micro m)
            throws Exception {
        if (rc.isMovementReady()) {
            Direction d = bug2Helper(rc.getLocation(), dest, AROUND, minRadiusSquared, maxRadiusSquared);
            // Direction d = bug2Helper(dest, AROUND, minRadiusSquared, maxRadiusSquared);
            if (d == Direction.CENTER) {
                d = rc.getLocation().directionTo(dest);
            }
            microMove(m.micro(d, dest));
        }
    }

    /**
     * Default movement micro - avoid clusters of bots, especially on non-allied
     * paint
     */
    public static Micro defaultMicro = (Direction d, MapLocation dest) -> {
        int[] scores = new int[9];
        MapLocation nxt = me.add(d);
        scores[dirOrd(d)] += 20;
        if (d != Direction.CENTER) {
            scores[dirOrd(d.rotateLeft())] += 15;
            scores[dirOrd(d.rotateRight())] += 15;
        }
        for (Direction dir : DIRECTIONS) {
            if (canMoveSoft(d)) {
                scores[dirOrd(d)] += 5;
            }
            if (!rc.onTheMap(nxt)) {
                scores[dirOrd(d)] -= 100;
            }
            scores[dirOrd(d)] += 10 * (getChebyshevDistance(me, dest) - getChebyshevDistance(me.add(d), dest));
        }
        return scores;
    };

    public static boolean microMove(int[] scores) throws Exception {
        int best = 0;
        int numBest = 1;
        for (int i = scores.length; --i >= 1;) {
            if (scores[i] > scores[best]) {
                best = i;
                numBest = 1;
            } else if (scores[i] == best && Random.rand() % ++numBest == 0) {
                best = i;
            }
        }
        // if (scores[best] > 0) {
        return move(ALL_DIRECTIONS[best]);
        // }
        // return false;
    }

    // false if it didn't move
    public static boolean move(Direction dir) throws Exception {
        if (rc.canTurn(dir)) {
            rc.turn(dir);
        }
        if (rc.canSenseLocation(me.add(dir)) && rc.senseMapInfo(me.add(dir)).isDirt() && rc.canRemoveDirt(me.add(dir))) {
            rc.removeDirt(me.add(dir));
        }
        if (rc.canMove(dir)) {
            if (rc.canMove(dir)) {
                rc.move(dir);
            }
            movementCooldown += GameConstants.TURNING_COOLDOWN; // supposed to be moving cooldown?
            lastDir = dir;
            lastMove = rc.getRoundNum();
            RobotPlayer.updateMove();
            return true;
        }
        return false;
    }

    public static boolean canMove(Direction dir) throws Exception {
        if (rc.canMove(dir)) {
            return true;
        }
        if (rc.canSenseLocation(me.add(dir)) && rc.senseMapInfo(me.add(dir)).isDirt()) {
            return true;
        }
//        if (rc.canSenseRobotAtLocation(me.add(dir)) && Random.rand() % 10 == 0) {
//            return true;
//        }
        return false;
    }

    public static boolean canMoveSoft(Direction dir) throws Exception {
        if (rc.canMove(dir)) {
            return true;
        }
        if (rc.canSenseLocation(me.add(dir)) && rc.senseMapInfo(me.add(dir)).isDirt()) {
            return true;
        }
        if (rc.canSenseRobotAtLocation(me.add(dir)) && Random.rand() % 10 == 0) {
            return true;
        }
        return false;
    }

}
