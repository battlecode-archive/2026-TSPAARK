package stresstest_rush;

import battlecode.common.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Queue;
import java.util.LinkedList;

public class $Global {
    public static RobotController rc;
    public static Team team;
    public static Team opponentTeam;

    public static MapLocation me;
    public static MapLocation spawn;
    public static RobotInfo[] allyRobots;
    public static RobotInfo[] opponentRobots;
    public static RobotInfo[] cats;
    public static StringBuilder allyRobotsString;
    public static StringBuilder opponentRobotsString;
    public static MapInfo[] nearbyMapInfos;
    public static int roundSpawned;
    public static int round;
    public static int mapWidth;
    public static int mapHeight;
    public static int mapArea;
    public static MapLocation mapCenter;
    public static List<MapLocation> cheeseMines;

    // --- Communication Constants ---
    // Shared Array Indices
    public static final int SYMMETRY_STATE_SHARED_ARRAY_IDX = 0;
    public static final int KING_LOCATION_SHARED_ARRAY_IDX = 1;
    public static final int KING_DISTRESS_SHARED_ARRAY_IDX = 2;
    public static final int CHEESE_MINE_SHARED_ARRAY_IDX = 3;

    // Squeak Communication Codes
    public static final int KING_ASSIGNED_SYMMETRY_COMM_CODE = 3; // King to Soldier: assigned symmetry
    public static final int SOLDIER_SYMMETRY_STATE_COMM_CODE = 4; // Soldier to others: my symmetry knowledge
    public static final int ENEMY_KING_LOCATION_COMM_CODE = 5; // General broadcast of enemy king location to trigger swarm


    // --- Global State ---
    // Swarm target
    public static MapLocation enemyKingLocation = null;
    public static int enemyKingSightingTurn = -1;

    // King spawning state
    public static int nextSymmetryToSpawn = 0; // 0=R, 1=V, 2=H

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


    public static final Direction[] DIRECTIONS = {
            Direction.NORTH,
            Direction.NORTHEAST,
            Direction.EAST,
            Direction.SOUTHEAST,
            Direction.SOUTH,
            Direction.SOUTHWEST,
            Direction.WEST,
            Direction.NORTHWEST,
    };
    public static final Direction[] ALL_DIRECTIONS = {
            Direction.SOUTHWEST,
            Direction.SOUTH,
            Direction.SOUTHEAST,
            Direction.EAST,
            Direction.NORTHEAST,
            Direction.NORTH,
            Direction.NORTHWEST,
            Direction.WEST,
            Direction.CENTER
    };

    public static double cooldown(int cheeseAmount, int cooldownToAdd) {
        return cooldownToAdd + cheeseAmount * GameConstants.CHEESE_COOLDOWN_PENALTY;
    }

    public static void initGlobals(RobotController rc1) throws Exception {
        rc = rc1;
        Random.state = rc.getID() * 0x2bda6bc + 0x9734e9;
        mapWidth = rc.getMapWidth();
        mapHeight = rc.getMapHeight();
        mapCenter = new MapLocation(mapWidth / 2, mapHeight / 2);
        mapArea = mapWidth * mapHeight;
        team = rc.getTeam();
        opponentTeam = team.opponent();
        roundSpawned = rc.getRoundNum();
        cheeseMines = new ArrayList<>();
        me = rc.getLocation();
        spawn = me;
        $Motion.previousLocation = me;

        // Initialize map for symmetry detection
        map = new int[mapWidth][mapHeight];
        symmQueue = new LinkedList<>();
    }

    public static MapLocation translateByStepsCount(MapLocation src, Direction dir, int count) throws Exception{
        MapLocation intermediateStep;
        for (int i = -1; ++i < count;){
            intermediateStep = src.add(dir);
            src = intermediateStep;
        }
        return src;
    }

    public static void updateGlobals() throws Exception {
        round = rc.getRoundNum();
        me = rc.getLocation();
        allyRobots = rc.senseNearbyRobots(-1, team);
        opponentRobots = rc.senseNearbyRobots(-1, opponentTeam);
        cats = rc.senseNearbyRobots(-1, Team.NEUTRAL);
        allyRobotsString = new StringBuilder();
        for (int i = allyRobots.length; --i >= 0;) {
            if (allyRobots[i].type.isRobotType()) {
                allyRobotsString.append(allyRobots[i].location.toString());
            }
        }
        opponentRobotsString = new StringBuilder();
        for (int i = opponentRobots.length; --i >= 0;) {
            if (opponentRobots[i].type.isRobotType()) {
                opponentRobotsString.append(opponentRobots[i].location.toString());
            }
        }
        nearbyMapInfos = rc.senseNearbyMapInfos();
    }

    public static float getAngleBetween(MapLocation from, MapLocation to) {
        if (from.equals(to)) {
            return 0;
        }
        int dx = to.x - from.x;
        int dy = to.y - from.y;
        return (float) Math.atan2(dy, dx); 
    }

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
        for (MapInfo tile : nearbyMapInfos) {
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
            for (MapLocation mine : cheeseMines) {
                if (mine.equals(pos)) {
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

    public static int dirOrd(Direction d) throws Exception {
        return switch (d) {
            case Direction.SOUTHWEST -> 0;
            case Direction.SOUTH -> 1;
            case Direction.SOUTHEAST -> 2;
            case Direction.EAST -> 3;
            case Direction.NORTHEAST -> 4;
            case Direction.NORTH -> 5;
            case Direction.NORTHWEST -> 6;
            case Direction.WEST -> 7;
            case Direction.CENTER -> 8;
            default -> throw new Exception("how did you get an invalid dir bros trying to go up");
        };
    }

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
