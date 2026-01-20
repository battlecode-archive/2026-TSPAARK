package DeltaCharlie;

import Charlie.Comms;
import Charlie.G;
import Charlie.Motion;
import Charlie.POI;
import Charlie.ZArrayList;
import Charlie.ZLocationSet;
import Charlie.ZRandom;
import battlecode.common.*;

public class RatKirk {
    public static final boolean ENABLE_INDICATORS = true;

    /**
     * State machine of rat king. Documentation here!!!
     */
    private enum Mode {
        /**
         * Default state. Active when no cats or enemy rats are detected.<br>
         * - Spawns Baby Rats up to a limit (12 before round 200, 8 after)<br>
         * - Builds a 3-tile wide dirt wall if a cat was sighted in the last 50 rounds
         */
        EXPLORE(0, 255, 0, "EXPL"), // lime
        /**
         * Active when any cat is visible. - Moves one step directly away from the nearest cat.<br>
         * - Places a Cat Trap (or Dirt if trap fails) 2 tiles towards the cat <br>
         * - Returns to EXPLORE after 3 turns with no cats visible
         */
        DEFEND_CAT(255, 0, 0, "D_CAT"), // red
        /**
         * Active when enemy robots are visible, but no cats are.<br>
         * - Moves one step directly away from the nearest enemy robot<br>
         * - If outnumbered, spawns a Baby Rat<br>
         * - Otherwise, places a Rat Trap near the enemy<br>
         * - Returns to EXPLORE when no enemies are visible
         */
        DEFEND_RAT(255, 0, 255, "D_RAT"); // magenta

        // NOTE: New king location indicators are orange (255, 180, 0) and (255, 100, 0)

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
    private static int targetSoldierCount;

