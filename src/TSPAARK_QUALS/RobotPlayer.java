package TSPAARK_QUALS;

import battlecode.common.*;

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
                    Comms.updateTurn();
                    G.indicatorString.append("COMMS=" + Clock.getBytecodeNum() + " ");
                    POI.updateTurn();
                    G.indicatorString.append("POI=" + Clock.getBytecodeNum() + " ");
                    if (rc.isBeingCarried()) {
                        RobotInfo opponent = G.rc.senseRobotAtLocation(G.me);
                        int health = opponent.getHealth();
                        int cheese = opponent.getRawCheeseAmount();
                        int direction = opponent.getDirection().ordinal();
                        int data = (cheese << 11) | (health << 4) | direction;
                        G.rc.squeak(Comms.constructMessage(Comms.MessageType.CARRIED, data));
                    } else {
                        switch (rc.getType()) {
                            case RAT_KING -> RatKirk.run();
                            case BABY_RAT -> {
                                if (G.roundSpawned < 22 && G.getChebyshevDistance(G.oSpawn, RatSoldier_Rush.getSymmetricalLocation(G.oSpawn, 2))< RatSoldier_Rush.RUSH_THRESHOLD / 3 && (G.getChebyshevDistance(G.oSpawn, RatSoldier_Rush.getSymmetricalLocation(G.oSpawn, 2)) > 10 || G.round > 10)) {
                                    G.indicatorString.append("ATTEMPTING RUSH ");
                                    RatSoldier_Rush.run();
                                } else {
                                    RatSoldier.run();
                                }
                            }
                            default -> {
                            }
                        }
                    }
                    G.indicatorString.append("RUN=" + Clock.getBytecodeNum() + " ");
                    POI.updateEndTurn();
                    G.indicatorString.append("POI=" + Clock.getBytecodeNum() + " ");
                } catch (GameActionException e) {
                    // System.err.println("Unexpected GameActionException");
                    G.indicatorString.append("[!] GAErr!");
                    // e.printStackTrace();
                    // G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker("GAEr: " + e.getMessage(), 255, 0, 0);
                } catch (Exception e) {
                    // System.err.println("Unexpected Exception");
                    G.indicatorString.append("[!] Err!");
                    // e.printStackTrace();
                    // G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker("Err: " + e.getMessage(), 255, 0, 0);
                }
                if (rc.getRoundNum() != r) {
                    // System.err.println("Bytecode overflow! (Round " + r + ", " + rc.getType() + ", " + rc.getLocation() + ")");
                    G.indicatorString.append("[!] BYTE=").append(r);
                    // G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker("Bytecode!", 255, 0, 255);
                }
                rc.setIndicatorString(G.indicatorString.toString());
                G.indicatorString = new StringBuilder();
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
