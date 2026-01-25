package Echo;

import battlecode.common.*;

public class G {
    // robot things that dont change
    public static RobotController rc;
    public static Team team;
    public static Team opponentTeam;
    public static UnitType myType;
    public static int roundSpawned;
    public static int mapWidth;
    public static int mapHeight;
    public static int mapArea;
    public static MapLocation mapCenter;
    public static MapLocation spawn;

    // the all-important indicator string
    public static StringBuilder indicatorString;

    // should be the same as ordered in the API (if its not we die)
    public static final Direction[] DIRECTIONS = {
            Direction.NORTH,
            Direction.NORTHEAST,
            Direction.EAST,
            Direction.SOUTHEAST,
            Direction.SOUTH,
            Direction.SOUTHWEST,
            Direction.WEST,
            Direction.NORTHWEST
    };
    public static final Direction[] ALL_DIRECTIONS = {
            Direction.NORTH,
            Direction.NORTHEAST,
            Direction.EAST,
            Direction.SOUTHEAST,
            Direction.SOUTH,
            Direction.SOUTHWEST,
            Direction.WEST,
            Direction.NORTHWEST,
            Direction.CENTER
    };
    public static final Direction[] CARDINAL_DIRECTIONS = {
            Direction.NORTH,
            Direction.EAST,
            Direction.SOUTH,
            Direction.WEST
    };
    public static final Direction[] DIAGONAL_DIRECTIONS = {
            Direction.NORTHWEST,
            Direction.NORTHEAST,
            Direction.SOUTHEAST,
            Direction.SOUTHWEST
    };

    // things that change every turn
    public static MapLocation me;
    public static Direction facing;
    public static int round;

    public static int cooperationEndedTurn = -1;
    private static boolean wasCooperating;

    // map data
    public static MapInfo[] visibleMapInfos;
    /**
     * MapData contains MapInfo for the entire map, updated at the beginning of a turn and on every
     * movement. It can be accessed using serialized ints from G.serializeLocation12, and moving through
     * the array can be done by adding dx + dy * mapWidth.
     */
    public static final MapInfo[] mapData = new MapInfo[3600]; // o god the expensive

    // bot tracking
    public static final ZArrayList<RobotInfo> allyRobots = new ZArrayList<>(32);
    public static final ZArrayList<RobotInfo> opponentRobots = new ZArrayList<>(32);
    public static final ZArrayList<RobotInfo> allyKings = new ZArrayList<>(2);
    public static final ZArrayList<RobotInfo> opponentKings = new ZArrayList<>(2);
    public static final ZArrayList<RobotInfo> cats = new ZArrayList<>(4);
    public static final StringBuilder allyRobotLocationString = new StringBuilder();
    public static final StringBuilder opponentRobotLocationString = new StringBuilder();
    public static final StringBuilder allyKingLocationString = new StringBuilder();
    public static final StringBuilder opponentKingLocationString = new StringBuilder();
    public static final StringBuilder catLocationString = new StringBuilder();

    // cheese location tracker
    public static final ZRingBuffer<Integer> cheeseHistory = new ZRingBuffer<>(20);
    public static int cheeseRate = 0;

    // simple utilities

    public static MapLocation translateByStepsCount(MapLocation src, Direction dir, int count) {
        return new MapLocation(src.x + dir.dx * count, src.y + dir.dy * count);
    }

    /** u + v */
    public static MapLocation vecAdd(MapLocation u, MapLocation v) {
        return u.translate(v.x, v.y);
    }

    /** u - v */
    public static MapLocation vecSub(MapLocation u, MapLocation v) {
        return u.translate(-v.x, -v.y);
    }

    /** u * v */
    public static int vecDot(MapLocation u, MapLocation v) {
        return u.x * v.x + u.y * v.y;
    }

    /** (u * v) / (|u||v|) */
    public static double normDot(MapLocation u, MapLocation v) {
        return (u.x * v.x + u.y * v.y) / Math.sqrt((u.x * u.x + u.y * u.y) * (v.x * v.x + v.y * v.y));
    }

