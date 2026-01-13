package Bravo_Rush;

import battlecode.common.Clock;
import battlecode.common.GameActionException;
import battlecode.common.MapLocation;
import battlecode.common.RobotController;

public class RobotPlayer {

    public static void run(RobotController rc) throws GameActionException {
        try {
            G.init(rc);
            // init bytecode count
            G.indicatorString.append("INIT=" + Clock.getBytecodeNum() + " ");
            while (true) {
                int r = rc.getRoundNum();
                try {
                    G.updateTurn();
                    G.indicatorString.append("GLOBALS=" + Clock.getBytecodeNum() + " ");
                    // BOT CODE GOES HERE
                    // BOT CODE GOES HERE
                    switch (rc.getType()) {
                        case RAT_KING -> RatKing.run();
                        case BABY_RAT -> RatSoldier.run();
                        default -> {
                            // what
                        }
                    }
                    // BOT CODE GOES HERE
                    // BOT CODE GOES HERE
                    G.indicatorString.append("RUN=" + Clock.getBytecodeNum() + " ");
                    rc.setIndicatorString(G.indicatorString.toString());
                    G.indicatorString = new StringBuilder();
                } catch (GameActionException e) {
                    System.err.println("Unexpected GameActionException");
                    G.indicatorString.append("[!] GAErr!");
                    rc.setIndicatorString(G.indicatorString.toString());
                    G.indicatorString = new StringBuilder();
                    e.printStackTrace();
                    G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker("GAEr: " + e.getMessage(), 255, 0, 0);
                } catch (Exception e) {
                    System.err.println("Unexpected Exception");
                    G.indicatorString.append("[!] Err!");
                    rc.setIndicatorString(G.indicatorString.toString());
                    G.indicatorString = new StringBuilder();
                    e.printStackTrace();
                    G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker("Err: " + e.getMessage(), 255, 0, 0);
                }
                if (rc.getRoundNum() != r) {
                    System.err.println("Bytecode overflow! (Round " + r + ", " + rc.getType() + ", " + rc.getLocation() + ")");
                    G.indicatorString.append("[!] BYTE=" + r + " ");
                    rc.setIndicatorString(G.indicatorString.toString());
                    G.indicatorString = new StringBuilder();
                    G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker("Bytecode!", 255, 0, 0);
                }
                Clock.yield();
            }
        } catch (GameActionException e) {
            System.err.println("Unexpected GameActionException");
            e.printStackTrace();
        } catch (Exception e) {
            System.err.println("Unexpected Exception");
            e.printStackTrace();
        }
    }
}
