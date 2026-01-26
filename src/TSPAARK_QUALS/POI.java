package TSPAARK_QUALS;

import battlecode.common.*;

public class POI {
    public static final boolean ENABLE_INDICATORS = false;

    /** All known cheese mines (quantized to /4 due to comms transmission) */
    public static final ZIndexableLocationSet cheeseMines = new ZIndexableLocationSet();
    /** New cheese mines that were just added, to be transferred to king */
    public static final ZRingBuffer<MapLocation> newCheeseMineQueue = new ZRingBuffer<MapLocation>(5);
    /** Seen a new mine this turn? Used since newCheeseMineQueue also contains mines from comms */
    public static boolean seenNewCheeseMine = false;

    // symmetry detection bitmask shenanigans
    private static final long[] walls = new long[60];
    private static final long[] mines = new long[60];
    private static final long[] explored = new long[66]; // extra indices for when king writes near edge of map
    public static final boolean[] symmetry = new boolean[] {
            true,
            true,
            true
    };
    public static int knownSymmetry = -1;
    public static int mineSymmetry = -1;

    /** Predicted locations from symmetry to try and explore */
    public static final ZIterableLocationSet[] predictedCheeseMines = new ZIterableLocationSet[] {
            new ZIterableLocationSet(),
            new ZIterableLocationSet(),
            new ZIterableLocationSet()
    };

    // the moment a symmetry is ruled out we must spread the info!!!

    /** Updates POI stuff at the start of a turn */
    public static void updateTurn() throws GameActionException {
        seenNewCheeseMine = false;
        update();
    }

    // prevents re-processing locations we've seen before
    private static final ZMonotonicLocationSet symmetryCheckedLocs = new ZMonotonicLocationSet();

    /** Updates map info on move */
    public static void update() throws GameActionException {
        if (G.rc.getType() == UnitType.RAT_KING && G.round > G.roundSpawned) {
            // rat kings use optimization from 2025, only check edge after moving (when not init)
            final int rx = G.me.x, ry = G.me.y;
            MapInfo info;
            MapLocation loc;
            // about 3k bytecode, if we're really pressed we can unroll this easily
            for (int i = G.RAT_KING_VISION_FRINGE.length; --i >= 0;) {
                loc = G.RAT_KING_VISION_FRINGE[i].translate(rx, ry);
                if (!symmetryCheckedLocs.contains(loc) && G.rc.onTheMap(loc)) {
                    info = G.mapData[loc.y * G.mapWidth + loc.x];
                    if (info.hasCheeseMine()) {
                        addCheeseMine(loc, true);
                    }
                    if (info.isWall()) {
                        walls[loc.y] |= 0b1L << loc.x;
                    }
                    // just do this for now
                    explored[loc.y] |= 0b1L << loc.x;
                    symmetryCheckedLocs.add(loc);
                }
            }
            // ok this is too complicated and not enough time
            // we're running low on bytecode so uh
            // avoid bit shifting with negative numbers or it will bork
            // wrapping is intentional; prevents negative indices when subtracting and writes outside 0-59 range
            // switch (rx) {
            // case 1 -> {
            // }
            // case 2 -> {
            // }
            // case 3 -> {
            // }
            // case 4 -> {
            // }
            // default -> {
            // explored[ry] |= 0b11111111111L << rx - 5;
            // explored[ry + 1] |= 0b111111111L << rx - 4;
            // explored[ry + 2] |= 0b111111111L << rx - 4;
            // explored[ry + 3] |= 0b111111111L << rx - 4;
            // explored[(ry + 65) % 66] |= 0b111111111L << rx - 4;
            // explored[(ry + 64) % 66] |= 0b111111111L << rx - 4;
            // explored[(ry + 63) % 66] |= 0b111111111L << rx - 4;
            // explored[ry + 4] |= 0b1111111L << rx - 3;
            // explored[(ry + 62) % 66] |= 0b1111111L << rx - 3;
            // explored[ry + 5] |= 0b1L << rx;
            // explored[(ry + 61) % 66] |= 0b1L << rx;
            // }
            // }
            // because of the wrapping the Y at 0-5 doesn't actually work
            // SPAARK has a bunch of complicated switches and even that doesn't cover all cases
        } else {
            MapLocation loc;
            for (int i = G.visibleMapInfos.length; --i >= 0;) {
                loc = G.visibleMapInfos[i].getMapLocation();
                if (!symmetryCheckedLocs.contains(loc)) {
                    if (G.visibleMapInfos[i].hasCheeseMine()) {
                        addCheeseMine(loc, true);
                    }
                    if (G.visibleMapInfos[i].isWall()) {
                        walls[loc.y] |= 0b1L << loc.x;
                    }
                    // this is a bit bytecode intense but with 8 turning directions I'm not writing a massive codegen
                    // + the location set should reduce computation of this part
                    explored[loc.y] |= 0b1L << loc.x;
                    symmetryCheckedLocs.add(loc);
                }
            }
        }
    }