    /** Component of u onto v */
    public static double vecComp(MapLocation u, MapLocation v) {
        return Math.sqrt(u.x * v.x + u.y * v.y) / Math.sqrt(v.x * v.x + v.y * v.y);
    }

    /** Projection of u onto v (truncates decimals) */
    public static MapLocation vecProj(MapLocation u, MapLocation v) {
        double c = Math.sqrt(u.x * v.x + u.y * v.y) / Math.sqrt(v.x * v.x + v.y * v.y);
        return new MapLocation((int) c * v.x, (int) c * v.y);
    }

    /** Manhattan distance - |dx| + |dy| */
    public static int getManhattanDistance(MapLocation a, MapLocation b) {
        return Math.abs(a.x - b.x) + Math.abs(a.y - b.y);
    }

    /** Chebyshev distance - max(|dx|, |dy|) */
    public static int getChebyshevDistance(MapLocation a, MapLocation b) {
        return Math.max(Math.abs(a.x - b.x), Math.abs(a.y - b.y));
    }

    /** Get the closest from a list to me */
    public static MapLocation getClosest(MapLocation[] a) {
        return getClosest(a, G.me);
    }

    /** Get the closest from a list to a location */
    public static MapLocation getClosest(MapLocation[] a, MapLocation me) {
        if (a.length == 0)
            return null;
        MapLocation closest = a[0], loc;
        int distance = me.distanceSquaredTo(a[0]);
        for (int i = a.length; --i >= 0;) {
            loc = a[i];
            if (me.distanceSquaredTo(loc) < distance) {
                closest = loc;
                distance = me.distanceSquaredTo(loc);
            }
        }
        return closest;
    }

    /** Get the closest from a list to me */
    public static MapLocation getClosest(ZArrayList<MapLocation> a) {
        return getClosest(a, G.me);
    }

    /** Get the closest from a list to a location */
    public static MapLocation getClosest(ZArrayList<MapLocation> a, MapLocation me) {
        if (a.size() == 0)
            return null;
        MapLocation closest = a.get(0), loc;
        int distance = me.distanceSquaredTo(closest);
        for (int i = a.size(); --i >= 0;) {
            loc = a.get(i);
            if (me.distanceSquaredTo(loc) < distance) {
                closest = loc;
                distance = me.distanceSquaredTo(loc);
            }
        }
        return closest;
    }

    /** Get the closest pair of locations between two lists */
    public static MapLocation getClosestPair(MapLocation[] a, MapLocation[] b) {
        if (a.length == 0 || b.length == 0)
            return null;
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

    /** Get the farthest from a list to me */
    public static MapLocation getFarthest(MapLocation[] a) {
        return getFarthest(a, G.me);
    }

    /** Get the farthest from a list to a location */
    public static MapLocation getFarthest(MapLocation[] a, MapLocation me) {
        if (a.length == 0)
            return null;
        MapLocation farthest = a[0], loc;
        int distance = me.distanceSquaredTo(a[0]);
        for (int i = a.length; --i >= 0;) {
            loc = a[i];
            if (me.distanceSquaredTo(loc) > distance) {
                farthest = loc;
                distance = me.distanceSquaredTo(loc);
            }
        }
        return farthest;
    }

    /** Get the closest from a list to me */
    public static MapLocation getFarthest(ZArrayList<MapLocation> a) {
        return getFarthest(a, G.me);
    }

    /** Get the closest from a list to a location */
    public static MapLocation getFarthest(ZArrayList<MapLocation> a, MapLocation me) {
        if (a.size() == 0)
            return null;
        MapLocation farthest = a.get(0), loc;
        int distance = me.distanceSquaredTo(farthest);
        for (int i = a.size(); --i >= 0;) {
            loc = a.get(i);
            if (me.distanceSquaredTo(loc) > distance) {
                farthest = loc;
                distance = me.distanceSquaredTo(loc);
            }
        }
        return farthest;
    }

    /** Clamp a location's coordinates to fit on the map */
    public static MapLocation clampLocationToMap(MapLocation loc) {
        return new MapLocation(Math.min(mapWidth - 1, Math.max(0, loc.x)), Math.min(mapHeight - 1, Math.max(0, loc.y)));
    }

    /** Check if we can be seen by a robot */
    public static boolean isInVisionConeOf(RobotInfo r) {
        return G.me.isWithinDistanceSquared(r.location, r.type.visionConeRadiusSquared, r.direction, r.type.visionConeAngle);
    }

    // global stuff things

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
        myType = rc.getType();
        roundSpawned = rc.getRoundNum();
        me = rc.getLocation();
        facing = rc.getDirection();
        spawn = me;
        indicatorString = new StringBuilder();
        wasCooperating = rc.isCooperation();
    }

