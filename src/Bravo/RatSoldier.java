package Bravo;

import battlecode.common.*;

public class RatSoldier {
    public static final boolean ENABLE_INDICATORS = true;

    /**
     * State machine of rat soldier. Documentation here!!!
     */
    private enum Mode {
        /**
         * Initial explore mode
         */
        EXPLORE_CARDINAL(100, 255, 100, "EXP_C"),
        /**
         * Return to the king after exploring a cardinal direction
         */
        RETURN_CARDINAL(0, 180, 0, "RET_C"),
        /**
         * General exploration, e.g., following diagonals, searching for features
         */
        EXPLORE(0, 255, 0, "EXP"),
        /**
         * Go back and forth between cheese mines and kings
         */
        ECONOMY(0, 255, 255, "ECON"),
        /**
         * Suicide mission to bait the cat away from allies and towards opponents
         */
        BAIT_CAT(255, 0, 255, "BAIT"),
        /**
         * Aggressive combat
         */
        ATTACK(255, 0, 0, "ATK"),
        /**
         * Defend the king with trap spam
         */
        DEFEND(255, 255, 0, "DEF");

        public final int r, g, b;
        public final String shortname;

        Mode(int r, int g, int b, String shortname) {
            this.r = r;
            this.g = g;
            this.b = b;
            this.shortname = shortname;
        }
    }

    private static Mode mode = Mode.EXPLORE_CARDINAL;

    public static void run() throws Exception {
        runPre();
        G.indicatorString.append("CHK_").append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE_CARDINAL -> checkExploreCardinal();
            case RETURN_CARDINAL -> checkReturnCardinal();
            case EXPLORE -> checkExplore();
            case ECONOMY -> checkEconomy();
            case BAIT_CAT -> checkBaitCat();
            case ATTACK -> checkAttack();
            case DEFEND -> checkDefend();
        }
        G.indicatorString.append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE_CARDINAL -> runExploreCardinal();
            case RETURN_CARDINAL -> runReturnCardinal();
            case EXPLORE -> runExplore();
            case ECONOMY -> runEconomy();
            case BAIT_CAT -> runBaitCat();
            case ATTACK -> runAttack();
            case DEFEND -> runDefend();
        }
        runPost();
    }

    // pre

    private static void runPre() throws Exception {}

    // state machine mode change

    private static void checkExploreCardinal() throws Exception {
        // return if really far (its probably safe)
        if (G.me.x <= 2 || G.me.x >= G.mapWidth - 3 || G.me.y <= 2 || G.me.y >= G.mapHeight - 3 || G.round - G.roundSpawned > 80) {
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

    private static void checkEconomy() throws Exception {
        // if target mine is not null:
        // - if too much cheese, set target king and remove target mine
        // - return
        // if target king is not null:
        // - if within range of king, transfer cheese and remove target king
        // if target mine is null:
        // - find a target mine and return if successful
        // set mode to explore since no stuff to do
    }

    private static void checkBaitCat() throws Exception {}

    private static void checkAttack() throws Exception {}

    private static void checkDefend() throws Exception {}

    // state machine execution

    private static Direction directionToExplore;
    private static void runExploreCardinal() throws Exception {
        MapLocation kingLoc = getKingLocation();

        // Move in the direction opposite to the king.
//        Direction directionToExplore = kingLoc.directionTo(G.me);
        if (directionToExplore == null) {
            directionToExplore = G.rc.getDirection();
        }

        MapLocation target = Motion.translateByStepsCount(G.me, directionToExplore, 10);
        Motion.treatDirtAsPassable = true;
        Motion.bugnavTowards(target, Motion.lookbackMicro);
        Motion.treatDirtAsPassable = false;
        if (ENABLE_INDICATORS) {
            MapLocation loc = G.me.add(directionToExplore);
            if (G.rc.onTheMap(loc)) {
                G.rc.setIndicatorLine(G.me, loc, mode.r, mode.g, mode.b);
            }
        }
        G.indicatorString.append("DIR=").append(directionToExplore).append(" ");
    }

    private static void runReturnCardinal() throws Exception {
        MapLocation kingLoc = getKingLocation();
        Motion.bugnavTowards(kingLoc, Motion.lookbackMicro);
        if (ENABLE_INDICATORS) {
            if (G.rc.onTheMap(kingLoc)) {
                G.rc.setIndicatorLine(G.me, kingLoc, mode.r, mode.g, mode.b);
            }
        }
    }

    private static void runExplore() throws Exception {}

    private static void runEconomy() throws Exception {
        // if target mine is not null:
        // - go to mine
        // - if within range of mine, collect cheese
        // - return
        // if target king is not null:
        // - go to king
        // - return
        // if somehow you got here, uh oh
    }

    private static void runBaitCat() throws Exception {}

    private static void runAttack() throws Exception {}

    private static void runDefend() throws Exception {}

    // post

    private static void runPost() throws Exception {
        // Set mode indicators AFTER moving
        if (ENABLE_INDICATORS) {
            G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);
        }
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
