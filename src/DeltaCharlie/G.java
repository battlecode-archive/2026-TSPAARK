package DeltaCharlie;

import Charlie.ZArrayList;
import Charlie.ZRandom;
import Charlie.ZRingBuffer;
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

    public static MapInfo[] visibleMapInfos;
    /**
     * MapData contains MapInfo for the entire map, updated as often as possible. It can be accessed
     * using serialized ints from G.serializeLocation12, and moving through the array can be done by
     * adding dx + dy * mapWidth.
     */
    public static final MapInfo[] mapData = new MapInfo[3600]; // o god the expensive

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

    public static final MapLocation[] RAT_KING_VISION_FRINGE = new MapLocation[] {
            new MapLocation(-5, 0),
            new MapLocation(-4, -3),
            new MapLocation(-4, -2),
            new MapLocation(-4, -1),
            new MapLocation(-4, 0),
            new MapLocation(-4, 1),
            new MapLocation(-4, 2),
            new MapLocation(-4, 3),
            new MapLocation(-3, 3),
            new MapLocation(5, 0),
            new MapLocation(4, -3),
            new MapLocation(4, -2),
            new MapLocation(4, -1),
            new MapLocation(4, 0),
            new MapLocation(4, 1),
            new MapLocation(4, 2),
            new MapLocation(4, 3),
            new MapLocation(3, -3),
            new MapLocation(0, 5),
            new MapLocation(-3, 4),
            new MapLocation(-2, 4),
            new MapLocation(-1, 4),
            new MapLocation(0, 4),
            new MapLocation(1, 4),
            new MapLocation(2, 4),
            new MapLocation(3, 4),
            new MapLocation(3, 3),
            new MapLocation(0, -5),
            new MapLocation(-3, -4),
            new MapLocation(-2, -4),
            new MapLocation(-1, -4),
            new MapLocation(0, -4),
            new MapLocation(1, -4),
            new MapLocation(2, -4),
            new MapLocation(3, -4),
            new MapLocation(-3, -3),
    };

    // things that change every turn
    public static MapLocation me;
    public static Direction facing;
    public static int round;
    public static final ZArrayList<RobotInfo> allyRobots = new ZArrayList<>(32);
    public static final ZArrayList<RobotInfo> opponentRobots = new ZArrayList<>(32);
    public static final ZArrayList<RobotInfo> allyKings = new ZArrayList<>(2);
    public static final ZArrayList<RobotInfo> opponentKings = new ZArrayList<>(2);
    public static final ZArrayList<RobotInfo> cats = new ZArrayList<>(4);
    private static StringBuilder allyRobotLocationString;
    private static StringBuilder opponentRobotLocationString;
    private static StringBuilder allyKingLocationString;
    private static StringBuilder opponentKingLocationString;
    private static StringBuilder catLocationString;

    // cheese location tracker
    public static final ZRingBuffer<Integer> cheeseHistory = new ZRingBuffer<>(20);
    public static int cheeseRate = 0;

    // simple utilities

    public static MapLocation translateByStepsCount(MapLocation src, Direction dir, int count) {
        return new MapLocation(src.x + dir.dx * count, src.y + dir.dy * count);
    }

    public static int getManhattanDistance(MapLocation a, MapLocation b) {
        return Math.abs(a.x - b.x) + Math.abs(a.y - b.y);
    }

    public static int getChebyshevDistance(MapLocation a, MapLocation b) {
        return Math.max(Math.abs(a.x - b.x), Math.abs(a.y - b.y));
    }

    public static MapLocation getClosest(MapLocation[] a) {
        return getClosest(a, G.me);
    }

    public static MapLocation getClosest(MapLocation[] a, MapLocation me) {
        if (a.length == 0)
            return null;
        MapLocation closest = a[0];
        int distance = me.distanceSquaredTo(a[0]);
        for (int i = a.length; --i >= 0;) {
            MapLocation loc = a[i];
            if (me.distanceSquaredTo(loc) < distance) {
                closest = loc;
                distance = me.distanceSquaredTo(loc);
            }
        }
        return closest;
    }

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

    public static boolean isAdjacentDirection(Direction target, Direction dir) {
        return target == dir || target == dir.rotateLeft() || target == dir.rotateRight();
    }

    public static MapLocation getFarthest(MapLocation[] a) {
        return getFarthest(a, G.me);
    }

    public static MapLocation getFarthest(MapLocation[] a, MapLocation me) {
        if (a.length == 0)
            return null;
        MapLocation closest = a[0];
        int distance = me.distanceSquaredTo(a[0]);
        for (int i = a.length; --i >= 0;) {
            MapLocation loc = a[i];
            if (me.distanceSquaredTo(loc) > distance) {
                closest = loc;
                distance = me.distanceSquaredTo(loc);
            }
        }
        return closest;
    }

    public static MapLocation clampLocationToMap(MapLocation loc) {
        return new MapLocation(Math.min(mapWidth - 1, Math.max(0, loc.x)), Math.min(mapHeight - 1, Math.max(0, loc.y)));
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
        allyRobotLocationString = new StringBuilder();
        opponentRobotLocationString = new StringBuilder();
        allyKingLocationString = new StringBuilder();
        opponentKingLocationString = new StringBuilder();
        catLocationString = new StringBuilder();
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
        updateMapData();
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
        updateMapData();
    }

    /** Update the mapInfo grid */
    public static void updateMapData() throws GameActionException {
        visibleMapInfos = rc.senseNearbyMapInfos();
        if (G.rc.getType() == UnitType.RAT_KING && G.round > G.roundSpawned) {
            // rat kings use optimization from 2025, only check edge after moving (when not init)
            MapLocation loc;
            int rx = G.me.x, ry = G.me.y;
            for (int i = RAT_KING_VISION_FRINGE.length; --i >= 0;) {
                loc = RAT_KING_VISION_FRINGE[i].translate(rx, ry);
                if (G.rc.canSenseLocation(loc)) {
                    mapData[loc.y * mapWidth + loc.x] = G.rc.senseMapInfo(loc);
                }
            }
        } else {
            MapLocation loc;
            for (int i = visibleMapInfos.length; --i >= 0;) {
                loc = visibleMapInfos[i].getMapLocation();
                mapData[loc.y * mapWidth + loc.x] = visibleMapInfos[i];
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
}
