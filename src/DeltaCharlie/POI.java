package DeltaCharlie;

import Charlie.Comms;
import Charlie.G;
import Charlie.ZIndexableLocationSet;
import Charlie.ZMonotonicLocationSet;
import Charlie.ZRingBuffer;
import battlecode.common.*;

public class POI {
    public static final boolean ENABLE_INDICATORS = true;
    public static final boolean ENABLE_SECTOR_GRID = false;
    public static final boolean ENABLE_SECTOR_STRINGS = false;

    // * Known cheese mines are CYAN
    // * New cheese mines in queue are TURQUOISE
    // * Predicted cheese mines are ORANGE
    // * Opponent kings are SCARLET

    /**
     * All known cheese mines from observation. Symmetry mines are stored in their respective
     * predictedCheeseMines. If the symmetry is known (through knownSymmetry) mines in
     * predictedCheeseMines can be treated as known mines.
     */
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
    /** The symmetry of the map (0 = horizontal, 1 = vertical, 2 = rotational) */
    public static int knownSymmetry = -1;
    // prevents re-processing locations we've seen before
    private static final ZMonotonicLocationSet symmetryCheckedLocs = new ZMonotonicLocationSet();
    /** The number of tiles we've seen in total */
    public static int exploredArea = 0;

    /** Predicted locations from symmetry. If a symmetry is invalid its set will be empty. */
    public static final ZIndexableLocationSet[] predictedCheeseMines = new ZIndexableLocationSet[] {
            new ZIndexableLocationSet(),
            new ZIndexableLocationSet(),
            new ZIndexableLocationSet()
    };

    // decay happens once every 25 turns so this is a bit weird
    public static final int OPPONENT_SECTOR_GROW_RATE = 2; // OPTNET_PARAM
    public static final int OPPONENT_SECTOR_DECAY_RATE = 1; // OPTNET_PARAM
    public static final int OPPONENT_KING_SECTOR_TIMER = 50; // OPTNET_PARAM

    /**
     * Tracks a representative "amount" of opponent bots in the map divided into a 5x5 grid. Because it
     * uses add it will snowball if lots of rats report opponents at a location, marking it as more
     * "dangerous". Is slowly lowered over time.
     */
    public static final int[] opponentSectors = new int[25];
    public static int sectorWidth;
    public static int sectorHeight;

    /**
     * Tracks opponent kings in the map divided into a 5x5 grid. Because it uses a timer since last seen
     * and uses the max value when merging, there is no snowballing effect.
     */
    public static final int[] opponentKings = new int[25];

    /** Run at start of game */
    public static void init() throws GameActionException {
        // https://www.desmos.com/calculator/wwst6mjjtq
        sectorWidth = (Charlie.G.mapWidth + 4) / 5;
        sectorHeight = (Charlie.G.mapHeight + 4) / 5;
    }

    /** Updates POI stuff at the start of a turn */
    public static void updateTurn() throws GameActionException {
        seenNewCheeseMine = false;
        update();
        // only update king to avoid double-counting
        int sector = 5 * (Charlie.G.me.y / sectorHeight) + Charlie.G.me.x / sectorWidth;
        if (Charlie.G.opponentKings.size() > 0)
            opponentKings[sector] = OPPONENT_KING_SECTOR_TIMER;
        // put at beginning so it doesnt go over everything
        if (ENABLE_SECTOR_GRID) {
            MapLocation loc;
            for (int i = 25; --i >= 0;) {
                loc = new MapLocation((i % 5) * sectorWidth, (i / 5) * sectorHeight);
                if (opponentKings[i] > 0)
                    Charlie.G.rc.setIndicatorDot(loc, 255, 0, 100);
                Charlie.G.rc.setIndicatorLine(loc, Charlie.G.clampLocationToMap(loc.translate(sectorWidth, sectorHeight)), opponentSectors[i] * 32, 0, 0);
            }
            for (int i = 5; --i >= 0;) {
                Charlie.G.rc.setIndicatorLine(new MapLocation(0, i * sectorHeight), new MapLocation(Charlie.G.mapWidth - 1, i * sectorHeight), 0, 0, 50);
                Charlie.G.rc.setIndicatorLine(new MapLocation(i * sectorWidth, 0), new MapLocation(i * sectorWidth, Charlie.G.mapHeight - 1), 0, 0, 50);
            }
        }
    }

