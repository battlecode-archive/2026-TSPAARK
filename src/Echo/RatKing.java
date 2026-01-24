package Echo;

import battlecode.common.*;

public class RatKing {
    public static final boolean ENABLE_INDICATORS = true;

    /**
     * State machine of rat king. Documentation here!!!
     */
    private enum Mode {
        /**
         * Initial state. Move perpendicularly from the symmetry point to the center of the map to try and
         * sidestep any rush bots (most rush diagonally first). Will also try to avoid moving close to
         * horizontal/vertical bots.
         */
        SIDESTEP_RUSH(200, 0, 0, "STEP"), // dark red
        /**
         * Default state. Active when no cats or enemy rats are detected.<br>
         * - Spawns Baby Rats up to a limit (decided based on round number and economy)<br>
         * - Builds a 3-tile wide dirt wall if a cat was sighted in the last 50 rounds
         */
        EXPLORE(200, 0, 255, "EXPL"), // purple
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
        DEFEND_RAT(255, 0, 255, "D_RAT"); // magenta

        // NOTE: New king location indicators are orange (255, 180, 0) and (255, 100, 0)

        public final int r, g, b;
        public final String shortname;

        Mode(int r, int g, int b, String shortname) {
            this.r = r;
            this.g = g;
            this.b = b;
            this.shortname = shortname;
        }
    }

    private static Mode mode = Mode.SIDESTEP_RUSH;

    public static void run() throws GameActionException {
        runPre();
        G.indicatorString.append("PRE=").append(Clock.getBytecodeNum()).append(' ');
        G.indicatorString.append("CHK_").append(mode.shortname).append(' ');
        switch (mode) {
            case SIDESTEP_RUSH -> checkSidestepRush();
            case EXPLORE -> checkExplore();
            case DEFEND_CAT -> checkDefendCat();
            case DEFEND_RAT -> checkDefendRat();
        }
        G.indicatorString.append("CHK=").append(Clock.getBytecodeNum()).append(' ');
        G.indicatorString.append(mode.shortname).append(' ');
        switch (mode) {
            case SIDESTEP_RUSH -> runSidestepRush();
            case EXPLORE -> runExplore();
            case DEFEND_CAT -> runDefendCat();
            case DEFEND_RAT -> runDefendRat();
        }
        G.indicatorString.append("RUN=").append(Clock.getBytecodeNum()).append(' ');
        runPost();
        G.indicatorString.append("POST=").append(Clock.getBytecodeNum()).append(' ');
    }

    /* -------- COMMON -------- */

    private static int kingIndex = -1;
    private static int targetRatCount;
    private static int initialRatsSpawned = 0;
    private static boolean[] initialCardinalRatsSpawned = new boolean[4]; // N, E, S, W
    private static final MapLocation[] spawnLocations = new MapLocation[] {
            new MapLocation(-2, -2),
            new MapLocation(-1, -2),
            new MapLocation(0, -2),
            new MapLocation(1, -2),
            new MapLocation(2, -2),
            new MapLocation(-2, 2),
            new MapLocation(-1, 2),
            new MapLocation(0, 2),
            new MapLocation(1, 2),
            new MapLocation(2, 2),
            new MapLocation(-2, -1),
            new MapLocation(-2, 0),
            new MapLocation(-2, 1),
            new MapLocation(2, -1),
            new MapLocation(2, 0),
            new MapLocation(2, 1),
    };
    // set this for the king to broadcast OH SHIT IM DYING AAAAAA
    private static boolean isEndangered = false;

    private static void tryPickupCheese() throws GameActionException {
        MapLocation loc;
        for (int i = 8; --i >= 0;) {
            if (G.rc.canPickUpCheese(loc = G.me.add(G.DIRECTIONS[i]))) {
                G.rc.pickUpCheese(loc);
            }
        }
    }

