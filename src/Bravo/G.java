package Bravo;

import battlecode.common.*;

public class G {
    public static final boolean ENABLE_INDICATORS = true;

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
    /** MapData contains MapInfo for the entire map, updated as often as possible */
    public static MapInfo[] mapData;

    // should be the same as ordered in the API
    public static final Direction[] DIRECTIONS = {Direction.WEST, Direction.NORTHWEST, Direction.NORTH, Direction.NORTHEAST, Direction.EAST, Direction.SOUTHEAST, Direction.SOUTH, Direction.SOUTHWEST};
    public static final Direction[] ALL_DIRECTIONS = Direction.allDirections();
    public static final Direction[] CARDINAL_DIRECTIONS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    public static final Direction[] DIAGONAL_DIRECTIONS = {Direction.NORTHWEST, Direction.NORTHEAST, Direction.SOUTHEAST, Direction.SOUTHWEST};

    // things that change every turn
    public static MapLocation me;
    public static int round;
    public static ZArrayList<RobotInfo> allyRobots = new ZArrayList<>();
    public static ZArrayList<RobotInfo> opponentRobots = new ZArrayList<>(64);
    public static ZArrayList<RobotInfo> cats = new ZArrayList<>(8);
    public static StringBuilder allyRobotLocationString;
    public static StringBuilder opponentRobotLocationString;
    public static StringBuilder catLocationString;
    public static ZArrayList<MapLocation> cheeseMines = new ZArrayList<>(32);

    /** Run at start of game */
    public static void init(RobotController rc) throws Exception {
        G.rc = rc;
        Random.state = rc.getID() * 0x2bda6bc + 0x9734e9;
        mapWidth = rc.getMapWidth();
        mapHeight = rc.getMapHeight();
        mapCenter = new MapLocation(mapWidth / 2, mapHeight / 2);
        mapArea = mapWidth * mapHeight;
        team = rc.getTeam();
        opponentTeam = team.opponent();
        roundSpawned = rc.getRoundNum();
        mapData = new MapInfo[mapHeight * mapWidth];
        me = rc.getLocation();
        spawn = me;
        indicatorString = new StringBuilder();
    }

    /** Resets globals for the start of a new turn */
    public static void updateTurn() throws Exception {
        me = rc.getLocation();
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
    public static void updateInfos() throws Exception {
        me = rc.getLocation();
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

    /**
     * Mimics the old rc.senseNearbyMapInfos without the vision cone restriction.
     * 
     * @apiNote Can return a lot of null!
     */
    // public static MapInfo[] getNearbyMapData(int radiusSquared) {

    // }

    /**
     * Mimics the old rc.senseNearbyMapInfos without the vision cone restriction.
     * 
     * @apiNote Can return a lot of null!
     */
    // public static MapInfo[] getNearbyMapData(int radiusSquared, MapLocation center) {

    // }

    /**
     * Get map data within a rectangular area.
     * 
     * @apiNote Can return a lot of null!
     */
    // public static MapInfo[] getNearbyMapData(MapLocation corner1, MapLocation corner2) {

    // }

    /**
     * Get map data within a rectangular area.
     * 
     * @apiNote Can return a lot of null!
     */
    // public static MapInfo[] getNearbyMapData(int x, int y, int w, int h) {

    // }

    public static int getNumSoldiers() throws Exception {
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

    public static int getNumSoldiers(boolean modify) throws Exception {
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
            numSoldiers -= round / 100;
        }
        return numSoldiers;
    }
}