    /** Updates POI on move */
    public static void update() throws GameActionException {
        if (Charlie.G.rc.getType() == UnitType.RAT_KING && Charlie.G.round > Charlie.G.roundSpawned) {
            // rat kings use optimization from 2025, only check edge after moving (when not init)
            final int rx = Charlie.G.me.x, ry = Charlie.G.me.y;
            MapInfo info;
            MapLocation loc;
            // about 3k bytecode, if we're really pressed we can unroll this easily
            for (int i = Charlie.G.RAT_KING_VISION_FRINGE.length; --i >= 0;) {
                loc = Charlie.G.RAT_KING_VISION_FRINGE[i].translate(rx, ry);
                if (!symmetryCheckedLocs.contains(loc) && Charlie.G.rc.onTheMap(loc)) {
                    info = Charlie.G.mapData[loc.y * Charlie.G.mapWidth + loc.x];
                    if (info.hasCheeseMine()) {
                        addCheeseMine(loc, false);
                    }
                    if (info.isWall()) {
                        walls[loc.y] |= 0b1L << loc.x;
                    }
                    // just do this for now
                    explored[loc.y] |= 0b1L << loc.x;
                    symmetryCheckedLocs.add(loc);
                    exploredArea++;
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
            for (int i = Charlie.G.visibleMapInfos.length; --i >= 0;) {
                loc = Charlie.G.visibleMapInfos[i].getMapLocation();
                if (!symmetryCheckedLocs.contains(loc)) {
                    if (Charlie.G.visibleMapInfos[i].hasCheeseMine()) {
                        addCheeseMine(loc, true);
                    }
                    if (Charlie.G.visibleMapInfos[i].isWall()) {
                        walls[loc.y] |= 0b1L << loc.x;
                    }
                    // this is a bit bytecode intense but with 8 turning directions I'm not writing a massive codegen
                    // + the location set should reduce computation of this part
                    explored[loc.y] |= 0b1L << loc.x;
                    symmetryCheckedLocs.add(loc);
                    exploredArea++;
                }
            }
        }
    }

    /** Process symmetries and squeak new info at the end of the turn */
    public static void updateEndTurn() throws GameActionException {
        // peak symmetry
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
                Charlie.G.indicatorString.append("!SYM! ");
            }
        }
        Charlie.G.indicatorString.append("SYM=").append(symmetry[0] ? '+' : 'X').append(symmetry[1] ? '+' : 'X').append(symmetry[2] ? '+' : 'X').append(knownSymmetry).append(' ');

        // update opponent tracking fully
        int sector = 5 * (Charlie.G.me.y / sectorHeight) + Charlie.G.me.x / sectorWidth;
        opponentSectors[sector] += Charlie.G.opponentRobots.size() * OPPONENT_SECTOR_GROW_RATE;
        if (Charlie.G.opponentKings.size() > 0)
            opponentKings[sector] = OPPONENT_KING_SECTOR_TIMER;
        // stupidly slow decay
        int r = Charlie.G.round % 25;
        opponentSectors[r] = Math.max(0, opponentSectors[r++] - OPPONENT_SECTOR_DECAY_RATE);
        r = (Charlie.G.round % 5) * 5;
        opponentKings[r++]--;
        opponentKings[r++]--;
        opponentKings[r++]--;
        opponentKings[r++]--;
        opponentKings[r++]--;

        if (ENABLE_INDICATORS) {
            for (MapLocation mine : cheeseMines) {
                Charlie.G.rc.setIndicatorDot(mine, 0, 180, 255);
            }
            for (MapLocation mine : newCheeseMineQueue) {
                Charlie.G.rc.setIndicatorDot(mine, 0, 255, 180);
            }
            // predictedCheeseMines shouldn't be used if their symmetry is false
            for (MapLocation mine : predictedCheeseMines[0]) {
                Charlie.G.setIndicatorLineClamped(mine, mine.add(Direction.NORTH), 255, 120, 0);
                Charlie.G.setIndicatorDotSafe(mine, 240, 180, 0);
            }
            for (MapLocation mine : predictedCheeseMines[1]) {
                Charlie.G.setIndicatorLineClamped(mine, mine.add(Direction.EAST), 255, 120, 0);
                Charlie.G.setIndicatorDotSafe(mine, 240, 180, 0);
            }
            for (MapLocation mine : predictedCheeseMines[2]) {
                Charlie.G.setIndicatorLineClamped(mine, mine.add(Direction.NORTHEAST), 255, 120, 0);
                Charlie.G.setIndicatorDotSafe(mine, 240, 180, 0);
            }
            if (ENABLE_SECTOR_STRINGS) {
                Charlie.G.indicatorString.append("SEC={[");
                for (int i = 25; --i >= 0;) {
                    Charlie.G.indicatorString.append(opponentSectors[i]).append(',');
                }
                Charlie.G.indicatorString.append("][");
                for (int i = 25; --i >= 0;) {
                    Charlie.G.indicatorString.append(opponentKings[i]).append(',');
                }
                Charlie.G.indicatorString.append("]} ");
            }
        }
    }

