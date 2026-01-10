package Bravo;

import battlecode.common.*;

public class RatKing {
    public static final boolean ENABLE_INDICATORS = true;

    /**
     * State machine of rat king. Documentation here!!!
     */
    private enum Mode {
        /**
         * Default state. Active when no cats or enemy rats are detected.
         * - Spawns Baby Rats up to a limit (12 before round 200, 8 after).
         * - Builds a 3-tile wide dirt wall if a cat was sighted in the last 50 rounds.
         */
        EXPLORE(0, 255, 0, "EXPL"),
        /**
         * Active when any cat is visible.
         * - Moves one step directly away from the nearest cat.
         * - Places a Cat Trap (or Dirt if trap fails) 2 tiles towards the cat.
         * - Returns to EXPLORE after 3 turns with no cats visible.
         */
        DEFEND_CAT(255, 0, 0, "DCAT"),
        /**
         * Active when enemy robots are visible, but no cats are.
         * - Moves one step directly away from the nearest enemy robot.
         * - If outnumbered, spawns a Baby Rat.
         * - Otherwise, places a Rat Trap near the enemy.
         * - Returns to EXPLORE when no enemies are visible.
         */
        DEFEND_RAT(255, 0, 255, "DRAT"),
        /**
         * Moves the Rat King to a new location.
         * (This mode is not currently used by the state machine).
         */
        REPOSITION(0, 0, 255, "REPO");

        public final int r, g, b;
        public final String shortname;

        Mode(int r, int g, int b, String shortname) {
            this.r = r;
            this.g = g;
            this.b = b;
            this.shortname = shortname;
        }
    }

    private static Mode mode = Mode.EXPLORE;
    private static boolean isFleeing = false;
    private static MapLocation originalLocation = null;
    private static int turnsWithoutCat = 0;
    private static Direction lastCatDirection = null;
    private static int lastCatSightingTurn = 0;
    private static int initialTrapsBuilt = 0;
    private static int nextMineToWriteIndex = 0;
    private static Direction spawnDirection = Direction.NORTH;

