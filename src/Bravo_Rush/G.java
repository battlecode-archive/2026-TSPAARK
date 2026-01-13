package Bravo_Rush;

import battlecode.common.*;
import java.util.LinkedList;
import java.util.Queue;

public class G {
    // robot things that dont change
    public static RobotController rc;
    public static Team team;
    public static Team opponentTeam;
    public static int roundSpawned;
    public static int mapWidth;
    public static int mapHeight;
    public static int mapArea;
    public static MapLocation mapCenter;
    public static MapLocation spawn;

    // the all-important indicator string
    public static StringBuilder indicatorString;

    public static MapInfo[] visibleMapInfos;
    /**
     * MapData contains MapInfo for the entire map, updated as often as possible. It can be accessed
     * using serialized ints from G.serializeLocation12, and moving through the array can be done by
     * adding dx + dy * mapWidth.
     */
    public static final MapInfo[] mapData = new MapInfo[3600]; // o god the expensive

    // should be the same as ordered in the API (if its not we die)
    public static final Direction[] DIRECTIONS = {Direction.NORTH, Direction.NORTHEAST, Direction.EAST, Direction.SOUTHEAST, Direction.SOUTH, Direction.SOUTHWEST, Direction.WEST, Direction.NORTHWEST};
    public static final Direction[] ALL_DIRECTIONS = {Direction.NORTH, Direction.NORTHEAST, Direction.EAST, Direction.SOUTHEAST, Direction.SOUTH, Direction.SOUTHWEST, Direction.WEST, Direction.NORTHWEST, Direction.CENTER};
    public static final Direction[] CARDINAL_DIRECTIONS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    public static final Direction[] DIAGONAL_DIRECTIONS = {Direction.NORTHWEST, Direction.NORTHEAST, Direction.SOUTHEAST, Direction.SOUTHWEST};

    // things that change every turn
    public static MapLocation me;
    public static Direction facing;
    public static int round;
    public static ZArrayList<RobotInfo> allyRobots = new ZArrayList<>();
    public static ZArrayList<RobotInfo> opponentRobots = new ZArrayList<>(64);
    public static ZArrayList<RobotInfo> cats = new ZArrayList<>(8);
    private static StringBuilder allyRobotLocationString;
    private static StringBuilder opponentRobotLocationString;
    private static StringBuilder catLocationString;

    public static final ZIndexableLocationSet cheeseMines = new ZIndexableLocationSet();
    public static final ZRingBuffer<MapLocation> newCheeseMineQueue = new ZRingBuffer<MapLocation>(5);

    /** Run at start of game */
    public static void init(RobotController rc) throws GameActionException {
        G.rc = rc;
        ZRandom.state = rc.getID() * 0x2bda6bc + 0x9734e9;
        mapWidth = rc.getMapWidth();
        mapHeight = rc.getMapHeight();
        mapCenter = new MapLocation(mapWidth / 2, mapHeight / 2);
        mapArea = mapWidth * mapHeight;
        team = rc.getTeam();
        opponentTeam = team.opponent();
        roundSpawned = rc.getRoundNum();
        me = rc.getLocation();
        facing = rc.getDirection();
        spawn = me;
        indicatorString = new StringBuilder();
        // Initialize map for symmetry detection
        map = new int[mapWidth][mapHeight];
        symmQueue = new LinkedList<>();
    }

    /** Resets globals for the start of a new turn */
    public static void updateTurn() throws GameActionException {
        me = rc.getLocation();
        facing = rc.getDirection();
        round = rc.getRoundNum();
        allyRobots.clear();
        opponentRobots.clear();
        cats.clear();
        RobotInfo[] visibleAllies = rc.senseNearbyRobots(-1, team);
        RobotInfo[] visibleOpponents = rc.senseNearbyRobots(-1, opponentTeam);
        RobotInfo[] visibleCats = rc.senseNearbyRobots(-1, Team.NEUTRAL);
        allyRobotLocationString = new StringBuilder();
        opponentRobotLocationString = new StringBuilder();
        catLocationString = new StringBuilder();
        for (int i = visibleAllies.length; --i >= 0;) {
            allyRobots.add(visibleAllies[i]);
            allyRobotLocationString.append(visibleAllies[i].location.toString());
        }
        for (int i = visibleOpponents.length; --i >= 0;) {
            opponentRobots.add(visibleOpponents[i]);
            opponentRobotLocationString.append(visibleOpponents[i].location.toString());
        }
        for (int i = visibleCats.length; --i >= 0;) {
            cats.add(visibleCats[i]);
            catLocationString.append(visibleCats[i].location.toString());
        }
        updateMapData();
    }

