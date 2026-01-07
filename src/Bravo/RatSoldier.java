package Bravo;

import battlecode.common.*;

public class RatSoldier {
    public static final boolean ENABLE_INDICATORS = true;

    private enum Mode {
        /** Initial explore mode */
        EXPLORE_CARDINAL(100, 255, 100),
        /** Return to the king after exploring a cardinal direction */
        RETURN_CARDINAL(0, 180, 0),
        /** General exploration, e.g., following diagonals, searching for features */
        EXPLORE(0, 255, 0),
        /** Collect cheese from a cheese mine or other source */
        CHEESE(0, 255, 255),
        /** Similar to collect, potentially for other resources or specific gathering tasks */
        GATHER(0, 180, 255),
        /** Deliver collected cheese or resources to the Rat King */
        DELIVER(0, 100, 255);

        public final int r, g, b;

        Mode(int r, int g, int b) {
            this.r = r;
            this.g = g;
            this.b = b;
        }
    }

    private static Mode mode = Mode.EXPLORE_CARDINAL;

    public static void run() throws Exception {
        runPre();
        G.indicatorString.append("CHECK_").append(mode).append(" ");
        switch (mode) {
            case EXPLORE_CARDINAL -> checkExploreCardinal();
            case RETURN_CARDINAL -> checkReturnCardinal();
            case EXPLORE -> checkExplore();
            case CHEESE -> checkCheese();
            case GATHER -> checkGather();
            case DELIVER -> checkDeliver();
        }
        G.indicatorString.append(mode).append(" ");
        switch (mode) {
            case EXPLORE_CARDINAL -> runExploreCardinal();
            case RETURN_CARDINAL -> runReturnCardinal();
            case EXPLORE -> runExplore();
            case CHEESE -> runCheese();
            case GATHER -> runGather();
            case DELIVER -> runDeliver();
        }
        runPost();
    }

    // pre

    private static void runPre() throws Exception {}

    // state machine mode change

    private static void checkExploreCardinal() throws Exception {
        // return if really far (better to get incomplete data than none)
        if (G.me.x <= 2 || G.me.x >= G.mapWidth - 3 || G.me.y <= 2 || G.me.y >= G.mapHeight - 3 || G.round - G.roundSpawned > 30) {
            mode = Mode.RETURN_CARDINAL;
        }
    }

    private static void checkReturnCardinal() throws Exception {
        MapLocation kingLoc = getKingLocation();
        if (G.me.distanceSquaredTo(kingLoc) <= 12) {
            // sqeak or something
            mode = Mode.EXPLORE;
        }
    }

    private static void checkExplore() throws Exception {}

    private static void checkCheese() throws Exception {}

    private static void checkGather() throws Exception {}

    private static void checkDeliver() throws Exception {}

    // state machine execution

    private static void runExploreCardinal() throws Exception {
        MapLocation kingLoc = getKingLocation();

        // Move in the direction opposite to the king.
        Direction directionToExplore = kingLoc.directionTo(G.me);

        MapLocation target = Motion.translateByStepsCount(G.me, directionToExplore, 10);
        Motion.bugnavTowards(target);
        if (ENABLE_INDICATORS) {
            MapLocation loc = G.me.add(directionToExplore);
            if (G.rc.onTheMap(loc))
                G.rc.setIndicatorLine(G.me, loc, mode.r, mode.g, mode.b);
        }
        G.indicatorString.append("DIR=").append(directionToExplore).append(" ");
    }

    private static void runReturnCardinal() throws Exception {
        MapLocation kingLoc = getKingLocation();
        Motion.bugnavTowards(kingLoc);
        if (ENABLE_INDICATORS) {
            if (G.rc.onTheMap(kingLoc))
                G.rc.setIndicatorLine(G.me, kingLoc, mode.r, mode.g, mode.b);
        }
    }

    private static void runExplore() throws Exception {}

    private static void runCheese() throws Exception {}

    private static void runGather() throws Exception {}

    private static void runDeliver() throws Exception {}

    // post

    private static void runPost() throws Exception {
        // Set mode indicators AFTER moving
        if (ENABLE_INDICATORS)
            G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);
    }

    // etc

    private static MapLocation getKingLocation() throws GameActionException {
        // check for a nearby king in the allyRobots list
        for (int i = G.allyRobots.size(); --i >= 0;) {
            RobotInfo robot = G.allyRobots.get(i);
            if (robot != null && robot.type == UnitType.RAT_KING) {
                G.indicatorString.append(robot.getLocation()).append(" ");
                return robot.getLocation();
            }
        }

        // if no king is nearby, get the location from the shared array
        int kingLocInt = G.rc.readSharedArray(0);
        return Comms.unpackLocation8(kingLocInt);
    }
}
