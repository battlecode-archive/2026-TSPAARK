package TSPAARK_QUALS;

import battlecode.common.*;

public class RatSoldier {
    public static final double AGGRESSION_MODIFIER = 0.9; // lower = more aggressive explore
    public static final boolean ENABLE_INDICATORS = false;
    public static final boolean ENABLE_THROW_MICRO_INDICATORS = false;

    /**
     * State machine of rat soldier. Documentation here!!!
     */
    private enum Mode {
        /**
         * Initial explore mode
         */
        EXPLORE_CARDINAL(100, 255, 100, "EXP_C"), // light lime
        /**
         * General exploration, e.g., following diagonals, searching for features
         */
        EXPLORE(0, 255, 0, "EXP"), // lime
        /**
         * Temporarily scout for cheese when found during exploration
         */
        SCOUT_CHEESE(255, 255, 150, "SCT"), // pale yellow
        /**
         * Fallback exploration logic from Alfa
         */
        ALFA_EXPLORE(0, 180, 0, "EXP_A"), // green
        /**
         * Go to a cheese mine
         */
        ECON_MINE(0, 255, 255, "ECON_M"), // cyan
        /**
         * Collect cheese around a mine
         */
        ECON_COLLECT(0, 180, 180, "ECON_C"), // dark cyan
        /**
         * Return to the nearest king after exploring or gathering cheese
         */
        RETURN_KING(255, 255, 0, "RET"), // yellow
        /**
         * Return to king for reporting two new mines.
         */
        RETURN_KING_DUAL_MINE(255, 105, 180, "RET_DM"), // hot pink
        /**
         * Move to the new target location broadcasted by the king.
         */
        COMBAT(255, 0, 0, "ATK"), // red
        /**
         * Move to a location squeaked by a friendly rat in combat.
         */
        GOTO_SQUEAKED_TARGET(255, 165, 0, "GOTO_SQ"), // orange
        /**
         * Attack a cat when it's facing away
         */
        COMBAT_CAT(255, 0, 200, "ATK_C"), // scarlet
        /**
         * Suicide mission to bait the cat away from allies and towards opponents
         */
        BAIT_CAT(255, 0, 255, "BAIT"), // magenta
        /**
         * Attempt to create as many kings as possible through coordination with other rats.<br>
         * - Rats spawned in the endgame (last 100 or so rounds) or exploring in the endgame will change to
         * this mode<br>
         * - All non-combat rats will also enter this mode if we have a lot of cheese (4 * rounds remaining
         * or so)<br>
         * - Rats read new king location from shared array and head there, the first rat that reaches the
         * location (or sees it) sits on the center<br>
         * - If the location is obstructed, rats spreadRandomly() until one starts broadcasting KING_NUCLEUS
         * squeaks<br>
         * - Any rat that hears a KING_NUCLEUS squeak will override its target location - Rats avoid moving
         * within the 3x3 range normally (micro), but will move into the 3x3 range if there's <7 rats + if
         * somehow there's >7 they will move out
         */
        CREATE_KING(0, 0, 255, "KING"); // blue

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

    private static Mode mode = Mode.EXPLORE_CARDINAL;