    /** Updates globals during a turn */
    public static void updateInfos() throws GameActionException {
        me = rc.getLocation();
        facing = rc.getDirection();
        // merging new information with old stuff to combat vision cone
        RobotInfo[] visibleAllies = rc.senseNearbyRobots(-1, team);
        RobotInfo[] visibleOpponents = rc.senseNearbyRobots(-1, opponentTeam);
        RobotInfo[] visibleCats = rc.senseNearbyRobots(-1, Team.NEUTRAL);
        for (int i = visibleAllies.length; --i >= 0;) {
            if (allyRobotLocationString.indexOf(visibleAllies[i].location.toString()) == -1) {
                allyRobots.add(visibleAllies[i]);
                allyRobotLocationString.append(visibleAllies[i].location.toString());
            }
        }
        for (int i = visibleOpponents.length; --i >= 0;) {
            if (opponentRobotLocationString.indexOf(visibleOpponents[i].location.toString()) == -1) {
                opponentRobots.add(visibleOpponents[i]);
                opponentRobotLocationString.append(visibleOpponents[i].location.toString());
            }
        }
        for (int i = visibleCats.length; --i >= 0;) {
            if (catLocationString.indexOf(visibleCats[i].location.toString()) == -1) {
                cats.add(visibleCats[i]);
                catLocationString.append(visibleCats[i].location.toString());
            }
        }
        updateMapData();
    }

    /** Update the mapInfo grid */
    public static void updateMapData() {
        visibleMapInfos = rc.senseNearbyMapInfos();
        MapLocation loc;
        for (int i = visibleMapInfos.length; --i >= 0;) {
            loc = visibleMapInfos[i].getMapLocation();
            mapData[loc.y * mapWidth + loc.x] = visibleMapInfos[i];
            // also be updating cheese mines
            if (visibleMapInfos[i].hasCheeseMine() && cheeseMines.add(loc)) {
                newCheeseMineQueue.offer(loc);
            }
        }
    }

    /** Here in case for whatever reason adding MapInfo manually is necessary */
    public static void patchMapData(MapInfo info) {
        MapLocation loc = info.getMapLocation();
        mapData[loc.y * mapWidth + loc.x] = info;
    }

    /** Get MapInfo for a specific location (can be null!!) */
    public static MapInfo getMapData(MapLocation loc) {
        return mapData[loc.y * mapWidth + loc.x];
    }

    /** Get MapInfo for an absolute location (can be null!!) */
    public static MapInfo getMapData(int x, int y) {
        return mapData[y * mapWidth + x];
    }

    /** Get MapInfo for a relative location (can be null!!) */
    public static MapInfo getMapDataRelative(int dx, int dy) {
        return mapData[(me.y + dy) * mapWidth + (me.x + dx)];
    }

    /** Get MapInfo for a relative location (can be null!!) */
    public static MapInfo getMapDataRelative(Direction dir) {
        return mapData[(me.y + dir.dy) * mapWidth + (me.x + dir.dx)];
    }

    /**
     * Get map data within a rectangular area. This uses a lot of bytecode and accessing specific
     * MapInfo should be done manually using G.mapData!
     * 
     * @apiNote Can return a lot of null!
     */
    public static MapInfo[] getMapDataRect(MapLocation corner1, MapLocation corner2) {
        return getMapDataBoundedRect(Math.min(corner1.x, corner2.x), Math.min(corner1.y, corner2.y), Math.max(corner1.x, corner2.x), Math.max(corner1.y, corner2.y));
    }

    /**
     * Get map data within a rectangular area. This uses a lot of bytecode and accessing specific
     * MapInfo should be done manually using G.mapData!
     * 
     * @apiNote Can return a lot of null!
     */
    public static MapInfo[] getMapDataRect(int x, int y, int w, int h) {
        return getMapDataBoundedRect(x, y, x + w - 1, y + h - 1);
    }

