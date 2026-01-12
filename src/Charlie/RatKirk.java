package Charlie;

import battlecode.common.*;

public class RatKirk {
    public static final boolean ENABLE_INDICATORS = false;

    /**
     * State machine of rat king. Documentation here!!!
     */
    private enum Mode {
        /**
         * Default state. Active when no cats or enemy rats are detected.<br>
         * - Spawns Baby Rats up to a limit (12 before round 200, 8 after)<br>
         * - Builds a 3-tile wide dirt wall if a cat was sighted in the last 50 rounds
         */
        EXPLORE(0, 255, 0, "EXPL"), // lime
        /**
         * Active when any cat is visible. - Moves one step directly away from the nearest cat.<br>
         * - Places a Cat Trap (or Dirt if trap fails) 2 tiles towards the cat <br>
         * - Returns to EXPLORE after 3 turns with no cats visible
         */
        DEFEND_CAT(255, 0, 0, "D_CAT"), // red
        /**
         * Active when enemy robots are visible, but no cats are.<br>
         * - Moves one step directly away from the nearest enemy robot<br>
         * - If outnumbered, spawns a Baby Rat<br>
         * - Otherwise, places a Rat Trap near the enemy<br>
         * - Returns to EXPLORE when no enemies are visible
         */
        DEFEND_RAT(255, 0, 255, "D_RAT"), // magenta
        /**
         * Moves the Rat King to a new location. (This mode is not currently used by the state machine).
         */
        REPOSITION(0, 0, 255, "REPO"); // blue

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

    // pre
    private static int nextMineToWriteIndex = 0;
    private static int initialTrapsBuilt = 0;
    // defense stuff
    private static boolean isFleeing = false;
    private static int turnsWithoutCat = 0;
    private static Direction lastCatDirection = null;
    private static int lastCatSightingTurn = 0;
    private static boolean hasSeenCat = false;
    // explore
    private static int mineCenterMovementStartRound = 0;
    // spawning (always)
    private static Direction spawnDirection = Direction.NORTH;

    public static void run() throws GameActionException {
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

    private static void runPre() throws GameActionException {
        tryPickupCheese();
        // will fix this later to actually fit all kings
        // TODO: see Comms.java
        if (G.roundSpawned == 1) {
            int encodedLocation = Comms.packLocation8(G.me);
            G.rc.writeSharedArray(Comms.ArrayLocation.KING_LOCATION_START, encodedLocation);
        }
        if (!G.cats.isEmpty()) {
            hasSeenCat = true;
        }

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
                int mineData = message >>> 3;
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
            }
        }

        if (!G.cheeseMines.isEmpty()) {
            if (nextMineToWriteIndex >= G.cheeseMines.size()) {
                nextMineToWriteIndex = 0; // Wrap around
            }
            MapLocation mineLocation = G.cheeseMines.get(nextMineToWriteIndex);
            G.rc.writeSharedArray(Comms.ArrayLocation.MINE_BROADCAST_X, mineLocation.x + 1); // +1 to show that it's there
            G.rc.writeSharedArray(Comms.ArrayLocation.MINE_BROADCAST_Y, mineLocation.y);
            nextMineToWriteIndex++;
        } else {
            G.rc.writeSharedArray(Comms.ArrayLocation.MINE_BROADCAST_X, 0);
        }

        // Create lots of kings and spawn rats if possible after round 1900
        if (G.round == 1900) {
            G.rc.setTimelineMarker("King Spam", 255, 255, 0);
            // first try to place near king within vision radius so it won't be obstructed
            // oh no the bytecode
            // MapLocation adjLoc = createKingLocationCodegen();
        }
        if (G.round >= 1900) {
            G.indicatorString.append("KING_SPAM ");
        }
        // testing thing
        int a = Clock.getBytecodeNum();
        MapLocation test = createKingLocationCodegen();
        G.indicatorString.append(test).append(" ");
        G.setIndicatorDotSafe(test, 255, 180, 0);
        G.indicatorString.append("GEN=").append(Clock.getBytecodeNum() - a).append(" ");
    }

    // state machine mode change

