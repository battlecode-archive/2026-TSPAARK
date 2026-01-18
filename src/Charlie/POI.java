package Charlie;

import battlecode.common.*;

public class POI {
    public static final boolean ENABLE_INDICATORS = true;

    /** All known cheese mines (quantized to /4 due to comms transmission) */
    public static final ZIndexableLocationSet cheeseMines = new ZIndexableLocationSet();
    /** New cheese mines that were just added, to be transferred to king */
    public static final ZRingBuffer<MapLocation> newCheeseMineQueue = new ZRingBuffer<MapLocation>(5);

    // symmetry detection bitmask shenanigans
    private static final long[] walls = new long[60];
    private static final long[] mines = new long[60];
    private static final long[] explored = new long[66]; // extra indices for when king writes near edge of map
    public static final boolean[] symmetry = new boolean[] {
            true,
            true,
            true
    };

    /** Predicted locations from symmetry to try and explore */
    public static final ZIndexableLocationSet predictedMineLocations = new ZIndexableLocationSet();

    // the moment a symmetry is ruled out we must spread the info!!!

    /** Updates POI stuff at the start of a turn */
    public static void updateTurn() throws GameActionException {
        update();
    }

    // prevents re-processing locations we've seen before
    private static final ZLocationSet symmetryCheckedLocs = new ZLocationSet();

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
                if (G.rc.onTheMap(loc)) {
                    info = G.mapData[loc.y * G.mapWidth + loc.x];
                    if (info.hasCheeseMine() && cheeseMines.add(loc)) {
                        newCheeseMineQueue.offer(loc);
                        mines[loc.y] |= 0b1L << loc.x;
                    }
                    if (info.isWall()) {
                        walls[loc.y] |= 0b1L << loc.x;
                    }
                    // just do this for now
                    explored[loc.y] |= 0b1L << loc.x;
                }
            }
            // ok this is too complicated and not enough time
            // we're running low on bytecode so uh
            // avoid bit shifting with negative numbers or it will bork
            // wrapping is intentional; prevents negative indices when subtracting and writes outside 0-59 range
            // switch (rx) {
            //     case 1 -> {

            //     }
            //     case 2 -> {

            //     }
            //     case 3 -> {

            //     }
            //     case 4 -> {

            //     }
            //     default -> {
            //         explored[ry] |= 0b11111111111L << rx - 5;
            //         explored[ry + 1] |= 0b111111111L << rx - 4;
            //         explored[ry + 2] |= 0b111111111L << rx - 4;
            //         explored[ry + 3] |= 0b111111111L << rx - 4;
            //         explored[(ry + 65) % 66] |= 0b111111111L << rx - 4;
            //         explored[(ry + 64) % 66] |= 0b111111111L << rx - 4;
            //         explored[(ry + 63) % 66] |= 0b111111111L << rx - 4;
            //         explored[ry + 4] |= 0b1111111L << rx - 3;
            //         explored[(ry + 62) % 66] |= 0b1111111L << rx - 3;
            //         explored[ry + 5] |= 0b1L << rx;
            //         explored[(ry + 61) % 66] |= 0b1L << rx;
            //     }
            // }
            // because of the wrapping the Y at 0-5 doesn't actually work
        } else {
            MapLocation loc;
            for (int i = G.visibleMapInfos.length; --i >= 0;) {
                loc = G.visibleMapInfos[i].getMapLocation();
                if (!symmetryCheckedLocs.contains(loc)) {
                    if (G.visibleMapInfos[i].hasCheeseMine() && cheeseMines.add(loc)) {
                        newCheeseMineQueue.offer(loc);
                        mines[loc.y] |= 0b1L << loc.x;
                    }
                    if (G.visibleMapInfos[i].isWall()) {
                        walls[loc.y] |= 0b1L << loc.x;
                    }
                    // this is a bit bytecode intense but with 8 turning directions I'm not writing a massive codegen
                    // + the location set should reduce computation of this part
                    explored[loc.y] |= 0b1L << loc.x;
                }
            }
        }
        // SPAARK explore system uses a big switch and hardcoded bitmasks
        // the switch prevents writing to negative index and going over 59 is fine since array length is 64
        // it also only checks the edges of the vision radius but we have less visible tiles
        // and a location set to ignore checked locations so we should be fine?
    }

    /** Process symmetries and consolidate opponent tracking at the end of the turn */
    public static void updateEndTurn() throws GameActionException {
        symmetry[0] = symmetry[0] && isSymmetryValid(0);
        symmetry[1] = symmetry[1] && isSymmetryValid(1);
        symmetry[2] = symmetry[2] && isSymmetryValid(2);
        G.indicatorString.append("SYM=").append(symmetry[0] ? '+' : 'X').append(symmetry[1] ? '+' : 'X').append(symmetry[2] ? '+' : 'X').append(' ');
        spreadPOIInfo();
        if (ENABLE_INDICATORS) {
            for (MapLocation mine : POI.cheeseMines) {
                G.setIndicatorDotSafe(mine, 255, 255, 0);
            }
            for (MapLocation mine : POI.newCheeseMineQueue) {
                G.setIndicatorDotSafe(mine, 255, 100, 0);
            }
        }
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
            case 0: // horizontal
                for (int i = yMax; --i >= yMin;) {
                    exploredRow = explored[i] & explored[h - i - 1];
                    if (((walls[i] ^ walls[h - i - 1]) & exploredRow) != 0)
                        return false;
                    if (((mines[i] ^ mines[h - i - 1]) & exploredRow) != 0) {
                        return false;
                    }
                }
                return true;
            case 1: // vertical
                for (int i = yMax; --i >= yMin;) {
                    exploredRow = (Long.reverse(explored[i]) >> (64 - w)) & explored[i];
                    if ((((Long.reverse(walls[i]) >> (64 - w)) ^ walls[i]) & exploredRow) != 0)
                        return false;
                    if ((((Long.reverse(mines[i]) >> (64 - w)) ^ mines[i]) & exploredRow) != 0)
                        return false;
                }
                return true;
            case 2: // rotational
                for (int i = yMax; --i >= yMin;) {
                    exploredRow = (Long.reverse(explored[i]) >> (64 - w)) & explored[h - i - 1];
                    if ((((Long.reverse(walls[i]) >> (64 - w)) ^ walls[h - i - 1]) & exploredRow) != 0)
                        return false;
                    if ((((Long.reverse(mines[i]) >> (64 - w)) ^ mines[h - i - 1]) & exploredRow) != 0)
                        return false;
                }
                return true;
            default:
                throw new IllegalStateException("Invalid symmetry argument");
        }
    }

    // run at the end of a baby rat's turn to try and spread POI info
    private static int mineSqueakIndex = 0;

    public static void spreadPOIInfo() {
        if (G.allyRobots.length > 0 && !POI.newCheeseMineQueue.isEmpty()) {
            mineSqueakIndex %= POI.newCheeseMineQueue.size();
            Comms.squeak(Comms.constructMessage(Comms.MessageType.MINE, Comms.packLocation12(POI.newCheeseMineQueue.get(mineSqueakIndex++))));
        }
    }
}