    private static void trySpawnRats() throws GameActionException {
        // special rush rat spam
        MapLocation rotationalEnemySpawn = POI.getSymmetricalLocation(G.spawn, 2);
        // spam rats as much as possible until rush called off
        if (G.rc.isActionReady() && G.rc.getRoundNum() <= RatSoldierRush.RUSH_RATS_MAX && (RatSoldierRush.kingFound || G.getChebyshevDistance(G.spawn, rotationalEnemySpawn) < RatSoldierRush.RUSH_DIST_THRESHOLD / 3)) {
            MapLocation bestLoc = null, loc;
            int bestDist = 9999;
            for (int i = spawnLocations.length; --i >= 0;) {
                loc = spawnLocations[i].translate(G.me.x, G.me.y);
                if (G.rc.canBuildRat(loc)) {
                    int dist = loc.distanceSquaredTo(G.mapCenter);
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestLoc = loc;
                    }
                }
            }

            if (bestLoc != null) {
                G.rc.buildRat(bestLoc);
                return;
            }
        }

        // Spawn 4 cardinal rats at the beginning of a new king's life
        if (G.rc.isActionReady() && G.round < G.roundSpawned + 10 && initialRatsSpawned < 4) {
            for (int i = 0; i < 4; i++) {
                if (!initialCardinalRatsSpawned[i]) {
                    Direction spawnDir = G.CARDINAL_DIRECTIONS[i];
                    MapLocation spawnLoc = G.me.add(spawnDir).add(spawnDir);
                    if (G.rc.canBuildRat(spawnLoc)) {
                        G.rc.buildRat(spawnLoc);
                        initialCardinalRatsSpawned[i] = true;
                        initialRatsSpawned++;
                    }
                }
            }
        }

        // TODO: defensively spawn rats?