    /**
     * Get map data within a rectangular area. This uses a lot of bytecode and accessing specific
     * MapInfo should be done manually using G.mapData!
     * 
     * @apiNote Can return a lot of null!
     */
    public static MapInfo[] getMapDataBoundedRect(int x1, int y1, int x2, int y2) {
        MapInfo[] result = new MapInfo[(x2 - x1 + 1) * (y2 - y1 + 1)];
        int index = 0;
        // for (int y = y2; --y >= y1;) {
        int iEnd = y1 * mapWidth;
        for (int i = y2 * mapWidth; i >= iEnd; i -= mapWidth) {
            for (int x = x2; --x >= x1;) {
                // result[index++] = mapData[y * mapWidth + x];
                result[index++] = mapData[i + x];
            }
        }
        return result;
    }

    // 12-bit location serialization - these mostly exist as reference for accessing mapData

    /** Serialize a location into 12 bits - This can be used to index G.mapData */
    public static int serializeLocation12(MapLocation loc) {
        return loc.y * G.mapWidth + loc.x;
    }

    /** Deserialize a location from 12 bits */
    public static MapLocation deserializeLocation12(int n) {
        return new MapLocation(n % G.mapWidth, n / G.mapWidth);
    }

    /** Translate a serialized 12-bit location with a direction */
    public static int addSerializedLocation12(int n, Direction d) {
        return n + d.dy * G.mapWidth + d.dx;
    }

    /** Translate a serialized 12-bit location with an offset */
    public static int translateSerializedLocation12(int n, int dx, int dy) {
        return n + dy * G.mapWidth + dx;
    }

    /** Translate a serialized 12-bit location by adding a location */
    public static int translateSerializedLocation12(int n, MapLocation loc) {
        return n + loc.y * G.mapWidth + loc.x;
    }

    // safe indicators
    public static void setIndicatorDotSafe(MapLocation loc, int r, int b, int g) throws GameActionException {
        if (rc.onTheMap(loc)) {
            rc.setIndicatorDot(loc, r, b, g);
        }
    }

    public static void setIndicatorLineSafe(MapLocation loc1, MapLocation loc2, int r, int g, int b) throws GameActionException {
        if (rc.onTheMap(loc1) && rc.onTheMap(loc2)) {
            rc.setIndicatorLine(loc1, loc2, r, g, b);
        }
    }
    
    public static void setIndicatorLineClamped(MapLocation loc1, MapLocation loc2, int r, int g, int b) throws GameActionException {
        rc.setIndicatorLine(new MapLocation(Math.min(mapWidth - 1, Math.max(0, loc1.x)), Math.min(mapHeight - 1, Math.max(0, loc1.y))), new MapLocation(Math.min(mapWidth - 1, Math.max(0, loc2.x)), Math.min(mapHeight - 1, Math.max(0, loc2.y))), r, g, b);
    }

    // thing
    public static int getNumSoldiers() throws GameActionException {
        int currentRatCost = rc.getCurrentRatCost();
        // The formula for cost is: 10 + 10 * floor(num_baby_rats / 4)
        // Let C = currentRatCost, N = num_baby_rats
        // C = 10 + 10 * floor(N / 4)
        // (C - 10) / 10 = floor(N / 4)
        // From the example: 25 baby rats -> cost 70.
        // If C = 70, then (70 - 10) / 10 = 6.
        // To get N = 25 from this, we observe 25 = 4 * 6 + 1.
        // So, N = 4 * ((C - 10) / 10) + 1
        int factor = (currentRatCost - 10) / 10;
        int numSoldiers = 4 * factor + 1;
        return numSoldiers;
    }

    public static int getNumSoldiers(boolean modify) throws GameActionException {
        int currentRatCost = rc.getCurrentRatCost();
        // The formula for cost is: 10 + 10 * floor(num_baby_rats / 4)
        // Let C = currentRatCost, N = num_baby_rats
        // C = 10 + 10 * floor(N / 4)
        // (C - 10) / 10 = floor(N / 4)
        // From the example: 25 baby rats -> cost 70.= 70, then (70 - 10) / 10 = 6.
        // To get N = 25 from this, we observe 25 = 4 * 6 + 1.
        // So, N = 4 * ((C - 10) / 10) + 1
        int factor = (currentRatCost - 10) / 10;
        int numSoldiers = 4 * factor + 1;
        if (modify) {
            numSoldiers -= Math.min(round / 100, 8);
        }
        return numSoldiers;
    }

    // Symmetry detection variables
    public static boolean isHSYM = true; // Horizontal symmetry
    public static boolean isVSYM = true; // Vertical symmetry
    public static boolean isRSYM = true; // Rotational symmetry (180 degrees)

    // Map representation for symmetry detection
    public static int[][] map;
    public static Queue<MapLocation> symmQueue;

