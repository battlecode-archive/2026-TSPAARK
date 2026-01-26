package TSPAARK_QUALS;

import battlecode.common.*;

public class RatKirk {
    public static final boolean ENABLE_INDICATORS = false;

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
    public static int bonusTargetRats = 0;
    private static int targetSoldierCount;

    public static void run() throws GameActionException {
        runPre();
        G.indicatorString.append("CHK_").append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE -> checkExplore();
            case DEFEND_CAT -> checkDefendCat();
            case DEFEND_RAT -> checkDefendRat();
        }
        G.indicatorString.append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE -> runExplore();
            case DEFEND_CAT -> runDefendCat();
            case DEFEND_RAT -> runDefendRat();
        }
        runPost();
    }

    /* -------- COMMON -------- */

    // private static boolean isFleeing = false;
    private static int turnsWithoutCat = 0;
    // private static Direction lastCatDirection = null;
    // private static int lastCatSightingTurn = 0;
    // private static boolean hasSeenCat = false;

    private static void tryPickupCheese() throws GameActionException {
        for (MapInfo mapInfo : G.visibleMapInfos) {
            if (mapInfo.getCheeseAmount() > 0) {
                if (G.rc.canPickUpCheese(mapInfo.getMapLocation())) {
                    G.rc.pickUpCheese(mapInfo.getMapLocation());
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
        if (Comms.kingCount > 1) {
            bonusTargetRats = (Comms.kingCount - 1) * 8;
        } else {
            bonusTargetRats = 0;
        }

        if (kingIndex > 0 && G.rc.getGlobalCheese() <= 10) {
            G.rc.disintegrate();
        }

        if (G.round <= G.roundSpawned + 1) {
            // This is our first turn as a king. Stop the spam.
            G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION, 0);
            G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1, 0);
        }

        runComms();

        // if (!G.cats.isEmpty()) {
        //     hasSeenCat = true;
        // }

        targetSoldierCount = 12;
        if (G.rc.getRoundNum() < 50) {
            targetSoldierCount = 12;
        } else if (G.rc.getGlobalCheese() < 500) {
            targetSoldierCount = 8;
        } else if (G.rc.getGlobalCheese() < 1000) {
            targetSoldierCount = 12;
        } else {
            targetSoldierCount = 12 + (G.rc.getGlobalCheese() - 2000) / 1000 * 4;
            targetSoldierCount += 4 * POI.cheeseMines.size() / 4;
        }
        targetSoldierCount += bonusTargetRats;
        G.rc.writeSharedArray(Comms.ArrayLocation.TARGET_SOLDIER_COUNT, targetSoldierCount);

        tryPickupCheese();
    }

    private static void runComms() throws GameActionException {
        // allocating kings to array
        switch (G.round % 3) {
            case 0 -> {
                // kings allocate themselves
                kingIndex = -1;
                for (int i = -1; ++i < Comms.ArrayLocation.KING_LOCATION_LENGTH;) {
                    if (G.rc.readSharedArray(i + Comms.ArrayLocation.KING_LOCATION_START) == 0) {
                        kingIndex = i;
                        // add a bit to avoid 0
                        G.rc.writeSharedArray(i + Comms.ArrayLocation.KING_LOCATION_START, Comms.packLocation8(G.me) | 0b100000000);
                        break;
                    }
                }
            }
            // case 1 handled in updateTurn()
            case 2 -> {
                // king clears array
                for (int i = Comms.ArrayLocation.KING_LOCATION_LENGTH; --i >= 0;) {
                    G.rc.writeSharedArray(i + Comms.ArrayLocation.KING_LOCATION_START, 0);
                }
            }
        }

        // rotating cheese
        if (!POI.cheeseMines.isEmpty() && kingIndex >= 0) {
            // 7th bit ensures >0
            mineWriteIndex %= POI.cheeseMines.size();
            MapLocation loc = POI.cheeseMines.get(mineWriteIndex++);
            int wrIndex = Comms.ArrayLocation.KING_MINE_BROADCAST_START + kingIndex * 2;
            G.rc.writeSharedArray(wrIndex, loc.x | 0b1000000);
            G.rc.writeSharedArray(wrIndex + 1, loc.y);
        }

        // Create lots of kings and spawn rats if possible after round 1900
        // only do this if you're the first king (if that king dies a new king becomes the first king btw)
        if (G.round >= KING_SPAM_START_ROUND && G.rc.getAllCheese() > KING_SPAM_MIN_CHEESE && G.cheeseRate > KING_SPAM_MIN_CHEESE_RATE && kingIndex == 0 && Comms.kingCount < 2 && G.round < 1200) {
            G.indicatorString.append("KING_SPAM ");
            // update location when new king is made
            if (Comms.kingCount > lastNumKings && Comms.kingCount < 5) {
                G.indicatorString.append("NEW_KING_LOCATION ");
                G.rc.setTimelineMarker("New king location", 255, 180, 0);
                // first try to place near king within vision radius so it won't be obstructed
                // oh no the bytecode
                MapLocation newLoc = getNewKingLocationCodegen();
                G.indicatorString.append("LOC_GEN=").append(Clock.getBytecodeNum()).append(" ");
                if (newLoc == null) {
                    newLoc = G.getClosest(POI.cheeseMines.getKeys());
                }
                if (newLoc == null) {
                    G.indicatorString.append("KING_SPAM_FAIL! ");
                    // last ditch just put it on self and hope it works
                    G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION, G.me.x | 0b1000000);
                    G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1, G.me.y);
                    if (ENABLE_INDICATORS) {
                        G.setIndicatorDotSafe(G.me, 255, 100, 0);
                    }
                } else {
                    G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION, newLoc.x);
                    G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1, newLoc.y);
                    if (ENABLE_INDICATORS) {
                        G.setIndicatorDotSafe(newLoc, 255, 100, 0);
                        G.setIndicatorLineSafe(G.me, newLoc, 255, 100, 0);
                    }
                }
            }
            if (Comms.kingCount > lastNumKings && Comms.kingCount == 5) {
                // ok thats enough
                // i have no idea if this will work as intended this whole thing is jank
                G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION, 0);
                G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1, 0);
            }
            lastNumKings = Comms.kingCount;
        }

        // Emergency new king logic
        if (G.rc.readSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION) == 0 && G.rc.getHealth() < 100 && G.rc.getAllCheese() > 1000 && Comms.kingCount == 1) {
            MapLocation closestMine = null;
            int minDistSq = Integer.MAX_VALUE;

            for (int i = 0; i < POI.cheeseMines.size(); i++) {
                MapLocation mine = POI.cheeseMines.get(i);
                int distSq = G.me.distanceSquaredTo(mine);
                if (distSq < minDistSq) {
                    minDistSq = distSq;
                    closestMine = mine;
                }
            }

            if (closestMine != null) {
                G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION, closestMine.x);
                G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1, closestMine.y);
                if (ENABLE_INDICATORS) {
                    G.setIndicatorDotSafe(closestMine, 255, 100, 0); // Orange indicator for new king location
                }
                remoteMinePairValidCounter = 0;
                potentialNewKingLocation = null;
                return; // Early exit from runComms if an emergency king location is set.
            }
        }
        // Check for remote mine pairs to set up a new king
        boolean foundValidPair = false;
        MapLocation newPotentialLocation = null;
        G.indicatorString.append(G.rc.getGlobalCheese()).append(" ");
        if (G.rc.getGlobalCheese() > 1500 + Comms.kingCount * 1000 && Comms.kingCount < 5 && G.rc.readSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION) == 0 && (G.round < 1200 || Comms.kingCount < 2)) {
            if (POI.cheeseMines.size() >= Math.max(2, Comms.kingCount * 2 + 2)) {
                int chebyshevModifier = (G.rc.getAllCheese() - 1500) / 500;
                for (int i = 0; i < POI.cheeseMines.size(); i++) {
                    for (int j = i + 1; j < POI.cheeseMines.size(); j++) {
                        MapLocation mine1 = POI.cheeseMines.get(i);
                        MapLocation mine2 = POI.cheeseMines.get(j);
//                        if (POI.mineSymmetry != -1 && (POI.predictedCheeseMines[POI.mineSymmetry].contains(mine1) || POI.predictedCheeseMines[POI.mineSymmetry].contains(mine2))) {
//                            continue;
//                        }

                        // Check if mines are close to each other
                        if (G.getChebyshevDistance(mine1, mine2) < 30 + chebyshevModifier) {
                            boolean allKingsFar = true;
                            // Check if both mines are far from ALL kings
                            // Also check our own location
                            if (G.getChebyshevDistance(mine1, G.me) <= 8 || G.getChebyshevDistance(mine2, G.me) <= 8) {
                                allKingsFar = false;
                            } else {
                                for (int k = 0; k < Comms.kingCount; k++) {
                                    MapLocation kingLoc = Comms.kings[k];
                                    if (kingLoc != null) {
                                        if (G.getChebyshevDistance(mine1, kingLoc) <= 8 || G.getChebyshevDistance(mine2, kingLoc) <= 8) {
                                            allKingsFar = false;
                                            break;
                                        }
                                    }
                                }
                            }

                            if (allKingsFar) {
                                foundValidPair = true;
                                if (G.getChebyshevDistance(mine1, G.me) < G.getChebyshevDistance(mine2, G.me)) {
                                    newPotentialLocation = mine1;
                                } else {
                                    newPotentialLocation = mine2;
                                }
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
            G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION, potentialNewKingLocation.x);
            G.rc.writeSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1, potentialNewKingLocation.y);
            if (ENABLE_INDICATORS) {
                G.setIndicatorDotSafe(potentialNewKingLocation, 255, 100, 0);
            }
            remoteMinePairValidCounter = 0;
            potentialNewKingLocation = null;
        }

        // symmetry sync
        int currentSymmetrySync = G.rc.readSharedArray(Comms.ArrayLocation.SYMMETRY_FLAG);
        int newSymmetrySync = (POI.knownSymmetry + 1) << 3 | (POI.symmetry[0] ? 1 : 0) << 2 | (POI.symmetry[1] ? 1 : 0) << 1 | (POI.symmetry[0] ? 1 : 0);
        if (currentSymmetrySync != newSymmetrySync)
            G.rc.writeSharedArray(Comms.ArrayLocation.SYMMETRY_FLAG, newSymmetrySync);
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
        int w = G.mapWidth, m = G.me.y * w + G.me.x;
        if (((!G.rc.onTheMap(G.me.translate(-3, -4)) || G.mapData[m + -4 * w + -3].isWall()) && (locs.remove(1, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, -4)) || G.mapData[m + -4 * w + -2].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, -4)) || G.mapData[m + -4 * w + -1].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, -4)) || G.mapData[m + -4 * w].isWall()) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, -4)) || G.mapData[m + -4 * w + 1].isWall()) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -4)) || G.mapData[m + -4 * w + 2].isWall()) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, -4)) || G.mapData[m + -4 * w + 3].isWall()) && (locs.remove(5, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, -3)) || G.mapData[m + -3 * w + -4].isWall()) && (locs.remove(0, 1) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, -3)) || G.mapData[m + -3 * w + -3].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(0, 1) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, -3)) || G.mapData[m + -3 * w + -2].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && (locs.remove(0, 1) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, -3)) || G.mapData[m + -3 * w + -1].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, -3)) || G.mapData[m + -3 * w].isWall()) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, -3)) || G.mapData[m + -3 * w + 1].isWall()) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -3)) || G.mapData[m + -3 * w + 2].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, -3)) || G.mapData[m + -3 * w + 3].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(5, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, -3)) || G.mapData[m + -3 * w + 4].isWall()) && (locs.remove(6, 1) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, -2)) || G.mapData[m + -2 * w + -4].isWall()) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, -2)) || G.mapData[m + -2 * w + -3].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, -2)) || G.mapData[m + -2 * w + -2].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, -2)) || G.mapData[m + -2 * w + -1].isWall()) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, -2)) || G.mapData[m + -2 * w].isWall()) && (locs.remove(2, 0) || true) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, -2)) || G.mapData[m + -2 * w + 1].isWall()) && (locs.remove(3, 0) || true) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -2)) || G.mapData[m + -2 * w + 2].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && (locs.remove(4, 0) || true) && (locs.remove(5, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, -2)) || G.mapData[m + -2 * w + 3].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && (locs.remove(5, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, -2)) || G.mapData[m + -2 * w + 4].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, -1)) || G.mapData[m + -1 * w + -4].isWall()) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, -1)) || G.mapData[m + -1 * w + -3].isWall()) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, -1)) || G.mapData[m + -1 * w + -2].isWall()) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -1)) || G.mapData[m + -1 * w + 2].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, -1)) || G.mapData[m + -1 * w + 3].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, -1)) || G.mapData[m + -1 * w + 4].isWall()) && (locs.remove(6, 1) || true) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, 0)) || G.mapData[m + -4].isWall()) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 0)) || G.mapData[m + -3].isWall()) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 0)) || G.mapData[m + -2].isWall()) && (locs.remove(0, 2) || true) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 0)) || G.mapData[m + 2].isWall()) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 0)) || G.mapData[m + 3].isWall()) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, 0)) || G.mapData[m + 4].isWall()) && (locs.remove(6, 2) || true) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, 1)) || G.mapData[m + 1 * w + -4].isWall()) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 1)) || G.mapData[m + 1 * w + -3].isWall()) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 1)) || G.mapData[m + 1 * w + -2].isWall()) && (locs.remove(0, 3) || true) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 1)) || G.mapData[m + 1 * w + 2].isWall()) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 1)) || G.mapData[m + 1 * w + 3].isWall()) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, 1)) || G.mapData[m + 1 * w + 4].isWall()) && (locs.remove(6, 3) || true) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, 2)) || G.mapData[m + 2 * w + -4].isWall()) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 2)) || G.mapData[m + 2 * w + -3].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 2)) || G.mapData[m + 2 * w + -2].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && (locs.remove(0, 4) || true) && (locs.remove(0, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, 2)) || G.mapData[m + 2 * w + -1].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, 2)) || G.mapData[m + 2 * w].isWall()) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, 2)) || G.mapData[m + 2 * w + 1].isWall()) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 2)) || G.mapData[m + 2 * w + 2].isWall()) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 2)) || G.mapData[m + 2 * w + 3].isWall()) && (locs.remove(5, 6) || true) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, 2)) || G.mapData[m + 2 * w + 4].isWall()) && (locs.remove(6, 4) || true) && (locs.remove(6, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-4, 3)) || G.mapData[m + 3 * w + -4].isWall()) && (locs.remove(0, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 3)) || G.mapData[m + 3 * w + -3].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(0, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 3)) || G.mapData[m + 3 * w + -2].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && (locs.remove(0, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, 3)) || G.mapData[m + 3 * w + -1].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, 3)) || G.mapData[m + 3 * w].isWall()) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, 3)) || G.mapData[m + 3 * w + 1].isWall()) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 3)) || G.mapData[m + 3 * w + 2].isWall()) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && (locs.remove(6, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 3)) || G.mapData[m + 3 * w + 3].isWall()) && (locs.remove(5, 6) || true) && (locs.remove(6, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(4, 3)) || G.mapData[m + 3 * w + 4].isWall()) && (locs.remove(6, 5) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-3, 4)) || G.mapData[m + 4 * w + -3].isWall()) && (locs.remove(1, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 4)) || G.mapData[m + 4 * w + -2].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, 4)) || G.mapData[m + 4 * w + -1].isWall()) && (locs.remove(1, 6) || true) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, 4)) || G.mapData[m + 4 * w].isWall()) && (locs.remove(2, 6) || true) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, 4)) || G.mapData[m + 4 * w + 1].isWall()) && (locs.remove(3, 6) || true) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 4)) || G.mapData[m + 4 * w + 2].isWall()) && (locs.remove(4, 6) || true) && (locs.remove(5, 6) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(3, 4)) || G.mapData[m + 4 * w + 3].isWall()) && (locs.remove(5, 6) || true)))
            ; // remove the last && false to stop "dead code" warnings
        if (locs.isEmpty())
            return null;
        // non-codegen king exclusion (this is like 4k bytecode lmao)
        ZArrayList<MapLocation> ratKings = new ZArrayList<>(5);
        RobotInfo r;
        for (int i = G.allyRobots.size(); --i >= 0;) {
            if ((r = G.allyRobots.get(i)).getType() == UnitType.RAT_KING) {
                // oops relative
                ratKings.add(r.getLocation().translate(-G.me.x + 3, -G.me.y + 3));
            }
        }
        ZLocationSet filtered = locs;
        if (!ratKings.isEmpty()) {
            // expensive copy
            filtered = new ZLocationSet();
            filtered.union(locs);
            for (MapLocation check : locs) {
                for (int i = ratKings.size(); --i >= 0;) {
                    if (G.getChebyshevDistance(check, ratKings.get(i)) <= 2) {
                        filtered.remove(check);
                    }
                }
            }
        }
        if (filtered.isEmpty())
            return null;
        if (ENABLE_INDICATORS) {
            for (MapLocation l : filtered) {
                G.setIndicatorDotSafe(G.me.translate(l.x - 3, l.y - 3), 255, 180, 0);
            }
        }
        return (filtered.get(ZRandom.randInt(filtered.size())).translate(G.me.x - 3, G.me.y - 3));
    }

    /* -------- EXPLORE -------- */

    private static int numInitialRatsSpawned = 0;
    private static boolean[] initialCardinalRatsSpawned = new boolean[4]; // N, E, S, W
    // private static int mineCenterMovementStartRound = 0;
    private static int ratsSpawnedForRush = 0;
    // TODO: make spawning its own thing so we dont runExplore() a ton and bytecode
    private static Direction spawnDirection = Direction.NORTH;

    private static void checkExplore() throws GameActionException {
        if (G.cats.length > 0) {
            mode = Mode.DEFEND_CAT;
            // isFleeing = true;
        } else if (!G.opponentRobots.isEmpty()) {
            mode = Mode.DEFEND_RAT;
        }
    }

    private static void runExplore() throws GameActionException {
        // Rush spawning logic
        MapLocation rotationalEnemySpawn = getSymmetricalLocation(G.spawn, 2);
        if (G.getChebyshevDistance(G.oSpawn, getSymmetricalLocation(G.oSpawn, 2)) < RatSoldier_Rush.RUSH_THRESHOLD / 3 && rotationalEnemySpawn != null && G.me.distanceSquaredTo(rotationalEnemySpawn) < RatSoldier_Rush.RUSH_THRESHOLD * RatSoldier_Rush.RUSH_THRESHOLD) {
            if (G.rc.isActionReady() && ratsSpawnedForRush < 28 && G.rc.getRoundNum() < 29) {
                ZArrayList<MapLocation> spawnRing = new ZArrayList<>(16);
                for (int x = -2; x <= 2; x++) {
                    for (int y = -2; y <= 2; y++) {
                        if (Math.max(Math.abs(x), Math.abs(y)) == 2) {
                            spawnRing.add(new MapLocation(G.me.x + x, G.me.y + y));
                        }
                    }
                }

                MapLocation bestLoc = null;
                int bestDist = 9999;

                for (MapLocation loc : spawnRing) {
                    if (G.rc.canBuildRat(loc)) {
                        int dist = loc.distanceSquaredTo(G.mapCenter);
                        if (dist < bestDist) {
                            bestDist = dist;
                            bestLoc = loc;
                        }
                    }
                }

                if (bestLoc != null) {
                    G.rc.buildRat(bestLoc);
                    ratsSpawnedForRush++;
                    return; // Action consumed
                }
            }
        }

        
        // Spawning
        // Find the rat with the most cheese
        RobotInfo richestRat = null;
        int maxCheese = -1;
        for (RobotInfo robot : G.allyRobots) {
            if (robot.getType() == UnitType.BABY_RAT && G.rc.getLocation().distanceSquaredTo(robot.getLocation()) <= G.rc.getType().getVisionRadiusSquared()) {
                int cheese = robot.getRawCheeseAmount();
                if (cheese > maxCheese) {
                    maxCheese = cheese;
                    richestRat = robot;
                }
            }
        }

        boolean waitForTransfer = false;
        if (richestRat != null && richestRat.getRawCheeseAmount() > 0) {
            // Now, perform a BFS/flood fill from the richest rat to see if it can reach the king
            // within 3 Chebyshev units
            ZLocationSet visited = new ZLocationSet();
            ZArrayList<MapLocation> queue = new ZArrayList<>();
            queue.add(richestRat.getLocation());
            visited.add(richestRat.getLocation());

            boolean reachable = false;
            int head = 0; // Use head pointer for ZArrayList as a queue
            while (head < queue.size()) {
                MapLocation current = queue.get(head++);

                if (G.getChebyshevDistance(current, G.rc.getLocation()) <= 3) {
                    reachable = true;
                    break;
                }

                for (Direction dir : G.DIRECTIONS) {
                    MapLocation next = current.add(dir);
                    // Only explore within vision radius and on passable terrain
                    if (G.rc.getLocation().distanceSquaredTo(next) <= G.rc.getType().getVisionRadiusSquared() && G.rc.onTheMap(next) && !visited.contains(next)) {
                        MapInfo info = G.getMapData(next);
                        if (info != null && info.isPassable()) {
                            visited.add(next);
                            queue.add(next);
                        }
                    }
                }
            }

            if (!reachable) {
                // If the richest rat cannot reach the king, move the king towards the rat
                Motion.fuzzyMove(G.rc.getLocation().directionTo(richestRat.getLocation()));
                waitForTransfer = true;
                if (ENABLE_INDICATORS) {
                    G.setIndicatorLineClamped(G.rc.getLocation(), richestRat.getLocation(), 255, 165, 0); // Orange line
                }
            }
        }
        // Movement
        if (G.round - G.roundSpawned > 100) {
            MapLocation closestMine = null;
            int minDistanceSq = Integer.MAX_VALUE;
            if (!POI.cheeseMines.isEmpty()) {
                for (int i = 0; i < POI.cheeseMines.size(); i++) {
                    MapLocation mine = POI.cheeseMines.get(i);
                    int distSq = G.me.distanceSquaredTo(mine);
                    if (distSq < minDistanceSq) {
                        minDistanceSq = distSq;
                        closestMine = mine;
                    }
                }
            }

            if (closestMine != null && minDistanceSq > 0 && !waitForTransfer) {
                Motion.bugnavTowards(closestMine);
            }
        }
        

        // Spawn 4 cardinal rats at the beginning of a new king's life
        if (G.round < G.roundSpawned + 10 && numInitialRatsSpawned < 4 && G.rc.isActionReady()) {
            for (int i = 0; i < 4; i++) {
                if (!initialCardinalRatsSpawned[i]) {
                    Direction spawnDir = G.CARDINAL_DIRECTIONS[i];
                    MapLocation spawnLoc = G.me.add(spawnDir).add(spawnDir);
                    if (G.rc.canBuildRat(spawnLoc)) {
                        G.rc.buildRat(spawnLoc);
                        initialCardinalRatsSpawned[i] = true;
                        numInitialRatsSpawned++;
                        return; // Action consumed
                    }
                }
            }
        }
        
        if (G.getNumSoldiers() < targetSoldierCount) {
            if (G.rc.isActionReady()) {
                if (G.rc.getRoundNum() <= 20) {
                    // Early game spawning: use rotating spawnDirection
                    if (canSpawn(spawnDirection)) {
                        spawn(spawnDirection);
                        spawnDirection = spawnDirection.rotateRight().rotateRight().rotateRight();
                    }
                } else {
                    // Late game spawning: use 16-tile search logic
                    ZArrayList<MapLocation> spawnRing = new ZArrayList<>(16);
                    for (int x = -2; x <= 2; x++) {
                        for (int y = -2; y <= 2; y++) {
                            if (Math.max(Math.abs(x), Math.abs(y)) == 2) {
                                spawnRing.add(new MapLocation(G.me.x + x, G.me.y + y));
                            }
                        }
                    }

                    MapLocation bestLoc = null;
                    int bestDist = 9999;
                    Direction dirToCenter = G.me.directionTo(G.mapCenter);

                    for (MapLocation loc : spawnRing) {
                        if (G.rc.canBuildRat(loc)) {
                            Direction dirToLoc = G.me.directionTo(loc);
                            int dist = Math.abs(dirToLoc.ordinal() - dirToCenter.ordinal());
                            dist = Math.min(dist, 8 - dist); // angular distance
                            if (dist < bestDist) {
                                bestDist = dist;
                                bestLoc = loc;
                            }
                        }
                    }

                    if (bestLoc != null) {
                        G.rc.buildRat(bestLoc);
                    }
                }
            }
        }

        if (G.rc.isActionReady()) {
            for (int x = -2; x <= 2; x++) {
                for (int y = -2; y <= 2; y++) {
                    if (Math.max(Math.abs(x), Math.abs(y)) == 2) {
                        MapLocation dirtLoc = new MapLocation(G.me.x + x, G.me.y + y);
                        if (G.rc.canRemoveDirt(dirtLoc)) {
                            G.rc.removeDirt(new MapLocation(G.me.x + x, G.me.y + y));
                            break;
                        }
                    }
                }
            }
        }
    }

    private static boolean canSpawn(Direction dir) {
        return G.rc.canBuildRat(G.me.add(dir).add(dir));
    }

    private static void spawn(Direction dir) throws GameActionException {
        // no Motion.turn because no mapData update needed
        if (G.rc.canTurn()) {
            G.rc.turn(dir);
            G.facing = dir;
        }
        G.rc.buildRat(G.me.add(dir).add(dir));
    }

    /* -------- DEFEND (CAT) -------- */

    private static void checkDefendCat() throws GameActionException {
        if (G.cats.length == 0) {
            turnsWithoutCat++;
            if (turnsWithoutCat >= 3) {
                // isFleeing = false;
                mode = Mode.EXPLORE;
            }
        } else {
            // hasSeenCat = true;
            turnsWithoutCat = 0;
            // lastCatSightingTurn = G.rc.getRoundNum();
            // lastCatDirection = G.me.directionTo(G.cats.get(0).getLocation());
        }
    }

    private static void runDefendCat() throws GameActionException {
        if (G.cats.length > 0) {
            MapLocation catLocation = G.cats.get(0).getLocation();
            Direction dirAway = catLocation.directionTo(G.me);

            if (Motion.move(dirAway) || Motion.move(dirAway.rotateRight()) || Motion.move(dirAway.rotateLeft()))
                ;
            else if (G.rc.isActionReady()) {
                dirAway = catLocation.directionTo(G.me);
                Direction[] checks = new Direction[] {
                        dirAway,
                        dirAway.rotateRight(),
                        dirAway.rotateLeft()
                };
                int minDirt = 4;
                Direction bestDirection = Direction.CENTER;
                for (Direction dir : checks) {
                    int dirt = 0;
                    MapLocation shiftedMe = G.me.add(dir);
                    if (G.getMapData(shiftedMe.add(dir)).isDirt()) {
                        dirt++;
                    }
                    if (G.getMapData(shiftedMe.add(dir.rotateLeft())).isDirt()) {
                        dirt++;
                    }
                    if (G.getMapData(shiftedMe.add(dir.rotateRight())).isDirt()) {
                        dirt++;
                    }
                    if (dirt < minDirt) {
                        minDirt = dirt;
                        bestDirection = dir;
                    }
                }
                MapLocation shiftedMe = G.me.add(bestDirection);
                if (G.rc.canRemoveDirt(shiftedMe.add(bestDirection))) {
                    G.rc.removeDirt(shiftedMe.add(bestDirection));
                } else if (G.getMapData(shiftedMe.add(bestDirection.rotateLeft())).isDirt()) {
                    G.rc.removeDirt(shiftedMe.add(bestDirection.rotateLeft()));
                } else if (G.getMapData(shiftedMe.add(bestDirection.rotateRight())).isDirt()) {
                    G.rc.removeDirt(shiftedMe.add(bestDirection.rotateRight()));
                }
            }

            if (G.rc.isActionReady()) {
                // New logic for placing trap
                MapLocation bestTrapLoc = null;
                int minScore = Integer.MAX_VALUE;

                // King's body
                MapLocation[] kingBody = new MapLocation[9];
                int k = 0;
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dy = -1; dy <= 1; dy++) {
                        kingBody[k++] = new MapLocation(G.me.x + dx, G.me.y + dy);
                    }
                }

                // Cat's body
                MapLocation[] catBody = new MapLocation[4];
                catBody[0] = catLocation;
                catBody[1] = new MapLocation(catLocation.x + 1, catLocation.y);
                catBody[2] = new MapLocation(catLocation.x, catLocation.y + 1);
                catBody[3] = new MapLocation(catLocation.x + 1, catLocation.y + 1);

                // Ring of tiles around the king (radius 2)
                for (Direction dir : G.DIRECTIONS) {
                    MapLocation ringLoc = G.me.add(dir).add(dir);

                    if (G.rc.canPlaceCatTrap(ringLoc) || G.rc.canPlaceDirt(ringLoc)) {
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
                    if (G.rc.canPlaceCatTrap(bestTrapLoc)) {
                        G.rc.placeCatTrap(bestTrapLoc);
                    } else if (G.rc.canPlaceDirt(bestTrapLoc) && (G.me.directionTo(bestTrapLoc) == G.me.directionTo(catLocation) || G.me.directionTo(bestTrapLoc) == G.me.directionTo(catLocation).rotateRight() || G.me.directionTo(bestTrapLoc) == G.me.directionTo(catLocation).rotateLeft())) {
                        G.rc.placeDirt(bestTrapLoc);
                    }
                }
            }
        }
    }

    /* -------- DEFEND (RAT) -------- */

    private static void checkDefendRat() throws GameActionException {
        if (G.opponentRobots.isEmpty()) { // If no opponent robots are visible
            mode = Mode.EXPLORE;
        }
    }

    private static void runDefendRat() throws GameActionException {
        if (!G.opponentRobots.isEmpty()) {
            // Find the closest opponent robot
            RobotInfo closestOpponent = null;
            int closestDistSq = Integer.MAX_VALUE;
            for (int i = 0; i < G.opponentRobots.size(); i++) {
                RobotInfo robot = G.opponentRobots.get(i);
                int distSq = G.me.distanceSquaredTo(robot.getLocation());
                if (distSq < closestDistSq) {
                    closestDistSq = distSq;
                    closestOpponent = robot;
                }
            }

            if (closestOpponent != null && G.rc.canAttack(closestOpponent.getLocation()) && G.allyRobots.size() >= G.opponentRobots.size() - 2) {
                G.rc.attack(closestOpponent.getLocation());
            }

            if (closestOpponent != null) {
                // Move away from the opponent
                MapLocation opponentLocation = closestOpponent.getLocation();

                Motion.move(opponentLocation.directionTo(G.me));

                if (G.rc.isActionReady()) {
                    int allyBabyRatsCount = 0;
                    for (int i = 0; i < G.allyRobots.size(); i++) {
                        if (G.allyRobots.get(i).getType() == UnitType.BABY_RAT) {
                            allyBabyRatsCount++;
                        }
                    }

                    // If outnumbered, spawn more rats (BABY_RATs)
                    if (allyBabyRatsCount < 2 * G.opponentRobots.size()) { // Comparing ally BABY_RATs to all opponent robots
                        for (Direction dir : G.DIRECTIONS) {
                            MapLocation spawnLoc = G.me.add(dir).add(dir);
                            if (G.rc.canBuildRat(spawnLoc)) {
                                G.rc.buildRat(spawnLoc);
                                return; // Action taken
                            }
                        }
                    }

                    // Place rat traps near the opponent robot
                    for (Direction dir : G.DIRECTIONS) {
                        MapLocation trapLoc = opponentLocation.add(dir);
                        if (G.rc.canPlaceRatTrap(trapLoc)) {
                            G.rc.placeRatTrap(trapLoc);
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
            G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);
        }
    }

    private static MapLocation getSymmetricalLocation(MapLocation loc, int symmetry) {
        switch (symmetry) {
            case 0: // Horizontal
                return new MapLocation(
                    Math.max(1, Math.min(G.mapWidth - 2, loc.x)),
                    Math.max(1, Math.min(G.mapHeight - 2, G.mapHeight - loc.y - 1))
                );
            case 1: // Vertical
                return new MapLocation(
                    Math.max(1, Math.min(G.mapWidth - 2, G.mapWidth - loc.x - 1)),
                    Math.max(1, Math.min(G.mapHeight - 2, loc.y))
                );
            case 2: // Rotational
                return new MapLocation(
                    Math.max(1, Math.min(G.mapWidth - 2, G.mapWidth - loc.x - 1)),
                    Math.max(1, Math.min(G.mapHeight - 2, G.mapHeight - loc.y - 1))
                );
            default:
                return null;
        }
    }
}