    /** Resets globals for the start of a new turn */
    public static void updateTurn() throws GameActionException {
        UnitType newType = rc.getType();
        if (newType != myType) {
            myType = newType;
            if (myType == UnitType.RAT_KING) {
                roundSpawned = round;
            }
        }
        me = rc.getLocation();
        facing = rc.getDirection();
        round = rc.getRoundNum();
        allyRobots.clear();
        opponentRobots.clear();
        allyKings.clear();
        opponentKings.clear();
        cats.clear();
        RobotInfo[] visibleAllies = rc.senseNearbyRobots(-1, team);
        RobotInfo[] visibleOpponents = rc.senseNearbyRobots(-1, opponentTeam);
        RobotInfo[] visibleCats = rc.senseNearbyRobots(-1, Team.NEUTRAL);
        allyRobotLocationString.delete(0, Integer.MAX_VALUE);
        opponentRobotLocationString.delete(0, Integer.MAX_VALUE);
        allyKingLocationString.delete(0, Integer.MAX_VALUE);
        opponentKingLocationString.delete(0, Integer.MAX_VALUE);
        catLocationString.delete(0, Integer.MAX_VALUE);
        RobotInfo robot;
        for (int i = visibleAllies.length; --i >= 0;) {
            robot = visibleAllies[i];
            allyRobots.add(robot);
            allyRobotLocationString.append(robot.location.toString());
            if (robot.getType() == UnitType.RAT_KING) {
                allyKings.add(robot);
                allyKingLocationString.append(robot.location.toString());
            }
        }
        for (int i = visibleOpponents.length; --i >= 0;) {
            robot = visibleOpponents[i];
            opponentRobots.add(robot);
            opponentRobotLocationString.append(robot.location.toString());
            if (robot.getType() == UnitType.RAT_KING) {
                opponentKings.add(robot);
                opponentKingLocationString.append(robot.location.toString());
            }
        }
        for (int i = visibleCats.length; --i >= 0;) {
            cats.add(visibleCats[i]);
            catLocationString.append(visibleCats[i].location.toString());
        }
        // cheese rate is tracked over 20 turns to reduce randomness
        switch (cheeseHistory.size()) {
            case 0 -> {
                cheeseRate = G.rc.getAllCheese();
            }
            case 20 -> {
                cheeseRate = G.rc.getAllCheese() - cheeseHistory.poll();
                cheeseHistory.offer(G.rc.getAllCheese());
            }
            default -> {
                cheeseRate = G.rc.getAllCheese() - cheeseHistory.peekStart();
                cheeseHistory.offer(G.rc.getAllCheese());
            }
        }

        boolean isCooperating = rc.isCooperation();
        if (wasCooperating && !isCooperating) {
            if (cooperationEndedTurn == -1) {
                cooperationEndedTurn = round;
            }
        }
        wasCooperating = isCooperating;

        updateMap();
    }

