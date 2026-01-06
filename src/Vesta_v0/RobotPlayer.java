package Vesta_v0;

import Vesta_v0.Core.Global;
import Vesta_v0.Core.Motion;
import battlecode.common.*;

import java.util.Objects;
import java.util.Random;


/**
 * RobotPlayer is the class that describes your main robot strategy.
 * The run() method inside this class is like your main function: this is what we'll call once your robot
 * is created!
 */
public class RobotPlayer extends Global {
    /**
     * We will use this variable to count the number of turns this robot has been alive.
     * You can use static variables like this to save any information you want. Keep in mind that even though
     * these variables are static, in Battlecode they aren't actually shared between your robots.
     */
    static int turnCount = 0;

    /**
     * A random number generator.
     * We will use this RNG to make some random moves. The Random class is provided by the java.util.Random
     * import at the top of this file. Here, we *seed* the RNG with a constant number (6147); this makes sure
     * we get the same sequence of numbers every time this code is run. This is very useful for debugging!
     */
    static final Random rng = new Random(6147);

    /** Array containing all the possible movement directions. */
    static final Direction[] directions = {
        Direction.NORTH,
        Direction.NORTHEAST,
        Direction.EAST,
        Direction.SOUTHEAST,
        Direction.SOUTH,
        Direction.SOUTHWEST,
        Direction.WEST,
        Direction.NORTHWEST,
    };

    /**
     * run() is the method that is called when a robot is instantiated in the Battlecode world.
     * It is like the main function for your robot. If this method returns, the robot dies!
     *
     * @param rc  The RobotController object. You use it to perform actions from this robot, and to get
     *            information on its current status. Essentially your portal to interacting with the world.
     **/
    @SuppressWarnings("unused")
    public static void run(RobotController rc) throws GameActionException {
        System.out.println(" INFO | Spawned bot with id " + rc.getID());
        rc.setIndicatorString("Spawn turn");
        initGlobals(rc);

        while (true) {
            turnCount += 1;  // We have now been alive for one more turn!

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
        Direction dir = directions[rng.nextInt(directions.length)];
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