    // thing

    public static double getExploredProportion() {
        return exploredArea / Charlie.G.mapArea;
    }

    // symmetry

    /** Try to add a new cheese mine and try to predict symmetry locations */
    public static void addCheeseMine(MapLocation loc, boolean isNewInfo) throws GameActionException {
        if (cheeseMines.add(loc)) {
            // previously undiscovered
            mines[loc.y] |= 0b1L << loc.x;
            explored[loc.y] |= 0b1L << loc.x; // mark as explored to clear symmetries faster
            if (isNewInfo) {
                // new mine from vision and not comms
                newCheeseMineQueue.offer(loc);
                seenNewCheeseMine = true;
            }
            if (symmetry[0]) {
                MapLocation loc2 = new MapLocation(loc.x, Charlie.G.mapHeight - loc.y - 1);
                if (!cheeseMines.contains(loc2))
                    predictedCheeseMines[0].add(loc2);
            }
            if (symmetry[1]) {
                MapLocation loc2 = new MapLocation(Charlie.G.mapWidth - loc.x - 1, loc.y);
                if (!cheeseMines.contains(loc2))
                    predictedCheeseMines[1].add(loc2);
            }
            if (symmetry[2]) {
                MapLocation loc2 = new MapLocation(Charlie.G.mapWidth - loc.x - 1, Charlie.G.mapHeight - loc.y - 1);
                if (!cheeseMines.contains(loc2))
                    predictedCheeseMines[2].add(loc2);
            }
            predictedCheeseMines[0].remove(loc);
            predictedCheeseMines[1].remove(loc);
            predictedCheeseMines[2].remove(loc);
            if (ENABLE_INDICATORS)
                Charlie.G.setIndicatorLineSafe(Charlie.G.me, loc, 0, 180, 255);
        }
    }

    public static void onKnownSymmetry(int i) {
        knownSymmetry = i;
        switch (knownSymmetry) {
            case 0 -> {
                symmetry[0] = true;
                symmetry[1] = false;
                symmetry[2] = false;
                predictedCheeseMines[1].clear();
                predictedCheeseMines[2].clear();
            }
            case 1 -> {
                symmetry[0] = false;
                symmetry[1] = true;
                symmetry[2] = false;
                predictedCheeseMines[0].clear();
                predictedCheeseMines[2].clear();
            }
            case 2 -> {
                symmetry[0] = false;
                symmetry[1] = false;
                symmetry[2] = true;
                predictedCheeseMines[0].clear();
                predictedCheeseMines[1].clear();
            }
        }
    }

