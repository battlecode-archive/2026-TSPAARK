package Echo;

import battlecode.common.*;

public class RobotPlayer {

    public static void run(RobotController rc) throws GameActionException {
        try {
            G.init(rc);
            POI.init();
            // init bytecode count
            G.indicatorString.append("INIT=" + Clock.getBytecodeNum() + " ");
            while (true) {
                int r = rc.getRoundNum();
                try {
                    G.updateTurn();
                    G.indicatorString.append("GLOBALS=" + Clock.getBytecodeNum() + " ");
                    Comms.updateTurn();
                    G.indicatorString.append("COMMS=" + Clock.getBytecodeNum() + " ");
                    POI.updateTurn();
                    G.indicatorString.append("POI=" + Clock.getBytecodeNum() + " ");
                    switch (rc.getType()) {
                        case RAT_KING -> RatKing.run();
                        case BABY_RAT -> RatSoldier.run();
                        default -> {
                        }
                    }
                    G.indicatorString.append("RUN=" + Clock.getBytecodeNum() + " ");
                    POI.updateEndTurn();
                    G.indicatorString.append("POI=" + Clock.getBytecodeNum() + " ");
                } catch (GameActionException e) {
                    System.err.println("Unexpected GameActionException");
                    G.indicatorString.append("[!] GAErr!");
                    e.printStackTrace();
                    G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker("GAEr: " + e.getMessage(), 255, 0, 0);
                } catch (Exception e) {
                    System.err.println("Unexpected Exception");
                    G.indicatorString.append("[!] Err!");
                    e.printStackTrace();
                    G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker("Err: " + e.getMessage(), 255, 0, 0);
                }
                if (rc.getRoundNum() != r) {
                    System.err.println("Bytecode overflow! (Round " + r + ", " + rc.getType() + ", " + rc.getLocation() + ")");
                    G.indicatorString.append("[!] BYTE=").append(r);
                    G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker("Bytecode!", 255, 0, 255);
                }
                rc.setIndicatorString(G.indicatorString.toString());
                G.indicatorString = new StringBuilder();
                Clock.yield();
                // while (rc.getRoundNum() == r);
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
