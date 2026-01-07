package Vesta_v0_nav;

import battlecode.common.*;

public class RobotPlayer extends $Comms {

    public static void run(RobotController rc) throws GameActionException {
        try {
            initGlobals(rc);
            indicatorString = new StringBuilder();
            // init bytecode count
            indicatorString.append("INIT=" + Clock.getBytecodeNum() + " ");
            while (true) {
                int r = rc.getRoundNum();
                try {
                    updateNewTurnGlobals();
                    indicatorString.append("GLOBALS=" + Clock.getBytecodeNum() + " ");
                    // BOT CODE GOES HERE
                    // BOT CODE GOES HERE
                    if (rc.getType() == UnitType.RAT_KING) {
                        RatKing.run(rc);
                    } else {
                        RatSoldier.run(rc);
                    }
                    // BOT CODE GOES HERE
                    // BOT CODE GOES HERE
                    rc.setIndicatorString(indicatorString.toString());
                    indicatorString = new StringBuilder();
                } catch (GameActionException e) {
                    System.out.println("Unexpected GameActionException");
                    indicatorString.append(" GAErr!");
                    rc.setIndicatorString(indicatorString.toString());
                    indicatorString = new StringBuilder();
                    e.printStackTrace();
                } catch (Exception e) {
                    System.out.println("Unexpected Exception");
                    indicatorString.append(" Err!");
                    rc.setIndicatorString(indicatorString.toString());
                    indicatorString = new StringBuilder();
                    e.printStackTrace();
                }
                if (rc.getRoundNum() != r) {
                    System.err.println("Bytecode overflow! (Round " + r + ", " + rc.getType() + ", " + rc.getLocation() + ")");
                    indicatorString.append("BYTE=" + r + " ");
                }
                Clock.yield();
            }
        } catch (GameActionException e) {
            System.out.println("Unexpected GameActionException");
            e.printStackTrace();
        } catch (Exception e) {
            System.out.println("Unexpected Exception");
            e.printStackTrace();
        }
        System.out.println(" INFO | Spawned bot with id " + rc.getID());
        rc.setIndicatorString("Spawn turn");
        initGlobals(rc);
    }
}