    private static boolean isSymmetryValid(int symmetry) {
        // SPAARK copy-paste, basically
        // importantly, this ONLY checks visible areas as we only need to check an area once
        final int w = Charlie.G.mapWidth, h = Charlie.G.mapHeight;
        long exploredRow;
        int yMax = Math.min(Charlie.G.me.y + 5, h), yMin = Math.max(Charlie.G.me.y - 4, 0);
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

    // comms

    private static int mineSqueakIndex = 0;
    private static int opponentSectorRow = 0;

    public static int getSymmetryBitmask() {
        return (knownSymmetry + 1) << 3 | (symmetry[0] ? 0b1 : 0) | (symmetry[1] ? 0b10 : 0) | (symmetry[2] ? 0b100 : 0);
    }

    public static void mergeSymmetryBitmask(int bits) {
        int known = (bits >> 3) - 1;
        if (known != -1 && POI.knownSymmetry == -1) {
            onKnownSymmetry(known);
            Charlie.G.indicatorString.append("!COMM_SYM! ");
        } else {
            if (symmetry[0] && !(symmetry[0] = (bits & 0b1) > 0))
                predictedCheeseMines[0].clear();
            if (symmetry[1] && !(symmetry[1] = (bits & 0b10) > 0))
                predictedCheeseMines[1].clear();
            if (symmetry[2] && !(symmetry[2] = (bits & 0b100) > 0))
                predictedCheeseMines[2].clear();
        }
    }

    public static void mergeOpponentTracking(int message) {
        int row = (message >> 25) * 5;
        int sector, r = row;
        // I wouldn't know if this were bugged it's too unreadable
        if (((sector = (message & 0xF) * 4) > opponentSectors[r] && (opponentSectors[r++] = sector) < 0) || ((sector = ((message >> 4) & 0xF) * 4) > opponentSectors[r] && (opponentSectors[r++] = sector) < 0)
                || ((sector = ((message >> 8) & 0xF) * 4) > opponentSectors[r] && (opponentSectors[r++] = sector) < 0) || ((sector = ((message >> 12) & 0xF) * 4) > opponentSectors[r] && (opponentSectors[r++] = sector) < 0)
                || ((sector = ((message >> 16) & 0xF) * 4) > opponentSectors[r] && (opponentSectors[r] = sector) < 0))
            ;
        r = row;
        if (((message & 0b100000000000000000000) > 0 && (opponentKings[r++] = OPPONENT_KING_SECTOR_TIMER) < 0) || ((message & 0b1000000000000000000000) > 0 && (opponentKings[r++] = OPPONENT_KING_SECTOR_TIMER) < 0)
                || ((message & 0b10000000000000000000000) > 0 && (opponentKings[r++] = OPPONENT_KING_SECTOR_TIMER) < 0) || ((message & 0b100000000000000000000000) > 0 && (opponentKings[r++] = OPPONENT_KING_SECTOR_TIMER) < 0)
                || ((message & 0b1000000000000000000000000) > 0 && (opponentKings[r++] = OPPONENT_KING_SECTOR_TIMER) < 0))
            ;
    }

    /** Squeak POI info at the end of the round (only soldiers call this) */
    public static void spreadPOIInfo() {
        if (Comms.canSqueak()) {
            if (Charlie.G.allyRobots.length > 0 && !newCheeseMineQueue.isEmpty() && G.round % 2 == 0) {
                mineSqueakIndex %= newCheeseMineQueue.size();
                // 12 bits for mine location
                // 5-bit bitmask for symmetry
                int message = getSymmetryBitmask() << 12 | Comms.packLocation12(newCheeseMineQueue.get(mineSqueakIndex++));
                Comms.squeak(Comms.constructMessage(Comms.MessageType.MINE, message));
                // what to do with last 11 bits
            } else {
                opponentSectorRow %= 5;
                int r = opponentSectorRow * 5;
                // 4 bits for each column (divided by 4 with a cap at 16) - 20
                // also a 1 bit flag for each column of king - 5
                // 3 bits for sector row - 3
                int opponentData =
                        Math.min(opponentSectors[r + 4] / 4, 15) << 16 | Math.min(opponentSectors[r + 3] / 4, 15) << 12 | Math.min(opponentSectors[r + 2] / 4, 15) << 8 | Math.min(opponentSectors[r + 1] / 4, 15) << 4 | Math.min(opponentSectors[r] / 4, 15);
                int kingData = (opponentKings[r + 4] > 0 ? 0b1000000000000000000000000 : 0) | (opponentKings[r + 3] > 0 ? 0b100000000000000000000000 : 0) | (opponentKings[r + 2] > 0 ? 0b10000000000000000000000 : 0)
                        | (opponentKings[r + 1] > 0 ? 0b1000000000000000000000 : 0) | (opponentKings[r] > 0 ? 0b100000000000000000000 : 0);
                Comms.squeak(Comms.constructMessage(Comms.MessageType.OPPONENT, opponentSectorRow << 25 | kingData | opponentData));
                // total 28 bits, exactly the limit
            }
        }
    }
}
