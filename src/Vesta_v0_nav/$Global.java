package Vesta_v0_nav;

import battlecode.common.*;

public class $Global {
    // common rc stuff
    public static RobotController rc;
    public static Team team;
    public static Team opponentTeam;
    public static int roundSpawned;
    public static int round;
    public static int mapWidth;
    public static int mapHeight;
    public static int mapArea;
    public static MapLocation mapCenter;
    public static StringBuilder indicatorString;

    // OOPS
    public static MapInfo[] nearbyMapInfos;

    // big map tracking thing that gets updated
    static MapInfo[] mapData;

    public static final Direction[] DIRECTIONS = {Direction.NORTH, Direction.NORTHEAST, Direction.EAST, Direction.SOUTHEAST, Direction.SOUTH, Direction.SOUTHWEST, Direction.WEST, Direction.NORTHWEST,};
    public static final Direction[] ALL_DIRECTIONS = {Direction.SOUTHWEST, Direction.SOUTH, Direction.SOUTHEAST, Direction.EAST, Direction.NORTHEAST, Direction.NORTH, Direction.NORTHWEST, Direction.WEST, Direction.CENTER};

    // things that change every turn
    public static MapLocation me;
    public static MapLocation spawn;
    public static ZLinkedList<RobotInfo> allyRobots;
    public static ZLinkedList<RobotInfo> opponentRobots;
    public static ZLinkedList<RobotInfo> cats;
    public static StringBuilder allyRobotLocationString;
    public static StringBuilder opponentRobotLocationString;
    public static StringBuilder catLocationString;
    public static ZArrayList<MapLocation> cheeseMines = new ZArrayList<>(32);

    /**Run at start of round */
    public static void initGlobals(RobotController rc1) throws GameActionException {
        rc = rc1;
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
        $Motion.previousLocation = me;
        indicatorString = new StringBuilder();
    }


    /**Resets globals for the start of a new turn */
    public static void updateNewTurnGlobals() throws GameActionException {
        me = rc.getLocation();
        allyRobots.clear();
        opponentRobots.clear();
        cats.clear();
        nearbyMapInfos = rc.senseNearbyMapInfos();
    }

    /**Updates globals for the turn */
    public static void updateGlobals() throws GameActionException {
        // RobotInfo[] visibleAllies = rc.senseNearbyRobots(-1, team);
        // RobotInfo[] visibleOpponents = rc.senseNearbyRobots(-1, opponentTeam);
        // RobotInfo[] visibleCats = rc.senseNearbyRobots(-1, Team.NEUTRAL);
        // allyRobotsString = new StringBuilder();
        // for (int i = allyRobots.length; --i >= 0;) {
        //     allyRobotsString.append(allyRobots[i].location.toString());
        // }
        // opponentRobotsString = new StringBuilder();
        // for (int i = opponentRobots.length; --i >= 0;) {
        //     opponentRobotsString.append(opponentRobots[i].location.toString());
        // }
        // nearbyMapInfos = rc.senseNearbyMapInfos();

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
            numSoldiers -= round / 100;
        }
        return numSoldiers;
    }
}