    // Map cell types for symmetry
    public static final int UNKNOWN = 0;
    public static final int EMPTY = 1;
    public static final int WALL = 2;
    public static final int CHEESE_MINE = 3;

    // Bytecode limit for symmetry updates per turn
    public static final int SYMM_BYTECODE = 1000;

    // King spawning state
    public static int nextSymmetryToSpawn = 0; // 0=R, 1=V, 2=H

    // --- Symmetry Helper Functions ---
    public static MapLocation getHSym(MapLocation loc) { // Horizontal symmetry
        return new MapLocation(mapWidth - 1 - loc.x, loc.y);
    }

    public static MapLocation getVSym(MapLocation loc) { // Vertical symmetry
        return new MapLocation(loc.x, mapHeight - 1 - loc.y);
    }

    public static MapLocation getRSym(MapLocation loc) { // Rotational symmetry (180 degrees)
        return new MapLocation(mapWidth - 1 - loc.x, mapHeight - 1 - loc.y);
    }

    public static void scout() { // Scouts surrounding squares and updates symmetry
        for (MapInfo tile : visibleMapInfos) {
            updateTile(tile);
        }
    }

    public static void updateTile(MapInfo m) { // updates each new tiles seen, pushes unseen tiles to queue to process symmetry
        int type;
        MapLocation pos = m.getMapLocation();

        if (pos.x < 0 || pos.x >= mapWidth || pos.y < 0 || pos.y >= mapHeight) {
            return; // Out of bounds
        }

        if (m.isWall()) {
            type = WALL;
        } else if (m.hasCheeseMine()) {
            type = CHEESE_MINE;
            boolean knownMine = false;
            for (int i = 0; i < cheeseMines.size(); i++) {
                if (cheeseMines.get(i).equals(pos)) {
                    knownMine = true;
                    break;
                }
            }
            if (!knownMine) {
                cheeseMines.add(pos);
            }
        } else {
            type = EMPTY;
        }

        if (type != map[pos.x][pos.y]) {
            map[pos.x][pos.y] = type;
            symmQueue.add(pos);
        }
    }

    public static void updateSymm() throws GameActionException {
        while (!symmQueue.isEmpty()) {
            if (Clock.getBytecodesLeft() < SYMM_BYTECODE) return;

            MapLocation pos = symmQueue.poll();
            int curType = map[pos.x][pos.y];

            // Horizontal Symmetry Check
            if (isHSYM) {
                MapLocation nxt = getHSym(pos);
                if (rc.onTheMap(nxt)) {
                    int nxtType = map[nxt.x][nxt.y];
                    if (nxtType != UNKNOWN) { // Only break if symmetric tile has been observed
                        if (curType != nxtType) {
                            isHSYM = false;
                            rc.setIndicatorLine(pos, nxt, 255, 0, 0); // Red line for broken symmetry
                        }
                    }
                }
            }

            // Vertical Symmetry Check
            if (isVSYM) {
                MapLocation nxt = getVSym(pos);
                if (rc.onTheMap(nxt)) {
                    int nxtType = map[nxt.x][nxt.y];
                    if (nxtType != UNKNOWN) {
                        if (curType != nxtType) {
                            isVSYM = false;
                            rc.setIndicatorLine(pos, nxt, 0, 255, 0); // Green line for broken symmetry
                        }
                    }
                }
            }

            // Rotational Symmetry Check
            if (isRSYM) {
                MapLocation nxt = getRSym(pos);
                if (rc.onTheMap(nxt)) {
                    int nxtType = map[nxt.x][nxt.y];
                    if (nxtType != UNKNOWN) {
                        if (curType != nxtType) {
                            isRSYM = false;
                            rc.setIndicatorLine(pos, nxt, 0, 0, 255); // Blue line for broken symmetry
                        }
                    }
                }
            }
        }
    }

    public static int intFromMapLocation(MapLocation loc, int accuracy) {
        int scaledX = loc.x / accuracy;
        int scaledY = loc.y / accuracy;
        int scaledWidth = mapWidth / accuracy;
        return scaledX * scaledWidth + scaledY;
    }

    public static MapLocation mapLocationFromInt(int data, int accuracy) {
        int scaledWidth = mapWidth / accuracy;
        int scaledX = data / scaledWidth;
        int scaledY = data % scaledWidth;
        return new MapLocation(scaledX * accuracy, scaledY * accuracy);
    }
}