    /** Process symmetries and consolidate opponent tracking at the end of the turn */
    public static void updateEndTurn() throws GameActionException {
        if (knownSymmetry == -1) {
            if (mineSymmetry == -1 && predictedCheeseMines[0].size() > 2) { // mine symmetry not yet determined
                // Check if all predicted mines are the same for remaining symmetries
                ZArrayList<Integer> activeSymmetries = new ZArrayList<>();
                if (symmetry[0]) activeSymmetries.add(0);
                if (symmetry[1]) activeSymmetries.add(1);
                if (symmetry[2]) activeSymmetries.add(2);

                if (activeSymmetries.size() > 1) {
                    boolean allSame = true;
                    ZIterableLocationSet refSet = predictedCheeseMines[activeSymmetries.get(0)];
                    
                    for (int i = 1; i < activeSymmetries.size(); i++) {
                        ZIterableLocationSet otherSet = predictedCheeseMines[activeSymmetries.get(i)];
                        if (refSet.list.length != otherSet.list.length) {
                            allSame = false;
                            break;
                        }
                        if (refSet.list.length > 0) { // no need to check contents for empty sets
                            for (MapLocation loc : refSet) {
                                if (!otherSet.contains(loc)) {
                                    allSame = false;
                                    break;
                                }
                            }
                        }
                        if (!allSame) break;
                    }

                    if (allSame) {
                        mineSymmetry = activeSymmetries.get(ZRandom.randInt(activeSymmetries.size()));
                        G.indicatorString.append("!MINESYM!").append(mineSymmetry);
                    }
                }
            }

            if (mineSymmetry != -1) {
                if (isSymmetryValid(mineSymmetry)) {
                    onKnownSymmetry(mineSymmetry);
                    G.indicatorString.append("!SYMMINE! ");
                } else {
                    // was a bad hint, reset
                    mineSymmetry = -1;
                }
            }

            // if symmetry is now known, we can skip the rest
            if (knownSymmetry == -1) {
                int symmetryCount = 0, sym = -1;
                if (symmetry[0]) {
                    if (symmetry[0] = isSymmetryValid(0)) {
                        symmetryCount++;
                        sym = 0;
                    } else
                        predictedCheeseMines[0].clear();
                }
                if (symmetry[1]) {
                    if (symmetry[1] = isSymmetryValid(1)) {
                        symmetryCount++;
                        sym = 1;
                    } else
                        predictedCheeseMines[1].clear();
                }
                if (symmetry[2]) {
                    if (symmetry[2] = isSymmetryValid(2)) {
                        symmetryCount++;
                        sym = 2;
                    } else
                        predictedCheeseMines[2].clear();
                }
                if (symmetryCount == 1) {
                    onKnownSymmetry(sym);
                    G.indicatorString.append("!SYM! ");
                }
            }
        }
        G.indicatorString.append("SYM=").append(symmetry[0] ? '+' : 'X').append(symmetry[1] ? '+' : 'X').append(symmetry[2] ? '+' : 'X').append(knownSymmetry).append(' ');
        spreadPOIInfo();
        if (ENABLE_INDICATORS) {
            for (MapLocation mine : cheeseMines) {
                G.rc.setIndicatorDot(mine, 0, 180, 255);
            }
            for (MapLocation mine : newCheeseMineQueue) {
                G.rc.setIndicatorDot(mine, 0, 255, 180);
            }
            // predictedCheeseMines shouldn't be used if their symmetry is false
            for (MapLocation mine : predictedCheeseMines[0]) {
                G.setIndicatorLineClamped(mine, mine.add(Direction.NORTH), 255, 120, 0);
                G.setIndicatorDotSafe(mine, 240, 180, 0);
            }
            for (MapLocation mine : predictedCheeseMines[1]) {
                G.setIndicatorLineClamped(mine, mine.add(Direction.EAST), 255, 120, 0);
                G.setIndicatorDotSafe(mine, 240, 180, 0);
            }
            for (MapLocation mine : predictedCheeseMines[2]) {
                G.setIndicatorLineClamped(mine, mine.add(Direction.NORTHEAST), 255, 120, 0);
                G.setIndicatorDotSafe(mine, 240, 180, 0);
            }
        }
    }

