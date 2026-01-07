package Vesta_v0_nav;

import battlecode.common.*;

public class RatSoldier extends $Comms {
    private static Mode currentMode = Mode.EXPLORE_CARDINAL;

    public static void run(RobotController rc) throws Exception {
        // PRE MODE BLOCK
        if (roundSpawned < 20) {
            // This rat is an initial explorer
        }

        // Check for map boundaries to trigger a return
        if (currentMode == Mode.EXPLORE_CARDINAL) {
            MapLocation me = rc.getLocation();
            int mapWidth = rc.getMapWidth();
            int mapHeight = rc.getMapHeight();
            if (me.x <= 2 || me.x >= mapWidth - 3 || me.y <= 2 || me.y >= mapHeight - 3) {
                currentMode = Mode.RETURN_CARDINAL;
            }
        }


        // MODE BLOCK
        // This block contains the main logic for each mode
        switch (currentMode) {
            case EXPLORE_CARDINAL:
                // This logic is for rats spawned early in the game to explore.
                if (roundSpawned < 20) {
                    MapLocation kingLoc = getKingLocation();
                    MapLocation me = rc.getLocation();
                    
                    // Move in the direction opposite to the king.
                    Direction directionToExplore = kingLoc.directionTo(me);
                    
                    MapLocation target = translateByStepsCount(me, directionToExplore, 10);
                    indicatorString.append(target).append(" ");
                    rc.setIndicatorLine(me, target, 255, 255, 255);
                    bugnavTowards(target);
                }
                break;
            case EXPLORE:
                // Logic for general exploration (e.g., following diagonals)
                break;
            case COLLECT:
                // Logic for collecting cheese or resources
                break;
            case GATHER:
                // Logic for gathering specific items or resources
                break;
            case DELIVER:
                // Logic for delivering collected items or resources
                break;
            case RETURN_CARDINAL:
                MapLocation kingLoc = getKingLocation();
                bugnavTowards(kingLoc);
                break;
        }

        // POST MODE BLOCK
        // This block runs after the main mode logic
        // Can be used for common cleanup, updating global state, or bytecode management
    }

    private static MapLocation getKingLocation() throws GameActionException {
        // check for a nearby king in the allyRobots list
        for (int i = allyRobots.size(); --i >= 0;) {
            RobotInfo robot = allyRobots.get(i);
            if (robot != null && robot.type == UnitType.RAT_KING) {
                indicatorString.append(robot.getLocation()).append(" ");
                return robot.getLocation();
            }
        }
    
        // if no king is nearby, get the location from the shared array
        int kingLocInt = rc.readSharedArray(0);
        return mapLocationFromInt(kingLocInt, 4);
    }

    // Define the different operational modes for the RatSoldier
    private enum Mode {
        EXPLORE_CARDINAL,   // Focus on exploring initial cardinal directions
        EXPLORE,            // General exploration, e.g., following diagonals, searching for features
        COLLECT,            // Collect cheese from a cheese mine or other source
        GATHER,             // Similar to collect, potentially for other resources or specific gathering tasks
        DELIVER,            // Deliver collected cheese or resources to the Rat King
        RETURN_CARDINAL     // Return to the king after exploring a cardinal direction
    }
}