    public static void run() throws GameActionException {
        runPre();
        G.indicatorString.append("CHK_").append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE_CARDINAL -> checkExploreCardinal();
            case EXPLORE -> checkExplore();
            case SCOUT_CHEESE -> checkScoutCheese();
            case ALFA_EXPLORE -> checkAlfaExplore();
            case ECON_MINE -> checkEconMine();
            case ECON_COLLECT -> checkEconCollect();
            case RETURN_KING -> checkReturnKing();
            case RETURN_KING_DUAL_MINE -> checkReturnKingDualMine();
            case GOTO_SQUEAKED_TARGET -> checkGotoSqueakedTarget();
            case COMBAT -> checkCombat();
            case COMBAT_CAT -> checkCombatCat();
            case BAIT_CAT -> checkBaitCat();
            case CREATE_KING -> checkCreateKing();
        }
        G.indicatorString.append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE_CARDINAL -> runExploreCardinal();
            case EXPLORE -> runExplore();
            case SCOUT_CHEESE -> runScoutCheese();
            case ALFA_EXPLORE -> runAlfaExplore();
            case ECON_MINE -> runEconMine();
            case ECON_COLLECT -> runEconCollect();
            case RETURN_KING -> runReturnKing();
            case RETURN_KING_DUAL_MINE -> runReturnKingDualMine();
            case GOTO_SQUEAKED_TARGET -> runGotoSqueakedTarget();
            case COMBAT -> runCombat();
            case COMBAT_CAT -> runCombatCat();
            case BAIT_CAT -> runBaitCat();
            case CREATE_KING -> runCreateKing();
        }
        runPost();
    }

    /* -------- COMMON -------- */

    public static MapLocation kingLocation;
    private static int newKingBroadcastX = 0;
    private static int newKingBroadcastY = 0;
    private static int lastOpponentSeenTurn = 0;
    private static int[] opponentRatHistory = new int[3];
    private static int historyIndex = 0;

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

    private static void runPre() throws GameActionException {
        opponentRatHistory[historyIndex] = G.opponentRobots.length;
        historyIndex = (historyIndex + 1) % 3;

        kingLocation = G.spawn;
        // check for a nearby king in the allyRobots list
        for (int i = G.allyRobots.size(); --i >= 0;) {
            RobotInfo robot = G.allyRobots.get(i);
            if (robot.type == UnitType.RAT_KING) {
                kingLocation = robot.getLocation();
                break;
            }
        }

        // if no king is nearby, get the location from the shared array
        MapLocation closest = Comms.kings[0];
        if (kingLocation == G.spawn && closest != null) {
            int closestDist = G.me.distanceSquaredTo(closest);
            int dist;
            for (int i = 1; i < Comms.kingCount; i++) {
                dist = G.me.distanceSquaredTo(Comms.kings[i]);
                if (dist < closestDist) {
                    closest = Comms.kings[i];
                    closestDist = dist;
                }
            }
            kingLocation = closest;
        }

        if (G.rc.getRawCheese() >= 40) {
            mode = Mode.RETURN_KING;
        }
        runComms();

        if (mode != Mode.COMBAT && Comms.inCombatTarget != null) {
            mode = Mode.GOTO_SQUEAKED_TARGET;
        }

        checkReturnKingDualMineConditions();
        checkBaitCatConditions();
        checkCombatCatConditions();
        checkCreateKingConditions();
        checkCombatConditions();

        tryPickupCheese();
    }

    private static void runComms() throws GameActionException {

        newKingBroadcastX = G.rc.readSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION);
        newKingBroadcastY = G.rc.readSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1);
    }

    /* -------- CARDINAL EXPLORE -------- */

    private static Direction directionToExplore;
    private static MapLocation targetCardinalLocation;

    private static void checkExploreCardinal() throws GameActionException {
        if (G.roundSpawned > 11) {
            mode = Mode.EXPLORE;
            checkExplore();
            return;
        }
        // return if really far (its probably safe)
        if (G.me.x <= 2 || G.me.x >= G.mapWidth - 3 || G.me.y <= 2 || G.me.y >= G.mapHeight - 3 || G.round - G.roundSpawned > 80) {
            mode = Mode.RETURN_KING;
            checkReturnKing();
            return;
        }

        // if 3 units out in our mapinfo array in G.java in the direction we're moving we have
        // mapinfo.iswall
        if (directionToExplore == null) {
            directionToExplore = G.rc.getDirection();
        }
        MapLocation loc3 = G.translateByStepsCount(G.me, directionToExplore, 3);
        if (G.rc.onTheMap(loc3)) {
            MapInfo info = G.getMapData(loc3);
            if (info != null && info.isWall()) {
                mode = Mode.RETURN_KING;
                checkReturnKing();
            }
        }

        for (int i = G.visibleMapInfos.length; --i >= 0;) {
            if (G.visibleMapInfos[i].hasCheeseMine()) {
                mode = Mode.RETURN_KING;
                checkReturnKing();
                break;
            }
        }

        Motion.treatDirtAsPassable = true;
        Motion.allowDigging = true;
    }

    private static void runExploreCardinal() throws GameActionException {
        // Move in the direction opposite to the king.
        if (directionToExplore == null || targetCardinalLocation == null) {
            directionToExplore = G.rc.getDirection();
            targetCardinalLocation = G.translateByStepsCount(G.me, directionToExplore, 100);
        }

        Motion.bugnavTowards(targetCardinalLocation, Motion.lookbackMicro);
        if (ENABLE_INDICATORS) {
            MapLocation loc = G.me.add(directionToExplore);
            G.setIndicatorLineClamped(G.me, loc, mode.r, mode.g, mode.b);
        }
        G.indicatorString.append("DIR=").append(directionToExplore).append(" ");
    }

    /* -------- EXPLORE -------- */

    public static final int EXPL_PASS_DIRT_CHEESE_THRESH = 500; // OPTNET_PARAM
    private static Direction exploreDir = null;
    private static MapLocation exploreTarget = null;
    private static int turnStartedExploring = -1;
    private static int exploreDirSwitchCount = 0;
    private static int lastExploreDirSwitchTurn = 0;

    private static void checkExplore() throws GameActionException {
        if (!POI.cheeseMines.isEmpty() && (turnStartedExploring != -1 && G.round - turnStartedExploring > 100 || G.round > 250 || G.rc.getID() % 2 == 1 && G.round > 150)) {
            mode = Mode.ECON_MINE;
            checkEconMine();
            return;
        }

//        if (POI.seenNewCheeseMine) {
//            mode = Mode.RETURN_KING;
//        }

        // if we see cheese we go look for the mine
        MapLocation farthestCheese = null;
        int maxDist = -1;
        for (MapInfo info : G.visibleMapInfos) {
            if (info.getCheeseAmount() > 0 && !info.hasCheeseMine()) {
                int distSq = G.me.distanceSquaredTo(info.getMapLocation());
                if (distSq > maxDist) {
                    maxDist = distSq;
                    farthestCheese = info.getMapLocation();
                }
            }
        }

        if (farthestCheese != null) {
            mode = Mode.SCOUT_CHEESE;
            scoutingTarget = farthestCheese;
            scoutingStartedTurn = G.round;
            return;
        }

        Motion.treatDirtAsPassable = true;
        Motion.allowDigging = true;
    }

    private static void runExplore() throws GameActionException {
        if (exploreDir == null) {
            exploreDir = G.DIRECTIONS[ZRandom.rand() % 8]; // Start with random cardinal
        }

        if (!isExploreOnMap(exploreDir) || shouldForceNewDirection(exploreDir)) {
            if (G.round - lastExploreDirSwitchTurn <= 8) {
                exploreDirSwitchCount++;
            } else {
                exploreDirSwitchCount = 1;
            }
            lastExploreDirSwitchTurn = G.round;

            if (exploreDirSwitchCount >= 5) {
                mode = Mode.ALFA_EXPLORE;
                // reset counter
                exploreDirSwitchCount = 0;
                // dont waste this turn, run more anyway
            }
            // New direction finding logic
            switch (exploreDir) {
                case NORTH:
                case SOUTH:
                case EAST:
                case WEST:
                    // It's a cardinal direction. Let's try to move diagonally away from the corner.
                    int east = (G.mapWidth - 1 - G.me.x) <= G.me.x ? 1 : -1; // 1 if closer to east
                    int north = (G.mapHeight - 1 - G.me.y) <= G.me.y ? 1 : -1; // 1 if closer to north

                    if (exploreDir == Direction.NORTH || exploreDir == Direction.SOUTH) {
                        if (east == 1)
                            exploreDir = (north == 1) ? Direction.SOUTHWEST : Direction.NORTHWEST;
                        else
                            exploreDir = (north == 1) ? Direction.SOUTHEAST : Direction.NORTHEAST;
                    } else { // EAST or WEST
                        if (north == 1)
                            exploreDir = (east == 1) ? Direction.SOUTHWEST : Direction.SOUTHEAST;
                        else
                            exploreDir = (east == 1) ? Direction.NORTHWEST : Direction.NORTHEAST;
                    }

                    // If the new diagonal is also blocked, then just rotate.
                    if (!isExploreOnMap(exploreDir) || shouldForceNewDirection(exploreDir)) {
                        // Fallback to simple rotation
                        Direction currentDir = exploreDir;
                        for (int i = 0; i < 8; i++) {
                            currentDir = currentDir.rotateRight();
                            if (isExploreOnMap(exploreDir)) {
                                exploreDir = currentDir;
                                break;
                            }
                        }
                    }
                    break;

                default: // It's a diagonal direction
                    // Just rotate until we find a good direction
                    Direction currentDir = exploreDir;
                    if (ZRandom.rand() % 2 == 0) {
                        for (int i = 0; i < 8; i++) {
                            currentDir = currentDir.rotateRight();
                            if (isExploreOnMap(currentDir)) {
                                exploreDir = currentDir;
                                break;
                            }
                        }
                    } else {
                        for (int i = 0; i < 8; i++) {
                            currentDir = currentDir.rotateLeft();
                            if (isExploreOnMap(currentDir)) {
                                exploreDir = currentDir;
                                break;
                            }
                        }
                    }
                    break;
            }
        }

        exploreTarget = G.translateByStepsCount(G.me, exploreDir, 100);
        Motion.bugnavTowards(exploreTarget, Motion.lookbackMicro);

        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, exploreTarget, mode.r, mode.g, mode.b);
        }
    }

    private static boolean isExploreOnMap(Direction d) {
        return G.rc.onTheMap(G.translateByStepsCount(G.me, exploreDir, 4));
    }

    private static boolean shouldForceNewDirection(Direction d) {
        if (!isExploreOnMap(d)) {
            return true;
        }

        MapLocation loc = G.me;
        for (int i = -1; ++i < 4;) {
            loc = loc.add(d);
            if (G.getMapData(loc) != null && G.getMapData(loc).isWall()) {
                return true;
            }
        }
        return false;
    }

    /* -------- CHEESE SCOUTING -------- */

    private static MapLocation scoutingTarget = null;
    private static int scoutingStartedTurn = -1;

    private static void checkScoutCheese() throws GameActionException {
        // if we see a cheesemine
        for (int i = G.visibleMapInfos.length; --i >= 0;) {
            if (G.visibleMapInfos[i].hasCheeseMine()) {
                mode = Mode.RETURN_KING;
                return;
            }
        }

        if (G.round - scoutingStartedTurn > 3) {
            mode = Mode.EXPLORE;
            return;
        }

        Motion.treatDirtAsPassable = true;
        Motion.allowDigging = true;
    }

    private static void runScoutCheese() throws GameActionException {
        Motion.bugnavTowards(scoutingTarget, Motion.lookbackMicro);
        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, scoutingTarget, mode.r, mode.g, mode.b);
        }
    }

    /* -------- ALFA EXPLORE -------- */

    // TODO: rewrite explore, current one is ass

    private static MapLocation alfaExploreTarget = null;
    private static int turnsSinceLastAlfaExploreTarget = 0;

    private static void checkAlfaExplore() throws GameActionException {
        if (alfaExploreTarget != null && G.me.distanceSquaredTo(alfaExploreTarget) <= 18) {
            forceGenerateAlfaExplore();
        }
        if (POI.seenNewCheeseMine) {
            mode = Mode.RETURN_KING;
        }
        // if (previousLocation != null && G.me.distanceSquaredTo(previousLocation) < 2) {
        // consecutiveTurnsStuck++;
        // } else {
        // consecutiveTurnsStuck = 0;
        // }
        // if (consecutiveTurnsStuck >= 2) {
        // mode = Mode.EXPLORE;
        // }
        if (turnsSinceLastAlfaExploreTarget > (G.mapHeight + G.mapWidth) * 2) {
            mode = Mode.EXPLORE;
        }

        Motion.treatDirtAsPassable = G.rc.getAllCheese() > EXPL_PASS_DIRT_CHEESE_THRESH;
        Motion.allowDigging = true;
    }

    private static void runAlfaExplore() throws GameActionException {
        if (alfaExploreTarget == null) {
            forceGenerateAlfaExplore();
        }

        boolean isNearEdge = G.me.x < 3 || G.me.x >= G.mapWidth - 3 || G.me.y < 3 || G.me.y >= G.mapHeight - 3;
        if (isNearEdge && !G.rc.onTheMap(alfaExploreTarget)) {
            forceGenerateAlfaExplore();
        }

        Motion.bugnavTowards(alfaExploreTarget, Motion.lookbackMicro);
        turnsSinceLastAlfaExploreTarget++;
        // previousLocation = G.me;

        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, alfaExploreTarget, mode.r, mode.g, mode.b);
        }
    }

    private static void forceGenerateAlfaExplore() {
        turnsSinceLastAlfaExploreTarget = 0;
        int randomX = ZRandom.rand() % G.mapWidth;
        int randomY = ZRandom.rand() % G.mapHeight;
        alfaExploreTarget = new MapLocation(randomX, randomY);
    }

    /* -------- ECONOMY (MINE + COLLECT) -------- */

    public static final int ECON_PASS_DIRT_CHEESE_THRESH = 5000; // OPTNET_PARAM
    public static final int ECON_RET_CHEESE_THRESH = 50; // OPTNET_PARAM
    public static final int ECON_RET_TURN_THRESH = 10; // OPTNET_PARAM
    private static MapLocation gatherTargetMine = null;
    private static MapLocation lastVisitedMine = null;
    private static boolean econFinishedBy10Turns = false;
    private static int collectStartedTurn = -1;

    private static void checkEconMine() throws GameActionException {
        if (gatherTargetMine == null) {
            if (POI.cheeseMines.isEmpty()) {
                mode = Mode.EXPLORE;
                return;
            }

            // avoid kings sitting on top of mines
            ZArrayList<MapLocation> availableMines = new ZArrayList<>();
            for (int i = 0; i < POI.cheeseMines.size(); i++) {
                MapLocation mine = POI.cheeseMines.get(i);
                boolean isNearKing = false;
                for (int k = 0; k < Comms.kingCount; k++) { // Iterate through all active kings
                    MapLocation kingLoc = Comms.kings[k];
                    if (kingLoc != null && G.getChebyshevDistance(mine, kingLoc) <= 3) {
                        isNearKing = true;
                        break; // Found a king too close, break from inner loop
                    }
                }
                if (!isNearKing) {
                    availableMines.add(mine);
                }
            }

            if (availableMines.isEmpty()) {
                mode = Mode.EXPLORE; // No available mines, so explore
                return;
            }

            // pick a different mine as the last one was slow
            if (lastVisitedMine != null && !econFinishedBy10Turns) {
                do {
                    gatherTargetMine = availableMines.get(ZRandom.rand() % availableMines.size());
                } while (gatherTargetMine.equals(lastVisitedMine) && availableMines.size() > 1);
            } else {
                gatherTargetMine = availableMines.get(ZRandom.rand() % availableMines.size());
            }
        } else {
            for (int k = 0; k < Comms.kingCount; k++) { // Iterate through all active kings
                MapLocation kingLoc = Comms.kings[k];
                if (kingLoc != null && G.getChebyshevDistance(gatherTargetMine, kingLoc) <= 3) {
                    gatherTargetMine = null;
                    checkEconMine();
                    return;
                }
            }
        }

        if (G.me.distanceSquaredTo(gatherTargetMine) <= 2) {
            mode = Mode.ECON_COLLECT;
            collectStartedTurn = G.round;
        }

        Motion.treatDirtAsPassable = G.rc.getAllCheese() > ECON_PASS_DIRT_CHEESE_THRESH;
        Motion.allowDigging = true;
    }

    private static void checkEconCollect() throws GameActionException {
        if (collectStartedTurn != -1) { // if harvesting
            if (G.rc.getRawCheese() >= ECON_RET_CHEESE_THRESH) {
                econFinishedBy10Turns = false;
                lastVisitedMine = gatherTargetMine;
                gatherTargetMine = null;
                collectStartedTurn = -1;
                mode = Mode.RETURN_KING;
                return;
            }
            if (G.round - collectStartedTurn > ECON_RET_TURN_THRESH) {
                econFinishedBy10Turns = true;
                lastVisitedMine = gatherTargetMine;
                gatherTargetMine = null;
                collectStartedTurn = -1;
                mode = Mode.RETURN_KING;
                return;
            }
        }

        Motion.treatDirtAsPassable = G.rc.getAllCheese() > ECON_PASS_DIRT_CHEESE_THRESH;
        Motion.allowDigging = true;
    }

    private static void runEconMine() throws GameActionException {
        if (gatherTargetMine == null) {
            if (G.rc.getHealth() >= AGGRESSION_MODIFIER * G.rc.getType().getHealth() && ZRandom.rand() % 2 > 0 && POI.mineSymmetry != -1) {
                gatherTargetMine = POI.predictedCheeseMines[POI.mineSymmetry].get(ZRandom.rand() % POI.predictedCheeseMines[POI.knownSymmetry].size());
            } else {
                gatherTargetMine = POI.cheeseMines.get(ZRandom.rand() % POI.cheeseMines.size());
            }
        }
        // move to mine
        Motion.bugnavTowards(gatherTargetMine, Motion.lookbackMicro);
        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, gatherTargetMine, mode.r, mode.g, mode.b);
        }
    }

    private static void runEconCollect() throws GameActionException {
        // harvest
        MapLocation bestCheese = null;
        int maxCheese = 0;
        for (MapInfo info : G.visibleMapInfos) {
            if (info.getCheeseAmount() > maxCheese) {
                maxCheese = info.getCheeseAmount();
                bestCheese = info.getMapLocation();
            }
        }
        if (bestCheese != null) {
            Motion.bugnavTowards(bestCheese, Motion.lookbackMicro);
        } else {
            // move randomly around the mine
            Motion.moveRandomly();
        }
    }

    /* -------- RETURN TO KING -------- */

    public static final int RET_PASS_DIRT_CHEESE_THRESH = 1000; // OPTNET_PARAM
    public static final int RETURN_KING_ECO_THRESHOLD = 2;
    private static int currReturnCount = 0;

    private static void checkReturnKing() throws GameActionException {
        if (POI.newCheeseMineQueue.isEmpty() && G.rc.getRawCheese() == 0 && G.me.distanceSquaredTo(kingLocation) <= 12) {
            currReturnCount++;
            if (currReturnCount - G.rc.getID() % 2 >= RETURN_KING_ECO_THRESHOLD) {
                mode = Mode.ECON_MINE;
                checkEconMine();
            } else {
                mode = Mode.EXPLORE;
            }
        }

        // if the king has placed dirt around itself we don't want to get stuck
        Motion.treatDirtAsPassable = G.me.distanceSquaredTo(kingLocation) <= 20 || G.rc.getAllCheese() > RET_PASS_DIRT_CHEESE_THRESH;
        Motion.allowDigging = true;
    }

    private static void runReturnKing() throws GameActionException {
        if (G.me.distanceSquaredTo(kingLocation) <= 12) {
            // very aggressively transfer cheese
            // spin if we're at the king but can't see it
            if (G.rc.canTransferCheese(kingLocation, G.rc.getRawCheese())) {
                G.rc.transferCheese(kingLocation, G.rc.getRawCheese());
            } else {
                if (!Motion.turn(G.me.directionTo(kingLocation))) { // on top of location
                    Motion.turn(G.rc.getDirection().rotateRight().rotateRight());
                }
                if (G.rc.canTransferCheese(kingLocation, G.rc.getRawCheese())) {
                    G.rc.transferCheese(kingLocation, G.rc.getRawCheese());
                }
            }
            // Squeak new mine locations
            if (Comms.canSqueak() && !POI.newCheeseMineQueue.isEmpty()) {
                int message = (POI.knownSymmetry + 1) << 12 | Comms.packLocation12(POI.newCheeseMineQueue.poll());
                Comms.squeak(Comms.constructMessage(Comms.MessageType.MINE, message));
            }
        }
        Motion.bugnavTowards(kingLocation, Motion.lookbackMicro);
        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, kingLocation, mode.r, mode.g, mode.b);
        }
    }

    /* -------- DUAL MINE THING idk -------- */

    public static MapLocation dualMineLocationToReport = null;

    private static void checkReturnKingDualMineConditions() throws GameActionException {
        if (POI.newCheeseMineQueue.size() >= 2 && G.round - lastOpponentSeenTurn > 20 && G.rc.getGlobalCheese() > 1500 + 500 * Comms.kingCount && G.round < 1000) {
            for (int i = 0; i < POI.newCheeseMineQueue.size(); i++) {
                for (int j = i + 1; j < POI.newCheeseMineQueue.size(); j++) {
                    MapLocation mine1 = POI.newCheeseMineQueue.get(i);
                    MapLocation mine2 = POI.newCheeseMineQueue.get(j);

                    if (G.getChebyshevDistance(mine1, mine2) < 20) {
                        int dist1 = G.getChebyshevDistance(mine1, kingLocation);
                        int dist2 = G.getChebyshevDistance(mine2, kingLocation);

                        if (dist1 >= 20 && dist2 >= 20) {
                            if (mode != Mode.RETURN_KING_DUAL_MINE) {
                                dualMineLocationToReport = mine1; // report the first one
                                mode = Mode.RETURN_KING_DUAL_MINE;
                                return;
                            }
                        }
                    }
                }
            }
        }
    }

    private static void checkReturnKingDualMine() throws GameActionException {
        if (G.me.distanceSquaredTo(kingLocation) <= 12) {
            // omg king
            if (Comms.canSqueak() && dualMineLocationToReport != null) {
                Comms.squeak(Comms.constructMessage(Comms.MessageType.DUAL_MINE_LOCATION, Comms.packLocation12(dualMineLocationToReport)));
                dualMineLocationToReport = null;
            }
            if (POI.newCheeseMineQueue.isEmpty()) {
                mode = Mode.EXPLORE;
                // DO NOT CALL A BUNCH OF CHEKC MODES IT WASTES BYTECODE
            }
        } else {
            // re-check if there is any valid dual mine pair
            boolean found_pair = false;
            if (POI.newCheeseMineQueue.size() >= 2) {
                for (int i = 0; i < POI.newCheeseMineQueue.size(); i++) {
                    for (int j = i + 1; j < POI.newCheeseMineQueue.size(); j++) {
                        MapLocation mine1 = POI.newCheeseMineQueue.get(i);
                        MapLocation mine2 = POI.newCheeseMineQueue.get(j);

                        if (G.getChebyshevDistance(mine1, mine2) < 20) {
                            if (kingLocation == null)
                                continue;
                            int dist1 = G.getChebyshevDistance(mine1, kingLocation);
                            int dist2 = G.getChebyshevDistance(mine2, kingLocation);

                            if (dist1 >= 20 && dist2 >= 20) {
                                dualMineLocationToReport = mine1; // update to new valid target
                                found_pair = true;
                                break;
                            }
                        }
                    }
                    if (found_pair)
                        break;
                }
            }

            if (!found_pair) {
                dualMineLocationToReport = null;
                mode = Mode.EXPLORE;
            }
        }

        Motion.treatDirtAsPassable = true; // get there ASAP
        Motion.allowDigging = true;
    }

    private static void runReturnKingDualMine() throws GameActionException {
        // reuse runReturnKing
        runReturnKing();
        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, kingLocation, mode.r, mode.g, mode.b);
        }
    }

    /* -------- GOTO SQUEAKED TARGET -------- */

    private static void checkGotoSqueakedTarget() throws GameActionException {
        if (Comms.inCombatTarget == null) {
            mode = Mode.EXPLORE;
            checkExplore();
            return;
        }
        if (G.opponentRobots.length > 0) {
            mode = Mode.COMBAT;
            checkCombat();
            return;
        }
        if (G.me.distanceSquaredTo(Comms.inCombatTarget) <= 2) {
            mode = Mode.EXPLORE;
            checkExplore();
            return;
        }

        Motion.treatDirtAsPassable = true;
        Motion.allowDigging = true;
    }

    private static void runGotoSqueakedTarget() throws GameActionException {
        if (Comms.inCombatTarget != null) {
            Motion.bugnavTowards(Comms.inCombatTarget, Motion.lookbackMicro);
            if (ENABLE_INDICATORS) {
                G.setIndicatorLineClamped(G.me, Comms.inCombatTarget, mode.r, mode.g, mode.b);
            }
        }
    }

    /* -------- COMBAT (RATS) -------- */

    private static RobotInfo attackTarget = null;
    private static RobotInfo previousAttackTarget = null;

    private static void checkCombatConditions() throws GameActionException {
        if (G.rc.getCarrying() != null) {
            if (mode == Mode.COMBAT) {
                mode = Mode.EXPLORE;
            }
            doThrowMicro();
            return;
        }
        if (G.opponentRobots.length > 0) {
            lastOpponentSeenTurn = G.round;
            mode = Mode.COMBAT;
            // Find the closest enemy
            int minPlayerDistSq = Integer.MAX_VALUE;
            RobotInfo closestEnemy = null;
            for (int i = -1; ++i < G.opponentRobots.length;) {
                RobotInfo enemy = G.opponentRobots.get(i);
                int distSq = G.me.distanceSquaredTo(enemy.getLocation());
                if (distSq < minPlayerDistSq) {
                    minPlayerDistSq = distSq;
                    closestEnemy = enemy;
                } else if (distSq == minPlayerDistSq) {
                    // Tie-breaker: distance to king
                    if (enemy.getLocation().distanceSquaredTo(kingLocation) < closestEnemy.getLocation().distanceSquaredTo(kingLocation)) {
                        closestEnemy = enemy;
                    }
                }
            }
            if (attackTarget != null) {
                previousAttackTarget = attackTarget;
            }
            attackTarget = closestEnemy;
        }
    }

    private static void checkCombat() throws GameActionException {
        G.rc.setIndicatorLine(G.me, attackTarget.getLocation(), mode.r, mode.g, mode.b);
        if (previousAttackTarget != null && !G.rc.canSenseRobot(previousAttackTarget.getID()) && previousAttackTarget.getHealth() > 10) {
            MapLocation prevLoc = previousAttackTarget.getLocation();
            MapLocation closestLoc = null;
            int closestDist = Integer.MAX_VALUE;
            for (Direction dir : G.DIRECTIONS) {
                if (!G.rc.canSenseLocation(prevLoc.add(dir))) {
                    int dist = G.getChebyshevDistance(prevLoc.add(dir), G.me);
                    if (closestLoc == null || closestDist > dist) {
                        closestLoc = prevLoc.add(dir);
                        closestDist = dist;
                    }
                }
            }

//            if (closestLoc == null) {
//                // opponent bot despawned? wtf something's wrong
//                G.rc.resign();
//            }

            if (closestLoc != null && closestLoc.distanceSquaredTo(G.me) <= 13) {
                Motion.turn(G.me.directionTo(closestLoc));
                if (G.rc.canSenseRobot(previousAttackTarget.getID())) {
                    attackTarget = G.rc.senseRobot(previousAttackTarget.getID());
                }
            }
        }
        if (attackTarget == null || !G.rc.canSenseRobot(attackTarget.getID())) {
            mode = Mode.EXPLORE;
            attackTarget = null;
            checkExplore();
            return;
        }

        Motion.treatDirtAsPassable = false;
        Motion.allowDigging = true;
    }

    private static void attemptPlaceRatTrap() throws GameActionException {
        Direction[] dirs = new Direction[] {G.rc.getDirection(), G.rc.getDirection().rotateRight(), G.rc.getDirection().rotateLeft()};
        for (Direction dir : dirs) {
            if (G.rc.canPlaceRatTrap(G.me.add(dir))) {
                G.rc.placeRatTrap(G.me.add(dir));
                return;
            }
        }
    }
    private static void handleAttack(RobotInfo target) throws GameActionException {
        MapLocation targetLoc = target.getLocation();
        if (G.rc.canAttack(targetLoc)) {
            if (target.getHealth() - 10 > G.rc.getHealth()) {
                G.rc.attack(targetLoc, 2);
            } else {
                G.rc.attack(targetLoc);
            }
        }
    }

    private static boolean hasTrapBetween(MapLocation a, MapLocation b) {
        Direction dirTo = a.directionTo(b);
        MapInfo a1 = G.getMapData(a.add(dirTo));
        MapInfo a2 = G.getMapData(a.add(dirTo.rotateRight()));
        MapInfo a3 = G.getMapData(a.add(dirTo.rotateLeft()));
        if (a1 != null && a1.getTrap() == TrapType.RAT_TRAP) {
            return true;
        }
        if (a2 != null && a2.getTrap() == TrapType.RAT_TRAP) {
            return true;
        }
        return a3 != null && a3.getTrap() == TrapType.RAT_TRAP;
    }

    private static void runCombat() throws GameActionException {
        if (Comms.canSqueak() && attackTarget != null) {
            Comms.squeak(Comms.constructMessage(Comms.MessageType.IN_COMBAT_TARGET, Comms.packLocation12(attackTarget.getLocation())));
        }
        Motion.allowDigging = true;
        MapLocation targetLoc = attackTarget.getLocation();
        Direction toTarget = G.me.directionTo(targetLoc);
        if (previousAttackTarget != null) {
            if (attackTarget.getRawCheeseAmount() == previousAttackTarget.getRawCheeseAmount() - 20 && G.isInViewSectorOf(attackTarget)) {
                Motion.move(toTarget.opposite());
                return;
            }
        }
        if (G.opponentRobots.length >= 3 && G.getChebyshevDistance(kingLocation, targetLoc) > 6 && G.getChebyshevDistance(G.me, targetLoc) > 2) {
            if (G.rc.getRawCheese() >= 40) {
                G.rc.placeRatTrap(G.me.add(G.rc.getDirection()));
            }
            Motion.bugnavTowards(kingLocation, Motion.lookbackMicro);
        }

        if (attackTarget.getType() == UnitType.RAT_KING) {
            if (G.getChebyshevDistance(G.me, targetLoc) == 2) {
                Motion.turn(toTarget);
                if (G.rc.canAttack(G.me.add(toTarget))) {
                    G.rc.attack(G.me.add(toTarget));
                }
                Motion.fuzzyMove(toTarget.opposite());
            } else if (G.getChebyshevDistance(G.me, targetLoc) == 3) {
                if (G.rc.isMovementReady() && G.rc.isActionReady()) {
                    Motion.fuzzyMove(toTarget);
                    Motion.turn(toTarget);
                    toTarget = G.me.directionTo(targetLoc);
                    if (G.rc.canAttack(G.me.add(toTarget))) {
                        G.rc.attack(G.me.add(toTarget));
                    }
                }
            } else if (G.getChebyshevDistance(G.me, targetLoc) == 4 && G.rc.canMove(toTarget) && G.rc.isActionReady()) {
                Motion.turn(toTarget);
                Motion.move(toTarget);
                if (G.rc.canPlaceRatTrap(G.me.add(toTarget))) {
                    G.rc.placeRatTrap(G.me.add(toTarget));
                }
            } else {
                Motion.lookbackPriorityTarget = targetLoc;
                Motion.bugnavTowards(targetLoc, Motion.lookbackMicro);
                Motion.lookbackPriorityTarget = null;
            }
            return;
        }
        boolean useThrow = true;
        for (int count : opponentRatHistory) {
            if (count > 1) {
                useThrow = false;
                break;
            }
        }
        if (useThrow || G.getChebyshevDistance(targetLoc, kingLocation) <= 5 && G.rc.getID() % 2 == 0) {
            runCombatThrow();
            return;
        }

        if (attackTarget.getCarryingRobot() != null) {
            runCombatThrow();
            return;
        }


        // CASE 1: WE CAN ENGAGE THE OPPONENT
        if (G.rc.isMovementReady() && G.getMapData(G.me.add(toTarget)) != null && !G.getMapData(G.me.add(toTarget)).isWall()) {
            // this should never happen in this situation
            if (!G.rc.isTurningReady()) G.rc.setTimelineMarker("MICRO ERROR: CANNOT TURN IN COMBAT", mode.r, mode.g, mode.b);
            if (G.getChebyshevDistance(G.me, targetLoc) > 2) {
                if (attackTarget.getHealth() - 10 > G.rc.getHealth() && (G.rc.getRawCheese() < 20 || !G.rc.isActionReady())) {
                    Motion.bugnavAway(targetLoc, Motion.lookbackMicro);
                } else {
                    if (G.getChebyshevDistance(G.me, targetLoc) == 3) {
                        if (G.rc.getHealth() >= attackTarget.getHealth() - 40 && G.rc.isActionReady() || !G.isInViewSectorOf(attackTarget)) {
                            Motion.fuzzyMove(toTarget, true, true);
                        }
                    } else {
                        Motion.fuzzyMove(toTarget, true, true);
                    }
                    if (G.rc.isActionReady() && (attackTarget.getHealth() > 50 || attackTarget.getHealth() - 10 > G.rc.getHealth()) && !hasTrapBetween(G.me, targetLoc) && G.isInViewSectorOf(attackTarget)) {
                        attemptPlaceRatTrap();
                    }
                }
            } else if (G.getChebyshevDistance(G.me, targetLoc) == 2) {
                if (G.rc.isActionReady()) {
                    boolean canBeSeen = G.isInViewSectorOf(attackTarget);
                    if (attackTarget.getHealth() > 50 && !hasTrapBetween(G.me, targetLoc) && canBeSeen) {
                        Motion.turn(toTarget);
                        attemptPlaceRatTrap();
                    } else if (canBeSeen && attackTarget.getHealth() - 10 > G.rc.getHealth()) {
                        if (G.rc.getRawCheese() >= 20) {
                            Motion.turn(toTarget);
                            attemptPlaceRatTrap();
                        } else {
                            Motion.bugnavAway(targetLoc, Motion.lookbackMicro);
                        }
                    } else {
                        MapLocation expectedLocation = G.me.add(toTarget);
                        if (!isCardinal(expectedLocation.directionTo(targetLoc))) {
                            if (G.rc.getDirection() != toTarget) {
                                Motion.turn(toTarget);
                            }
                            Motion.move(toTarget);
                            if (G.rc.canTurn()) {
                                Motion.turn(G.me.directionTo(targetLoc));
                            }
                            handleAttack(attackTarget);
                        } else if (!canBeSeen) {
                            runCombatThrow();
                        } else {
                            MapLocation moveTarget = null;
                            for (Direction dir : G.DIAGONAL_DIRECTIONS) {
                                MapLocation temp = targetLoc.add(dir);
                                if (G.getChebyshevDistance(G.me, temp) == 1) {
                                    moveTarget = temp;
                                    break;
                                }
                            }

                            if (moveTarget != null) {
                                toTarget = G.me.directionTo(moveTarget);
                                if (G.rc.getDirection() != toTarget) {
                                    Motion.turn(toTarget);
                                }
                                Motion.move(toTarget);
                                if (G.rc.canTurn()) {
                                    Motion.turn(G.me.directionTo(targetLoc));
                                }
                                handleAttack(attackTarget);
                            } else {
                                Motion.bugnavAway(targetLoc, Motion.lookbackMicro);
                            }

                        }
                    }
                } else {
                    Motion.fuzzyMove(toTarget.opposite());
                }
            } else if (G.getChebyshevDistance(G.me, targetLoc) < 2) {
                if (G.rc.getHealth() < attackTarget.getHealth() - 10) {
                    runCombatThrow();
                }
                if (G.rc.isActionReady()) {
                    if (attackTarget.getHealth() > 50 && G.isInViewSectorOf(attackTarget)) {
                        Motion.fuzzyMove(toTarget.opposite());
                        Motion.turn(toTarget);
                        attemptPlaceRatTrap();
                    } else {
                        if (isCardinal(attackTarget.getDirection())) {
                            runCombatThrow();
                        } else {
                            Motion.turn(toTarget);
                            handleAttack(attackTarget);
                            if (G.isInViewSectorOf(attackTarget) && !isCardinal(toTarget)) {
                                Motion.fuzzyMove(toTarget.opposite());
                            }
                        }
                    }
                }
            }
        } else {
            Motion.turn(toTarget);
        }

        handleAttack(attackTarget);
    }

    private static boolean isCardinal(Direction dir) {
        for (Direction d : G.CARDINAL_DIRECTIONS) {
            if (d == dir) {
                return true;
            }
        }
        return false;
    }

    private static void runCombatThrow() throws GameActionException {
        if (G.rc.getCarrying() != null) {
            doThrowMicro();
        }
        MapLocation targetLoc = attackTarget.getLocation();

        if (G.rc.canCarryRat(targetLoc)) {
            G.rc.carryRat(targetLoc);
            doThrowMicro();
            return;
        }

        Direction counterDirection = attackTarget.getDirection();
        MapLocation[] negativeTargets;

        MapLocation[] positiveTargets;
        // essentially "can i pick up this rat" with health comparison, accounting for bite w/ cheese
        if (G.rc.getHealth() > attackTarget.getHealth() || (G.rc.getHealth() > attackTarget.getHealth() + 10 && G.rc.isActionReady())
                || (G.rc.getRawCheese() >= 100 && G.rc.isMovementReady() && G.rc.isActionReady() && G.rc.getHealth() > attackTarget.getHealth() + 10)) {
            negativeTargets = new MapLocation[] {};
            positiveTargets = new MapLocation[] {
                    targetLoc.add(counterDirection),
                    targetLoc.add(counterDirection.rotateLeft()),
                    targetLoc.add(counterDirection.rotateRight()),
                    targetLoc.add(counterDirection.opposite()),
                    targetLoc.add(counterDirection.opposite().rotateLeft()),
                    targetLoc.add(counterDirection.opposite().rotateRight()),
                    targetLoc.add(counterDirection.opposite().rotateLeft().rotateLeft()),
                    targetLoc.add(counterDirection.opposite().rotateRight().rotateRight())
            };
        } else {
            positiveTargets = new MapLocation[] {
                    targetLoc.add(counterDirection.opposite()),
                    targetLoc.add(counterDirection.opposite().rotateLeft()),
                    targetLoc.add(counterDirection.opposite().rotateRight()),
                    targetLoc.add(counterDirection.opposite().rotateLeft().rotateLeft()),
                    targetLoc.add(counterDirection.opposite().rotateRight().rotateRight())
            };
            negativeTargets = new MapLocation[] {
                    targetLoc.add(counterDirection),
                    targetLoc.add(counterDirection.rotateLeft()),
                    targetLoc.add(counterDirection.rotateRight())
            };
        }

        if (ENABLE_THROW_MICRO_INDICATORS) {
            G.setIndicatorLineSafe(G.me, targetLoc, mode.r, mode.g, mode.b);
            for (MapLocation neg : negativeTargets) {
                G.setIndicatorDotSafe(neg, 255, 0, 0);
            }
            for (MapLocation pos : positiveTargets) {
                G.setIndicatorDotSafe(pos, 0, 255, 0);
            }
        }

        boolean dangerFlag = false;
        for (MapLocation neg : negativeTargets) {
            if (G.me == neg) {
                dangerFlag = true;
                break;
            }
        }

        // CASE 1: WE CAN MOVE THIS TURN
        // boolean turnAvailable = false;
        boolean strafeLocationFound = false;
        if (G.rc.isMovementReady()) {
            if (ENABLE_THROW_MICRO_INDICATORS) {
                for (MapLocation pos : positiveTargets) {
                    if (G.getChebyshevDistance(G.me, pos) == 1) {
                        G.setIndicatorLineSafe(G.me, pos, 0, 255, 0);
                    }
                }
            }
            // for (MapLocation pos : positiveTargets) {
            // if (G.getMapData(pos))
            // }
            for (MapLocation pos : positiveTargets) {
                // Direction strafeDirection = G.me.directionTo(pos);
                if (G.getChebyshevDistance(G.me, pos) == 1 && G.rc.canMove(G.me.directionTo(pos))) {
                    strafeLocationFound = true;
                    // if (G.rc.getDirection() == strafeDirection) {
                    //     turnAvailable = true;
                    // }
                    Motion.move(G.me.directionTo(pos)); // force move, even if it means strafing
                    if (!G.rc.canSenseRobot(attackTarget.getID())) {
                        if (Motion.turn(G.me.directionTo(targetLoc))) {
                            if (G.rc.canCarryRat(targetLoc)) {
                                G.rc.carryRat(targetLoc);
                                doThrowMicro();
                            } else {
                                doThrowAttack(targetLoc, attackTarget);
                                if (G.rc.canTurn()) {
                                    Motion.turn(G.me.directionTo(targetLoc));
                                }
                            }
                        }
                    } else {
                        if (G.rc.canCarryRat(targetLoc)) {
                            G.rc.carryRat(targetLoc);
                            doThrowMicro();
                        } else {
                            doThrowAttack(targetLoc, attackTarget);
                            if (G.rc.canTurn()) {
                                Motion.turn(G.me.directionTo(targetLoc));
                            }
                        }
                    }

                }
            }

            if (strafeLocationFound) {
                Motion.bugnavTowards(targetLoc);
            } else if (dangerFlag) {
                if (G.rc.isActionReady() && G.rc.getGlobalCheese() > 750) {
                    MapLocation trapLoc = G.me;
                    if (G.rc.canMove(G.me.directionTo(targetLoc).opposite())) {
                        Motion.move(G.me.directionTo(targetLoc).opposite());
                    } else if (G.rc.canMove(G.me.directionTo(targetLoc).opposite().rotateLeft())) {
                        Motion.move(G.me.directionTo(targetLoc).opposite().rotateLeft());
                    } else if (G.rc.canMove(G.me.directionTo(targetLoc).opposite().rotateRight())) {
                        Motion.move(G.me.directionTo(targetLoc).opposite().rotateRight());
                    }
                    if (G.rc.canPlaceRatTrap(G.me.add(G.me.directionTo(targetLoc)))) {
                        G.rc.placeRatTrap(G.me.add(G.me.directionTo(targetLoc)));
                    } else {
                        G.rc.placeRatTrap(trapLoc);
                    }
                } else {
                    Motion.lookbackRequiredTarget = targetLoc;
                    Motion.bugnavAway(targetLoc, Motion.lookbackMicro);
                    Motion.lookbackRequiredTarget = null;
                }
            } else {

                if (G.rc.isActionReady() && G.rc.getGlobalCheese() > 750) {
                    if (G.rc.canPlaceRatTrap(targetLoc.add(targetLoc.directionTo(G.me)))) {
                        if (G.rc.canTurn(G.me.directionTo(targetLoc))) {
                            G.rc.turn(G.me.directionTo(targetLoc));
                        }
                        G.rc.placeRatTrap(targetLoc.add(targetLoc.directionTo(G.me)));
                        return;
                    }
                }
            }
        }

        if (G.rc.canAttack(targetLoc)) {
            G.rc.attack(targetLoc);
        } else {
            Motion.bugnavTowards(targetLoc);
            if (G.rc.canAttack(targetLoc)) {
                G.rc.attack(targetLoc);
            }
        }
    }

    private static void doThrowMicro() throws GameActionException {
         if (!G.rc.isActionReady()) {
            return;
         }
        // I will assume the rat is already being carried.

        Direction bestDir = null;
        int closestTargetDist = 6; // max search distance + 1
        // MapLocation throwTarget = null;
        boolean opponentBonus = false;

        for (Direction dir : G.DIRECTIONS) {
            MapLocation oneStep = G.me.add(dir);

            // Disqualify if the tile in that direction next to our unit is blocked
            boolean isBlocked = false;
            if (!G.rc.onTheMap(oneStep) || G.getMapData(oneStep) != null && !G.getMapData(oneStep).isPassable()) {
                continue;
            }
            MapInfo mi = G.getMapData(oneStep);
            if (mi != null && (mi.isWall() || mi.isDirt())) {
                isBlocked = true;
                if (ENABLE_THROW_MICRO_INDICATORS) {
                    G.indicatorString.append("B").append(dir.ordinal()).append(" ");
                    G.setIndicatorDotSafe(oneStep, 0, 0, 0);
                }
            } else if (mi == null) {
                // Can't sense, assume blocked
                isBlocked = true;
                if (ENABLE_THROW_MICRO_INDICATORS)
                    G.indicatorString.append("N").append(dir.ordinal()).append(" ");
            }

            if (!isBlocked) {
                for (int i = -1; ++i < G.allyRobots.size();) {
                    RobotInfo ri = G.allyRobots.get(i);
                    if (ri.location.equals(oneStep)) {
                        isBlocked = true;
                        if (ENABLE_THROW_MICRO_INDICATORS) {
                            G.setIndicatorDotSafe(oneStep, 255, 255, 255);
                            G.indicatorString.append("B").append(dir.ordinal()).append(" ");
                        }
                        break;
                    }
                }
            }

            if (!isBlocked) {
                for (int i = -1; ++i < G.opponentRobots.size();) {
                    RobotInfo ri = G.opponentRobots.get(i);
                    if (ri.location.equals(oneStep) && G.rc.getCarrying().getID() != ri.getID()) {
                        isBlocked = true;
                        if (ENABLE_THROW_MICRO_INDICATORS) {
                            G.setIndicatorDotSafe(oneStep, 255, 150, 150);
                            G.indicatorString.append("B").append(dir.ordinal()).append(" ");
                        }
                        break;
                    }
                }
            }

            if (isBlocked)
                continue;


            boolean allyInTheWay = false;
            for (int j = -1; ++j < G.allyRobots.size();) {
                RobotInfo ri = G.allyRobots.get(j);
                int dx = ri.location.x - G.me.x;
                int dy = ri.location.y - G.me.y;
                int dist = Math.max(Math.abs(dx), Math.abs(dy));
                if (dist > 0 && dist <= 3) {
                    // Check if it is in the same direction as dir
                    if (dx * dir.dy == dy * dir.dx && Integer.signum(dx) == dir.dx && Integer.signum(dy) == dir.dy) {
                        allyInTheWay = true;
                        if (ENABLE_THROW_MICRO_INDICATORS)
                            G.indicatorString.append("A").append(dir.ordinal()).append(" ");
                        break;
                    }
                }
            }
            if (allyInTheWay) {
                continue;
            }

            // Now find the closest wall/dirt in this valid direction
            for (int i = 2; i <= 5; i++) {
                MapLocation scanLoc = G.me.translate(dir.dx * i, dir.dy * i);
                if (!G.rc.onTheMap(scanLoc)) {
                    if (!opponentBonus) {
                        // G.setIndicatorLineSafe(G.me, scanLoc, 0, 0, 0);
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                            // throwTarget = scanLoc;
                        }
                        if (ENABLE_THROW_MICRO_INDICATORS)
                            G.indicatorString.append("M").append(dir.ordinal()).append(" ");
                    }
                    break; // Found the first wall/dirt, so stop scanning further in this direction
                }


                MapInfo info = G.getMapData(scanLoc);

                boolean currentHasOpponentBonus = false;
                // Check for opponents
                for (int j = -1; ++j < G.opponentRobots.size();) {
                    RobotInfo robot = G.opponentRobots.get(j);
                    if (robot.location.equals(scanLoc)) {
                        currentHasOpponentBonus = true;
                        if (ENABLE_THROW_MICRO_INDICATORS) {
                            G.rc.setIndicatorLine(G.me, scanLoc, 255, 255, 255);
                            G.indicatorString.append("V").append(dir.ordinal()).append(" ");
                        }
                        break;
                    }
                }
                if (currentHasOpponentBonus) {
                    if (!opponentBonus) {
                        closestTargetDist = i;
                        bestDir = dir;
                        // throwTarget = scanLoc;
                        opponentBonus = true;
                    } else {
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                            // throwTarget = scanLoc;
                        }
                    }
                    break; // found opponent, so stop scan
                }

                if (info != null && (info.isWall() || info.isDirt())) {
                    if (currentHasOpponentBonus == opponentBonus) {
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                            // throwTarget = scanLoc;
                        }
                        if (ENABLE_THROW_MICRO_INDICATORS) {
                            G.rc.setIndicatorLine(G.me, scanLoc, 0, 0, 0);
                            G.indicatorString.append("W").append(dir.ordinal()).append(" ");
                        }
                    }
                    break; // Found the first wall/dirt, so stop scanning further in this direction
                }
            }
        }

        if (bestDir == null) {
            // bestDir = getKingLocation().directionTo(G.me);
        }

        if (bestDir != null) {
            if (G.facing != bestDir) {
                Motion.turn(bestDir);
            }
            if (G.rc.getDirection() == bestDir) {
                G.rc.throwRat();
            }
        }
    }

    private static void doThrowAttack(MapLocation targetLoc, RobotInfo attackTarget) throws GameActionException {
        int myHealth = G.rc.getHealth();
        int oppHealth = attackTarget.getHealth();
        if (oppHealth == myHealth) {
            if (G.rc.canAttack(targetLoc)) {
                G.rc.attack(targetLoc, 1);
            }
        } else if (oppHealth < myHealth) {
            if (G.rc.canAttack(targetLoc)) {
                G.rc.attack(targetLoc);
            }
        } else if (oppHealth - 2 < myHealth) {
            if (G.rc.canAttack(targetLoc, Math.max(2, oppHealth - 9 - myHealth))) {
                G.rc.attack(targetLoc, Math.max(2, oppHealth - 9 - myHealth));
            }
        } else if (G.rc.getRawCheese() >= 100 && oppHealth - 8 < myHealth) {
            if (G.rc.canAttack(targetLoc, Math.max(50, oppHealth - 9 - myHealth))) {
                G.rc.attack(targetLoc, Math.max(50, oppHealth - 9 - myHealth));
            }
        } else {
            if (G.rc.canAttack(targetLoc)) {
                G.rc.attack(targetLoc, 1);
            }
        }

        // G.indicatorString.append("THP:").append(G.rc.senseRobot(attackTarget.getID()).getHealth()).append("
        // ");
    }

    /* -------- COMBAT (CATS) -------- */

    private static void checkCombatCatConditions() throws GameActionException {
//         TODO: re-implement this mode? cats are too difficult to kite now
         if (G.cats.length > 0 && G.rc.getRawCheese() <= 20) {
             RobotInfo cat = G.cats.get(0);
             Direction catDir = cat.getDirection();
             Direction dirToMe = cat.getLocation().directionTo(G.me);
             int angle = Math.abs(catDir.ordinal() - dirToMe.ordinal());
             if (G.rc.getGlobalCheese() > 1500 && angle > 2 && angle < 6 || G.rc.isCooperation()) { // cat is facing away
                mode = Mode.COMBAT_CAT;
             }
         }
    }

    private static void checkCombatCat() throws GameActionException {
        if (G.cats.length == 0) {
            mode = Mode.EXPLORE;
            checkExplore();
        }

        Motion.treatDirtAsPassable = false;
        Motion.allowDigging = true;
    }

    private static void runCombatCat() throws GameActionException {
        if (G.cats.length > 0) {
            RobotInfo cat = G.cats.get(0);
            MapLocation attackLoc = G.me.add(G.me.directionTo(cat.getLocation()));
            MapLocation catLoc = cat.getLocation();

            MapLocation[] catBody = new MapLocation[4];
            catBody[0] = cat.getLocation();
            catBody[1] = new MapLocation(cat.getLocation().x + 1, cat.getLocation().y);
            catBody[2] = new MapLocation(cat.getLocation().x, cat.getLocation().y + 1);
            catBody[3] = new MapLocation(cat.getLocation().x + 1, cat.getLocation().y + 1);

            if (G.rc.isCooperation()) {
                for (MapLocation body : catBody) {
                    for (Direction dir : G.ALL_DIRECTIONS) {
                        if (G.rc.canPlaceCatTrap(body.add(dir))) {
                            G.rc.placeCatTrap(body.add(dir));
                        } else if (G.rc.canTurn()) {
                            Motion.turn(G.me.directionTo(body.add(dir)));
                            if (G.rc.canPlaceCatTrap(body.add(dir))) {
                                G.rc.placeCatTrap(body.add(dir));
                            }
                        }
                    }
                }
                Motion.bugnavTowards(catLoc);
                for (MapLocation body : catBody) {
                    for (Direction dir : G.ALL_DIRECTIONS) {
                        if (G.rc.canPlaceCatTrap(body.add(dir))) {
                            G.rc.placeCatTrap(body.add(dir));
                        } else if (G.rc.canTurn()) {
                            Motion.turn(G.me.directionTo(body.add(dir)));
                            if (G.rc.canPlaceCatTrap(body.add(dir))) {
                                G.rc.placeCatTrap(body.add(dir));
                            }
                        }
                    }
                }
                return;
            }
            // if already in a blind spot and can attack, do it
            if (!G.rc.isActionReady() || G.rc.canAttack(attackLoc)) {
                Direction catDir = cat.getDirection();
                Direction dirToMe = cat.getLocation().directionTo(G.me);
                Motion.turn(dirToMe.opposite());
                int angle = Math.abs(catDir.ordinal() - dirToMe.ordinal());
                if (ENABLE_INDICATORS)
                    G.rc.setIndicatorLine(G.me, catLoc, mode.r, mode.g, mode.b);
                if (angle > 2 && angle < 6 && G.rc.canAttack(attackLoc)) { // cat is facing away
                    G.rc.attack(attackLoc);
                    return;
                }
            }

            // Move to a blind spot
            Direction behindCatDir = cat.getDirection().opposite();
            MapLocation targetLoc = cat.getLocation().add(behindCatDir);

            // find a bordering tile that is a blind spot

            MapLocation bestTarget = null;
            int bestDist = Integer.MAX_VALUE;

            for (MapLocation bodyPart : catBody) {
                for (Direction dir : G.DIRECTIONS) {
                    MapLocation borderingTile = bodyPart.add(dir);
                    if (G.rc.canMove(G.me.directionTo(borderingTile))) {
                        Direction catDir = cat.getDirection();
                        Direction dirToTile = cat.getLocation().directionTo(borderingTile);
                        int angle = Math.abs(catDir.ordinal() - dirToTile.ordinal());
                        if (angle > 2 && angle < 6) { // tile is in blind spot
                            int dist = G.me.distanceSquaredTo(borderingTile);
                            if (dist < bestDist) {
                                bestDist = dist;
                                bestTarget = borderingTile;
                            }
                        }
                    }
                }
            }

            if (bestTarget != null) {
                Motion.bugnavTowards(bestTarget, Motion.lookbackMicro);
            } else {
                // if no such tile, just move behind
                Motion.bugnavTowards(targetLoc, Motion.lookbackMicro);
            }
            if (G.rc.canAttack(G.me.add(G.me.directionTo(cat.getLocation())))) {
                G.rc.attack(G.me.add(G.me.directionTo(cat.getLocation())));
            }
        }
    }

    /* -------- CAT BAITING -------- */

    // private static int baitCatMoveAwayCounter = 0;
    private static MapLocation lastCatLocation = null;
    private static int lastCatSeenTurn = 0;

    private static void checkBaitCatConditions() throws GameActionException {
        if (G.cats.length > 0 && G.rc.getRawCheese() <= 100) {
            MapLocation catLoc = G.cats.get(0).getLocation();
            ZArrayList<MapLocation> line = getLine(G.me, catLoc);

            // we can safely ignore cats if there's walls between

            int consecutiveWallsOnLine = 0;
            boolean twoAdjacentWalls = false;
            int maxConsecutiveWallsOnLine = 0;

            for (MapLocation locOnLine : line) {
                MapInfo infoOnLine = G.getMapData(locOnLine);
                if (infoOnLine != null && infoOnLine.isWall()) {
                    consecutiveWallsOnLine++;
                    // Check for adjacent walls
                    for (Direction dir : G.DIRECTIONS) {
                        MapLocation adjacentLoc = locOnLine.add(dir);
                        MapInfo adjacentInfo = G.getMapData(adjacentLoc);
                        if (adjacentInfo != null && adjacentInfo.isWall()) {
                            twoAdjacentWalls = true;
                            break; // Found an adjacent wall, no need to check other neighbors
                        }
                    }
                } else {
                    maxConsecutiveWallsOnLine = Math.max(maxConsecutiveWallsOnLine, consecutiveWallsOnLine);
                    consecutiveWallsOnLine = 0;
                }
                if (twoAdjacentWalls) {
                    break; // Found adjacent walls, no need to check rest of the line
                }
            }
            maxConsecutiveWallsOnLine = Math.max(maxConsecutiveWallsOnLine, consecutiveWallsOnLine);

            if (maxConsecutiveWallsOnLine > 4) {
                Comms.squeak(Comms.constructMessage(Comms.MessageType.CAT, Comms.packLocation12(catLoc)));
            }

            if (!twoAdjacentWalls) {
                mode = Mode.BAIT_CAT;
                if (G.rc.canAttack(catLoc)) {
                    G.rc.attack(catLoc);
                }
            }
        }
    }

    private static void checkBaitCat() throws GameActionException {
        if (G.cats.length > 0) {
            lastCatSeenTurn = G.round;
            lastCatLocation = G.cats.get(0).getLocation();
        }
        if (G.round - lastCatSeenTurn > 5) {
            mode = Mode.EXPLORE;
            // baitCatMoveAwayCounter = 0;
            checkExplore();
        }

        Motion.treatDirtAsPassable = false;
        Motion.allowDigging = true;
    }

    private static void runBaitCat() throws GameActionException {
        if (kingLocation == null) {
            mode = Mode.EXPLORE;
            return;
        }

        MapLocation catLoc = lastCatLocation; // Use last known cat location
        if (G.cats.length > 0) { // Update if cat is visible
            catLoc = G.cats.get(0).getLocation();
        }

        // --- Existing Alfa-ported trap placement logic ---
        // Assuming G.cats.length > 0 here because of checkBaitCatConditions
        RobotInfo visibleCat = G.cats.get(0);
        Direction catDir = visibleCat.getDirection();
        Direction dirToMe = catLoc.directionTo(G.me);
        boolean isFacingMe = (dirToMe == catDir || dirToMe == catDir.rotateLeft() || dirToMe == catDir.rotateRight());
        boolean isMovementCooldownLow = G.rc.getRawCheese() < 100; // Original logic from Alfa

        if (isFacingMe && isMovementCooldownLow) {
            MapLocation bestTrapLoc = null;
            int bestDistToMidpoint = Integer.MAX_VALUE;

            MapLocation[] trapSpocs = new MapLocation[] {
                    new MapLocation(catLoc.x - 1, catLoc.y - 1),
                    new MapLocation(catLoc.x, catLoc.y - 1),
                    new MapLocation(catLoc.x + 1, catLoc.y - 1),
                    new MapLocation(catLoc.x + 2, catLoc.y - 1),
                    new MapLocation(catLoc.x - 1, catLoc.y),
                    new MapLocation(catLoc.x + 2, catLoc.y),
                    new MapLocation(catLoc.x - 1, catLoc.y + 1),
                    new MapLocation(catLoc.x + 2, catLoc.y + 1),
                    new MapLocation(catLoc.x - 1, catLoc.y + 2),
                    new MapLocation(catLoc.x, catLoc.y + 2),
                    new MapLocation(catLoc.x + 1, catLoc.y + 2),
                    new MapLocation(catLoc.x + 2, catLoc.y + 2)
            };


            for (MapLocation trapLoc : trapSpocs) {
                if (G.rc.canPlaceCatTrap(trapLoc)) {
                    MapLocation midpoint = new MapLocation((G.spawn.x + catLoc.x) / 2, (G.spawn.y + catLoc.y) / 2);
                    int distToMidpoint = trapLoc.distanceSquaredTo(midpoint);
                    if (distToMidpoint < bestDistToMidpoint) {
                        bestDistToMidpoint = distToMidpoint;
                        bestTrapLoc = trapLoc;
                    }
                }
            }

            if (bestTrapLoc != null) {
                G.rc.placeCatTrap(bestTrapLoc);
                // this was -1, but that would end up being a cat message at (0, 0)
                Comms.squeak(Comms.constructMessage(Comms.MessageType.CAT, Comms.packLocation12(catLoc)));
                return; // Action taken, return
            }
        }
        // --- End of existing Alfa-ported trap placement logic ---

        // --- New baiting logic ---
        // if (G.me.distanceSquaredTo(kingLocation) > catLoc.distanceSquaredTo(kingLocation)) {
        // if (baitCatMoveAwayCounter == 0) { // Only set counter and squeak once
        // baitCatMoveAwayCounter = 5;
        // Comms.squeak(Comms.constructMessage(Comms.MessageType.CAT, Comms.packLocation12(catLoc))); //
        // Generic cat baiting message
        // }
        // if (baitCatMoveAwayCounter > 0) {
        // Motion.bugnavAway(kingLocation, Motion.lookbackMicro);
        // baitCatMoveAwayCounter--;
        // }
        // } else {
        // Reset counter if condition is no longer met
        // baitCatMoveAwayCounter = 0;

        // MapLocation awayFromKingTarget = G.translateByStepsCount(kingLocation,
        // kingLocation.directionTo(catLoc), 2 * G.getChebyshevDistance(kingLocation, catLoc));
        Motion.bugnavAround(catLoc, 4, 81, Motion.lookbackMicro);
        if (ENABLE_INDICATORS) {
            G.rc.setIndicatorLine(G.me, catLoc, mode.r, mode.g, mode.b);
        }
        // G.rc.setIndicatorLine(G.me, awayFromKingTarget, 255, 0, 255); // prio target
        // Motion.bugnavAround(catLoc, 4, 81, awayFromKingTarget); // bugnavAround with prioritization
        // }
    }

    private static ZArrayList<MapLocation> getLine(MapLocation start, MapLocation end) {
        ZArrayList<MapLocation> line = new ZArrayList<>();
        int x0 = start.x;
        int y0 = start.y;
        int x1 = end.x;
        int y1 = end.y;

        int dx = Math.abs(x1 - x0);
        int dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1;
        int sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;

        while (true) {
            line.add(new MapLocation(x0, y0));
            if (x0 == x1 && y0 == y1)
                break;
            int e2 = 2 * err;
            if (e2 >= dy) {
                err += dy;
                x0 += sx;
            }
            if (e2 <= dx) {
                err += dx;
                y0 += sy;
            }
        }
        return line;
    }

    /* -------- KING CREATION -------- */

    public static final int NEW_KING_DROP_CHEESE_RATE = 20; // OPTNET_PARAM
    public static final int NEW_KING_DROP_DIST = 225; // OPTNET_PARAM
    public static final int NEW_KING_PASS_DIRT_CHEESE_THRESH = 2000; // OPTNET_PARAM
    public static final int NEW_KING_MIN_DIST_OBSTRUCT_CHECK = 40; // OPTNET_PARAM
    private static MapLocation newKingTarget = null;
    private static MapLocation lastArrayNewKingTarget = null;
    private static boolean newKingTargetObstructed = false;
    private static boolean foundKingNucleus = false;
    private static boolean isKingNucleus = false;
    private static int nucleusSearchCooldown = 0;

    @SuppressWarnings("incomplete-switch")
    private static void checkCreateKingConditions() throws GameActionException {
        // this can be triggered at any point
        int spamX = G.rc.readSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION);
        if (spamX > 0) {
            int spamY = G.rc.readSharedArray(Comms.ArrayLocation.NEW_KING_LOCATION + 1);
            MapLocation target = new MapLocation(spamX & 0b111111, spamY);
            // drop all explore but only do economy if cheese sufficient
            // returning to king means slow rats + we need the cheese
            switch (mode) {
                case EXPLORE_CARDINAL:
                case EXPLORE:
                case SCOUT_CHEESE:
                case ALFA_EXPLORE:
                case RETURN_KING_DUAL_MINE:
                    // all of these cna be interrupted by create king call
                    mode = Mode.CREATE_KING;
                    break;
                case ECON_MINE:
                case COMBAT_CAT:
                case BAIT_CAT:
                    // these only get interrupted with sufficient cheese
                    if (G.cheeseRate >= NEW_KING_DROP_CHEESE_RATE || G.me.distanceSquaredTo(target) <= NEW_KING_DROP_DIST) {
                        mode = Mode.CREATE_KING;
                    }
                    break;
                case ECON_COLLECT:
                case RETURN_KING:
                case COMBAT:
                case CREATE_KING:
                    // these can't be interrupted at all
                    break;
            }
        }
    }

    private static void checkCreateKing() throws GameActionException {
        // yeah we ain't leaving if we can help it
        if (newKingBroadcastX == 0) {
            mode = Mode.EXPLORE;
            newKingTarget = null;
            lastArrayNewKingTarget = null;
            newKingTargetObstructed = false;
            foundKingNucleus = false;
            isKingNucleus = false;
            return;
        }
        MapLocation target = new MapLocation(newKingBroadcastX & 0b111111, newKingBroadcastY);
        if (newKingTarget == null || !target.equals(lastArrayNewKingTarget)) {
            newKingTarget = target;
            newKingTargetObstructed = false;
            foundKingNucleus = false;
            isKingNucleus = false;
            nucleusSearchCooldown = 6; // prevent previous nuclei squeaks from being processed
            G.indicatorString.append("LOC_RESET ");
        }
        lastArrayNewKingTarget = target;
        nucleusSearchCooldown--;

        Motion.treatDirtAsPassable = true;
        Motion.allowDigging = true;
    }

    private static void runCreateKing() throws GameActionException {
        // path to target first, and if obstructed, spread and greedily become king center
        // we might end up making a lot of kings accidentally but whatever
        // if however there's a nearby king nuclei we go there
        if (!foundKingNucleus && !Comms.nearbyKingNuclei.isEmpty() && nucleusSearchCooldown <= 0) {
            newKingTarget = G.getClosest(Comms.nearbyKingNuclei.getKeys());
            foundKingNucleus = true;
            G.indicatorString.append("NUCLEUS=").append(newKingTarget).append(" ");
        }
        if (isKingNucleus) {
            // isKingNucleus not necessarily already on the target
            if (!G.me.equals(newKingTarget)) {
                Motion.bugnavTowards(newKingTarget, Motion.lookbackMicro);
            }
            // constantly broadcast this
            Comms.squeak(Comms.constructMessage(Comms.MessageType.KING_NUCLEUS, 0));
            // spin
            Motion.turn(G.facing.rotateRight().rotateRight());
            // try to form
            if (G.rc.canBecomeRatKing()) {
                G.rc.becomeRatKing();
            }
            G.indicatorString.append("IS_NUCLEUS ");
            if (ENABLE_INDICATORS) {
                G.setIndicatorDotSafe(newKingTarget, 255, 100, 0);
                G.setIndicatorLineSafe(G.me, newKingTarget, 255, 100, 0);
                G.setIndicatorLineSafe(G.me.add(Direction.NORTHWEST), G.me.add(Direction.NORTHEAST), 255, 100, 0);
                G.setIndicatorLineSafe(G.me.add(Direction.NORTHEAST), G.me.add(Direction.SOUTHEAST), 255, 100, 0);
                G.setIndicatorLineSafe(G.me.add(Direction.SOUTHEAST), G.me.add(Direction.SOUTHWEST), 255, 100, 0);
                G.setIndicatorLineSafe(G.me.add(Direction.SOUTHWEST), G.me.add(Direction.NORTHWEST), 255, 100, 0);
            }
        } else {
            // don't randomly create a king nucleus out in the middle of nowhere (and no redundant checks)
            if (!foundKingNucleus && !newKingTargetObstructed && G.me.distanceSquaredTo(newKingTarget) < NEW_KING_MIN_DIST_OBSTRUCT_CHECK) {
                MapInfo[] targetAreaInfos = G.getMapDataRect(G.clampLocationToMap(newKingTarget.add(Direction.NORTHWEST)), G.clampLocationToMap(newKingTarget.add(Direction.NORTHEAST)));
                for (int i = targetAreaInfos.length; --i >= 0;) {
                    if (targetAreaInfos[i] != null && targetAreaInfos[i].isWall()) {
                        newKingTargetObstructed = true;
                        break;
                    }
                }
                RobotInfo r;
                for (int i = G.allyRobots.size(); --i >= 0;) {
                    if ((r = G.allyRobots.get(i)).getType() == UnitType.RAT_KING && G.getChebyshevDistance(r.getLocation(), newKingTarget) <= 2) {
                        newKingTargetObstructed = true;
                        break;
                    }
                }
            }
            if (newKingTargetObstructed) {
                // greedily grab locations (using all the bytecode in the world to do so)
                Motion.spreadRandomly();
                G.indicatorString.append("OBSTRUCTED ");
                MapLocation seedLoc = getNewKingNucleusLocationCodegen();
                if (seedLoc != null) {
                    newKingTarget = seedLoc;
                    foundKingNucleus = true;
                    isKingNucleus = true;
                    // squeak this to try and stop other rats from also becoming nucleus
                    Comms.squeak(Comms.constructMessage(Comms.MessageType.KING_NUCLEUS, 0));
                    // probably go sit on it
                    Motion.bugnavTowards(newKingTarget, Motion.lookbackMicro);
                    G.indicatorString.append("IS_NUCLEUS=").append(newKingTarget).append(" ");
                    if (ENABLE_INDICATORS) {
                        G.setIndicatorDotSafe(newKingTarget, 255, 100, 0);
                        G.setIndicatorLineSafe(G.me, newKingTarget, 255, 100, 0);
                        G.setIndicatorLineSafe(newKingTarget.add(Direction.NORTHWEST), newKingTarget.add(Direction.NORTHEAST), 255, 100, 0);
                        G.setIndicatorLineSafe(newKingTarget.add(Direction.NORTHEAST), newKingTarget.add(Direction.SOUTHEAST), 255, 100, 0);
                        G.setIndicatorLineSafe(newKingTarget.add(Direction.SOUTHEAST), newKingTarget.add(Direction.SOUTHWEST), 255, 100, 0);
                        G.setIndicatorLineSafe(newKingTarget.add(Direction.SOUTHWEST), newKingTarget.add(Direction.NORTHWEST), 255, 100, 0);
                    }
                }
            } else {
                // not a nucleus and target not obstructed
                int numRats = 0;
                for (int i = 9; --i >= 0;) {
                    if (G.rc.canSenseRobotAtLocation(newKingTarget.add(G.ALL_DIRECTIONS[i])))
                        numRats++;
                }
                Motion.lookbackPriorityTarget = newKingTarget;
                if (numRats < 7) {
                    if (!G.me.isAdjacentTo(newKingTarget) || !G.rc.canSenseRobotAtLocation(newKingTarget)) {
                        // sit there once we're there (but also become nucleus if no nucleus)
                        Motion.bugnavTowards(newKingTarget, Motion.lookbackMicro);
                    }
                    G.indicatorString.append("NUCLEUS_<7 ");
                } else if (numRats > 7 && G.getChebyshevDistance(G.me, newKingTarget) <= 2) {
                    Motion.bugnavAway(newKingTarget, Motion.lookbackMicro);
                    G.indicatorString.append("NUCLEUS_>7 ");
                } else {
                    Motion.bugnavAround(newKingTarget, 2, 15);
                    G.indicatorString.append("NUCLEUS_=7 ");
                }
                Motion.lookbackPriorityTarget = null;
                if (G.me.equals(newKingTarget)) {
                    foundKingNucleus = true;
                    isKingNucleus = true;
                    G.indicatorString.append("IS_NUCLEUS=").append(newKingTarget).append(" ");
                    if (ENABLE_INDICATORS) {
                        G.setIndicatorDotSafe(newKingTarget, 255, 100, 0);
                        G.setIndicatorLineSafe(G.me.add(Direction.NORTHWEST), G.me.add(Direction.NORTHEAST), 255, 100, 0);
                        G.setIndicatorLineSafe(G.me.add(Direction.NORTHEAST), G.me.add(Direction.SOUTHEAST), 255, 100, 0);
                        G.setIndicatorLineSafe(G.me.add(Direction.SOUTHEAST), G.me.add(Direction.SOUTHWEST), 255, 100, 0);
                        G.setIndicatorLineSafe(G.me.add(Direction.SOUTHWEST), G.me.add(Direction.NORTHWEST), 255, 100, 0);
                    }
                }
                if (ENABLE_INDICATORS) {
                    G.setIndicatorLineSafe(G.me, newKingTarget, mode.r, mode.g, mode.b);
                    G.setIndicatorDotSafe(newKingTarget, 255, 100, 0);
                }
            }
        }
        // just in case we have cheese
        if (G.me.distanceSquaredTo(kingLocation) <= 12) {
            // very aggressively transfer cheese
            if (G.rc.canTransferCheese(kingLocation, G.rc.getRawCheese())) {
                G.rc.transferCheese(kingLocation, G.rc.getRawCheese());
            }if (G.rc.canTransferCheese(kingLocation.add(kingLocation.directionTo(G.me)), G.rc.getRawCheese())) {
                G.rc.transferCheese(kingLocation.add(kingLocation.directionTo(G.me)), G.rc.getRawCheese());
            }
            // Squeak new mine locations
            if (Comms.canSqueak() && !POI.newCheeseMineQueue.isEmpty()) {
                int message = (POI.knownSymmetry + 1) << 12 | Comms.packLocation12(POI.newCheeseMineQueue.poll());
                Comms.squeak(Comms.constructMessage(Comms.MessageType.MINE, message));
            }
        }
    }

    private static MapLocation getNewKingNucleusLocationCodegen() throws GameActionException {
        // middle square is put first since getting is just get first
        ZLocationSet locs = new ZLocationSet();
        locs.add(new MapLocation(1, 1));
        locs.add(new MapLocation(0, 0));
        locs.add(new MapLocation(1, 0));
        locs.add(new MapLocation(2, 0));
        locs.add(new MapLocation(2, 1));
        locs.add(new MapLocation(2, 2));
        locs.add(new MapLocation(1, 2));
        locs.add(new MapLocation(0, 2));
        locs.add(new MapLocation(0, 1));
        int i, w = G.mapWidth, m = G.me.y * w + G.me.x;
        if (((!G.rc.onTheMap(G.me.translate(-2, -2)) || (G.mapData[(i = m + -2 * w + -2)] != null && G.mapData[i].isWall())) && (locs.remove(0, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, -2)) || (G.mapData[(i = m + -2 * w + -1)] != null && G.mapData[i].isWall())) && (locs.remove(0, 0) || true) && (locs.remove(1, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, -2)) || (G.mapData[(i = m + -2 * w)] != null && G.mapData[i].isWall())) && (locs.remove(0, 0) || true) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, -2)) || (G.mapData[(i = m + -2 * w + 1)] != null && G.mapData[i].isWall())) && (locs.remove(1, 0) || true) && (locs.remove(2, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -2)) || (G.mapData[(i = m + -2 * w + 2)] != null && G.mapData[i].isWall())) && (locs.remove(2, 0) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, -1)) || (G.mapData[(i = m + -1 * w + -2)] != null && G.mapData[i].isWall())) && (locs.remove(0, 0) || true) && (locs.remove(0, 1) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, -1)) || (G.mapData[(i = m + -1 * w + -1)] != null && G.mapData[i].isWall())) && (locs.remove(0, 0) || true) && (locs.remove(0, 1) || true) && (locs.remove(1, 0) || true) && (locs.remove(1, 1) || true)
                        && false)
                || ((!G.rc.onTheMap(G.me.translate(0, -1)) || (G.mapData[(i = m + -1 * w)] != null && G.mapData[i].isWall())) && (locs.remove(0, 0) || true) && (locs.remove(0, 1) || true) && (locs.remove(1, 0) || true) && (locs.remove(1, 1) || true)
                        && (locs.remove(2, 0) || true) && (locs.remove(2, 1) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, -1)) || (G.mapData[(i = m + -1 * w + 1)] != null && G.mapData[i].isWall())) && (locs.remove(1, 0) || true) && (locs.remove(1, 1) || true) && (locs.remove(2, 0) || true) && (locs.remove(2, 1) || true)
                        && false)
                || ((!G.rc.onTheMap(G.me.translate(2, -1)) || (G.mapData[(i = m + -1 * w + 2)] != null && G.mapData[i].isWall())) && (locs.remove(2, 0) || true) && (locs.remove(2, 1) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 0)) || (G.mapData[(i = m + -2)] != null && G.mapData[i].isWall())) && (locs.remove(0, 0) || true) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, 0)) || (G.mapData[(i = m + -1)] != null && G.mapData[i].isWall())) && (locs.remove(0, 0) || true) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && (locs.remove(1, 0) || true)
                        && (locs.remove(1, 1) || true) && (locs.remove(1, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, 0)) || (G.mapData[(i = m)] != null && G.mapData[i].isWall())) && (locs.remove(0, 0) || true) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && (locs.remove(1, 0) || true)
                        && (locs.remove(1, 1) || true) && (locs.remove(1, 2) || true) && (locs.remove(2, 0) || true) && (locs.remove(2, 1) || true) && (locs.remove(2, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, 0)) || (G.mapData[(i = m + 1)] != null && G.mapData[i].isWall())) && (locs.remove(1, 0) || true) && (locs.remove(1, 1) || true) && (locs.remove(1, 2) || true) && (locs.remove(2, 0) || true)
                        && (locs.remove(2, 1) || true) && (locs.remove(2, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 0)) || (G.mapData[(i = m + 2)] != null && G.mapData[i].isWall())) && (locs.remove(2, 0) || true) && (locs.remove(2, 1) || true) && (locs.remove(2, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 1)) || (G.mapData[(i = m + 1 * w + -2)] != null && G.mapData[i].isWall())) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, 1)) || (G.mapData[(i = m + 1 * w + -1)] != null && G.mapData[i].isWall())) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && (locs.remove(1, 1) || true) && (locs.remove(1, 2) || true)
                        && false)
                || ((!G.rc.onTheMap(G.me.translate(0, 1)) || (G.mapData[(i = m + 1 * w)] != null && G.mapData[i].isWall())) && (locs.remove(0, 1) || true) && (locs.remove(0, 2) || true) && (locs.remove(1, 1) || true) && (locs.remove(1, 2) || true)
                        && (locs.remove(2, 1) || true) && (locs.remove(2, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, 1)) || (G.mapData[(i = m + 1 * w + 1)] != null && G.mapData[i].isWall())) && (locs.remove(1, 1) || true) && (locs.remove(1, 2) || true) && (locs.remove(2, 1) || true) && (locs.remove(2, 2) || true)
                        && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 1)) || (G.mapData[(i = m + 1 * w + 2)] != null && G.mapData[i].isWall())) && (locs.remove(2, 1) || true) && (locs.remove(2, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-2, 2)) || (G.mapData[(i = m + 2 * w + -2)] != null && G.mapData[i].isWall())) && (locs.remove(0, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(-1, 2)) || (G.mapData[(i = m + 2 * w + -1)] != null && G.mapData[i].isWall())) && (locs.remove(0, 2) || true) && (locs.remove(1, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(0, 2)) || (G.mapData[(i = m + 2 * w)] != null && G.mapData[i].isWall())) && (locs.remove(0, 2) || true) && (locs.remove(1, 2) || true) && (locs.remove(2, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(1, 2)) || (G.mapData[(i = m + 2 * w + 1)] != null && G.mapData[i].isWall())) && (locs.remove(1, 2) || true) && (locs.remove(2, 2) || true) && false)
                || ((!G.rc.onTheMap(G.me.translate(2, 2)) || (G.mapData[(i = m + 2 * w + 2)] != null && G.mapData[i].isWall())) && (locs.remove(2, 2) || true)))
            ; // remove the last && false to stop "dead code" warnings
        if (locs.isEmpty())
            return null;
        // non-codegen king exclusion (still expensive)
        ZArrayList<MapLocation> ratKings = new ZArrayList<>(5);
        RobotInfo r;
        for (i = G.allyRobots.size(); --i >= 0;) {
            if ((r = G.allyRobots.get(i)).getType() == UnitType.RAT_KING) {
                // different relative
                ratKings.add(r.getLocation().translate(-G.me.x + 1, -G.me.y + 1));
            }
        }
        ZLocationSet filtered = locs;
        if (!ratKings.isEmpty()) {
            // expensive copy
            filtered = new ZLocationSet();
            filtered.union(locs);
            for (MapLocation check : locs) {
                for (i = ratKings.size(); --i >= 0;) {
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
                G.setIndicatorDotSafe(G.me.translate(l.x - 1, l.y - 1), 255, 180, 0);
            }
        }
        if (filtered.contains(1, 1))
            return G.me;
        return (filtered.get(ZRandom.randInt(filtered.size())).translate(G.me.x - 1, G.me.y - 1));
    }

    /* -------- POST -------- */

    private static void runPost() throws GameActionException {
        tryPickupCheese();

        // combat info takes priority over POI, so spreading it here blocks later POI update
        broadcastCombatInfo();
        // Set mode indicators AFTER moving
        if (ENABLE_INDICATORS) {
            G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);
        }
    }

    public static void broadcastCombatInfo() {}
}