    public static void run() throws GameActionException {
        runPre();
        Charlie.G.indicatorString.append("CHK_").append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE -> checkExplore();
            case DEFEND_CAT -> checkDefendCat();
            case DEFEND_RAT -> checkDefendRat();
        }
        Charlie.G.indicatorString.append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE -> runExplore();
            case DEFEND_CAT -> runDefendCat();
            case DEFEND_RAT -> runDefendRat();
        }
        runPost();
    }

    /* -------- COMMON -------- */

    private static boolean isFleeing = false;
    private static int turnsWithoutCat = 0;
    private static Direction lastCatDirection = null;
    private static int lastCatSightingTurn = 0;
    private static boolean hasSeenCat = false;

    private static void tryPickupCheese() throws GameActionException {
        for (MapInfo mapInfo : Charlie.G.visibleMapInfos) {
            if (mapInfo.getCheeseAmount() > 0) {
                if (Charlie.G.rc.canPickUpCheese(mapInfo.getMapLocation())) {
                    Charlie.G.rc.pickUpCheese(mapInfo.getMapLocation());
                }
            }
        }
    }

    /* -------- PRE -------- */

    public static final int KING_SPAM_START_ROUND = 1900; // OPTNET_PARAM
    public static final int KING_SPAM_MIN_CHEESE = 1000; // OPTNET_PARAM
    public static final int KING_SPAM_MIN_CHEESE_RATE = 10; // OPTNET_PARAM
    private static int kingIndex = -1;
    private static int mineWriteIndex = 0;
    private static int lastNumKings = 0;
    private static int remoteMinePairValidCounter = 0;
    private static MapLocation potentialNewKingLocation = null;

    private static void runPre() throws GameActionException {
        if (Charlie.G.round <= Charlie.G.roundSpawned + 1) {
            // This is our first turn as a king. Stop the spam.
            Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION, 0);
            Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION + 1, 0);
        }

        runComms();

        if (!Charlie.G.cats.isEmpty()) {
            hasSeenCat = true;
        }

        targetSoldierCount = 16;
        if (Charlie.G.rc.getRoundNum() < 50) {
            targetSoldierCount = 20;
        } else if (Charlie.G.rc.getGlobalCheese() < 500) {
            targetSoldierCount = 8;
        } else if (Charlie.G.rc.getGlobalCheese() < 2000) {
            targetSoldierCount = 16;
        } else {
            targetSoldierCount = 16 + (Charlie.G.rc.getGlobalCheese() - 2000) / 1000 * 4;
        }
        targetSoldierCount += (Charlie.Comms.kingCount - 1) * 8;
        Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.TARGET_SOLDIER_COUNT, targetSoldierCount);

        tryPickupCheese();
    }

    private static void runComms() throws GameActionException {
        // allocating kings to array
        switch (Charlie.G.round % 3) {
            case 0 -> {
                // kings allocate themselves
                kingIndex = -1;
                for (int i = -1; ++i < Charlie.Comms.ArrayLocation.KING_LOCATION_LENGTH;) {
                    if (Charlie.G.rc.readSharedArray(i + Charlie.Comms.ArrayLocation.KING_LOCATION_START) == 0) {
                        kingIndex = i;
                        // add a bit to avoid 0
                        Charlie.G.rc.writeSharedArray(i + Charlie.Comms.ArrayLocation.KING_LOCATION_START, Charlie.Comms.packLocation8(Charlie.G.me) | 0b100000000);
                        break;
                    }
                }
            }
            // case 1 handled in updateTurn()
            case 2 -> {
                // king clears array
                for (int i = Charlie.Comms.ArrayLocation.KING_LOCATION_LENGTH; --i >= 0;) {
                    Charlie.G.rc.writeSharedArray(i + Charlie.Comms.ArrayLocation.KING_LOCATION_START, 0);
                }
            }
        }

        // rotating cheese
        if (!Charlie.POI.cheeseMines.isEmpty() && kingIndex >= 0) {
            // 7th bit ensures >0
            mineWriteIndex %= Charlie.POI.cheeseMines.size();
            MapLocation loc = Charlie.POI.cheeseMines.get(mineWriteIndex++);
            int wrIndex = Charlie.Comms.ArrayLocation.KING_MINE_BROADCAST_START + kingIndex * 2;
            Charlie.G.rc.writeSharedArray(wrIndex, loc.x | 0b1000000);
            Charlie.G.rc.writeSharedArray(wrIndex + 1, loc.y);
        }

        // Create lots of kings and spawn rats if possible after round 1900
        // only do this if you're the first king (if that king dies a new king becomes the first king btw)
        if (Charlie.G.round >= KING_SPAM_START_ROUND && Charlie.G.rc.getAllCheese() > KING_SPAM_MIN_CHEESE && Charlie.G.cheeseRate > KING_SPAM_MIN_CHEESE_RATE && kingIndex == 0 && Charlie.Comms.kingCount < 2 && Charlie.G.round < 1200) {
            Charlie.G.indicatorString.append("KING_SPAM ");
            // update location when new king is made
            if (Charlie.Comms.kingCount > lastNumKings && Charlie.Comms.kingCount < 5) {
                Charlie.G.indicatorString.append("NEW_KING_LOCATION ");
                Charlie.G.rc.setTimelineMarker("New king location", 255, 180, 0);
                // first try to place near king within vision radius so it won't be obstructed
                // oh no the bytecode
                MapLocation newLoc = getNewKingLocationCodegen();
                Charlie.G.indicatorString.append("LOC_GEN=").append(Clock.getBytecodeNum()).append(" ");
                if (newLoc == null) {
                    newLoc = Charlie.G.getClosest(Charlie.POI.cheeseMines.getKeys());
                }
                if (newLoc == null) {
                    Charlie.G.indicatorString.append("KING_SPAM_FAIL! ");
                    // last ditch just put it on self and hope it works
                    Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION, Charlie.G.me.x | 0b1000000);
                    Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION + 1, Charlie.G.me.y);
                    if (ENABLE_INDICATORS) {
                        Charlie.G.setIndicatorDotSafe(Charlie.G.me, 255, 100, 0);
                    }
                } else {
                    Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION, newLoc.x);
                    Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION + 1, newLoc.y);
                    if (ENABLE_INDICATORS) {
                        Charlie.G.setIndicatorDotSafe(newLoc, 255, 100, 0);
                        Charlie.G.setIndicatorLineSafe(Charlie.G.me, newLoc, 255, 100, 0);
                    }
                }
            }
            if (Charlie.Comms.kingCount > lastNumKings && Charlie.Comms.kingCount == 5) {
                // ok thats enough
                // i have no idea if this will work as intended this whole thing is jank
                Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION, 0);
                Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION + 1, 0);
            }
            lastNumKings = Charlie.Comms.kingCount;
        }

        // Emergency new king logic
        if (Charlie.G.rc.readSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION) == 0 && Charlie.G.rc.getHealth() < 100 && Charlie.G.rc.getAllCheese() > 1000 && Charlie.Comms.kingCount == 1) {
            MapLocation closestMine = null;
            int minDistSq = Integer.MAX_VALUE;

            for (int i = 0; i < Charlie.POI.cheeseMines.size(); i++) {
                MapLocation mine = Charlie.POI.cheeseMines.get(i);
                int distSq = Charlie.G.me.distanceSquaredTo(mine);
                if (distSq < minDistSq) {
                    minDistSq = distSq;
                    closestMine = mine;
                }
            }

            if (closestMine != null) {
                Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION, closestMine.x);
                Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION + 1, closestMine.y);
                if (ENABLE_INDICATORS) {
                    Charlie.G.setIndicatorDotSafe(closestMine, 255, 100, 0); // Orange indicator for new king location
                }
                remoteMinePairValidCounter = 0;
                potentialNewKingLocation = null;
                return; // Early exit from runComms if an emergency king location is set.
            }
        }
        // Check for remote mine pairs to set up a new king
        boolean foundValidPair = false;
        MapLocation newPotentialLocation = null;
        if (Charlie.Comms.kingCount < 5 && Charlie.G.rc.readSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION) == 0 && (Charlie.G.round < 1200 || Charlie.Comms.kingCount < 2)) {
            if (Charlie.POI.cheeseMines.size() >= 2) {
                int chebyshevModifier = (Charlie.G.rc.getAllCheese() - 1500) / 500;
                for (int i = 0; i < Charlie.POI.cheeseMines.size(); i++) {
                    for (int j = i + 1; j < Charlie.POI.cheeseMines.size(); j++) {
                        MapLocation mine1 = Charlie.POI.cheeseMines.get(i);
                        MapLocation mine2 = Charlie.POI.cheeseMines.get(j);

                        // Check if mines are close to each other
                        if (Charlie.G.getChebyshevDistance(mine1, mine2) < 30 + chebyshevModifier && Charlie.G.rc.getGlobalCheese() > 1500 + Charlie.Comms.kingCount * 1000) {
                            boolean allKingsFar = true;
                            // Check if both mines are far from ALL kings
                            // Also check our own location
                            if (Charlie.G.getChebyshevDistance(mine1, Charlie.G.me) <= 20 - chebyshevModifier || Charlie.G.getChebyshevDistance(mine2, Charlie.G.me) <= 20 - chebyshevModifier) {
                                allKingsFar = false;
                            } else {
                                for (int k = 0; k < Charlie.Comms.kingCount; k++) {
                                    MapLocation kingLoc = Charlie.Comms.kings[k];
                                    if (kingLoc != null) {
                                        if (Charlie.G.getChebyshevDistance(mine1, kingLoc) <= 15 - chebyshevModifier || Charlie.G.getChebyshevDistance(mine2, kingLoc) <= 15 - chebyshevModifier) {
                                            allKingsFar = false;
                                            break;
                                        }
                                    }
                                }
                            }

                            if (allKingsFar) {
                                foundValidPair = true;
                                newPotentialLocation = mine1;
                                break;
                            }
                        }
                    }
                    if (foundValidPair) {
                        break;
                    }
                }
            }
        }

        if (foundValidPair) {
            if (potentialNewKingLocation != null && potentialNewKingLocation.equals(newPotentialLocation)) {
                remoteMinePairValidCounter++;
            } else {
                potentialNewKingLocation = newPotentialLocation;
                remoteMinePairValidCounter = 1;
            }
        } else {
            potentialNewKingLocation = null;
            remoteMinePairValidCounter = 0;
        }

        if (remoteMinePairValidCounter >= 3) {
            // Found a good spot. Broadcast it for a new king.
            Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION, potentialNewKingLocation.x);
            Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.NEW_KING_LOCATION + 1, potentialNewKingLocation.y);
            if (ENABLE_INDICATORS) {
                Charlie.G.setIndicatorDotSafe(potentialNewKingLocation, 255, 100, 0);
            }
            remoteMinePairValidCounter = 0;
            potentialNewKingLocation = null;
        }

        // symmetry sync
        int currentSymmetrySync = Charlie.G.rc.readSharedArray(Charlie.Comms.ArrayLocation.SYMMETRY_FLAG);
        int newSymmetrySync = (Charlie.POI.knownSymmetry + 1) << 3 | (Charlie.POI.symmetry[0] ? 1 : 0) << 2 | (Charlie.POI.symmetry[1] ? 1 : 0) << 1 | (Charlie.POI.symmetry[0] ? 1 : 0);
        if (currentSymmetrySync != newSymmetrySync)
            Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.SYMMETRY_FLAG, newSymmetrySync);

        // opponent sync
        int row = Charlie.G.round % 5;
        int r = row * 5;
        Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.KING_OPP_BROADCAST_START, row << 5 | Charlie.POI.opponentSectors[r++] & 0b11111);
        Charlie.G.rc.writeSharedArray(Charlie.Comms.ArrayLocation.KING_OPP_BROADCAST_START + 1, (Charlie.POI.opponentSectors[r++] & 0b11111) << 5 | Charlie.POI.opponentSectors[r++] & 0b11111);
        Charlie.G.rc.writeSharedArray(Comms.ArrayLocation.KING_OPP_BROADCAST_START + 2, (Charlie.POI.opponentSectors[r++] & 0b11111) << 5 | Charlie.POI.opponentSectors[r++] & 0b11111);
    }

    private static MapLocation getNewKingLocationCodegen() throws GameActionException {
        ZLocationSet locs = new ZLocationSet();
        locs.add(1, 6);
        locs.add(2, 6);
        locs.add(3, 6);
        locs.add(4, 6);
        locs.add(5, 6);
        locs.add(6, 1);
        locs.add(6, 2);
        locs.add(6, 3);
        locs.add(6, 4);
        locs.add(6, 5);
        locs.add(1, 0);
        locs.add(2, 0);
        locs.add(3, 0);
        locs.add(4, 0);
        locs.add(5, 0);
        locs.add(0, 1);
        locs.add(0, 2);
        locs.add(0, 3);
        locs.add(0, 4);
        locs.add(0, 5);
        int w = Charlie.G.mapWidth, m = Charlie.G.me.y * w + Charlie.G.me.x;
        if (((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-3, -4)) || Charlie.G.mapData[m + -4 * w + -3].isWall()) && (locs.remove(1, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-2, -4)) || Charlie.G.mapData[m + -4 * w + -2].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-1, -4)) || Charlie.G.mapData[m + -4 * w + -1].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(0, -4)) || Charlie.G.mapData[m + -4 * w].isWall()) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(1, -4)) || Charlie.G.mapData[m + -4 * w + 1].isWall()) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(2, -4)) || Charlie.G.mapData[m + -4 * w + 2].isWall()) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(3, -4)) || Charlie.G.mapData[m + -4 * w + 3].isWall()) && (locs.remove(5, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-4, -3)) || Charlie.G.mapData[m + -3 * w + -4].isWall()) && (locs.remove(0, 1) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-3, -3)) || Charlie.G.mapData[m + -3 * w + -3].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(0, 1) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-2, -3)) || Charlie.G.mapData[m + -3 * w + -2].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && (locs.remove(0, 1) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-1, -3)) || Charlie.G.mapData[m + -3 * w + -1].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(0, -3)) || Charlie.G.mapData[m + -3 * w].isWall()) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(1, -3)) || Charlie.G.mapData[m + -3 * w + 1].isWall()) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(2, -3)) || Charlie.G.mapData[m + -3 * w + 2].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(3, -3)) || Charlie.G.mapData[m + -3 * w + 3].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(5, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(4, -3)) || Charlie.G.mapData[m + -3 * w + 4].isWall()) && (locs.remove(6, 1) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-4, -2)) || Charlie.G.mapData[m + -2 * w + -4].isWall()) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-3, -2)) || Charlie.G.mapData[m + -2 * w + -3].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-2, -2)) || Charlie.G.mapData[m + -2 * w + -2].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-1, -2)) || Charlie.G.mapData[m + -2 * w + -1].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(0, -2)) || Charlie.G.mapData[m + -2 * w].isWall()) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(1, -2)) || Charlie.G.mapData[m + -2 * w + 1].isWall()) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(2, -2)) || Charlie.G.mapData[m + -2 * w + 2].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(3, -2)) || Charlie.G.mapData[m + -2 * w + 3].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && (locs.remove(5, 0) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(4, -2)) || Charlie.G.mapData[m + -2 * w + 4].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-4, -1)) || Charlie.G.mapData[m + -1 * w + -4].isWall()) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-3, -1)) || Charlie.G.mapData[m + -1 * w + -3].isWall()) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-2, -1)) || Charlie.G.mapData[m + -1 * w + -2].isWall()) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(2, -1)) || Charlie.G.mapData[m + -1 * w + 2].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(3, -1)) || Charlie.G.mapData[m + -1 * w + 3].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(4, -1)) || Charlie.G.mapData[m + -1 * w + 4].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-4, 0)) || Charlie.G.mapData[m + -4].isWall()) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-3, 0)) || Charlie.G.mapData[m + -3].isWall()) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-2, 0)) || Charlie.G.mapData[m + -2].isWall()) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(2, 0)) || Charlie.G.mapData[m + 2].isWall()) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(3, 0)) || Charlie.G.mapData[m + 3].isWall()) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(4, 0)) || Charlie.G.mapData[m + 4].isWall()) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-4, 1)) || Charlie.G.mapData[m + 1 * w + -4].isWall()) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-3, 1)) || Charlie.G.mapData[m + 1 * w + -3].isWall()) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-2, 1)) || Charlie.G.mapData[m + 1 * w + -2].isWall()) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(2, 1)) || Charlie.G.mapData[m + 1 * w + 2].isWall()) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(3, 1)) || Charlie.G.mapData[m + 1 * w + 3].isWall()) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(4, 1)) || Charlie.G.mapData[m + 1 * w + 4].isWall()) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-4, 2)) || Charlie.G.mapData[m + 2 * w + -4].isWall()) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-3, 2)) || Charlie.G.mapData[m + 2 * w + -3].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-2, 2)) || Charlie.G.mapData[m + 2 * w + -2].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-1, 2)) || Charlie.G.mapData[m + 2 * w + -1].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(0, 2)) || Charlie.G.mapData[m + 2 * w].isWall()) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(1, 2)) || Charlie.G.mapData[m + 2 * w + 1].isWall()) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(2, 2)) || Charlie.G.mapData[m + 2 * w + 2].isWall()) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(3, 2)) || Charlie.G.mapData[m + 2 * w + 3].isWall()) && (locs.remove(5, 6) || true) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(4, 2)) || Charlie.G.mapData[m + 2 * w + 4].isWall()) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-4, 3)) || Charlie.G.mapData[m + 3 * w + -4].isWall()) && (locs.remove(0, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-3, 3)) || Charlie.G.mapData[m + 3 * w + -3].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(0, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-2, 3)) || Charlie.G.mapData[m + 3 * w + -2].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && (locs.remove(0, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-1, 3)) || Charlie.G.mapData[m + 3 * w + -1].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(0, 3)) || Charlie.G.mapData[m + 3 * w].isWall()) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(1, 3)) || Charlie.G.mapData[m + 3 * w + 1].isWall()) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(2, 3)) || Charlie.G.mapData[m + 3 * w + 2].isWall()) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && (locs.remove(6, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(3, 3)) || Charlie.G.mapData[m + 3 * w + 3].isWall()) && (locs.remove(5, 6) || true) && (locs.remove(6, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(4, 3)) || Charlie.G.mapData[m + 3 * w + 4].isWall()) && (locs.remove(6, 5) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-3, 4)) || Charlie.G.mapData[m + 4 * w + -3].isWall()) && (locs.remove(1, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-2, 4)) || Charlie.G.mapData[m + 4 * w + -2].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(-1, 4)) || Charlie.G.mapData[m + 4 * w + -1].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(0, 4)) || Charlie.G.mapData[m + 4 * w].isWall()) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(1, 4)) || Charlie.G.mapData[m + 4 * w + 1].isWall()) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(2, 4)) || Charlie.G.mapData[m + 4 * w + 2].isWall()) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && false)
                || ((!Charlie.G.rc.onTheMap(Charlie.G.me.translate(3, 4)) || Charlie.G.mapData[m + 4 * w + 3].isWall()) && (locs.remove(5, 6) || true)))
            ; // remove the last && false to stop "dead code" warnings
        if (locs.isEmpty())
            return null;
        // non-codegen king exclusion (this is like 4k bytecode lmao)
        ZArrayList<MapLocation> ratKings = new ZArrayList<>(5);
        RobotInfo r;
        for (int i = Charlie.G.allyRobots.size(); --i >= 0;) {
            if ((r = Charlie.G.allyRobots.get(i)).getType() == UnitType.RAT_KING) {
                // oops relative
                ratKings.add(r.location.translate(-Charlie.G.me.x + 3, -Charlie.G.me.y + 3));
            }
        }
        ZLocationSet filtered = locs;
        if (!ratKings.isEmpty()) {
            // expensive copy
            filtered = new ZLocationSet();
            filtered.union(locs);
            for (MapLocation check : locs) {
                for (int i = ratKings.size(); --i >= 0;) {
                    if (Charlie.G.getChebyshevDistance(check, ratKings.get(i)) <= 2) {
                        filtered.remove(check);
                    }
                }
            }
        }
        if (filtered.isEmpty())
            return null;
        if (ENABLE_INDICATORS) {
            for (MapLocation l : filtered) {
                Charlie.G.setIndicatorDotSafe(Charlie.G.me.translate(l.x - 3, l.y - 3), 255, 180, 0);
            }
        }
        return (filtered.get(ZRandom.randInt(filtered.size())).translate(Charlie.G.me.x - 3, Charlie.G.me.y - 3));
    }

    /* -------- EXPLORE -------- */

    private static int numInitialRatsSpawned = 0;
    private static boolean[] initialCardinalRatsSpawned = new boolean[4]; // N, E, S, W
    private static int mineCenterMovementStartRound = 0;
    // TODO: make spawning its own thing so we dont runExplore() a ton and bytecode
    private static Direction spawnDirection = Direction.NORTH;

    private static void checkExplore() throws GameActionException {
        if (Charlie.G.cats.length > 0) {
            mode = Mode.DEFEND_CAT;
            isFleeing = true;
        } else if (!Charlie.G.opponentRobots.isEmpty()) {
            mode = Mode.DEFEND_RAT;
        }
    }

    private static void runExplore() throws GameActionException {
        // Spawn 4 cardinal rats at the beginning of a new king's life
        if (Charlie.G.round < Charlie.G.roundSpawned + 10 && numInitialRatsSpawned < 4 && Charlie.G.rc.isActionReady()) {
            for (int i = 0; i < 4; i++) {
                if (!initialCardinalRatsSpawned[i]) {
                    Direction spawnDir = Charlie.G.CARDINAL_DIRECTIONS[i];
                    MapLocation spawnLoc = Charlie.G.me.add(spawnDir).add(spawnDir);
                    if (Charlie.G.rc.canBuildRat(spawnLoc)) {
                        Charlie.G.rc.buildRat(spawnLoc);
                        initialCardinalRatsSpawned[i] = true;
                        numInitialRatsSpawned++;
                        return; // Action consumed
                    }
                }
            }
        }

        // TODO: i have no idea why this is so complicated

        if (!hasSeenCat && Charlie.G.rc.getRoundNum() > 100) { // Check if we should even consider this logic
            if (Charlie.POI.cheeseMines.isEmpty()) {
                Charlie.Motion.bugnavTowards(Charlie.G.mapCenter);
                return; // Don't do other explore logic
            } else if (Charlie.POI.cheeseMines.size() > 1) {
                java.util.ArrayList<MapLocation> mines = new java.util.ArrayList<>();
                for (int i = 0; i < Charlie.POI.cheeseMines.size(); i++) {
                    mines.add(POI.cheeseMines.get(i));
                }

                int avgX = 0;
                int avgY = 0;
                for (MapLocation mine : mines) {
                    avgX += mine.x;
                    avgY += mine.y;
                }
                MapLocation center = new MapLocation(avgX / mines.size(), avgY / mines.size());

                MapLocation farthestMine = null;
                int maxDist = -1;
                for (MapLocation mine : mines) {
                    int dist = mine.distanceSquaredTo(center);
                    if (dist > maxDist) {
                        maxDist = dist;
                        farthestMine = mine;
                    }
                }
                mines.remove(farthestMine);

                if (!mines.isEmpty()) {
                    avgX = 0;
                    avgY = 0;
                    for (MapLocation mine : mines) {
                        avgX += mine.x;
                        avgY += mine.y;
                    }
                    MapLocation targetCenter = new MapLocation(avgX / mines.size(), avgY / mines.size());

                    int targetDist = (Charlie.G.mapHeight + Charlie.G.mapWidth) / 4;
                    if (mineCenterMovementStartRound > 0 && Charlie.G.round - mineCenterMovementStartRound > 50) {
                        targetDist /= 2;
                    }

                    if (Charlie.G.me.distanceSquaredTo(targetCenter) > targetDist * targetDist) {
                        if (mineCenterMovementStartRound == 0) {
                            mineCenterMovementStartRound = Charlie.G.round;
                        }
                        Charlie.Motion.bugnavTowards(targetCenter);

                        if (Charlie.G.getNumSoldiers() < targetSoldierCount) {
                            if (Charlie.G.rc.isActionReady()) {
                                if (Charlie.G.rc.getRoundNum() <= 20) {
                                    // Early game spawning: use rotating spawnDirection
                                    if (canSpawn(spawnDirection)) {
                                        spawn(spawnDirection);
                                        spawnDirection = spawnDirection.rotateRight().rotateRight().rotateRight();
                                    }
                                } else {
                                    // Late game spawning: use 16-tile search logic
                                    java.util.ArrayList<MapLocation> spawnRing = new java.util.ArrayList<>();
                                    for (int x = -2; x <= 2; x++) {
                                        for (int y = -2; y <= 2; y++) {
                                            if (Math.max(Math.abs(x), Math.abs(y)) == 2) {
                                                spawnRing.add(new MapLocation(Charlie.G.me.x + x, Charlie.G.me.y + y));
                                            }
                                        }
                                    }

                                    MapLocation bestLoc = null;
                                    int bestDist = 9999;
                                    Direction dirToCenter = Charlie.G.me.directionTo(Charlie.G.mapCenter);

                                    for (MapLocation loc : spawnRing) {
                                        if (Charlie.G.rc.canBuildRat(loc)) {
                                            Direction dirToLoc = Charlie.G.me.directionTo(loc);
                                            int dist = Math.abs(dirToLoc.ordinal() - dirToCenter.ordinal());
                                            dist = Math.min(dist, 8 - dist); // angular distance
                                            if (dist < bestDist) {
                                                bestDist = dist;
                                                bestLoc = loc;
                                            }
                                        }
                                    }

                                    if (bestLoc != null) {
                                        Charlie.G.rc.buildRat(bestLoc);
                                    }
                                }
                            }
                        }
                        return; // Don't do other explore logic
                    }
                }
            }
        }

        // Post-Fleeing Wall Building from Alfa
        if (!isFleeing) {
            // Not fleeing anymore, or never was.
            // At home base
            if (lastCatDirection != null && Charlie.G.rc.getRoundNum() - lastCatSightingTurn <= 50) {
                // Build a dirt wall
                Direction wallDir = lastCatDirection.rotateLeft().rotateLeft(); // Perpendicular
                MapLocation centerWall = Charlie.G.me.add(lastCatDirection).add(lastCatDirection); // 2 units away

                MapLocation[] wallLocs = {
                        centerWall.add(wallDir.opposite()),
                        centerWall,
                        centerWall.add(wallDir)
                };

                for (MapLocation loc : wallLocs) {
                    if (Charlie.G.rc.canPlaceDirt(loc)) {
                        Charlie.G.rc.placeDirt(loc);
                        break;
                    }
                }
            }
        }

        if (Charlie.G.getNumSoldiers() < targetSoldierCount) {
            if (Charlie.G.rc.isActionReady()) {
                if (Charlie.G.rc.getRoundNum() <= 20) {
                    // Early game spawning: use rotating spawnDirection
                    if (canSpawn(spawnDirection)) {
                        spawn(spawnDirection);
                        spawnDirection = spawnDirection.rotateRight().rotateRight().rotateRight();
                    }
                } else {
                    // Late game spawning: use 16-tile search logic
                    java.util.ArrayList<MapLocation> spawnRing = new java.util.ArrayList<>();
                    for (int x = -2; x <= 2; x++) {
                        for (int y = -2; y <= 2; y++) {
                            if (Math.max(Math.abs(x), Math.abs(y)) == 2) {
                                spawnRing.add(new MapLocation(Charlie.G.me.x + x, Charlie.G.me.y + y));
                            }
                        }
                    }

                    MapLocation bestLoc = null;
                    int bestDist = 9999;
                    Direction dirToCenter = Charlie.G.me.directionTo(Charlie.G.mapCenter);

                    for (MapLocation loc : spawnRing) {
                        if (Charlie.G.rc.canBuildRat(loc)) {
                            Direction dirToLoc = Charlie.G.me.directionTo(loc);
                            int dist = Math.abs(dirToLoc.ordinal() - dirToCenter.ordinal());
                            dist = Math.min(dist, 8 - dist); // angular distance
                            if (dist < bestDist) {
                                bestDist = dist;
                                bestLoc = loc;
                            }
                        }
                    }

                    if (bestLoc != null) {
                        Charlie.G.rc.buildRat(bestLoc);
                    }
                }
            }
        }

        // Move away from the center of the map
        if (!isFleeing && Charlie.G.rc.getRoundNum() < 50) {
            Direction awayFromCenter = Charlie.G.mapCenter.directionTo(Charlie.G.me);
            MapLocation target = Charlie.G.me.translate(awayFromCenter.dx * 100, awayFromCenter.dy * 100);

            // Check for dirt in the way
            MapLocation nextLoc = Charlie.G.me.add(awayFromCenter);
            if (Charlie.G.rc.canSenseLocation(nextLoc)) {
                MapInfo info = Charlie.G.getMapData(nextLoc);
                if (info != null && info.isDirt()) {
                    if (Charlie.G.rc.isActionReady() && Charlie.G.rc.canRemoveDirt(nextLoc)) {
                        Charlie.G.rc.removeDirt(nextLoc);
                    }
                }
            }

            if (Charlie.G.rc.isMovementReady()) {
                Charlie.Motion.bugnavTowards(target);
            }
        }
    }

    private static boolean canSpawn(Direction dir) {
        return Charlie.G.rc.canBuildRat(Charlie.G.me.add(dir).add(dir));
    }

    private static void spawn(Direction dir) throws GameActionException {
        // no Motion.turn because no mapData update needed
        if (Charlie.G.rc.canTurn()) {
            Charlie.G.rc.turn(dir);
            Charlie.G.facing = dir;
        }
        Charlie.G.rc.buildRat(Charlie.G.me.add(dir).add(dir));
    }

    /* -------- DEFEND (CAT) -------- */

    private static void checkDefendCat() throws GameActionException {
        if (Charlie.G.cats.length == 0) {
            turnsWithoutCat++;
            if (turnsWithoutCat >= 3) {
                isFleeing = false;
                mode = Mode.EXPLORE;
            }
        } else {
            hasSeenCat = true;
            turnsWithoutCat = 0;
            lastCatSightingTurn = Charlie.G.rc.getRoundNum();
            lastCatDirection = Charlie.G.me.directionTo(Charlie.G.cats.get(0).getLocation());
        }
    }

    private static void runDefendCat() throws GameActionException {
        if (Charlie.G.cats.length > 0) {
            MapLocation catLocation = Charlie.G.cats.get(0).getLocation();
            Direction dirAway = catLocation.directionTo(Charlie.G.me);

            if (Charlie.Motion.move(dirAway) || Charlie.Motion.move(dirAway.rotateRight()) || Charlie.Motion.move(dirAway.rotateLeft()))
                ;
            else if (Charlie.G.rc.isActionReady()) {
                MapLocation[] inefficient = new MapLocation[] {
                        Charlie.G.me.add(Direction.NORTH),
                        Charlie.G.me.add(Direction.EAST),
                        Charlie.G.me.add(Direction.SOUTH),
                        Charlie.G.me.add(Direction.WEST),
                        Charlie.G.me.add(Direction.NORTHEAST),
                        Charlie.G.me.add(Direction.SOUTHEAST),
                        Charlie.G.me.add(Direction.SOUTHWEST),
                        Charlie.G.me.add(Direction.NORTHWEST),
                };
                Direction[] checks = new Direction[] {
                        dirAway,
                        dirAway.rotateRight(),
                        dirAway.rotateLeft()
                };
                @SuppressWarnings("unchecked")
                ZArrayList<MapLocation>[] removals = new ZArrayList[] {
                        new ZArrayList<MapLocation>(5),
                        new ZArrayList<MapLocation>(5),
                        new ZArrayList<MapLocation>(5)
                };
                int lowestDirt = 1000;
                int bestIndex = 0;
                MapLocation check;
                @SuppressWarnings("unused")
                boolean unused;
                for (int dirIndex = 3; --dirIndex >= 0;) {
                    Direction dir = checks[dirIndex];
                    ZArrayList<MapLocation> rms = removals[dirIndex];
                    for (int i = 8; --i >= 0;) {
                        unused = Charlie.G.rc.onTheMap(check = inefficient[i].add(dir)) && Charlie.G.getMapData(check).isDirt() && rms.add(check);
                    }
                    if (rms.length < lowestDirt) {
                        lowestDirt = rms.length;
                        bestIndex = dirIndex;
                    }
                }
                MapLocation ohno = removals[bestIndex].get(0); // unsafe, can be null
                if (ohno != null && Charlie.G.rc.canRemoveDirt(ohno))
                    Charlie.G.rc.removeDirt(ohno);
            }

            if (Charlie.G.rc.isActionReady()) {
                // New logic for placing trap
                MapLocation bestTrapLoc = null;
                int minScore = Integer.MAX_VALUE;

                // King's body
                MapLocation[] kingBody = new MapLocation[9];
                int k = 0;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        kingBody[k++] = new MapLocation(Charlie.G.me.x + dx, Charlie.G.me.y + dy);
                    }
                }

                // Cat's body
                MapLocation[] catBody = new MapLocation[4];
                catBody[0] = catLocation;
                catBody[1] = new MapLocation(catLocation.x + 1, catLocation.y);
                catBody[2] = new MapLocation(catLocation.x, catLocation.y + 1);
                catBody[3] = new MapLocation(catLocation.x + 1, catLocation.y + 1);

                // Ring of tiles around the king (radius 2)
                for (Direction dir : Charlie.G.DIRECTIONS) {
                    MapLocation ringLoc = Charlie.G.me.add(dir).add(dir);

                    if (Charlie.G.rc.canPlaceCatTrap(ringLoc) || Charlie.G.rc.canPlaceDirt(ringLoc)) {
                        int score = 0;

                        // Min distance to king's body
                        int minKingDist = Integer.MAX_VALUE;
                        for (MapLocation kingTile : kingBody) {
                            minKingDist = Math.min(minKingDist, ringLoc.distanceSquaredTo(kingTile));
                        }
                        score += minKingDist;

                        // Min distance to cat's body
                        int minCatDist = Integer.MAX_VALUE;
                        for (MapLocation catTile : catBody) {
                            minCatDist = Math.min(minCatDist, ringLoc.distanceSquaredTo(catTile));
                        }
                        score += minCatDist;

                        if (score < minScore) {
                            minScore = score;
                            bestTrapLoc = ringLoc;
                        }
                    }
                }

                if (bestTrapLoc != null) {
                    if (Charlie.G.rc.canPlaceCatTrap(bestTrapLoc)) {
                        Charlie.G.rc.placeCatTrap(bestTrapLoc);
                    } else if (Charlie.G.rc.canPlaceDirt(bestTrapLoc)) {
                        Charlie.G.rc.placeDirt(bestTrapLoc);
                    }
                }
            }
        }
    }

    /* -------- DEFEND (RAT) -------- */

    private static void checkDefendRat() throws GameActionException {
        if (Charlie.G.opponentRobots.isEmpty()) { // If no opponent robots are visible
            mode = Mode.EXPLORE;
        }
    }

    private static void runDefendRat() throws GameActionException {
        if (!Charlie.G.opponentRobots.isEmpty()) {
            // Find the closest opponent robot
            RobotInfo closestOpponent = null;
            int closestDistSq = Integer.MAX_VALUE;
            for (int i = 0; i < Charlie.G.opponentRobots.size(); i++) {
                RobotInfo robot = Charlie.G.opponentRobots.get(i);
                int distSq = Charlie.G.me.distanceSquaredTo(robot.getLocation());
                if (distSq < closestDistSq) {
                    closestDistSq = distSq;
                    closestOpponent = robot;
                }
            }

            if (closestOpponent != null && Charlie.G.rc.canAttack(closestOpponent.getLocation()) && Charlie.G.allyRobots.size() >= Charlie.G.opponentRobots.size() - 2) {
                Charlie.G.rc.attack(closestOpponent.getLocation());
            }

            if (closestOpponent != null) {
                // Move away from the opponent
                MapLocation opponentLocation = closestOpponent.getLocation();

                Motion.move(opponentLocation.directionTo(Charlie.G.me));

                if (Charlie.G.rc.isActionReady()) {
                    int allyBabyRatsCount = 0;
                    for (int i = 0; i < Charlie.G.allyRobots.size(); i++) {
                        if (Charlie.G.allyRobots.get(i).getType() == UnitType.BABY_RAT) {
                            allyBabyRatsCount++;
                        }
                    }

                    // If outnumbered, spawn more rats (BABY_RATs)
                    if (allyBabyRatsCount < Charlie.G.opponentRobots.size()) { // Comparing ally BABY_RATs to all opponent robots
                        for (Direction dir : Charlie.G.DIRECTIONS) {
                            MapLocation spawnLoc = Charlie.G.me.add(dir).add(dir);
                            if (Charlie.G.rc.canBuildRat(spawnLoc)) {
                                Charlie.G.rc.buildRat(spawnLoc);
                                return; // Action taken
                            }
                        }
                    }

                    // Place rat traps near the opponent robot
                    for (Direction dir : Charlie.G.DIRECTIONS) {
                        MapLocation trapLoc = opponentLocation.add(dir);
                        if (Charlie.G.rc.canPlaceRatTrap(trapLoc)) {
                            Charlie.G.rc.placeRatTrap(trapLoc);
                            return; // Action taken
                        }
                    }
                }
            }
        }
    }

    /* -------- POST -------- */

    private static void runPost() throws GameActionException {
        // running explore again because king doesn't spawn bots when fleeing
        // TODO: this is weird and spawning should be separate
        runExplore();
        tryPickupCheese();
        // Set mode indicators AFTER moving
        if (ENABLE_INDICATORS) {
            Charlie.G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);
        }
    }
}
