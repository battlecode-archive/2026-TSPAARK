package Tester_rush;

import battlecode.common.*;



/**
 * RobotPlayer is the class that describes your main robot strategy.
 * The run() method inside this class is like your main function: this is what we'll call once your robot
 * is created!
 */
public class RobotPlayer extends $Global {
    /**
     * We will use this variable to count the number of turns this robot has been alive.
     * You can use static variables like this to save any information you want. Keep in mind that even though
     * these variables are static, in Battlecode they aren't actually shared between your robots.
     */
    static int turnCount = 0;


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
    public static void run(RobotController rc) throws Exception {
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
                } else if (roundSpawned > 20 && rc.readSharedArray(KING_DISTRESS_SHARED_ARRAY_IDX) == 0 || round > 80 && roundSpawned > 20) {
                    RatSoldier_Economy.run(rc);
                } else {
                    RatSoldier.run(rc);
                }

            } catch (GameActionException e) {
                // System.out.println("GameActionException");
                // e.printStackTrace();
                rc.setIndicatorString(e.getMessage());
            } catch (Exception e) {
                // System.out.println("Exception");
                // e.printStackTrace();
                rc.setIndicatorString(e.getMessage());
            } finally {
                Clock.yield();
            }
        }
    }


    public static void updateMove() throws Exception {
        // every time we move
        updateGlobals();
        $Motion.lastVisitedLocations.append(me.toString());
        switch ($Motion.lastVisitedLocations.length() % 8) {
            case 6:
                $Motion.lastVisitedLocations.append("  ");
                break;
            case 7:
                $Motion.lastVisitedLocations.append(" ");
                break;
        }
    }
}
