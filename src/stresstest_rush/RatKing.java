package stresstest_rush;

import battlecode.common.*;

import java.util.ArrayList;
import java.util.List;

public class RatKing extends $Motion {

    private static boolean isFleeing = false;
    private static int turnsWithoutCat = 0;
    private static Direction lastCatDirection = null;
    private static int lastCatSightingTurn = 0;
    private static int nextMineToWriteIndex = 0;

    public static void run(RobotController rc) throws Exception {
        updateGlobals(); // Update global robot data

        // --- Distress Call Logic ---
        if (opponentRobots.length >= 2) {
            rc.writeSharedArray(KING_DISTRESS_SHARED_ARRAY_IDX, 1);
        } else {
            rc.writeSharedArray(KING_DISTRESS_SHARED_ARRAY_IDX, 0);
        }

        // --- Fleeing Logic Ported from Alfa ---
        if (cats.length > 0) {
            // A cat is visible, enter or continue fleeing state.
            isFleeing = true;
            turnsWithoutCat = 0;
            lastCatSightingTurn = rc.getRoundNum();
            MapLocation catLocation = cats[0].getLocation();
            lastCatDirection = me.directionTo(catLocation);
            if (rc.canPlaceDirt(me.add(lastCatDirection).add(lastCatDirection))) {
                rc.placeDirt(me.add(lastCatDirection).add(lastCatDirection));
            }

            rc.setIndicatorString("Fleeing from cat at " + catLocation);

            // Flee using bugnav
            if (rc.isMovementReady()) {
                if (rc.canMove(lastCatDirection.opposite())) {
                    rc.move(lastCatDirection.opposite());
                }
                bugnavAway(catLocation);
            }
        } else {
            // No cat is visible.
            if (isFleeing) {
                turnsWithoutCat++;
                if (turnsWithoutCat >= 3) {
                    isFleeing = false; // Stop fleeing after 3 turns with no cat.
                    rc.setIndicatorString("No longer fleeing");
                }
            }
        }

        // --- Existing Logic ---
        scout(); // Sense nearby tiles
        updateSymm(); // Update global symmetry status based on sensed tiles

        // Communicate current symmetry state via shared array
        int symmetryBits = 0;
        if (isRSYM) symmetryBits |= (1 << 2); // bit 2 for Rotational
        if (isVSYM) symmetryBits |= (1 << 1); // bit 1 for Vertical
        if (isHSYM) symmetryBits |= (1 << 0); // bit 0 for Horizontal
        rc.writeSharedArray(SYMMETRY_STATE_SHARED_ARRAY_IDX, symmetryBits);

        // Write King's location to shared array
        rc.writeSharedArray(KING_LOCATION_SHARED_ARRAY_IDX, intFromMapLocation(me, 4)); // Use accuracy 4 for king location

        // Debug indicators for King's current symmetry understanding
        rc.setIndicatorLine(me, getRSym(me), isRSYM ? 0 : 255, 0, isRSYM ? 255 : 0);
        rc.setIndicatorLine(me, getVSym(me), isVSYM ? 0 : 255, isVSYM ? 255 : 0, 0);
        rc.setIndicatorLine(me, getHSym(me), isHSYM ? 255 : 0, isHSYM ? 0 : 255, 0);


        // Spawning Logic
        if (rc.isActionReady()) {
            int currentRatCost = rc.getCurrentRatCost();
            int currentCheese = rc.getGlobalCheese();

            // Spawn if we can afford it
            if (currentCheese >= currentRatCost && round < 30 || getNumSoldiers() < 8 || allyRobots.length < opponentRobots.length) {
                MapLocation[] symTargets = {getRSym(me), getVSym(me), getHSym(me)};
                boolean[] symmetryActive = {isRSYM, isVSYM, isHSYM};

                // Try to spawn for the next symmetry in the cycle, trying all 3 possibilities
                for (int i = 0; i < 3; i++) {
                    int symIdx = (nextSymmetryToSpawn + i) % 3;

                    if (symmetryActive[symIdx]) {
                        Direction idealDir = me.directionTo(symTargets[symIdx]);
                        if (idealDir == Direction.CENTER) {
                            idealDir = Direction.NORTH; // Fallback
                        }
                        Direction[] spawnDirs = {idealDir, idealDir.rotateLeft(), idealDir.rotateRight()};
                        
                        int spawnedSymmetryId = -1;

                        for (Direction spawnDir : spawnDirs) {
                            if (spawnDir == Direction.CENTER) continue;
                            MapLocation spawnLoc = me.add(spawnDir).add(spawnDir);
                            if (rc.canBuildRat(spawnLoc)) {
                                rc.buildRat(spawnLoc);
                                spawnedSymmetryId = symIdx;
                                break;
                            }
                        }

                        if (spawnedSymmetryId != -1) {
                            // Set counter for next turn's spawn
                            nextSymmetryToSpawn = (spawnedSymmetryId + 1) % 3;

                            // Squeak the assignment to the new soldier
                            int message = (KING_ASSIGNED_SYMMETRY_COMM_CODE << 5) | spawnedSymmetryId;
                            rc.squeak(message);
                            rc.setIndicatorString("Spawned rat for symm: " + spawnedSymmetryId);

                            return; // Action taken, end turn
                        }
                    }
                }
            }
        }

        if (!cheeseMines.isEmpty()) {
            if (nextMineToWriteIndex >= cheeseMines.size()) {
                nextMineToWriteIndex = 0; // Wrap around
            }
            MapLocation mineLocation = cheeseMines.get(nextMineToWriteIndex);
            int encodedMineLocation = intFromMapLocation(mineLocation, 2); // Using accuracy 2
            rc.writeSharedArray(CHEESE_MINE_SHARED_ARRAY_IDX, encodedMineLocation + 1); // Add 1 to avoid 0
            nextMineToWriteIndex++;
        }
    }
}