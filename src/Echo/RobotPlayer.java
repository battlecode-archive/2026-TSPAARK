package Echo;

import battlecode.common.*;

public class RobotPlayer {

    public static void run(RobotController rc) throws GameActionException {
        try {
            G.init(rc);
            POI.init();
            G.indicatorString.append("INIT=").append(Clock.getBytecodeNum()).append(' ');
            final MapLocation initialRushTarget = POI.getSymmetricalLocation(G.spawn, 2);
            final boolean isRush = G.roundSpawned < RatSoldierRush.RUSH_ROUND_THRESHOLD && G.getChebyshevDistance(G.spawn, initialRushTarget) < RatSoldierRush.RUSH_DIST_THRESHOLD + 5;
            for (;; Clock.yield()) { // trololol
                int r = G.rc.getRoundNum();
                try {
                    G.updateTurn();
                    G.indicatorString.append("GLOBAL=").append(Clock.getBytecodeNum()).append(' ');
                    Comms.updateTurn();
                    G.indicatorString.append("COMM=").append(Clock.getBytecodeNum()).append(' ');
                    POI.updateTurn();
                    G.indicatorString.append("POI=").append(Clock.getBytecodeNum()).append(' ');
                    if (rc.isBeingCarried()) {
                        // help combat micro by adding opponent bots that might not be seen by others
                        RobotInfo opponent = G.rc.senseRobotAtLocation(G.me);
                        int health = opponent.getHealth();
                        int cheese = opponent.getRawCheeseAmount();
                        int direction = opponent.getDirection().ordinal();
                        int data = (cheese << 11) | (health << 4) | direction;
                        G.rc.squeak(Comms.constructMessage(Comms.MessageType.CARRIED, data));
                    } else {
                        switch (rc.getType()) {
                            case RAT_KING -> RatKing.run();
                            case BABY_RAT -> {
                                // rush rats can re-enter rush mode if they see a king later
                                // this is NOT a bug (ok well it WAS, now it's a feature)
                                // rush rats tend to stay clumped for a little bit after calling off the rush
                                // if they see a king (which they probably will if they overshot the king)
                                // they can re-enter rush mode and obliterate the king with hyper-aggressiveness
                                // on small maps we delay the rush to let the opponent bots disperse a bit so we can get
                                // a combat advantage when we reach the king
                                if (isRush && (G.getChebyshevDistance(G.spawn, initialRushTarget) > 10 || G.round > 10))
                                    RatSoldierRush.run();
                                else
                                    RatSoldier.run();
                            }
                            default -> {
                            }
                        }
                    }
                    POI.updateEndTurn();
                    G.indicatorString.append("POI=").append(Clock.getBytecodeNum()).append(' ');
                } catch (GameActionException e) {
                    System.err.println("Unexpected GameActionException");
                    G.indicatorString.append("[!] GAErr!");
                    e.printStackTrace();
                    G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker(G.me.toString() + " GAEr: " + e.getMessage(), 255, 0, 0);
                } catch (Exception e) {
                    System.err.println("Unexpected Exception");
                    G.indicatorString.append("[!] Err!");
                    e.printStackTrace();
                    G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker(G.me.toString() + " Err: " + e.getMessage(), 255, 0, 0);
                }
                if (rc.getRoundNum() != r) {
                    System.err.println("Bytecode overflow! (Round " + r + ", " + G.rc.getType() + ", " + G.rc.getLocation() + ")");
                    G.indicatorString.append("[!] BYTE=").append(r);
                    G.rc.setIndicatorLine(new MapLocation(0, 0), G.rc.getLocation(), 255, 0, 0);
                    G.rc.setTimelineMarker(G.me.toString() + " Bytecode!", 255, 0, 255);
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