    /** Updates globals during a turn */
    public static void updateInfos() throws GameActionException {
        me = rc.getLocation();
        facing = rc.getDirection();
        // merging new information with old stuff to combat vision cone
        RobotInfo[] visibleAllies = rc.senseNearbyRobots(-1, team);
        RobotInfo[] visibleOpponents = rc.senseNearbyRobots(-1, opponentTeam);
        RobotInfo[] visibleCats = rc.senseNearbyRobots(-1, Team.NEUTRAL);
        RobotInfo robot;
        for (int i = visibleAllies.length; --i >= 0;) {
            if (allyRobotLocationString.indexOf(visibleAllies[i].location.toString()) == -1) {
                robot = visibleAllies[i];
                allyRobots.add(robot);
                allyRobotLocationString.append(robot.location.toString());
                if (robot.getType() == UnitType.RAT_KING && allyKingLocationString.indexOf(robot.location.toString()) == -1) {
                    allyKings.add(robot);
                    allyKingLocationString.append(robot.location.toString());
                }
            }
        }
        for (int i = visibleOpponents.length; --i >= 0;) {
            if (opponentRobotLocationString.indexOf(visibleOpponents[i].location.toString()) == -1) {
                robot = visibleOpponents[i];
                opponentRobots.add(robot);
                opponentRobotLocationString.append(robot.location.toString());
                if (robot.getType() == UnitType.RAT_KING && allyKingLocationString.indexOf(robot.location.toString()) == -1) {
                    opponentKings.add(robot);
                    opponentKingLocationString.append(robot.location.toString());
                }
            }
        }
        for (int i = visibleCats.length; --i >= 0;) {
            if (catLocationString.indexOf(visibleCats[i].location.toString()) == -1) {
                cats.add(visibleCats[i]);
                catLocationString.append(visibleCats[i].location.toString());
            }
        }
        updateMap();
    }

    /** Updates both mapData and POI information */
    public static void updateMap() throws GameActionException {
        visibleMapInfos = rc.senseNearbyMapInfos();
        Codegen.updateMap();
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
        if (loc != null && rc.onTheMap(loc)) {
            rc.setIndicatorDot(loc, r, b, g);
        } else {
            indicatorString.append("INV=").append(loc).append(' ');
        }
    }

    public static void setIndicatorLineSafe(MapLocation loc1, MapLocation loc2, int r, int g, int b) throws GameActionException {
        if (loc1 != null && loc2 != null && rc.onTheMap(loc1) && rc.onTheMap(loc2)) {
            rc.setIndicatorLine(loc1, loc2, r, g, b);
        } else {
            indicatorString.append("INV=").append(loc1).append('>').append(loc2).append(' ');
        }
    }

    public static void setIndicatorLineClamped(MapLocation loc1, MapLocation loc2, int r, int g, int b) throws GameActionException {
        if (loc1 != null && loc2 != null) {
            rc.setIndicatorLine(clampLocationToMap(loc1), clampLocationToMap(loc2), r, g, b);
        } else {
            indicatorString.append("INV=").append(loc1).append('>').append(loc2).append(' ');
        }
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

    // um
    public static void buildSomeFuckingSplashers() throws GameActionException {
        G.rc.setIndicatorLine(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 255, 0, 0);
        G.rc.setIndicatorLine(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 0, 255, 0);
        G.rc.setIndicatorLine(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 0, 255, 255);
        G.rc.setIndicatorLine(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 255, 255, 0);
        G.rc.setIndicatorLine(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 255, 0, 255);
        G.rc.setIndicatorLine(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 0, 0, 255);
        G.rc.setIndicatorLine(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 0, 180, 255);
        G.rc.setIndicatorLine(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 0, 180, 0);
        G.rc.setIndicatorLine(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 255, 180, 0);
        G.rc.setIndicatorLine(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 0, 200, 200);
        for (int i = 5; --i >= 0;) {
            G.rc.setIndicatorDot(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 0, 0, 0);
            G.rc.setIndicatorDot(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 255, 255, 255);
            G.rc.setIndicatorDot(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 255, 0, 0);
            G.rc.setIndicatorDot(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 0, 255, 0);
            G.rc.setIndicatorDot(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 0, 255, 255);
            G.rc.setIndicatorDot(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 255, 0, 255);
            G.rc.setIndicatorDot(new MapLocation(ZRandom.randInt(G.mapWidth), ZRandom.randInt(G.mapHeight)), 255, 255, 0);
        }
    }

    public static void OBLITERATE() throws GameActionException {
        int r = rc.getRoundNum();
        while (r == rc.getRoundNum()) {
            G.rc.setIndicatorLine(me, mapCenter, 0, 0, 0);
            G.rc.setTimelineMarker(
                    "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
                    0, 0, 0);
        }
    }
}
