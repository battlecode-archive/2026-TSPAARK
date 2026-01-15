package Charlie_Stable;

import Charlie.Comms;
import Charlie.G;
import Charlie.RatKirk;
import Charlie.RatSoldier;
import battlecode.common.*;

public class RobotPlayer {

    public static void run(RobotController rc) throws GameActionException {
        try {
            Charlie.G.init(rc);
            // init bytecode count
            Charlie.G.indicatorString.append("INIT=" + Clock.getBytecodeNum() + " ");
            while (true) {
                int r = rc.getRoundNum();
                try {
                    Charlie.G.updateTurn();
                    Charlie.G.indicatorString.append("GLOBALS=" + Clock.getBytecodeNum() + " ");
                    Comms.updateTurn();
                    Charlie.G.indicatorString.append("COMMS=" + Clock.getBytecodeNum() + " ");
                    switch (rc.getType()) {
                        case RAT_KING -> RatKirk.run();
                        case BABY_RAT -> RatSoldier.run();
                        default -> {}
                    }
                    Charlie.G.indicatorString.append("RUN=" + Clock.getBytecodeNum() + " ");
                    rc.setIndicatorString(Charlie.G.indicatorString.toString());
                    Charlie.G.indicatorString = new StringBuilder();
                } catch (GameActionException e) {
                    // System.err.println("Unexpected GameActionException");
                    Charlie.G.indicatorString.append("[!] GAErr!");
                    rc.setIndicatorString(Charlie.G.indicatorString.toString());
                    Charlie.G.indicatorString = new StringBuilder();
                    // e.printStackTrace();
                    // Charlie.G.rc.setIndicatorLine(new MapLocation(0, 0), Charlie.G.rc.getLocation(), 255, 0, 0);
                    Charlie.G.rc.setTimelineMarker("GAEr: " + e.getMessage(), 255, 0, 0);
                } catch (Exception e) {
                    // System.err.println("Unexpected Exception");
                    Charlie.G.indicatorString.append("[!] Err!");
                    rc.setIndicatorString(Charlie.G.indicatorString.toString());
                    Charlie.G.indicatorString = new StringBuilder();
                    // e.printStackTrace();
                    // Charlie.G.rc.setIndicatorLine(new MapLocation(0, 0), Charlie.G.rc.getLocation(), 255, 0, 0);
                    Charlie.G.rc.setTimelineMarker("Err: " + e.getMessage(), 255, 0, 0);
                }
                if (rc.getRoundNum() != r) {
                    // System.err.println("Bytecode overflow! (Round " + r + ", " + rc.getType() + ", " + rc.getLocation() + ")");
                    Charlie.G.indicatorString.append("[!] BYTE=" + r + " ");
                    rc.setIndicatorString(Charlie.G.indicatorString.toString());
                    Charlie.G.indicatorString = new StringBuilder();
                    // Charlie.G.rc.setIndicatorLine(new MapLocation(0, 0), Charlie.G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker("Bytecode!", 255, 0, 0);
                }
                Clock.yield();
            }
        } catch (GameActionException e) {
//            System.err.println("Unexpected GameActionException");
//            e.printStackTrace();
        } catch (Exception e) {
//            System.err.println("Unexpected Exception");
//            e.printStackTrace();
        }
    }
}
