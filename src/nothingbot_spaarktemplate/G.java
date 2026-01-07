package nothingbot_spaarktemplate;

import battlecode.common.*;

/**
 * Use this class to hold global constants and variables not suited for their own modules, like the robot controller
 */
public class G {
    // stuff that doesn't change
    public static RobotController rc;
    public static MapLocation mapCenter;
    public static int mapWidth;
    public static int mapHeight;
    public static int mapArea;
    public static Team team;
    public static Team opponentTeam;
    public static int roundSpawned;

    public static final Direction[] DIRECTIONS = {
            Direction.SOUTHWEST,
            Direction.SOUTH,
            Direction.SOUTHEAST,
            Direction.EAST,
            Direction.NORTHEAST,
            Direction.NORTH,
            Direction.NORTHWEST,
            Direction.WEST,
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

    public static int dirOrd(Direction d) throws Exception {
        switch (d) {
            case Direction.SOUTHWEST:
                return 0;
            case Direction.SOUTH:
                return 1;
            case Direction.SOUTHEAST:
                return 2;
            case Direction.EAST:
                return 3;
            case Direction.NORTHEAST:
                return 4;
            case Direction.NORTH:
                return 5;
            case Direction.NORTHWEST:
                return 6;
            case Direction.WEST:
                return 7;
            case Direction.CENTER:
                return 8;
            default:
                throw new Exception("how did you get an invalid dir");
        }
    }

    public static final MapLocation invalidLoc = new MapLocation(-1, -1);

    // stuff that changes
    public static StringBuilder indicatorString;
    public static MapLocation me;
    public static int round;
    public static RobotInfo[] allyRobots;
    public static RobotInfo[] opponentRobots;
    public static RobotInfo[] cats;
    public static StringBuilder allyRobotsString;
    public static StringBuilder opponentRobotsString;
    public static MapInfo[] nearbyMapInfos;

    // so this stuff might change

    // divide all coordinates by 2, now 30x30
    // 1/4th the size of 60x60, don't need the resolution
    public static int[][] lastVisited = new int[30][30];

    public static void setLastVisited(int x, int y, int n) {
        lastVisited[y / 2][x / 2] = n + 2000;
    }

    public static void setLastVisited(MapLocation loc, int n) {
        lastVisited[loc.y / 2][loc.x / 2] = n + 2000;
    }

    public static int getLastVisited(int x, int y) {
        return lastVisited[y / 2][x / 2] - 2000;
    }

    public static int getLastVisited(MapLocation loc) {
        return lastVisited[loc.y / 2][loc.x / 2] - 2000;
    }
}
