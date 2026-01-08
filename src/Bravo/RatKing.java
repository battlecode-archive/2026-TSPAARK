package Bravo;

import battlecode.common.*;

public class RatKing {
    public static final boolean ENABLE_INDICATORS = true;

    /**
     * State machine of rat king. Documentation here!!!
     */
    private enum Mode {
        /** Focus on exploring the map with rats */
        EXPLORE(0, 255, 0, "EXPL"),
        /** Respond to detected enemy cats, possibly with suicide missions */
        DEFEND_CAT(255, 0, 0, "DCAT"),
        /** Protect existing rats from threats */
        DEFEND_RAT(255, 0, 255, "DRAT"),
        /** Move the RatKing to a more advantageous position */
        REPOSITION(0, 0, 255, "REPO");

        public final int r, g, b;
        public final String shortname;

        Mode(int r, int g, int b, String shortname) {
            this.r = r;
            this.g = g;
            this.b = b;
            this.shortname = shortname;
        }
    }

    private static Mode mode = Mode.EXPLORE;

    public static void run() throws Exception {
        runPre();
        G.indicatorString.append("CHK_").append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE -> checkExplore();
            case DEFEND_CAT -> checkDefendCat();
            case DEFEND_RAT -> checkDefendRat();
            case REPOSITION -> checkReposition();
        }
        G.indicatorString.append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE -> runExplore();
            case DEFEND_CAT -> runDefendCat();
            case DEFEND_RAT -> runDefendRat();
            case REPOSITION -> runReposition();
        }
        runPost();
    }

    // pre

    private static void runPre() throws Exception {
        int encodedLocation = Comms.packLocation8(G.me);
        G.rc.writeSharedArray(0, encodedLocation);
        tryInitialExplore();
    }

    // state machine mode change

    private static void checkExplore() throws Exception {}

    private static void checkDefendCat() throws Exception {}

    private static void checkDefendRat() throws Exception {}

    private static void checkReposition() throws Exception {}

    // state machine execution

    private static void runExplore() throws Exception {}

    private static void runDefendCat() throws Exception {}

    private static void runDefendRat() throws Exception {}

    private static void runReposition() throws Exception {}

    // post

    private static void runPost() throws Exception {
        // Set mode indicators AFTER moving
        if (G.ENABLE_INDICATORS) {
            G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);
        }
    }

    // spawning explore rats

    private static int initialRatsSpawned = 0;
    private static boolean[] hasExploredDirection = new boolean[G.DIRECTIONS.length];
    private static boolean[] isDirectionSafe = new boolean[G.DIRECTIONS.length];

    private static void tryInitialExplore() throws Exception {
        if (initialRatsSpawned < 4) {
            Direction dir = G.CARDINAL_DIRECTIONS[initialRatsSpawned];
            if (canSpawn(dir)) {
                if (!isDirectionBlocked(dir, 5)) {
                    spawn(dir);
                    hasExploredDirection[dir.ordinal()] = true;
                } else {
                    Direction longestDiagonal = findLongestUnexploredDiagonal();
                    if (longestDiagonal != null && canSpawn(longestDiagonal)) {
                        spawn(longestDiagonal);
                        hasExploredDirection[longestDiagonal.ordinal()] = true;
                    }
                }
            }
            initialRatsSpawned++;

            G.indicatorString.append("DirExp=[");
            for (int i = 0; i < G.DIRECTIONS.length; i++) {
                G.indicatorString.append(hasExploredDirection[i] ? "1" : "0");
            }
            G.indicatorString.append("] DirSafe=[");
            for (int i = 0; i < G.DIRECTIONS.length; i++) {
                G.indicatorString.append(isDirectionSafe[i] ? "1" : "0");
            }
            G.indicatorString.append("] ");
        }
    }

    private static boolean isDirectionBlocked(Direction dir, int distance) throws Exception {
        for (int i = 1; i <= distance; i++) {
            MapLocation targetLocation = new MapLocation(G.me.x + dir.dx * i, G.me.y + dir.dy * i);
            if (!G.rc.canSenseLocation(targetLocation) || G.rc.senseMapInfo(targetLocation).isWall()) {
                return true;
            }
        }
        return false;
    }

    private static Direction findLongestUnexploredDiagonal() throws Exception {
        Direction bestDir = Direction.CENTER;
        int maxDist = -1;

        MapLocation me = G.rc.getLocation();
        int mapWidth = G.rc.getMapWidth();
        int mapHeight = G.rc.getMapHeight();

        for (Direction dir : G.DIAGONAL_DIRECTIONS) {
            // Ensure the direction is one that can be ordered and is not CENTER
            if (dir.ordinal() < G.DIRECTIONS.length && !hasExploredDirection[dir.ordinal()]) {
                int dist = switch (dir) {
                    case NORTHEAST -> Math.min(mapWidth - 1 - me.x, mapHeight - 1 - me.y);
                    case SOUTHEAST -> Math.min(mapWidth - 1 - me.x, me.y);
                    case SOUTHWEST -> Math.min(me.x, me.y);
                    case NORTHWEST -> Math.min(me.x, mapHeight - 1 - me.y);
                    default -> 0;
                };

                if (dist > maxDist) {
                    maxDist = dist;
                    bestDir = dir;
                }
            }
        }
        return bestDir;
    }

    private static boolean canSpawn(Direction dir) {
        return G.rc.canBuildRat(G.me.add(dir).add(dir));
    }

    private static void spawn(Direction dir) throws Exception {
        G.rc.buildRat(G.me.add(dir).add(dir));
    }
}