        // normal spawning
        if (G.rc.isActionReady() && G.getNumSoldiers() < targetRatCount) {
            MapLocation bestLoc = null, loc;
            int bestDist = 9999;
            for (int i = spawnLocations.length; --i >= 0;) {
                loc = spawnLocations[i].translate(G.me.x, G.me.y);
                if (G.rc.canBuildRat(loc)) {
                    int dist = loc.distanceSquaredTo(G.mapCenter);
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

        // passively remove dirt
        if (G.rc.isActionReady()) {
            MapLocation loc;
            for (int i = spawnLocations.length; --i >= 0;) {
                loc = spawnLocations[i].translate(G.me.x, G.me.y);
                if (G.rc.canRemoveDirt(loc)) {
                    G.rc.removeDirt(loc);
                    break;
                }
            }
        }
    }

    /* -------- PRE -------- */

    public static final int EMERGENCY_KING_HP_THRESH = 200;
    public static final int EMERGENCY_KING_CHEESE_MIN = 1000;
    // disintigrate the king if we're out of cheese for an extended period of time
    public static final int CRIT_CHEESE_TIME_DISINTEGRATE_THRESH = 10;
    // cheese thresholds for target rat spawn counts
    public static final int LOW_CHEESE_THRESH = 500;
    public static final int HIGH_CHEESE_THRESH = 1000;
    // number of extra rats per cheese above the high threshold
    public static final double HIGH_CHEESE_BONUS_RATIO = 4.0 / 500;
    // number of extra rats per extra king
    public static final int KING_BONUS_RATIO = 8;
    private static int mineWriteIndex = 0;
    private static int criticalCheeseTime = 0;
    private static boolean setEmergencyKing = false;
    // we sample 5 random mines and then pick the best one to put a king on
    private static MapLocation[] mineSamples = new MapLocation[5];
    private static ZArrayList<Double> sampledMineScores = new ZArrayList<>(5);

    private static void runPre() throws GameActionException {
        // stop new king creation

        isEndangered = false;
        if (G.round <= G.roundSpawned + 1) {
            G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION, 0);
            G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1, 0);
        }

        // allocating kings to array
        switch (G.round % 3) {
            case 0 -> {
                // kings allocate themselves
                kingIndex = -1;
                for (int i = -1; ++i < Comms.ArrayLocation.KING_LOCATION_LENGTH;) {
                    if (G.rc.readSharedArray(i + Comms.ArrayLocation.KING_LOCATION_START) == 0) {
                        kingIndex = i;
                        int n = Comms.packLocation8(G.me) | (isEndangered ? 0b100000000 : 0);
                        G.rc.writeSharedArray(i + Comms.ArrayLocation.KING_LOCATION_START, n);
                        break;
                    }
                }
            }
            // case 1 handled in updateTurn()
            case 2 -> {
                // king clears array
                for (int i = Comms.ArrayLocation.KING_LOCATION_LENGTH; --i >= 0;) {
                    G.rc.writeSharedArray(i + Comms.ArrayLocation.KING_LOCATION_START, 0);
                }
            }
        }

        // OH NO WE HAVE NO CHEESE
        if (kingIndex > 0 && G.rc.getGlobalCheese() == 0) {
            // cut our losses and obliterate kings
            if (criticalCheeseTime > CRIT_CHEESE_TIME_DISINTEGRATE_THRESH)
                G.rc.disintegrate();
            criticalCheeseTime++;
            G.indicatorString.append("CRIT_CHEESE ");
        } else {
            criticalCheeseTime = 0;
        }

//        // global cheese and king count is a good indicator of economy health
//        targetRatCount = 16;
//        if (G.rc.getRoundNum() < 50) {
//            // we want more rats early-game for initial explore push and map control/rush
//            targetRatCount = 20;
//        } else if (G.rc.getGlobalCheese() < LOW_CHEESE_THRESH) {
//            // low cheese (we also disintigrate kings if it gets REALLY low)
//            targetRatCount = 8;
//        } else if (G.rc.getGlobalCheese() > HIGH_CHEESE_THRESH) {
//            targetRatCount = 16 + (int) ((G.rc.getGlobalCheese() - HIGH_CHEESE_THRESH) * HIGH_CHEESE_BONUS_RATIO);
//            targetRatCount += Math.max(0, G.cheeseRate / 4); // don't want accidental negative rats
//        }
        targetRatCount = 12;
        if (G.rc.getRoundNum() < 50) {
            targetRatCount = 12;
        } else if (G.rc.getGlobalCheese() < 500) {
            targetRatCount = 8;
        } else if (G.rc.getGlobalCheese() < 1000) {
            targetRatCount = 12;
        } else {
            targetRatCount = 12 + (G.rc.getGlobalCheese() - 2000) / 1000 * 4;
            targetRatCount += 4 * POI.cheeseMines.size() / 4;
        }
        // king count is also good indicator of economy health
        targetRatCount += (Comms.kingCount - 1) * KING_BONUS_RATIO;

        // emergency new king
        if (!setEmergencyKing && Comms.kingCount == 1 && G.rc.getHealth() < EMERGENCY_KING_HP_THRESH && G.rc.getAllCheese() > EMERGENCY_KING_CHEESE_MIN && G.rc.readSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION) == 0) {
            G.indicatorString.append("EMERGENCY_KING ");
            setEmergencyKing = true;
            MapLocation newLoc = G.getClosest(POI.cheeseMines.getKeys());
            if (newLoc == null)
                newLoc = getNewKingLocation();
            if (newLoc == null) {
                // last ditch just put it on self and hope it works
                G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION, G.me.x); // coords shouldn't be 0 anyway
                G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1, G.me.y);
                if (ENABLE_INDICATORS) {
                    G.setIndicatorDotSafe(G.me, 255, 100, 0);
                }
            } else {
                G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION, newLoc.x);
                G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1, newLoc.y);
                if (ENABLE_INDICATORS) {
                    G.setIndicatorDotSafe(newLoc, 255, 100, 0);
                    G.setIndicatorLineSafe(G.me, newLoc, 255, 100, 0);
                }
            }
        }

        // TODO: create a new king on a mine if the calculated benefits are good
        // we can do this slowly, sampling 1 mine every round
        // if ()

        // rotating cheese
        if (!POI.cheeseMines.isEmpty() && kingIndex >= 0) {
            // 7th bit ensures >0
            mineWriteIndex %= POI.cheeseMines.size();
            MapLocation loc = POI.cheeseMines.get(mineWriteIndex++);
            int wrIndex = Comms.ArrayLocation.KING_MINE_BROADCAST_START + kingIndex * 2;
            G.rc.writeSharedArray(wrIndex, loc.x);
            G.rc.writeSharedArray(wrIndex + 1, loc.y);
        }

        // symmetry sync
        int currentSymmetrySync = G.rc.readSharedArray(Comms.ArrayLocation.SYMMETRY_FLAG);
        int newSymmetrySync = (POI.knownSymmetry + 1) << 3 | (POI.symmetry[0] ? 1 : 0) << 2 | (POI.symmetry[1] ? 1 : 0) << 1 | (POI.symmetry[0] ? 1 : 0);
        if (currentSymmetrySync != newSymmetrySync)
            G.rc.writeSharedArray(Comms.ArrayLocation.SYMMETRY_FLAG, newSymmetrySync);

        // opponent sync
        int row = G.round % 5;
        int r = row * 5;
        G.rc.writeSharedArray(Comms.ArrayLocation.KING_OPP_BROADCAST_START, row << 5 | Math.min(POI.opponentSectors[r++] / 4, 31));
        G.rc.writeSharedArray(Comms.ArrayLocation.KING_OPP_BROADCAST_START + 1, Math.min(POI.opponentSectors[r++] / 4, 31) << 5 | Math.min(POI.opponentSectors[r++] / 4, 31));
        G.rc.writeSharedArray(Comms.ArrayLocation.KING_OPP_BROADCAST_START + 2, Math.min(POI.opponentSectors[r++] / 4, 31) << 5 | Math.min(POI.opponentSectors[r++] / 4, 31));

        tryPickupCheese();
    }

    private static MapLocation getNewKingLocation() throws GameActionException {
        ZLocationSet locs = Codegen.getNewKingLocationCodegen();
        if (locs.isEmpty())
            return null;
        // non-codegen king exclusion (this is like 4k bytecode lmao)
        ZLocationSet filtered = locs;
        if (!G.allyKings.isEmpty()) {
            // expensive copy
            filtered = locs.clone();
            MapLocation check;
            for (int i = locs.size(); --i >= 0;) {
                check = locs.get(i);
                for (int j = G.allyKings.size(); --j >= 0;) {
                    if (G.getChebyshevDistance(check, G.allyKings.get(j).location.translate(-G.me.x + 3, -G.me.y + 3)) <= 2) {
                        filtered.remove(check);
                    }
                }
            }
        }
        if (filtered.isEmpty())
            return null;
        if (ENABLE_INDICATORS) {
            for (MapLocation l : filtered) {
                G.setIndicatorDotSafe(G.me.translate(l.x - 3, l.y - 3), 255, 180, 0);
            }
        }
        return (filtered.get(ZRandom.randInt(filtered.size())).translate(G.me.x - 3, G.me.y - 3));
    }

    /* -------- SIDESTEP RUSH -------- */

    public static final int SIDESTEP_RUSH_ROUNDS = 100;
    private static MapLocation sidestepRushLocation = null;

    private static void checkSidestepRush() throws GameActionException {
        if (sidestepRushLocation == null || G.me.distanceSquaredTo(sidestepRushLocation) <= 5) {
            // try to sidestep a potential rush by rotating around the center (or just moving away)
            MapLocation u = G.vecSub(G.spawn, G.mapCenter);
            // we effectively want to move perpendicular to the rush source ("sidestep")
            // but being near the edge of the map forces us to follow the edge of the map
            // typically following the short edge works but with more square maps you don't really know
            // most teams rush diagonally first but we also want to avoid horizontal/vertical rushes
            // so we really want to move in a diagonal direction that's close to perpendicular from the center
            // oftentimes this just picks directly away from the center if we're directly diagonal
            Direction best = Direction.CENTER;
            double lowestDot = 29873249.234;
            for (Direction d : G.DIAGONAL_DIRECTIONS) {
                // too close to the edge of the map to get very far
                if (G.rc.onTheMap(G.translateByStepsCount(G.me, d, 5))) {
                    MapLocation loc = G.translateByStepsCount(G.me, d, 10);
                    // discourage moving towards the center by adding dot of direction to us (negative dot if toward center)
                    double dot = G.normDot(u, G.vecSub(loc, G.mapCenter)) - G.normDot(u, G.vecSub(loc, G.me));
                    if (dot < lowestDot) {
                        best = d;
                        lowestDot = dot;
                    }
                }
            }
            if (best == Direction.CENTER) {
                // how've you done that??? 5 in any direction is off the map????????????
                System.err.println("WHAT??? 5 IN ANY DIRECTION IS OFF THE MAP??????????????????????????????");
                G.rc.setTimelineMarker("Sidestep location generation failed!", 255, 255, 0);
            } else {
                sidestepRushLocation = G.clampLocationToMap(G.translateByStepsCount(G.me, best, 20));
            }
        }
        if (G.round > SIDESTEP_RUSH_ROUNDS) {
            mode = Mode.EXPLORE;
        }
    }

    private static void runSidestepRush() throws GameActionException {
        Motion.bugnavTowards(sidestepRushLocation);
        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, sidestepRushLocation, mode.r, mode.b, mode.b);
        }
    }

    /* -------- EXPLORE -------- */

    private static ZRingBuffer<MapLocation> floodfillQueue = new ZRingBuffer<>(32);

    private static void checkExplore() throws GameActionException {
        if (G.cats.length > 0) {
            mode = Mode.DEFEND_CAT;
        } else if (!G.opponentRobots.isEmpty()) {
            mode = Mode.DEFEND_RAT;
        }
    }

    private static void runExplore() throws GameActionException {
        // move towards rats that can't reach the king to transfer cheese over walls

        // Find the rat with the most cheese
        RobotInfo richestRat = null;
        int maxCheese = -1;
        for (RobotInfo robot : G.allyRobots) {
            if (robot.getType() == UnitType.BABY_RAT) {
                int cheese = robot.getRawCheeseAmount();
                if (cheese > maxCheese) {
                    maxCheese = cheese;
                    richestRat = robot;
                }
            }
        }
        boolean waitForTransfer = false;
        if (richestRat != null && richestRat.getRawCheeseAmount() > 0) {
            // Now, perform a BFS/flood fill from the richest rat to see if it can reach the king
            // within 3 Chebyshev units
            ZLocationSet visited = new ZLocationSet();
            floodfillQueue.clear();
            floodfillQueue.offer(richestRat.getLocation());
            visited.add(richestRat.getLocation());

            boolean reachable = false;
            MapLocation current, next;
            int visionRadiusSquared = G.rc.getType().getVisionRadiusSquared();
            while (!floodfillQueue.isEmpty()) {
                current = floodfillQueue.poll();
                if (G.getChebyshevDistance(current, G.me) <= 3) {
                    reachable = true;
                    break;
                }
                for (int i = 8; --i >= 0;) {
                    next = current.add(G.DIRECTIONS[i]);
                    // Only explore within vision radius and on passable terrain
                    if (G.me.distanceSquaredTo(next) <= visionRadiusSquared && G.rc.onTheMap(next) && !visited.contains(next)) {
                        MapInfo info = G.getMapData(next);
                        if (info != null && info.isPassable()) {
                            visited.add(next);
                            floodfillQueue.offer(next);
                        }
                    }
                }
            }
            if (!reachable) {
                // If the richest rat cannot reach the king, move the king towards the rat
                Motion.fuzzyMove(G.me.directionTo(richestRat.getLocation()));
                waitForTransfer = true;
                if (ENABLE_INDICATORS) {
                    G.setIndicatorLineClamped(G.me, richestRat.getLocation(), 100, 0, 255); // dark purple
                }
            }
        }

        // move towards the nearest mine
        MapLocation closestMine = G.getClosest(POI.cheeseMines.list);
        if (closestMine != null && G.me.distanceSquaredTo(closestMine) > 0 && !waitForTransfer) {
            Motion.bugnavTowards(closestMine);
            if (ENABLE_INDICATORS) {
                G.setIndicatorLineClamped(G.me, closestMine, mode.r, mode.g, mode.b);
            }
        }
    }

    /* -------- DEFEND (CAT) -------- */

    private static int turnsWithoutCat = 0;

    private static void checkDefendCat() throws GameActionException {
        if (G.cats.length == 0) {
            turnsWithoutCat++;
            if (turnsWithoutCat >= 3) {
                mode = Mode.EXPLORE;
            }
        } else {
            turnsWithoutCat = 0;
        }
    }

    private static void runDefendCat() throws GameActionException {
        if (G.cats.length > 0) {
            MapLocation catLocation = G.cats.get(0).getLocation();
            Direction dirAway = catLocation.directionTo(G.me);
            if (G.allyRobots.length < 3) {
                for (int i = spawnLocations.length; --i >= 0;) {
                    MapLocation loc = spawnLocations[i].translate(G.me.x, G.me.y);
                    if (G.rc.canBuildRat(loc)) {
                        G.rc.buildRat(loc);
                    }
                }
            }

            if (Motion.fuzzyMove(dirAway))
                ;
            else if (G.rc.isActionReady()) {
                MapLocation[] inefficient = new MapLocation[] {
                        G.me.add(Direction.NORTH),
                        G.me.add(Direction.EAST),
                        G.me.add(Direction.SOUTH),
                        G.me.add(Direction.WEST),
                        G.me.add(Direction.NORTHEAST),
                        G.me.add(Direction.SOUTHEAST),
                        G.me.add(Direction.SOUTHWEST),
                        G.me.add(Direction.NORTHWEST),
                };
                Direction[] checks = new Direction[] {
                        dirAway,
                        dirAway.rotateRight(),
                        dirAway.rotateLeft()
                };
                @SuppressWarnings("unchecked")
                ZArrayList<MapLocation>[] removals = new ZArrayList[] {
                        new ZArrayList<MapLocation>(5),
                        new ZArrayList<MapLocation>(5),
                        new ZArrayList<MapLocation>(5)
                };
                int lowestDirt = 1000;
                int bestIndex = 0;
                MapLocation check;
                @SuppressWarnings("unused")
                boolean unused;
                for (int dirIndex = 3; --dirIndex >= 0;) {
                    Direction dir = checks[dirIndex];
                    ZArrayList<MapLocation> rms = removals[dirIndex];
                    for (int i = 8; --i >= 0;) {
                        unused = G.rc.onTheMap(check = inefficient[i].add(dir)) && G.getMapData(check).isDirt() && rms.add(check);
                    }
                    if (rms.length < lowestDirt) {
                        lowestDirt = rms.length;
                        bestIndex = dirIndex;
                    }
                }
                MapLocation ohno = removals[bestIndex].get(0); // unsafe, can be null
                if (ohno != null && G.rc.canRemoveDirt(ohno))
                    G.rc.removeDirt(ohno);
                if (ohno == null) {
                    // oh no we're backed up against a wall
                    if (!Motion.move(dirAway.rotateLeft().rotateLeft()))
                        Motion.move(dirAway.rotateRight().rotateRight());
                }
            }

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
                    } else if (G.rc.canPlaceDirt(bestTrapLoc) && (G.me.directionTo(bestTrapLoc) == G.me.directionTo(catLocation) || G.me.directionTo(bestTrapLoc) == G.me.directionTo(catLocation).rotateRight()
                            || G.me.directionTo(bestTrapLoc) == G.me.directionTo(catLocation).rotateLeft())) {
                        G.rc.placeDirt(bestTrapLoc);
                    }
                }
            }
        }
    }

    /* -------- DEFEND (RAT) -------- */

    private static void checkDefendRat() throws GameActionException {
        if (G.opponentRobots.isEmpty()) { // If no opponent robots are visible
            mode = Mode.EXPLORE;
        }
    }

    private static void runDefendRat() throws GameActionException {

        if (!G.opponentRobots.isEmpty()) {
            if (G.opponentRobots.size() > 1) {
                isEndangered = true;
            }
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
                    if (G.allyRobots.size() <= G.opponentRobots.size() - 2) {
                        MapLocation closestLoc = null;
                        int closestDist = Integer.MAX_VALUE;
                        for (int i = spawnLocations.length; --i >= 0; ) {
                            MapLocation loc = spawnLocations[i].translate(G.me.x, G.me.y);

                            if (G.rc.canBuildRat(loc)) {
                                if (closestDist > loc.distanceSquaredTo(opponentLocation)) {
                                    closestLoc = loc;
                                }
                            }
                        }
                        if (closestLoc != null) {
                            G.rc.turn(closestLoc.directionTo(opponentLocation));
                            G.rc.buildRat(closestLoc);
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

    /* -------- POST -------- */

    private static void runPost() throws GameActionException {
        trySpawnRats();
        tryPickupCheese();

        // Set mode indicators AFTER moving
        if (ENABLE_INDICATORS) {
            G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);
        }
    }
}
