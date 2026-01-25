package Echo;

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
    public static final long[] walls = new long[60];
    public static final long[] mines = new long[60];
    public static final long[] explored = new long[66]; // extra indices for when king writes near edge of map
    /** Currently valid symmetries (0 = horizontal, 1 = vertical, 2 = rotational) */
    public static final boolean[] symmetry = new boolean[] {
            true,
            true,
            true
    };
    /** The symmetry of the map (0 = horizontal, 1 = vertical, 2 = rotational) */
    public static int knownSymmetry = -1;
    /** A set of all locations we've ever seen */
    public static final ZMonotonicLocationSet seenLocs = new ZMonotonicLocationSet();
    /** The number of tiles we've seen in total */
    public static int exploredArea = 0;

    /** Predicted locations from symmetry. If a symmetry is invalid its set will be empty. */
    public static final ZIndexableLocationSet[] predictedCheeseMines = new ZIndexableLocationSet[] {
            new ZIndexableLocationSet(),
            new ZIndexableLocationSet(),
            new ZIndexableLocationSet()
    };

    // divide the map into a 5x5 grid
    public static int sectorWidth;
    public static int sectorHeight;

    // decay happens once every 5 turns so this is a bit weird
    public static final int OPPONENT_SECTOR_GROW_RATE = 8; // OPTNET_PARAM
    public static final int OPPONENT_SECTOR_DECAY_RATE = 1; // OPTNET_PARAM

    /**
     * Tracks a representative "amount" of opponent bots in the map divided into a 5x5 grid. Because it
     * uses add it will snowball if lots of rats report opponents at a location, marking it as more
     * "dangerous". Is slowly lowered over time.
     */
    public static final int[] opponentSectors = new int[25];

    /** Run at start of game */
    public static void init() throws GameActionException {
        // https://www.desmos.com/calculator/wwst6mjjtq
        sectorWidth = (G.mapWidth + 4) / 5;
        sectorHeight = (G.mapHeight + 4) / 5;
    }

    /** Updates POI stuff at the start of a turn */
    public static void updateTurn() throws GameActionException {
        seenNewCheeseMine = false;
        // put at beginning so it doesnt go over everything
        if (ENABLE_SECTOR_GRID) {
            MapLocation loc;
            for (int i = 25; --i >= 0;) {
                loc = new MapLocation((i % 5) * sectorWidth, (i / 5) * sectorHeight);
                G.rc.setIndicatorLine(loc, G.clampLocationToMap(loc.translate(sectorWidth, sectorHeight)), opponentSectors[i] * 32, 0, 0);
            }
            for (int i = 5; --i >= 0;) {
                G.rc.setIndicatorLine(new MapLocation(0, i * sectorHeight), new MapLocation(G.mapWidth - 1, i * sectorHeight), 0, 0, 50);
                G.rc.setIndicatorLine(new MapLocation(i * sectorWidth, 0), new MapLocation(i * sectorWidth, G.mapHeight - 1), 0, 0, 50);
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
                G.indicatorString.append("!SYM! ");
            }
        }
        G.indicatorString.append("SYM=").append(symmetry[0] ? '#' : 'x').append(symmetry[1] ? '#' : 'x').append(symmetry[2] ? '#' : 'x').append(knownSymmetry).append(' ');

        // update opponent tracking fully
        int sector = 5 * (G.me.y / sectorHeight) + G.me.x / sectorWidth;
        int opponentFactor = G.opponentRobots.size() * OPPONENT_SECTOR_GROW_RATE;
        opponentSectors[sector] += opponentFactor;
        opponentFactor /= 2;
        if (sector - 5 >= 0)
            opponentSectors[sector - 5] += opponentFactor;
        if (sector + 5 < 25)
            opponentSectors[sector + 5] += opponentFactor;
        if (sector - 1 >= 0)
            opponentSectors[sector - 1] += opponentFactor;
        if (sector + 1 < 25)
            opponentSectors[sector + 1] += opponentFactor;
        // stupidly slow decay
        int r = (G.round % 5) * 5;
        opponentSectors[r] = Math.max(0, opponentSectors[r++] - OPPONENT_SECTOR_DECAY_RATE);
        opponentSectors[r] = Math.max(0, opponentSectors[r++] - OPPONENT_SECTOR_DECAY_RATE);
        opponentSectors[r] = Math.max(0, opponentSectors[r++] - OPPONENT_SECTOR_DECAY_RATE);
        opponentSectors[r] = Math.max(0, opponentSectors[r++] - OPPONENT_SECTOR_DECAY_RATE);
        opponentSectors[r] = Math.max(0, opponentSectors[r++] - OPPONENT_SECTOR_DECAY_RATE);

        if (ENABLE_INDICATORS) {
            // predictedCheeseMines should be empty if their symmetry is false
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
            for (MapLocation mine : cheeseMines) {
                G.rc.setIndicatorDot(mine, 0, 180, 255);
            }
            for (MapLocation mine : newCheeseMineQueue) {
                G.rc.setIndicatorDot(mine, 0, 255, 180);
            }
            if (ENABLE_SECTOR_STRINGS) {
                G.indicatorString.append("SEC=[");
                for (int i = 25; --i >= 0;) {
                    G.indicatorString.append(opponentSectors[i]).append(',');
                }
                G.indicatorString.append("] ");
            }
        }
    }

    // thing

    public static double getExploredProportion() {
        return exploredArea / G.mapArea;
    }

    public static int getOpponentTrackingAtLocation(MapLocation loc) {
        return opponentSectors[5 * (loc.y / sectorHeight) + loc.x / sectorWidth];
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
            predictedCheeseMines[0].remove(loc);
            predictedCheeseMines[1].remove(loc);
            predictedCheeseMines[2].remove(loc);
            if (ENABLE_INDICATORS)
                G.setIndicatorLineSafe(G.me, loc, 0, 180, 255);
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

    public static MapLocation getSymmetricalLocation(MapLocation loc, int symmetry) {
        switch (symmetry) {
            case 0: // Horizontal
                return new MapLocation(Math.max(1, Math.min(G.mapWidth - 2, loc.x)), Math.max(1, Math.min(G.mapHeight - 2, G.mapHeight - loc.y - 1)));
            case 1: // Vertical
                return new MapLocation(Math.max(1, Math.min(G.mapWidth - 2, G.mapWidth - loc.x - 1)), Math.max(1, Math.min(G.mapHeight - 2, loc.y)));
            case 2: // Rotational
                return new MapLocation(Math.max(1, Math.min(G.mapWidth - 2, G.mapWidth - loc.x - 1)), Math.max(1, Math.min(G.mapHeight - 2, G.mapHeight - loc.y - 1)));
            default:
                throw new IllegalStateException("????? Diagonal symmetry??????????????");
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
            G.indicatorString.append("!COMM_SYM! ");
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
        int d;
        if ((d = (message & 0b11111) * 4) > opponentSectors[row])
            opponentSectors[row] = d;
        if ((d = ((message >> 5) & 0b11111) * 4) > opponentSectors[row + 1])
            opponentSectors[row + 1] = d;
        if ((d = ((message >> 10) & 0b11111) * 4) > opponentSectors[row + 2])
            opponentSectors[row + 2] = d;
        if ((d = ((message >> 15) & 0b11111) * 4) > opponentSectors[row + 3])
            opponentSectors[row + 3] = d;
        if ((d = ((message >> 20) & 0b11111) * 4) > opponentSectors[row + 4])
            opponentSectors[row + 4] = d;
    }

    public static boolean disableSqueaks = false;

    /** Squeak POI info at the end of the round (only soldiers call this) */
    public static void spreadPOIInfo() {
        if (!disableSqueaks && Comms.canSqueak() && G.allyRobots.size() > 0 && G.cats.size() == 0) {
            if (!newCheeseMineQueue.isEmpty() && G.round % 2 == 0) {
                mineSqueakIndex %= newCheeseMineQueue.size();
                // 12 bits for mine location
                // 5-bit bitmask for symmetry
                int message = getSymmetryBitmask() << 12 | Comms.packLocation12(newCheeseMineQueue.get(mineSqueakIndex++));
                Comms.squeak(Comms.constructMessage(Comms.MessageType.MINE, message));
                // what to do with last 11 bits
            } else {
                opponentSectorRow %= 5;
                int r = opponentSectorRow * 5;
                // 5 bits for each column (divided by 4 with a cap at 31) - 20
                // 3 bits for sector row - 3
                int opponentData = Math.min(opponentSectors[r] / 4, 31);
                opponentData |= Math.min(opponentSectors[r + 1] / 4, 31) << 5;
                opponentData |= Math.min(opponentSectors[r + 2] / 4, 31) << 10;
                opponentData |= Math.min(opponentSectors[r + 3] / 4, 31) << 15;
                opponentData |= Math.min(opponentSectors[r + 4] / 4, 31) << 20;
                Comms.squeak(Comms.constructMessage(Comms.MessageType.OPPONENT, opponentSectorRow << 25 | opponentData));
                // total 28 bits
            }
        }
    }
}
