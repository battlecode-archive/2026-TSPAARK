package Vesta_v0;

import Vesta_v0.Core.*;
import Vesta_v0.Utility.*;
import battlecode.common.*;

/**
 * RobotPlayer is the class that describes your main robot strategy.
 * The run() method inside this class is like your main function: this is what we'll call once your robot
 * is created!
 */
public class RobotPlayer extends Global {
    static Random rng;

    public static void run(RobotController rc) throws GameActionException {
        rng = new Random(rc.getID());
        System.out.println(" INFO | Spawned bot with id " + rc.getID());
        rc.setIndicatorString("Spawn turn");
        initGlobals(rc);

        while (true) {
            // Try/catch blocks stop unhandled exceptions, which cause our robot to explode.
            try {
                updateGlobals();
                // Main logic
                if (rc.getType() == UnitType.RAT_KING) {
                    RatKing.run(rc);
                } else {
                    RatSoldier.run(rc);
                }

            } catch (GameActionException e) {
                System.out.println("GameActionException");
                e.printStackTrace();
            } catch (Exception e) {
                System.out.println("Exception");
                e.printStackTrace();
            } finally {
                Clock.yield();
            }
        }
    }

    /**
     * Run a single turn for rat kings.
     * This code is wrapped inside the infinite loop in run(), so it is called once per turn.
     */
    public static void runKing(RobotController rc) throws GameActionException{
        // Pick a direction to build in.
        Direction dir = DIRECTIONS[rng.rand() % DIRECTIONS.length];
        MapLocation nextLoc = rc.getLocation().add(dir);
    }


    /**
     * Run a single turn for baby rats.
     * This code is wrapped inside the infinite loop in run(), so it is called once per turn.
     */
    public static void runSoldier(RobotController rc) throws GameActionException{
        RobotInfo[] allyRobots = rc.senseNearbyRobots(-1, rc.getTeam());
    }

    public static void updateMove() throws Exception {
        // every time we move
        updateGlobals();
        Motion.lastVisitedLocations.append(me.toString());
        switch (Motion.lastVisitedLocations.length() % 8) {
            case 6:
                Motion.lastVisitedLocations.append("  ");
                break;
            case 7:
                Motion.lastVisitedLocations.append(" ");
                break;
        }
    }
}