    /** Try to add a new cheese mine and try to predict symmetry locations */
    public static void addCheeseMine(MapLocation loc, boolean fromSensing) throws GameActionException {
        if (cheeseMines.add(loc)) {
            // previously undiscovered
            mines[loc.y] |= 0b1L << loc.x;
            explored[loc.y] |= 0b1L << loc.x; // mark as explored to clear symmetries faster
            if (fromSensing) {
                // don't if read from kings
                newCheeseMineQueue.offer(loc);
                seenNewCheeseMine = true;
            }
            // rats will maybe go to these?
            switch (knownSymmetry) {
//                case 0 -> addCheeseMine(new MapLocation(loc.x, G.mapHeight - loc.y - 1), fromSensing);
//                case 1 -> addCheeseMine(new MapLocation(G.mapWidth - loc.x - 1, loc.y), fromSensing);
//                case 2 -> addCheeseMine(new MapLocation(G.mapWidth - loc.x - 1, G.mapHeight - loc.y - 1), fromSensing);
                default -> {
                    if (symmetry[0]) {
                        MapLocation loc2 = new MapLocation(loc.x, G.mapHeight - loc.y - 1);
                        if (!cheeseMines.contains(loc2))
                            predictedCheeseMines[0].add(loc2);
                    }
                    if (symmetry[1]) {
                        MapLocation loc2 = new MapLocation(G.mapWidth - loc.x - 1, loc.y);
                        if (!cheeseMines.contains(loc2))
                            predictedCheeseMines[1].add(loc2);
                    }
                    if (symmetry[2]) {
                        MapLocation loc2 = new MapLocation(G.mapWidth - loc.x - 1, G.mapHeight - loc.y - 1);
                        if (!cheeseMines.contains(loc2))
                            predictedCheeseMines[2].add(loc2);
                    }
                }
            }
            predictedCheeseMines[0].remove(loc);
            predictedCheeseMines[1].remove(loc);
            predictedCheeseMines[2].remove(loc);
            if (ENABLE_INDICATORS)
                G.setIndicatorLineSafe(G.me, loc, 0, 180, 255);
        }
    }

    public static void onKnownSymmetry(int i) {
        knownSymmetry = i;
        symmetry[0] = false;
        symmetry[1] = false;
        symmetry[2] = false;
        symmetry[knownSymmetry] = true;
//        cheeseMines.union(predictedCheeseMines[knownSymmetry]);
        if (knownSymmetry != 0) predictedCheeseMines[0].clear();
        if (knownSymmetry != 1) predictedCheeseMines[1].clear();
        if (knownSymmetry != 2) predictedCheeseMines[2].clear();
    }

    /** Checks if a symmetry is valid - ONLY IN VISIBLE AREAS */
    private static boolean isSymmetryValid(int symmetry) {
        // SPAARK copy-paste, basically
        // importantly, this ONLY checks visible areas as we only need to check an area once
        final int w = G.mapWidth, h = G.mapHeight;
        long exploredRow;
        int yMax = Math.min(G.me.y + 5, h), yMin = Math.max(G.me.y - 4, 0);
        switch (symmetry) {
            // only consider bits where we explored both it and its rotation
            // also only check area around bot (useless to check un-updated stuff)
            case 0 -> {
                // horizontal
                for (int i = yMax; --i >= yMin;) {
                    exploredRow = explored[i] & explored[h - i - 1];
                    if (((walls[i] ^ walls[h - i - 1]) & exploredRow) != 0)
                        return false;
                    if (((mines[i] ^ mines[h - i - 1]) & exploredRow) != 0) {
                        return false;
                    }
                }
                return true;
            }
            case 1 -> {
                // vertical
                for (int i = yMax; --i >= yMin;) {
                    exploredRow = (Long.reverse(explored[i]) >> (64 - w)) & explored[i];
                    if ((((Long.reverse(walls[i]) >> (64 - w)) ^ walls[i]) & exploredRow) != 0)
                        return false;
                    if ((((Long.reverse(mines[i]) >> (64 - w)) ^ mines[i]) & exploredRow) != 0)
                        return false;
                }
                return true;
            }
            case 2 -> {
                // rotational
                for (int i = yMax; --i >= yMin;) {
                    exploredRow = (Long.reverse(explored[i]) >> (64 - w)) & explored[h - i - 1];
                    if ((((Long.reverse(walls[i]) >> (64 - w)) ^ walls[h - i - 1]) & exploredRow) != 0)
                        return false;
                    if ((((Long.reverse(mines[i]) >> (64 - w)) ^ mines[h - i - 1]) & exploredRow) != 0)
                        return false;
                }
                return true;
            }
            default -> {
                throw new IllegalStateException("Invalid symmetry argument");
            }

        }
    }

    // run at the end of a baby rat's turn to try and spread POI info
    private static int mineSqueakIndex = 0;

    /** Squeak POI info at the end of the round */
    public static void spreadPOIInfo() {
        // all POI info will contain 2 bits of symmetry (0-3) with 0 being nothing and 1-3 being symmetries
        if (G.allyRobots.length > 0 && !newCheeseMineQueue.isEmpty() && G.cats.length == 0) {
            mineSqueakIndex %= newCheeseMineQueue.size();
            int message = (knownSymmetry + 1) << 12 | Comms.packLocation12(newCheeseMineQueue.get(mineSqueakIndex++));
            Comms.squeak(Comms.constructMessage(Comms.MessageType.MINE, message));
        }
    }
}