    private static void checkExplore() throws GameActionException {
        if (G.cats.length > 0) {
            mode = Mode.DEFEND_CAT;
            isFleeing = true;
        } else if (!G.opponentRobots.isEmpty()) {
            mode = Mode.DEFEND_RAT;
        }
    }

    private static void checkDefendCat() throws GameActionException {
        if (G.cats.length == 0) {
            turnsWithoutCat++;
            if (turnsWithoutCat >= 3) {
                isFleeing = false;
                mode = Mode.EXPLORE;
            }
        } else {
            hasSeenCat = true;
            turnsWithoutCat = 0;
            lastCatSightingTurn = G.rc.getRoundNum();
            lastCatDirection = G.me.directionTo(G.cats.get(0).getLocation());
        }
    }

    private static void checkDefendRat() throws GameActionException {
        if (G.opponentRobots.isEmpty()) { // If no opponent robots are visible
            mode = Mode.EXPLORE;
        }
    }

    private static void checkReposition() throws GameActionException {}

    // state machine execution

    private static void runExplore() throws GameActionException {
        if (!hasSeenCat && G.rc.getRoundNum() > 100) { // Check if we should even consider this logic
            if (G.cheeseMines.isEmpty()) {
                Motion.bugnavTowards(G.mapCenter);
                return; // Don't do other explore logic
            } else if (G.cheeseMines.size() > 1) {
                java.util.ArrayList<MapLocation> mines = new java.util.ArrayList<>();
                for (int i = 0; i < G.cheeseMines.size(); i++) {
                    mines.add(G.cheeseMines.get(i));
                }

                int avgX = 0;
                int avgY = 0;
                for (MapLocation mine : mines) {
                    avgX += mine.x;
                    avgY += mine.y;
                }
                MapLocation center = new MapLocation(avgX / mines.size(), avgY / mines.size());

                MapLocation farthestMine = null;
                int maxDist = -1;
                for (MapLocation mine : mines) {
                    int dist = mine.distanceSquaredTo(center);
                    if (dist > maxDist) {
                        maxDist = dist;
                        farthestMine = mine;
                    }
                }
                mines.remove(farthestMine);

                if (!mines.isEmpty()) {
                    avgX = 0;
                    avgY = 0;
                    for (MapLocation mine : mines) {
                        avgX += mine.x;
                        avgY += mine.y;
                    }
                    MapLocation targetCenter = new MapLocation(avgX / mines.size(), avgY / mines.size());

                    int targetDist = (G.mapHeight + G.mapWidth) / 4;
                    if (mineCenterMovementStartRound > 0 && G.round - mineCenterMovementStartRound > 50) {
                        targetDist /= 2;
                    }

                    if (G.me.distanceSquaredTo(targetCenter) > targetDist * targetDist) {
                        if (mineCenterMovementStartRound == 0) {
                            mineCenterMovementStartRound = G.round;
                        }
                        Motion.bugnavTowards(targetCenter);

                        // Normal operation: spawn rats
                        int targetSoldierCount;
                        if (G.rc.getRoundNum() < 200 || G.rc.getRawCheese() > 500) {
                            targetSoldierCount = 16;
                        } else if (G.rc.getRawCheese() > 2000) {
                            targetSoldierCount = 20;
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
                        return; // Don't do other explore logic
                    }
                }
            }
        }

        // Post-Fleeing Wall Building from Alfa
        if (!isFleeing) {
            // Not fleeing anymore, or never was.
            // At home base
            if (lastCatDirection != null && G.rc.getRoundNum() - lastCatSightingTurn <= 50) {
                // Build a dirt wall
                Direction wallDir = lastCatDirection.rotateLeft().rotateLeft(); // Perpendicular
                MapLocation centerWall = G.me.add(lastCatDirection).add(lastCatDirection); // 2 units away

                MapLocation[] wallLocs = {
                        centerWall.add(wallDir.opposite()), centerWall, centerWall.add(wallDir)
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
        } else if (G.rc.getRawCheese() > 2000) {
            targetSoldierCount = 20;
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
        if (!isFleeing && G.rc.getRoundNum() < 50) {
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

    private static void runDefendCat() throws GameActionException {
        if (G.cats.length > 0) {
            MapLocation catLocation = G.cats.get(0).getLocation();
            Direction dirAway = catLocation.directionTo(G.me);

            if (Motion.move(dirAway) || Motion.move(dirAway.rotateRight()) || Motion.move(dirAway.rotateLeft()))
                ;

            if (G.rc.isActionReady()) {
                // New logic for placing trap
                MapLocation bestTrapLoc = null;
                int minScore = Integer.MAX_VALUE;

                // King's body
                MapLocation[] kingBody = new MapLocation[9];
                int k = 0;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        kingBody[k++] = new MapLocation(G.me.x + dx, G.me.y + dy);
                    }
                }

                // Cat's body
                MapLocation[] catBody = new MapLocation[4];
                catBody[0] = catLocation;
                catBody[1] = new MapLocation(catLocation.x + 1, catLocation.y);
                catBody[2] = new MapLocation(catLocation.x, catLocation.y + 1);
                catBody[3] = new MapLocation(catLocation.x + 1, catLocation.y + 1);

                // Ring of tiles around the king (radius 2)
                for (Direction dir : G.DIRECTIONS) {
                    MapLocation ringLoc = G.me.add(dir).add(dir);

                    if (G.rc.canPlaceCatTrap(ringLoc) || G.rc.canPlaceDirt(ringLoc)) {
                        int score = 0;

                        // Min distance to king's body
                        int minKingDist = Integer.MAX_VALUE;
                        for (MapLocation kingTile : kingBody) {
                            minKingDist = Math.min(minKingDist, ringLoc.distanceSquaredTo(kingTile));
                        }
                        score += minKingDist;

                        // Min distance to cat's body
                        int minCatDist = Integer.MAX_VALUE;
                        for (MapLocation catTile : catBody) {
                            minCatDist = Math.min(minCatDist, ringLoc.distanceSquaredTo(catTile));
                        }
                        score += minCatDist;

                        if (score < minScore) {
                            minScore = score;
                            bestTrapLoc = ringLoc;
                        }
                    }
                }

                if (bestTrapLoc != null) {
                    if (G.rc.canPlaceCatTrap(bestTrapLoc)) {
                        G.rc.placeCatTrap(bestTrapLoc);
                    } else if (G.rc.canPlaceDirt(bestTrapLoc)) {
                        G.rc.placeDirt(bestTrapLoc);
                    }
                }
            }
        }
    }

    private static void runDefendRat() throws GameActionException {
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

            if (closestOpponent != null && G.rc.canAttack(closestOpponent.getLocation()) && G.allyRobots.size() >= G.opponentRobots.size() - 2) {
                G.rc.attack(closestOpponent.getLocation());
            }

            if (closestOpponent != null) {
                // Move away from the opponent
                MapLocation opponentLocation = closestOpponent.getLocation();

                Motion.move(opponentLocation.directionTo(G.me));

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

    private static void runReposition() throws GameActionException {}

    // post

    private static void runPost() throws GameActionException {
        // running explore again because king doesn't spawn bots when fleeing
        // TODO: this is weird and spawning should be separate
        runExplore();
        // Set mode indicators AFTER moving
        tryPickupCheese();
        if (ENABLE_INDICATORS) {
            G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);

            // Mine Indicators from Alfa
            for (int i = 0; i < G.cheeseMines.size(); i++) {
                MapLocation mine = G.cheeseMines.get(i);
                G.setIndicatorDotSafe(mine, 0, 255, 0);
            }
        }
    }

    // pre stuff

    private static void tryPickupCheese() throws GameActionException {
        for (MapInfo mapInfo : G.visibleMapInfos) {
            if (mapInfo.getCheeseAmount() > 0) {
                if (G.rc.canPickUpCheese(mapInfo.getMapLocation())) {
                    G.rc.pickUpCheese(mapInfo.getMapLocation());
                }
            }
        }
    }

    private static MapLocation createKingLocationCodegen() {
        ZLocationSet locs = new ZLocationSet();
        locs.add(1, 6);
        locs.add(2, 6);
        locs.add(3, 6);
        locs.add(4, 6);
        locs.add(5, 6);
        locs.add(6, 1);
        locs.add(6, 2);
        locs.add(6, 3);
        locs.add(6, 4);
        locs.add(6, 5);
        locs.add(1, 0);
        locs.add(2, 0);
        locs.add(3, 0);
        locs.add(4, 0);
        locs.add(5, 0);
        locs.add(0, 1);
        locs.add(0, 2);
        locs.add(0, 3);
        locs.add(0, 4);
        locs.add(0, 5);
        int w = G.mapWidth, m = G.me.y * w + G.me.x;
        if (((!G.rc.onTheMap(G.me.translate(-3, -4)) || G.mapData[m + -4 * w + -3].isWall()) && locs.remove(1, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, -4)) || G.mapData[m + -4 * w + -2].isWall()) && locs.remove(1, 0) && locs.remove(2, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, -4)) || G.mapData[m + -4 * w + -1].isWall()) && locs.remove(1, 0) && locs.remove(2, 0) && locs.remove(3, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, -4)) || G.mapData[m + -4 * w].isWall()) && locs.remove(2, 0) && locs.remove(3, 0) && locs.remove(4, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, -4)) || G.mapData[m + -4 * w + 1].isWall()) && locs.remove(3, 0) && locs.remove(4, 0) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -4)) || G.mapData[m + -4 * w + 2].isWall()) && locs.remove(4, 0) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, -4)) || G.mapData[m + -4 * w + 3].isWall()) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, -3)) || G.mapData[m + -3 * w + -3].isWall()) && locs.remove(1, 0) && locs.remove(0, 1) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, -3)) || G.mapData[m + -3 * w + -2].isWall()) && locs.remove(1, 0) && locs.remove(2, 0) && locs.remove(0, 1) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, -3)) || G.mapData[m + -3 * w + -1].isWall()) && locs.remove(1, 0) && locs.remove(2, 0) && locs.remove(3, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, -3)) || G.mapData[m + -3 * w].isWall()) && locs.remove(2, 0) && locs.remove(3, 0) && locs.remove(4, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, -3)) || G.mapData[m + -3 * w + 1].isWall()) && locs.remove(3, 0) && locs.remove(4, 0) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -3)) || G.mapData[m + -3 * w + 2].isWall()) && locs.remove(6, 1) && locs.remove(4, 0) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, -3)) || G.mapData[m + -3 * w + 3].isWall()) && locs.remove(6, 1) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, -2)) || G.mapData[m + -2 * w + -3].isWall()) && locs.remove(1, 0) && locs.remove(0, 1) && locs.remove(0, 2) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, -2)) || G.mapData[m + -2 * w + -2].isWall()) && locs.remove(1, 0) && locs.remove(2, 0) && locs.remove(0, 1) && locs.remove(0, 2) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, -2)) || G.mapData[m + -2 * w + -1].isWall()) && locs.remove(1, 0) && locs.remove(2, 0) && locs.remove(3, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, -2)) || G.mapData[m + -2 * w].isWall()) && locs.remove(2, 0) && locs.remove(3, 0) && locs.remove(4, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, -2)) || G.mapData[m + -2 * w + 1].isWall()) && locs.remove(3, 0) && locs.remove(4, 0) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -2)) || G.mapData[m + -2 * w + 2].isWall()) && locs.remove(6, 1) && locs.remove(6, 2) && locs.remove(4, 0) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, -2)) || G.mapData[m + -2 * w + 3].isWall()) && locs.remove(6, 1) && locs.remove(6, 2) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 2)) || G.mapData[m + 2 * w + -3].isWall()) && locs.remove(1, 6) && locs.remove(0, 4) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 2)) || G.mapData[m + 2 * w + -2].isWall()) && locs.remove(1, 6) && locs.remove(2, 6) && locs.remove(0, 4) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, 2)) || G.mapData[m + 2 * w + -1].isWall()) && locs.remove(1, 6) && locs.remove(2, 6) && locs.remove(3, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, 2)) || G.mapData[m + 2 * w].isWall()) && locs.remove(2, 6) && locs.remove(3, 6) && locs.remove(4, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, 2)) || G.mapData[m + 2 * w + 1].isWall()) && locs.remove(3, 6) && locs.remove(4, 6) && locs.remove(5, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 2)) || G.mapData[m + 2 * w + 2].isWall()) && locs.remove(4, 6) && locs.remove(5, 6) && locs.remove(6, 4) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 2)) || G.mapData[m + 2 * w + 3].isWall()) && locs.remove(5, 6) && locs.remove(6, 4) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 3)) || G.mapData[m + 3 * w + -3].isWall()) && locs.remove(1, 6) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 3)) || G.mapData[m + 3 * w + -2].isWall()) && locs.remove(1, 6) && locs.remove(2, 6) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, 3)) || G.mapData[m + 3 * w + -1].isWall()) && locs.remove(1, 6) && locs.remove(2, 6) && locs.remove(3, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, 3)) || G.mapData[m + 3 * w].isWall()) && locs.remove(2, 6) && locs.remove(3, 6) && locs.remove(4, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, 3)) || G.mapData[m + 3 * w + 1].isWall()) && locs.remove(3, 6) && locs.remove(4, 6) && locs.remove(5, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 3)) || G.mapData[m + 3 * w + 2].isWall()) && locs.remove(4, 6) && locs.remove(5, 6) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 3)) || G.mapData[m + 3 * w + 3].isWall()) && locs.remove(5, 6) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 4)) || G.mapData[m + 4 * w + -3].isWall()) && locs.remove(1, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 4)) || G.mapData[m + 4 * w + -2].isWall()) && locs.remove(1, 6) && locs.remove(2, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, 4)) || G.mapData[m + 4 * w + -1].isWall()) && locs.remove(1, 6) && locs.remove(2, 6) && locs.remove(3, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, 4)) || G.mapData[m + 4 * w].isWall()) && locs.remove(2, 6) && locs.remove(3, 6) && locs.remove(4, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, 4)) || G.mapData[m + 4 * w + 1].isWall()) && locs.remove(3, 6) && locs.remove(4, 6) && locs.remove(5, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 4)) || G.mapData[m + 4 * w + 2].isWall()) && locs.remove(4, 6) && locs.remove(5, 6) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 4)) || G.mapData[m + 4 * w + 3].isWall()) && locs.remove(5, 6) && false) || ((!G.rc.onTheMap(G.me.translate(-4, -3)) || G.mapData[m + -3 * w + -4].isWall()) && locs.remove(0, 1) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, -3)) || G.mapData[m + -3 * w + -3].isWall()) && locs.remove(1, 0) && locs.remove(0, 1) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, -3)) || G.mapData[m + -3 * w + -2].isWall()) && locs.remove(1, 0) && locs.remove(2, 0) && locs.remove(0, 1) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, -2)) || G.mapData[m + -2 * w + -4].isWall()) && locs.remove(0, 1) && locs.remove(0, 2) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, -2)) || G.mapData[m + -2 * w + -3].isWall()) && locs.remove(1, 0) && locs.remove(0, 1) && locs.remove(0, 2) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, -2)) || G.mapData[m + -2 * w + -2].isWall()) && locs.remove(1, 0) && locs.remove(2, 0) && locs.remove(0, 1) && locs.remove(0, 2) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, -1)) || G.mapData[m + -1 * w + -4].isWall()) && locs.remove(0, 1) && locs.remove(0, 2) && locs.remove(0, 3) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, -1)) || G.mapData[m + -1 * w + -3].isWall()) && locs.remove(0, 1) && locs.remove(0, 2) && locs.remove(0, 3) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, -1)) || G.mapData[m + -1 * w + -2].isWall()) && locs.remove(0, 1) && locs.remove(0, 2) && locs.remove(0, 3) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, 0)) || G.mapData[m + -4].isWall()) && locs.remove(0, 2) && locs.remove(0, 3) && locs.remove(0, 4) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 0)) || G.mapData[m + -3].isWall()) && locs.remove(0, 2) && locs.remove(0, 3) && locs.remove(0, 4) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 0)) || G.mapData[m + -2].isWall()) && locs.remove(0, 2) && locs.remove(0, 3) && locs.remove(0, 4) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, 1)) || G.mapData[m + 1 * w + -4].isWall()) && locs.remove(0, 3) && locs.remove(0, 4) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 1)) || G.mapData[m + 1 * w + -3].isWall()) && locs.remove(0, 3) && locs.remove(0, 4) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 1)) || G.mapData[m + 1 * w + -2].isWall()) && locs.remove(0, 3) && locs.remove(0, 4) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, 2)) || G.mapData[m + 2 * w + -4].isWall()) && locs.remove(0, 4) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 2)) || G.mapData[m + 2 * w + -3].isWall()) && locs.remove(1, 6) && locs.remove(0, 4) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 2)) || G.mapData[m + 2 * w + -2].isWall()) && locs.remove(1, 6) && locs.remove(2, 6) && locs.remove(0, 4) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, 3)) || G.mapData[m + 3 * w + -4].isWall()) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 3)) || G.mapData[m + 3 * w + -3].isWall()) && locs.remove(1, 6) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 3)) || G.mapData[m + 3 * w + -2].isWall()) && locs.remove(1, 6) && locs.remove(2, 6) && locs.remove(0, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -3)) || G.mapData[m + -3 * w + 2].isWall()) && locs.remove(6, 1) && locs.remove(4, 0) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, -3)) || G.mapData[m + -3 * w + 3].isWall()) && locs.remove(6, 1) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, -3)) || G.mapData[m + -3 * w + 4].isWall()) && locs.remove(6, 1) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -2)) || G.mapData[m + -2 * w + 2].isWall()) && locs.remove(6, 1) && locs.remove(6, 2) && locs.remove(4, 0) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, -2)) || G.mapData[m + -2 * w + 3].isWall()) && locs.remove(6, 1) && locs.remove(6, 2) && locs.remove(5, 0) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, -2)) || G.mapData[m + -2 * w + 4].isWall()) && locs.remove(6, 1) && locs.remove(6, 2) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -1)) || G.mapData[m + -1 * w + 2].isWall()) && locs.remove(6, 1) && locs.remove(6, 2) && locs.remove(6, 3) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, -1)) || G.mapData[m + -1 * w + 3].isWall()) && locs.remove(6, 1) && locs.remove(6, 2) && locs.remove(6, 3) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, -1)) || G.mapData[m + -1 * w + 4].isWall()) && locs.remove(6, 1) && locs.remove(6, 2) && locs.remove(6, 3) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 0)) || G.mapData[m + 2].isWall()) && locs.remove(6, 2) && locs.remove(6, 3) && locs.remove(6, 4) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 0)) || G.mapData[m + 3].isWall()) && locs.remove(6, 2) && locs.remove(6, 3) && locs.remove(6, 4) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, 0)) || G.mapData[m + 4].isWall()) && locs.remove(6, 2) && locs.remove(6, 3) && locs.remove(6, 4) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 1)) || G.mapData[m + 1 * w + 2].isWall()) && locs.remove(6, 3) && locs.remove(6, 4) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 1)) || G.mapData[m + 1 * w + 3].isWall()) && locs.remove(6, 3) && locs.remove(6, 4) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, 1)) || G.mapData[m + 1 * w + 4].isWall()) && locs.remove(6, 3) && locs.remove(6, 4) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 2)) || G.mapData[m + 2 * w + 2].isWall()) && locs.remove(4, 6) && locs.remove(5, 6) && locs.remove(6, 4) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 2)) || G.mapData[m + 2 * w + 3].isWall()) && locs.remove(5, 6) && locs.remove(6, 4) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, 2)) || G.mapData[m + 2 * w + 4].isWall()) && locs.remove(6, 4) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 3)) || G.mapData[m + 3 * w + 2].isWall()) && locs.remove(4, 6) && locs.remove(5, 6) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 3)) || G.mapData[m + 3 * w + 3].isWall()) && locs.remove(5, 6) && locs.remove(6, 5) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, 3)) || G.mapData[m + 3 * w + 4].isWall()) && locs.remove(6, 5)))
            ; // remove the last && false to stop "dead code" warnings
        if (locs.isEmpty())
            return null;
        return (locs.get(ZRandom.randInt(locs.size())).translate(G.me.x - 3, G.me.y - 3));
    }

    // spawning explore rats

    private static boolean canSpawn(Direction dir) {
        return G.rc.canBuildRat(G.me.add(dir).add(dir));
    }

    private static void spawn(Direction dir) throws GameActionException {
        // no Motion.turn because no mapData update needed
        if (G.rc.canTurn()) {
            G.rc.turn(dir);
            G.facing = dir;
        }
        G.rc.buildRat(G.me.add(dir).add(dir));
    }
}
