package nothingbot_spaarktemplate;

import battlecode.common.*;

public class RobotPlayer {
    public static void updateInfo() throws Exception {
        // every time we move, and every round
        G.me = G.rc.getLocation();
        G.allyRobots = G.rc.senseNearbyRobots(-1, G.team);
        G.opponentRobots = G.rc.senseNearbyRobots(-1, G.opponentTeam);
        G.cats = G.rc.senseNearbyRobots(-1, Team.NEUTRAL); // seems like a waste of bytecode
        G.allyRobotsString = new StringBuilder();
        for (int i = G.allyRobots.length; --i >= 0;) {
            G.allyRobotsString.append(G.allyRobots[i].location.toString());
        }
        G.opponentRobotsString = new StringBuilder();
        for (int i = G.opponentRobots.length; --i >= 0;) {
            G.opponentRobotsString.append(G.opponentRobots[i].location.toString());
        }
        G.nearbyMapInfos = G.rc.senseNearbyMapInfos();
    }

    public static void updateMove() throws Exception {
        // every time we move
        updateInfo();
        Motion.lastVisitedLocations.append(G.me.toString());
        switch (Motion.lastVisitedLocations.length() % 8) {
            case 6:
                Motion.lastVisitedLocations.append("  ");
                break;
            case 7:
                Motion.lastVisitedLocations.append(" ");
                break;
        }
    }

    public static void updateRound() throws Exception {
        // every round
        G.round = G.rc.getRoundNum();
        updateInfo();
        // UPDATE POI HERE
        // UPDATE POI HERE
        // UPDATE POI HERE
        // UPDATE POI HERE
    }

    public static void run(RobotController rc) throws Exception {
        try {
            // big init thing
            G.rc = rc;
            Random.state = G.rc.getID() * 0x2bda6bc + 0x9734e9;
            G.mapWidth = G.rc.getMapWidth();
            G.mapHeight = G.rc.getMapHeight();
            G.mapCenter = new MapLocation(G.mapWidth / 2, G.mapHeight / 2);
            G.mapArea = G.mapWidth * G.mapHeight;
            G.team = G.rc.getTeam();
            G.opponentTeam = G.team.opponent();
            G.roundSpawned = G.rc.getRoundNum();
            G.indicatorString = new StringBuilder();
            updateInfo();
            // init bytecode count
            G.indicatorString.append("INIT " + Clock.getBytecodeNum() + " ");
            while (true) {
                int r = G.rc.getRoundNum();
                try {
                    updateRound();
                    // BOT CODE GOES HERE
                    // BOT CODE GOES HERE
                    // BOT CODE GOES HERE
                    // BOT CODE GOES HERE
                    // BOT CODE GOES HERE
                    G.rc.setIndicatorString(G.indicatorString.toString());
                    G.indicatorString = new StringBuilder();
                } catch (GameActionException e) {
                    System.out.println("Unexpected GameActionException");
                    G.indicatorString.append(" GAErr!");
                    G.rc.setIndicatorString(G.indicatorString.toString());
                    G.indicatorString = new StringBuilder();
                    e.printStackTrace();
                } catch (Exception e) {
                    System.out.println("Unexpected Exception");
                    G.indicatorString.append(" Err!");
                    G.rc.setIndicatorString(G.indicatorString.toString());
                    G.indicatorString = new StringBuilder();
                    e.printStackTrace();
                }
                if (G.rc.getRoundNum() != r) {
                    System.err.println(
                            "Bytecode overflow! (Round " + r + ", " + G.rc.getType() + ", " + G.rc.getLocation() + ")");
                    G.indicatorString.append("BYTE=" + r + " ");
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
    }
}