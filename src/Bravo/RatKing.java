package Bravo;

import battlecode.common.*;

public class RatKing {
    // Define the different operational modes for the RatKing
    private enum Mode {
        EXPLORE,        // Focus on exploring the map with rats
        DEFEND_CAT,     // Respond to detected enemy cats, possibly with suicide missions
        DEFEND_RAT,     // Protect existing rats from threats
        REPOSITION      // Move the RatKing to a more advantageous position
    }

    private static Mode currentMode = Mode.EXPLORE; // Default mode
    private static int initialRatsSpawned = 0;

    // Tracking variables for exploration and safety
    // The size of these arrays will correspond to the number of possible directions in DIRECTIONS (8 directions)
    private static boolean[] hasExploredDirection = new boolean[G.DIRECTIONS.length];
    private static boolean[] isDirectionSafe = new boolean[G.DIRECTIONS.length];

    public static void run(RobotController rc) throws Exception {
        // PRE MODE BLOCK
        int encodedLocation = Comms.packLocation8(G.me);
        rc.writeSharedArray(0, encodedLocation);
        if (initialRatsSpawned < 4) {
            spawnInitialRats(rc);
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

        // MODE BLOCK
        // This block contains the main logic for each mode
        switch (currentMode) {
            case EXPLORE:
                // Logic for exploring the map
                break;
            case DEFEND_CAT:
                // Logic for defending against cats
                break;
            case DEFEND_RAT:
                // Logic for defending rats (e.g., from traps, enemy units)
                break;
            case REPOSITION:
                // Logic for moving the RatKing to a new strategic position
                break;
        }

        // POST MODE BLOCK
        // This block runs after the main mode logic
        // Can be used for common cleanup, updating global state, or bytecode management
    }

    private static void spawnInitialRats(RobotController rc) throws Exception {
        Direction dir = G.CARDINAL_DIRECTIONS[initialRatsSpawned];
        if (canSpawn(dir)) {
            if (!isDirectionBlocked(rc, dir, 5)) {
                spawn(dir);
                hasExploredDirection[dir.ordinal()] = true;
            } else {
                Direction longestDiagonal = findLongestUnexploredDiagonal(rc);
                if (longestDiagonal != null && canSpawn(longestDiagonal)) {
                    spawn(longestDiagonal);
                    hasExploredDirection[longestDiagonal.ordinal()] = true;
                }
            }
        }
    }

    private static boolean isDirectionBlocked(RobotController rc, Direction dir, int distance) throws Exception {
        for (int i = 1; i <= distance; i++) {
            MapLocation targetLocation = new MapLocation(G.me.x + dir.dx * i, G.me.y + dir.dy * i);
            if (!rc.canSenseLocation(targetLocation) || rc.senseMapInfo(targetLocation).isWall()) {
                return true;
            }
        }
        return false;
    }

    private static Direction findLongestUnexploredDiagonal(RobotController rc) throws Exception {
        Direction bestDir = Direction.CENTER;
        int maxDist = -1;

        MapLocation me = rc.getLocation();
        int mapWidth = rc.getMapWidth();
        int mapHeight = rc.getMapHeight();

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