    public static void run() throws Exception {
        runPre();
        G.indicatorString.append("CHK_").append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE -> checkExplore();
            case DEFEND_CAT -> checkDefendCat();
            case DEFEND_RAT -> checkDefendRat();
            case REPOSITION -> checkReposition();
        }
        G.indicatorString.append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE -> runExplore();
            case DEFEND_CAT -> runDefendCat();
            case DEFEND_RAT -> runDefendRat();
            case REPOSITION -> runReposition();
        }
        runPost();
    }

    // pre

    private static void runPre() throws Exception {
        int encodedLocation = Comms.packLocation8(G.me);
        G.rc.writeSharedArray(0, encodedLocation);
//        tryInitialExplore();

        // Initial Trap Building from Alfa
        if (initialTrapsBuilt < 8 && G.rc.getRoundNum() < 50 && G.rc.getRoundNum() % 2 == 1 && G.rc.getRoundNum() > 5) {
            if (G.rc.isActionReady()) {
                for (Direction dir : G.DIRECTIONS) {
                    MapLocation trapLoc = G.me.add(dir).add(dir);
                    if (G.rc.canPlaceCatTrap(trapLoc)) {
                        G.rc.placeCatTrap(trapLoc);
                        initialTrapsBuilt++;
                        break;
                    }
                }
            }
        }

        // Squeak Handling from Alfa
        Message[] squeaks = G.rc.readSqueaks(-1);
        for (Message squeak : squeaks) {
            int message = squeak.getBytes();
            int squeakType = message & 0b111;
            if (squeakType == Comms.MessageType.MINE) { // Cheese mine squeak
                long locationData = message >>> 3;
                while (locationData > 0) {
                    int mineData = (int) (locationData % G.mapArea);
                    MapLocation mineLocation = Comms.unpackLocation12(mineData);

                    boolean knownMine = false;
                    for (int i = 0; i < G.cheeseMines.size(); i++) {
                        if (G.cheeseMines.get(i).equals(mineLocation)) {
                            knownMine = true;
                            break;
                        }
                    }
                    if (!knownMine) {
                        G.cheeseMines.add(mineLocation);
                    }

                    locationData /= G.mapArea;
                }
            }
        }

        if (!G.cheeseMines.isEmpty()) {
            if (nextMineToWriteIndex >= G.cheeseMines.size()) {
                nextMineToWriteIndex = 0; // Wrap around
            }
            MapLocation mineLocation = G.cheeseMines.get(nextMineToWriteIndex);
            int encodedMineLocation = Comms.packLocation8(mineLocation);
            G.rc.writeSharedArray(1, encodedMineLocation + 1); // Add 1 to avoid 0
            nextMineToWriteIndex++;
        }
    }

    // state machine mode change

    private static void checkExplore() throws Exception {
        if (G.cats.length > 0) {
            mode = Mode.DEFEND_CAT;
            isFleeing = true;
            if (originalLocation == null) {
                originalLocation = G.me;
            }
        } else if (!G.opponentRobots.isEmpty()) {
            mode = Mode.DEFEND_RAT;
        }
    }

    private static void checkDefendCat() throws Exception {
        if (G.cats.length == 0) {
            turnsWithoutCat++;
            if (turnsWithoutCat >= 3) {
                isFleeing = false;
                mode = Mode.EXPLORE;
            }
        } else {
            turnsWithoutCat = 0;
            lastCatSightingTurn = G.rc.getRoundNum();
            lastCatDirection = G.me.directionTo(G.cats.get(0).getLocation());
        }
    }

    private static void checkDefendRat() throws Exception {
        if (G.opponentRobots.isEmpty()) { // If no opponent robots are visible
            mode = Mode.EXPLORE;
        }
    }

    private static void checkReposition() throws Exception {}

    // state machine execution

    private static void runExplore() throws Exception {
        // Post-Fleeing Wall Building from Alfa
        if (!isFleeing) {
            // Not fleeing anymore, or never was.
            // At home base
            if (lastCatDirection != null && G.rc.getRoundNum() - lastCatSightingTurn <= 50) {
                // Build a dirt wall
                Direction wallDir = lastCatDirection.rotateLeft().rotateLeft(); // Perpendicular
                MapLocation centerWall = G.me.add(lastCatDirection).add(lastCatDirection); // 2 units away

                MapLocation[] wallLocs = {
                        centerWall.add(wallDir.opposite()),
                        centerWall,
                        centerWall.add(wallDir)
                };

                for (MapLocation loc : wallLocs) {
                    if (G.rc.canPlaceDirt(loc)) {
                        G.rc.placeDirt(loc);
                        break;
                    }
                }
            }
        }

        // Normal operation: spawn rats
        int targetSoldierCount;
        if (G.rc.getRoundNum() < 200 || G.rc.getRawCheese() > 500) {
            targetSoldierCount = 16;
        } else {
            targetSoldierCount = 16;
        }

        if (G.getNumSoldiers() < targetSoldierCount) {
            if (G.rc.isActionReady()) {
                if (G.rc.getRoundNum() <= 20) {
                    // Early game spawning: use rotating spawnDirection
                    if (canSpawn(spawnDirection)) {
                        spawn(spawnDirection);
                        spawnDirection = spawnDirection.rotateRight().rotateRight().rotateRight();
                    }
                } else {
                    // Late game spawning: use 16-tile search logic
                    java.util.ArrayList<MapLocation> spawnRing = new java.util.ArrayList<>();
                    for (int x = -2; x <= 2; x++) {
                        for (int y = -2; y <= 2; y++) {
                            if (Math.max(Math.abs(x), Math.abs(y)) == 2) {
                                spawnRing.add(new MapLocation(G.me.x + x, G.me.y + y));
                            }
                        }
                    }

                    MapLocation bestLoc = null;
                    int bestDist = 9999;
                    Direction dirToCenter = G.me.directionTo(G.mapCenter);

                    for (MapLocation loc : spawnRing) {
                        if (G.rc.canBuildRat(loc)) {
                            Direction dirToLoc = G.me.directionTo(loc);
                            int dist = Math.abs(dirToLoc.ordinal() - dirToCenter.ordinal());
                            dist = Math.min(dist, 8 - dist); // angular distance
                            if (dist < bestDist) {
                                bestDist = dist;
                                bestLoc = loc;
                            }
                        }
                    }

                    if (bestLoc != null) {
                        G.rc.buildRat(bestLoc);
                    }
                }
            }
        }
        
        // Move away from the center of the map
        if (!isFleeing) {
            Direction awayFromCenter = G.mapCenter.directionTo(G.me);
            MapLocation target = G.me.translate(awayFromCenter.dx * 100, awayFromCenter.dy * 100);

            // Check for dirt in the way
            MapLocation nextLoc = G.me.add(awayFromCenter);
            if (G.rc.canSenseLocation(nextLoc)) {
                MapInfo info = G.getMapData(nextLoc);
                if (info != null && info.isDirt()) {
                    if (G.rc.isActionReady() && G.rc.canRemoveDirt(nextLoc)) {
                        G.rc.removeDirt(nextLoc);
                    }
                }
            }

            if (G.rc.isMovementReady()) {
                Motion.bugnavTowards(target);
            }
        }
    }

    private static void runDefendCat() throws Exception {
        if (G.cats.length > 0) {
            MapLocation catLocation = G.cats.get(0).getLocation();
            Direction dirAway = catLocation.directionTo(G.me);

            if (G.rc.isMovementReady()) {
                if (G.rc.canMove(dirAway)) {
                    G.rc.move(dirAway);
                }
            }

            if (G.rc.isActionReady()) {
                Direction dirToCat = G.me.directionTo(catLocation);
                MapLocation trapLoc = G.me.add(dirToCat).add(dirToCat);
                if (G.rc.canPlaceCatTrap(trapLoc)) {
                    G.rc.placeCatTrap(trapLoc);
                } else if (G.rc.canPlaceDirt(trapLoc)) {
                    G.rc.placeDirt(trapLoc);
                }
            }
        }
    }

    private static void runDefendRat() throws Exception {
        if (!G.opponentRobots.isEmpty()) {
            // Find the closest opponent robot
            RobotInfo closestOpponent = null;
            int closestDistSq = Integer.MAX_VALUE;
            for (int i = 0; i < G.opponentRobots.size(); i++) {
                RobotInfo robot = G.opponentRobots.get(i);
                int distSq = G.me.distanceSquaredTo(robot.getLocation());
                if (distSq < closestDistSq) {
                    closestDistSq = distSq;
                    closestOpponent = robot;
                }
            }

            if (G.rc.canAttack(closestOpponent.getLocation())) {
                G.rc.attack(closestOpponent.getLocation());
            }

            if (closestOpponent != null) {
                // Move away from the opponent
                MapLocation opponentLocation = closestOpponent.getLocation();
                Direction dirAway = opponentLocation.directionTo(G.me);
                if (G.rc.isMovementReady()) {
                    if (G.rc.canMove(dirAway)) {
                        G.rc.move(dirAway);
                    }
                }

                if (G.rc.isActionReady()) {
                    int allyBabyRatsCount = 0;
                    for (int i = 0; i < G.allyRobots.size(); i++) {
                        if (G.allyRobots.get(i).getType() == UnitType.BABY_RAT) {
                            allyBabyRatsCount++;
                        }
                    }

                    // If outnumbered, spawn more rats (BABY_RATs)
                    if (allyBabyRatsCount < G.opponentRobots.size() / 2) { // Comparing ally BABY_RATs to all opponent robots
                        for (Direction dir : G.DIRECTIONS) {
                            MapLocation spawnLoc = G.me.add(dir).add(dir);
                            if (G.rc.canBuildRat(spawnLoc)) {
                                G.rc.buildRat(spawnLoc);
                                return; // Action taken
                            }
                        }
                    }

                    // Place rat traps near the opponent robot
                    for (Direction dir : G.DIRECTIONS) {
                        MapLocation trapLoc = opponentLocation.add(dir);
                        if (G.rc.canPlaceRatTrap(trapLoc)) {
                            G.rc.placeRatTrap(trapLoc);
                            return; // Action taken
                        }
                    }
                }
            }
        }
    }

    private static void runReposition() throws Exception {}

    // post

    private static void runPost() throws Exception {
        // Set mode indicators AFTER moving
        runExplore();
        if (G.ENABLE_INDICATORS)
            G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);

        // Mine Indicators from Alfa
        for (int i = 0; i < G.cheeseMines.size(); i++) {
            MapLocation mine = G.cheeseMines.get(i);
            // Center dot (greenest)
            G.rc.setIndicatorDot(mine, 0, 255, 0);

            // Surrounding dots (paler green)
            for (Direction dir : G.DIRECTIONS) { // DIRECTIONS is the 8 cardinal/intercardinal directions
                G.rc.setIndicatorDot(mine.add(dir), 152, 251, 152);
            }
        }
    }

    // spawning explore rats

    private static int initialRatsSpawned = 0;
    private static boolean[] hasExploredDirection = new boolean[G.DIRECTIONS.length];
    private static boolean[] isDirectionSafe = new boolean[G.DIRECTIONS.length];

    private static void tryInitialExplore() throws Exception {
        if (initialRatsSpawned < 4) {
            Direction dir = G.CARDINAL_DIRECTIONS[initialRatsSpawned];
            if (canSpawn(dir)) {
                if (!isDirectionBlocked(dir, 5)) {
                    spawn(dir);
                    hasExploredDirection[dir.ordinal()] = true;
                } else {
                    Direction longestDiagonal = findLongestUnexploredDiagonal();
                    if (longestDiagonal != null && canSpawn(longestDiagonal)) {
                        spawn(longestDiagonal);
                        hasExploredDirection[longestDiagonal.ordinal()] = true;
                    }
                }
            }
            initialRatsSpawned++;

            G.indicatorString.append("DirExp=[");
            for (int i = 0; i < G.DIRECTIONS.length; i++) {
                G.indicatorString.append(hasExploredDirection[i] ? "1" : "0");
            }
            G.indicatorString.append("] DirSafe=[");
            for (int i = 0; i < G.DIRECTIONS.length; i++) {
                G.indicatorString.append(isDirectionSafe[i] ? "1" : "0");
            }
            G.indicatorString.append("] ");
        }
    }

    private static boolean isDirectionBlocked(Direction dir, int distance) throws Exception {
        for (int i = 1; i <= distance; i++) {
            MapLocation targetLocation = new MapLocation(G.me.x + dir.dx * i, G.me.y + dir.dy * i);
            if (!G.rc.canSenseLocation(targetLocation) || G.rc.senseMapInfo(targetLocation).isWall()) {
                return true;
            }
        }
        return false;
    }

    private static Direction findLongestUnexploredDiagonal() throws Exception {
        Direction bestDir = Direction.CENTER;
        int maxDist = -1;

        int mapWidth = G.rc.getMapWidth();
        int mapHeight = G.rc.getMapHeight();

        for (Direction dir : G.DIAGONAL_DIRECTIONS) {
            // Ensure the direction is one that can be ordered and is not CENTER
            if (dir.ordinal() < G.DIRECTIONS.length && !hasExploredDirection[dir.ordinal()]) {
                int dist = switch (dir) {
                    case NORTHEAST -> Math.min(mapWidth - 1 - G.me.x, mapHeight - 1 - G.me.y);
                    case SOUTHEAST -> Math.min(mapWidth - 1 - G.me.x, G.me.y);
                    case SOUTHWEST -> Math.min(G.me.x, G.me.y);
                    case NORTHWEST -> Math.min(G.me.x, mapHeight - 1 - G.me.y);
                    default -> 0;
                };

                if (dist > maxDist) {
                    maxDist = dist;
                    bestDir = dir;
                }
            }
        }
        return bestDir;
    }

    private static boolean canSpawn(Direction dir) {
        return G.rc.canBuildRat(G.me.add(dir).add(dir));
    }

    private static void spawn(Direction dir) throws Exception {
        if (G.rc.canTurn()) {
            G.rc.turn(dir);
        }
        G.rc.buildRat(G.me.add(dir).add(dir));
    }
}
