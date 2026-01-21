package Echo;

import battlecode.common.*;

public class RobotPlayer {

    public static void run(RobotController rc) throws GameActionException {
        try {
            G.init(rc);
            POI.init();
            // init bytecode count
            G.indicatorString.append("INIT=").append(Clock.getBytecodeNum()).append(' ');
            for (;; Clock.yield()) { // trololol
                int r = G.rc.getRoundNum();
                try {
                    G.updateMap();
                    G.indicatorString.append("MAP=").append(Clock.getBytecodeNum()).append(' ');
                    G.updateTurn();
                    G.indicatorString.append("GLOBALS=").append(Clock.getBytecodeNum()).append(' ');
                    Comms.updateTurn();
                    G.indicatorString.append("COMMS=").append(Clock.getBytecodeNum()).append(' ');
                    POI.updateTurn();
                    G.indicatorString.append("POI=").append(Clock.getBytecodeNum()).append(' ');
                    switch (G.rc.getType()) {
                        case RAT_KING -> RatKing.run();
                        case BABY_RAT -> RatSoldier.run();
                        default -> {
                        }
                    }
                    G.indicatorString.append("RUN=").append(Clock.getBytecodeNum()).append(' ');
                    POI.updateEndTurn();
                    G.indicatorString.append("POI=").append(Clock.getBytecodeNum()).append(' ');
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
                    System.err.println("Bytecode overflow! (Round " + r + ", " + G.rc.getType() + ", " + G.rc.getLocation() + ")");
                    G.indicatorString.append("[!] BYTE=").append(r);
                    G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker("Bytecode!", 255, 0, 255);
                }
                G.rc.setIndicatorString(G.indicatorString.toString());
                G.indicatorString = new StringBuilder();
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
