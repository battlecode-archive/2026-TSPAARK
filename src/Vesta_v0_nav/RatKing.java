package Vesta_v0_nav;

import battlecode.common.*;
import java.util.ArrayList;
import java.util.List;

public class RatKing extends $Comms {

    private static Mode currentMode = Mode.EXPLORE; // Default mode
    private static boolean initialRatsSpawned = false;

    // Tracking variables for exploration and safety
    // The size of these arrays will correspond to the number of possible directions in $Global.DIRECTIONS (8 directions)
    private static boolean[] hasExploredDirection = new boolean[$Global.DIRECTIONS.length];
    private static boolean[] isDirectionSafe = new boolean[$Global.DIRECTIONS.length];
    private static List<MapLocation> knownCheeseMines = new ArrayList<>();

    public static void run(RobotController rc) throws GameActionException {
        // PRE MODE BLOCK
        if (!initialRatsSpawned) {
            spawnInitialRats(rc);
            initialRatsSpawned = true;

            indicatorString.append("DirExp=[");
            for (int i = 0; i < $Global.DIRECTIONS.length; i++) {
                indicatorString.append(hasExploredDirection[i] ? "1" : "0");
            }
            indicatorString.append("] DirSafe=[");
            for (int i = 0; i < $Global.DIRECTIONS.length; i++) {
                indicatorString.append(isDirectionSafe[i] ? "1" : "0");
            }
            indicatorString.append("] ");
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

    private static void spawnInitialRats(RobotController rc) throws GameActionException {
        Direction[] cardinals = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
        for (Direction dir : cardinals) {
            if (canSpawn(dir)) {
                if (!isDirectionBlocked(rc, dir, 4)) {
                    spawn(dir);
                    try {
                        hasExploredDirection[$Global.dirOrd(dir)] = true;
                    } catch (Exception e) {
                        // Should not happen as cardinals are in $Global.DIRECTIONS
                        System.out.println("Error marking cardinal direction as explored: " + e.getMessage());
                    }
                } else {
                    Direction longestDiagonal = findLongestUnexploredDiagonal(rc);
                    if (longestDiagonal != null && canSpawn(longestDiagonal)) {
                        spawn(longestDiagonal);
                        try {
                            hasExploredDirection[$Global.dirOrd(longestDiagonal)] = true;
                        } catch (Exception e) {
                            // Should not happen as diagonals are in $Global.DIRECTIONS
                            System.out.println("Error marking diagonal direction as explored: " + e.getMessage());
                        }
                    }
                }
            }
        }
    }

    private static boolean isDirectionBlocked(RobotController rc, Direction dir, int distance) throws GameActionException {
        for (int i = 1; i <= distance; i++) {
            MapLocation targetLocation = new MapLocation(me.x + dir.dx * i, me.y + dir.dy * i);
            if (!rc.onTheMap(targetLocation) || rc.senseMapInfo(targetLocation).isWall()) {
                return true;
            }
        }
        return false;
    }

    private static Direction findLongestUnexploredDiagonal(RobotController rc) throws GameActionException {
        Direction bestDir = Direction.CENTER;
        int maxDist = -1;

        Direction[] diagonals = {Direction.NORTHEAST, Direction.SOUTHEAST, Direction.SOUTHWEST, Direction.NORTHWEST};
        MapLocation me = rc.getLocation();
        int mapWidth = rc.getMapWidth();
        int mapHeight = rc.getMapHeight();

        for (Direction dir : diagonals) {
            try {
                // Ensure the direction is one that can be ordered and is not CENTER
                if ($Global.dirOrd(dir) < $Global.DIRECTIONS.length && !hasExploredDirection[$Global.dirOrd(dir)]) {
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
            } catch (Exception e) {
                // Should not happen if logic for $Global.dirOrd is correct
                System.out.println("Error in findLongestUnexploredDiagonal: " + e.getMessage());
            }
        }
        return bestDir;
    }

    // Define the different operational modes for the RatKing
    private enum Mode {
        EXPLORE,        // Focus on exploring the map with rats
        DEFEND_CAT,     // Respond to detected enemy cats, possibly with suicide missions
        DEFEND_RAT,     // Protect existing rats from threats
        REPOSITION      // Move the RatKing to a more advantageous position
    }

    private static boolean canSpawn(Direction dir) {
        return rc.canBuildRat(me.add(dir).add(dir));
    }

    private static void spawn(Direction dir) throws GameActionException {
        rc.buildRat(me.add(dir).add(dir));
    }
}