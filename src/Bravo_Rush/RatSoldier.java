package Bravo_Rush;

import battlecode.common.*;

public class RatSoldier {
    public static final boolean ENABLE_INDICATORS = true;
    public static final boolean ENABLE_THROW_MICRO_INDICATORS = false;
    public static final boolean ENABLE_CAT_MICRO_INDICATORS = false;

    /**
     * State machine of rat soldier. Documentation here!!!
     */
    private enum Mode {
        /**
         * Initial explore mode
         */
        EXPLORE_CARDINAL(100, 255, 100, "EXP_C"), // light lime
        /**
         * Return to the king after exploring a cardinal direction
         */
        RETURN_CARDINAL(0, 180, 0, "RET"), // dark green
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
        ALFA_EXPLORE(100, 255, 0, "EXP_A"), // yellow-green
        /**
         * Go to a cheese mine
         */
        ECON_MINE(0, 255, 255, "ECON_M"), // cyan
        /**
         * Collect cheese around a mine
         */
        ECON_COLLECT(0, 180, 180, "ECON_C"), // dark cyan
        /**
         * Return to the king after exploring or gathering cheese
         */
        RETURN_KING(0, 100, 255, "RET"), // blue-ish
        /**
         * Aggressive combat
         */
        COMBAT(255, 0, 0, "ATK"), // red
        /**
         * Attack a cat when it's facing away
         */
        COMBAT_CAT(255, 0, 200, "ATK_C"), // scarlet
        /**
         * Suicide mission to bait the cat away from allies and towards opponents
         */
        BAIT_CAT(255, 0, 255, "BAIT"), // magenta
        /**
         * Defend the king with trap spam
         */
        DEFEND(255, 255, 0, "DEF"), // yellow
        /**
         * Attempt to create as many kings as possible through coordination with other kings.<br>
         * - Rats spawned in the endgame (last 100 or so rounds) or exploring in the endgame will change to
         * this mode<br>
         * - All non-combat rats will also enter this mode if we have a lot of cheese (4 * rounds remaining
         * or so)<br>
         * - Rats read new king location from shared array and head there, the first rat that reaches the
         * location (or sees it) sits on the center<br>
         * - Rats avoid moving within the 3x3 range normally (micro), but will move into the 3x3 range if
         * there's <7 rats + if somehow there's >7 they will move out
         */
        SPAM_KING(0, 0, 255, "KING"), // blue
        /**
         * Rush attack mode for early game.
         */
        RUSH_ATTACK(255, 100, 0, "RUSH");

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

    // cardinal explore
    private static Direction directionToExplore;
    private static MapLocation targetCardinalLocation;

    // normal explore
    private static Direction exploreDir = null;
    private static MapLocation exploreTarget = null;
    private static int turnStartedExploring = -1;
    private static int exploreDirSwitchCount = 0;
    private static int lastExploreDirSwitchTurn = 0;

    // Alfa explore
    private static MapLocation alfaExploreTarget = null;
    private static int turnsSinceLastAlfaExploreTarget = 0;
    // private static int consecutiveTurnsStuck = 0;
    // private static MapLocation previousLocation;

    // scouting cheese
    private static MapLocation scoutingTarget = null;
    private static int scoutingStartedTurn = -1;

    // attack condition thing
    // private static int previousHealth = 20;
    private static RobotInfo attackTarget = null;

    // gather/collect/econ stuff
    private static MapLocation gatherTargetMine = null;
    private static MapLocation lastVisitedMine = null;
    private static boolean econFinishedBy10Turns = false;
    private static int collectStartedTurn = -1;

    // bait cat
    private static int baitCatMoveAwayCounter = 0;
    private static MapLocation lastCatLocation = null;
    private static int lastCatSeenTurn = 0;

    // Rush attack variables
    private static boolean myIsHSYM = true, myIsVSYM = true, myIsRSYM = true;
    private static int targetSymmetryId = -1;
    private static MapLocation currentTargetLocation;
    private static MapLocation mySpawnLocation;
    private static MapLocation enemyKingLocation;
    private static int enemyKingSightingTurn = -1;

    public static void run() throws GameActionException {
        runPre();
        G.indicatorString.append("CHK_").append(mode.shortname).append(" ");
        switch (mode) {
            case RUSH_ATTACK -> checkRushAttack();
            case EXPLORE_CARDINAL -> checkExploreCardinal();
            case RETURN_CARDINAL -> checkReturnCardinal();
            case EXPLORE -> checkExplore();
            case SCOUT_CHEESE -> checkScoutCheese();
            case ALFA_EXPLORE -> checkAlfaExplore();
            case ECON_MINE -> checkEconMine();
            case ECON_COLLECT -> checkEconCollect();
            case RETURN_KING -> checkReturnKing();
            case COMBAT -> checkCombat();
            case COMBAT_CAT -> checkCombatCat();
            case BAIT_CAT -> checkBaitCat();
            case DEFEND -> checkDefend();
            case SPAM_KING -> checkSpamKing();
        }
        G.indicatorString.append(mode.shortname).append(" ");
        switch (mode) {
            case RUSH_ATTACK -> runRushAttack();
            case EXPLORE_CARDINAL -> runExploreCardinal();
            case RETURN_CARDINAL -> runReturnCardinal();
            case EXPLORE -> runExplore();
            case SCOUT_CHEESE -> runScoutCheese();
            case ALFA_EXPLORE -> runAlfaExplore();
            case ECON_MINE -> runEconMine();
            case ECON_COLLECT -> runEconCollect();
            case RETURN_KING -> runReturnKing();
            case COMBAT -> runCombat();
            case COMBAT_CAT -> runCombatCat();
            case BAIT_CAT -> runBaitCat();
            case DEFEND -> runDefend();
            case SPAM_KING -> runSpamKing();
        }
        runPost();
    }

    // pre

    private static void runPre() throws GameActionException {
        if (G.roundSpawned < 35) {
            mode = Mode.RUSH_ATTACK;
        }

        if (mySpawnLocation == null) {
            mySpawnLocation = G.me;
            if (G.roundSpawned >= 35) {
                // Not a rush unit, do normal init
            } else {
                // a rush unit, init rush variables
                int initialSymmetryBits = G.rc.readSharedArray(Comms.ArrayLocation.SYMMETRY_STATE_SHARED_ARRAY_IDX);
                myIsRSYM = (initialSymmetryBits & (1 << 2)) != 0;
                myIsVSYM = (initialSymmetryBits & (1 << 1)) != 0;
                myIsHSYM = (initialSymmetryBits & (1 << 0)) != 0;
            }
        }

        checkBaitCatConditions();
        checkCombatCatConditions();
        checkCombatConditions();
        tryPickupCheese();

        G.indicatorString.append(" H:").append(myIsHSYM)
                         .append(" V:").append(myIsVSYM)
                         .append(" R:").append(myIsRSYM);
        // if (G.round == G.roundSpawned) {
        // previousHealth = G.rc.getHealth();
        // }

        // king spam will override everything (holy massive if statement)
        // if (G.roundSpawned >= 1900 || G.round >= 1900 && (mode == Mode.EXPLORE || mode ==
        // Mode.ALFA_EXPLORE || mode == Mode.RETURN_KING || (G.rc.getAllCheese() >= 4 * (2000 - G.round) &&
        // mode != Mode.COMBAT && mode != Mode.DEFEND))) {
        // mode = Mode.SPAM_KING;
        // }

        // cheese mines get rotated through array each turn
        int mineX = G.rc.readSharedArray(Comms.ArrayLocation.MINE_BROADCAST_X);
        int mineY = G.rc.readSharedArray(Comms.ArrayLocation.MINE_BROADCAST_Y);
        if (mineX > 0) { // x range shifted by 1 so 0 is now "no position"
            G.cheeseMines.add(new MapLocation(mineX - 1, mineY));
            // Do NOT add to G.newCheeseMineQueue as it came from the king
        }
    }

    private static void checkBaitCatConditions() throws GameActionException {
        if (G.cats.length > 0 && G.rc.getRawCheese() <= 100) {
            MapLocation catLoc = G.cats.get(0).getLocation();
            java.util.ArrayList<MapLocation> line = getLine(G.me, catLoc);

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
                G.rc.squeak(Comms.constructMessage(Comms.MessageType.CAT, Comms.packLocation12(catLoc)));
            }

            if (!twoAdjacentWalls) {
                mode = Mode.BAIT_CAT;
                if (G.rc.canAttack(catLoc)) {
                    G.rc.attack(catLoc);
                }
            }
        }
    }

    private static void checkCombatConditions() throws GameActionException {
        if (G.opponentRobots.length > 0) {
            mode = Mode.COMBAT;
            RobotInfo kingTarget = null;
            for (int i = 0; i < G.opponentRobots.length; i++) {
                RobotInfo enemy = G.opponentRobots.get(i);
                if (enemy.type == UnitType.RAT_KING) {
                    kingTarget = enemy;
                    break;
                }
            }

            if (kingTarget != null) {
                attackTarget = kingTarget;
            } else {
                // Find the closest enemy
                int minPlayerDistSq = Integer.MAX_VALUE;
                RobotInfo closestEnemy = null;
                for (int i = 0; i < G.opponentRobots.length; i++) {
                    RobotInfo enemy = G.opponentRobots.get(i);
                    int distSq = G.me.distanceSquaredTo(enemy.getLocation());
                    if (distSq < minPlayerDistSq) {
                        minPlayerDistSq = distSq;
                        closestEnemy = enemy;
                    }
                }
                attackTarget = closestEnemy;
            }
        }
    }

    private static void checkCombatCatConditions() throws GameActionException {
        if (G.cats.length > 0 && G.rc.getRawCheese() <= 20) {
            RobotInfo cat = G.cats.get(0);
            Direction catDir = cat.getDirection();
            Direction dirToMe = cat.getLocation().directionTo(G.me);
            int angle = Math.abs(catDir.ordinal() - dirToMe.ordinal());
            if (angle > 2 && angle < 6) { // cat is facing away
//                mode = Mode.COMBAT_CAT;
            }
        }
    }

    // state machine mode change

    private static void checkExploreCardinal() throws GameActionException {

        if (G.roundSpawned > 11) {
            mode = Mode.EXPLORE;
        }
        // return if really far (its probably safe)
        if (G.me.x <= 2 || G.me.x >= G.mapWidth - 3 || G.me.y <= 2 || G.me.y >= G.mapHeight - 3 || G.round - G.roundSpawned > 80) {
            mode = Mode.RETURN_CARDINAL;
            return;
        }

        // if 3 units out in our mapinfo array in G.java in the direction we're moving we have
        // mapinfo.iswall
        if (directionToExplore == null) {
            directionToExplore = G.rc.getDirection();
        }
        MapLocation loc3 = Motion.translateByStepsCount(G.me, directionToExplore, 3);
        if (G.rc.onTheMap(loc3)) {
            MapInfo info = G.getMapData(loc3);
            if (info != null && info.isWall()) {
                mode = Mode.RETURN_CARDINAL;
            }
        }

        // if we see a cheesemine
        for (int i = G.visibleMapInfos.length; --i >= 0;) {
            if (G.visibleMapInfos[i].hasCheeseMine()) {
                mode = Mode.RETURN_CARDINAL;
            }
        }

        Motion.treatDirtAsPassable = true;

    }

    private static void checkReturnCardinal() throws GameActionException {
        MapLocation kingLoc = getKingLocation();
        if (G.me.distanceSquaredTo(kingLoc) <= 12) {
            if (G.rc.getRawCheese() > 0) {
                if (G.rc.canTransferCheese(kingLoc, G.rc.getRawCheese())) {
                    G.rc.transferCheese(kingLoc, G.rc.getRawCheese());
                } else {
                    // spin if we're at the king but can't see it
                    if (!Motion.turn(G.me.directionTo(kingLoc))) {
                        Motion.turn(G.rc.getDirection().rotateRight().rotateRight());
                    }
                    if (G.rc.canTransferCheese(kingLoc, G.rc.getRawCheese())) {
                        G.rc.transferCheese(kingLoc, G.rc.getRawCheese());
                    }
                }
            } else if (!G.newCheeseMineQueue.isEmpty()) {
                // slowly empty the newCheeseMines queue with squeaks to the king
                MapLocation mineLoc = G.newCheeseMineQueue.poll();
                G.rc.squeak(Comms.constructMessage(Comms.MessageType.MINE, Comms.packLocation12(mineLoc)));
            } else {
                mode = Mode.ECON_MINE;
                checkEconMine();
            }
        }
    }

    private static void checkExplore() throws GameActionException {
        if (!G.cheeseMines.isEmpty() && (turnStartedExploring != -1 && G.round - turnStartedExploring > 100 || G.round > 250 || G.rc.getID() % 2 == 1 && G.round > 150)) {
            mode = Mode.ECON_MINE;
            checkEconMine();
            return;
        }

        if (!G.newCheeseMineQueue.isEmpty()) {
            mode = Mode.RETURN_CARDINAL;
        }

        MapLocation farthestCheese = findFarthestCheese(false); // False to exclude cheese mines
        if (farthestCheese != null) {
            mode = Mode.SCOUT_CHEESE;
            scoutingTarget = farthestCheese;
            scoutingStartedTurn = G.round;
            return;
        }

        Motion.treatDirtAsPassable = true;
    }

    private static void checkScoutCheese() throws GameActionException {
        // if we see a cheesemine
        for (int i = G.visibleMapInfos.length; --i >= 0;) {
            if (G.visibleMapInfos[i].hasCheeseMine()) {
                mode = Mode.RETURN_CARDINAL;
                return;
            }
        }

        if (G.round - scoutingStartedTurn > 3) {
            mode = Mode.EXPLORE;
            return;
        }
    }

    private static void checkAlfaExplore() throws GameActionException {
        if (alfaExploreTarget != null && G.me.distanceSquaredTo(alfaExploreTarget) <= 18) {
            forceGenerateAlfaExplore();
        }
        if (!G.newCheeseMineQueue.isEmpty()) {
            mode = Mode.RETURN_CARDINAL;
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

        Motion.treatDirtAsPassable = true;
    }

    private static void checkEconMine() throws GameActionException {
        if (gatherTargetMine == null) {
            if (G.cheeseMines.isEmpty()) {
                mode = Mode.EXPLORE;
                return;
            }

            MapLocation kingLocation = getKingLocation();
            java.util.ArrayList<MapLocation> availableMines = new java.util.ArrayList<>();
            for (int i = 0; i < G.cheeseMines.size(); i++) {
                MapLocation mine = G.cheeseMines.get(i);
                if (kingLocation == null || Motion.getChebyshevDistance(mine, kingLocation) > 1) {
                    availableMines.add(mine);
                }
            }

            if (availableMines.isEmpty()) {
                mode = Mode.EXPLORE; // No available mines, so explore
                return;
            }

            if (lastVisitedMine != null && !econFinishedBy10Turns) {
                // must pick a different mine
                do {
                    gatherTargetMine = availableMines.get(ZRandom.rand() % availableMines.size());
                } while (gatherTargetMine.equals(lastVisitedMine) && availableMines.size() > 1);
            } else {
                gatherTargetMine = availableMines.get(ZRandom.rand() % availableMines.size());
            }
        }

        if (G.me.distanceSquaredTo(gatherTargetMine) <= 2) {
            mode = Mode.ECON_COLLECT;
            collectStartedTurn = G.round;
        }

        Motion.treatDirtAsPassable = false;
    }

    private static void checkEconCollect() throws GameActionException {
        if (collectStartedTurn != -1) { // if harvesting
            if (G.rc.getRawCheese() >= 40) {
                econFinishedBy10Turns = false;
                mode = Mode.RETURN_CARDINAL;
                resetGatherCollectState();
                return;
            }
            if (G.round - collectStartedTurn > 10) {
                econFinishedBy10Turns = true;
                mode = Mode.RETURN_CARDINAL;
                resetGatherCollectState();
                return;
            }
        }

        Motion.treatDirtAsPassable = false;
    }

    private static void checkReturnKing() throws GameActionException {}

    private static void checkCombat() throws GameActionException {
        if (attackTarget == null || !G.rc.canSenseRobot(attackTarget.getID())) {
            mode = Mode.EXPLORE;
            attackTarget = null;
            return;
        }
    }

    private static void checkCombatCat() throws GameActionException {
        if (G.cats.length == 0) {
            mode = Mode.EXPLORE;
        }
    }

    private static void checkBaitCat() throws GameActionException {
        if (G.cats.length > 0) {
            lastCatSeenTurn = G.round;
            lastCatLocation = G.cats.get(0).getLocation();
        }

        if (G.round - lastCatSeenTurn > 5) {
            mode = Mode.EXPLORE;
            baitCatMoveAwayCounter = 0; // reset counter
        }
    }

    private static void checkDefend() throws GameActionException {}

    private static void checkSpamKing() throws GameActionException {
        // yeah we ain't leaving
    }

    private static void checkRushAttack() throws GameActionException {
        // Switch to combat if enemies are visible
        if (G.opponentRobots.length > 0) {
            mode = Mode.COMBAT;
            return;
        }

        if (G.round > G.roundSpawned + 100 && enemyKingLocation == null) {
            mode = Mode.EXPLORE;
        }
    }

    // state machine execution
    private static void runRushAttack() throws GameActionException {
        // --- Communications and State Updates ---
        Message[] squeaks = G.rc.readSqueaks(-1);
        handleComms(squeaks);

        // --- High Priority: Swarm Logic ---
        if (enemyKingLocation != null) {
            currentTargetLocation = enemyKingLocation;
        } else {
            // --- Normal Symmetry Logic (if not swarming) ---
            G.rc.setIndicatorString("Symmetry Rush to " + currentTargetLocation);
            if (G.opponentRobots.length > 0) {
                if (G.rc.canPlaceRatTrap(G.me.add(G.rc.getDirection()))) {
                    G.rc.placeRatTrap(G.me.add(G.rc.getDirection()));
                }
            }
            G.scout();
            G.updateSymm();
            boolean currentTargetSymmetryValid = isTargetSymmetryValid();
            if (!currentTargetSymmetryValid || currentTargetLocation == null) {
                findNewTarget(); 
            }
            // Invalidate symmetry upon arrival at an empty target
            invalidateSymmetryIfTargetEmpty();
        }

        // --- Prioritized Broadcasting ---
        if (enemyKingLocation != null) {
            broadcastEnemyKingLocation();
        } else {
            broadcastSymmetryState();
        }

        // --- Movement ---
        if (currentTargetLocation != null && G.rc.isMovementReady()) {
            G.rc.setIndicatorLine(G.me, currentTargetLocation, 255, 255, 0);
            Motion.bugnavTowards(currentTargetLocation, Motion.lookbackMicro);
        }
    }

    // private static boolean tryThrowing() throws GameActionException {
    //     if (G.rc.getCarrying() != null) {
    //         doThrowMicro();
    //         return true;
    //     }
    //     return false;
    // }

    // private static boolean tryAttackingKing() throws GameActionException {
    //     for (RobotInfo opp : G.opponentRobots) {
    //         if (opp.getType() == UnitType.RAT_KING) {
    //             if (G.rc.canAttack(opp.getLocation(), Math.max(2, G.rc.getRawCheese()))) {
    //                 G.rc.attack(opp.getLocation(), Math.max(2, G.rc.getRawCheese()));
    //                 return true;
    //             }
    //             for (Direction dir : G.ALL_DIRECTIONS) {
    //                 MapLocation adjacentLoc = opp.getLocation().add(dir);
    //                 if (G.rc.canAttack(adjacentLoc)) {
    //                     G.rc.attack(adjacentLoc);
    //                     return true;
    //                 }
    //             }
    //         }
    //     }
    //     for (RobotInfo opp : G.opponentRobots) {
    //         if (G.rc.canAttack(opp.getLocation(), Math.max(2, G.rc.getRawCheese()))) {
    //             G.rc.attack(opp.getLocation(), Math.max(2, G.rc.getRawCheese()));
    //             return true;
    //         }
    //     }
    //     return false;
    // }

    // private static boolean tryCarryingSoldier() throws GameActionException {
    //     for (RobotInfo opp : G.opponentRobots) {
    //         if (opp.getType() == UnitType.BABY_RAT && G.rc.canCarryRat(opp.getLocation())) {
    //             G.rc.carryRat(opp.getLocation());
    //             return true;
    //         }
    //     }
    //     return false;
    // }

    private static void invalidateSymmetryIfTargetEmpty() throws GameActionException {
        if (currentTargetLocation != null && G.me.distanceSquaredTo(currentTargetLocation) <= 2) { // Arrived
            if (G.opponentRobots.length == 0) { // No enemies in sight
                int numSymmetries = (myIsRSYM ? 1 : 0) + (myIsVSYM ? 1 : 0) + (myIsHSYM ? 1 : 0);
                if (numSymmetries >= 1) {
                    boolean invalidated = false;
                    if (targetSymmetryId == 0 && myIsRSYM) {
                        myIsRSYM = false;
                        invalidated = true;
                    } else if (targetSymmetryId == 1 && myIsVSYM) {
                        myIsVSYM = false;
                        invalidated = true;
                    } else if (targetSymmetryId == 2 && myIsHSYM) {
                        myIsHSYM = false;
                        invalidated = true;
                    }
                    if (invalidated) findNewTarget();
                }
            }
        }
    }

    private static boolean handleComms(Message[] squeaks) throws GameActionException {
        boolean oldRSYM = myIsRSYM, oldVSYM = myIsVSYM, oldHSYM = myIsHSYM;
        for (Message squeak : squeaks) {
            int message = squeak.getBytes();
            int msgType = message & 0b11111;
            int data = message >>> 5;
            
            if (msgType == Comms.MessageType.KING_ASSIGNED_SYMMETRY_COMM_CODE) {
                targetSymmetryId = data;
            } else if (msgType == Comms.MessageType.SOLDIER_SYMMETRY_STATE_COMM_CODE) {
                int receivedSymmetryBits = data;
                myIsRSYM = myIsRSYM && (receivedSymmetryBits & (1 << 2)) != 0;
                myIsVSYM = myIsVSYM && (receivedSymmetryBits & (1 << 1)) != 0;
                myIsHSYM = myIsHSYM && (receivedSymmetryBits & (1 << 0)) != 0;
            } else if (msgType == Comms.MessageType.ENEMY_KING_LOCATION_COMM_CODE) {
                int receivedTurn = data & 0x7FF;
                if (receivedTurn > enemyKingSightingTurn) {
                    enemyKingSightingTurn = receivedTurn;
                    enemyKingLocation = G.mapLocationFromInt(data >>> 11, 1);
                }
            }
        }
        myIsHSYM = myIsHSYM && G.isHSYM;
        myIsVSYM = myIsVSYM && G.isVSYM;
        myIsRSYM = myIsRSYM && G.isRSYM;
        for (RobotInfo opp : G.opponentRobots) {
            if (opp.getType() == UnitType.RAT_KING) {
                enemyKingSightingTurn = G.rc.getRoundNum();
                enemyKingLocation = opp.getLocation();
            }
        }
        return oldRSYM != myIsRSYM || oldVSYM != myIsVSYM || oldHSYM != myIsHSYM;
    }

    private static void broadcastEnemyKingLocation() throws GameActionException {
        int loc = G.intFromMapLocation(enemyKingLocation, 1);
        int data = (loc << 11) | (enemyKingSightingTurn & 0x7FF);
        int message = (data << 5) | Comms.MessageType.ENEMY_KING_LOCATION_COMM_CODE;
        G.rc.squeak(message);
    }
    
    private static void broadcastSymmetryState() throws GameActionException {
        int data = ((myIsRSYM ? 4:0) | (myIsVSYM ? 2:0) | (myIsHSYM ? 1:0));
        int message = (data << 5) | Comms.MessageType.SOLDIER_SYMMETRY_STATE_COMM_CODE;
        G.rc.squeak(message);
    }
    
    private static boolean isTargetSymmetryValid() {
        if (targetSymmetryId == -1) return false;
        if (targetSymmetryId == 0) return myIsRSYM;
        if (targetSymmetryId == 1) return myIsVSYM;
        if (targetSymmetryId == 2) return myIsHSYM;
        return false;
    }

    private static void findNewTarget() throws GameActionException {
        MapLocation kingLocation = getKingLocation();
        if (kingLocation == null || kingLocation.equals(G.me)) {
            currentTargetLocation = null;
            return;
        }

        java.util.ArrayList<Integer> bestSymmetryIds = new java.util.ArrayList<>();
        float minAngleDiff = Float.MAX_VALUE; // Use float for angular diff

        if (myIsRSYM) {
            MapLocation rSymLoc = G.getRSym(kingLocation);
            float angleToTarget = (float) Math.atan2(rSymLoc.y - kingLocation.y, rSymLoc.x - kingLocation.x);
            float angleToMe = (float) Math.atan2(G.me.y - kingLocation.y, G.me.x - kingLocation.x);
            float angleDiff = Math.abs(angleToMe - angleToTarget);
            if (angleDiff > Math.PI) angleDiff = (float)(2 * Math.PI - angleDiff);

            if (angleDiff < minAngleDiff) {
                minAngleDiff = angleDiff;
                bestSymmetryIds.clear();
                bestSymmetryIds.add(0);
            } else if (angleDiff == minAngleDiff) bestSymmetryIds.add(0);
        }
        if (myIsVSYM) {
            MapLocation vSymLoc = G.getVSym(kingLocation);
            float angleToTarget = (float) Math.atan2(vSymLoc.y - kingLocation.y, vSymLoc.x - kingLocation.x);
            float angleToMe = (float) Math.atan2(G.me.y - kingLocation.y, G.me.x - kingLocation.x);
            float angleDiff = Math.abs(angleToMe - angleToTarget);
            if (angleDiff > Math.PI) angleDiff = (float)(2 * Math.PI - angleDiff);
            
            if (angleDiff < minAngleDiff) {
                minAngleDiff = angleDiff;
                bestSymmetryIds.clear();
                bestSymmetryIds.add(1);
            } else if (angleDiff == minAngleDiff) bestSymmetryIds.add(1);
        }
        if (myIsHSYM) {
            MapLocation hSymLoc = G.getHSym(kingLocation);
            float angleToTarget = (float) Math.atan2(hSymLoc.y - kingLocation.y, hSymLoc.x - kingLocation.x);
            float angleToMe = (float) Math.atan2(G.me.y - kingLocation.y, G.me.x - kingLocation.x);
            float angleDiff = Math.abs(angleToMe - angleToTarget);
            if (angleDiff > Math.PI) angleDiff = (float)(2 * Math.PI - angleDiff);

            if (angleDiff < minAngleDiff) {
                minAngleDiff = angleDiff;
                bestSymmetryIds.clear();
                bestSymmetryIds.add(2);
            } else if (angleDiff == minAngleDiff) bestSymmetryIds.add(2);
        }
        if (bestSymmetryIds.isEmpty()) {
            mode = Mode.EXPLORE;
            targetSymmetryId = -1;
            currentTargetLocation = null;
        } else {
            targetSymmetryId = bestSymmetryIds.get(ZRandom.rand() % bestSymmetryIds.size());
            if (targetSymmetryId == 0) currentTargetLocation = G.getRSym(kingLocation);
            else if (targetSymmetryId == 1) currentTargetLocation = G.getVSym(kingLocation);
            else if (targetSymmetryId == 2) currentTargetLocation = G.getHSym(kingLocation);
        }
    }
    
    private static void runExploreCardinal() throws GameActionException {

        // Move in the direction opposite to the king.
        // MapLocation kingLoc = getKingLocation();
        // Direction directionToExplore = kingLoc.directionTo(G.me);
        if (directionToExplore == null || targetCardinalLocation == null) {
            directionToExplore = G.rc.getDirection();
            targetCardinalLocation = Motion.translateByStepsCount(G.me, directionToExplore, ZRandom.rand() % (G.mapHeight + G.mapWidth) / 2);
        }

        Motion.bugnavTowards(targetCardinalLocation, Motion.lookbackMicro);
        if (ENABLE_INDICATORS) {
            MapLocation loc = G.me.add(directionToExplore);
            G.setIndicatorLineClamped(G.me, loc, mode.r, mode.g, mode.b);
        }
        G.indicatorString.append("DIR=").append(directionToExplore).append(" ");
    }

    private static void runReturnCardinal() throws GameActionException {
        // Squeak new mine locations
        if (G.allyRobots.length > 0 && !G.newCheeseMineQueue.isEmpty()) {
            G.rc.squeak(Comms.constructMessage(Comms.MessageType.MINE, Comms.packLocation12(G.newCheeseMineQueue.peekStart())));
        }
        MapLocation kingLoc = getKingLocation();
        // if (Motion.getChebyshevDistance(G.me, kingLoc) > 2) {
        Motion.bugnavTowards(kingLoc, Motion.lookbackMicro);
        // }
        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, kingLoc, mode.r, mode.g, mode.b);
        }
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

            if (exploreDirSwitchCount >= 4) {
                mode = Mode.ALFA_EXPLORE;
                // reset counter
                exploreDirSwitchCount = 0;
                return;
            }
            // New direction finding logic
            switch (exploreDir) {
                case NORTH:
                case SOUTH:
                case EAST:
                case WEST:
                    // It's a cardinal direction. Let's try to move diagonally away from the corner.
                    int east = eastCloser(); // 1 if closer to east
                    int north = northCloser(); // 1 if closer to north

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

        exploreTarget = Motion.translateByStepsCount(G.me, exploreDir, 100);
        Motion.bugnavTowards(exploreTarget, Motion.lookbackMicro);

        if (ENABLE_INDICATORS) {
            G.setIndicatorLineClamped(G.me, exploreTarget, mode.r, mode.g, mode.b);
        }
    }

    private static void runScoutCheese() throws GameActionException {
        Motion.bugnavTowards(scoutingTarget, Motion.lookbackMicro);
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
            G.rc.setIndicatorLine(G.me, alfaExploreTarget, mode.r, mode.g, mode.b);
        }
    }

    private static void runEconMine() throws GameActionException {
        if (gatherTargetMine == null) {
            gatherTargetMine = G.cheeseMines.get(ZRandom.rand() % G.cheeseMines.size());
        }
        // move to mine
        Motion.bugnavTowards(gatherTargetMine, Motion.lookbackMicro);
    }

    private static void runEconCollect() throws GameActionException {
        // harvest
        MapLocation bestCheese = getBestCheeseLocation();
        if (bestCheese != null) {
            Motion.bugnavTowards(bestCheese, Motion.lookbackMicro);
        } else {
            // move randomly around the mine
            Motion.moveRandomly();
        }
    }

    private static void runReturnKing() throws GameActionException {}

    private static void handleThrowAttack(MapLocation targetLoc, RobotInfo attackTarget) throws GameActionException {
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

//        G.indicatorString.append("THP:").append(G.rc.senseRobot(attackTarget.getID()).getHealth()).append(" ");
    }

    private static void runCombat() throws GameActionException {
        if (attackTarget != null && attackTarget.getType() == UnitType.RAT_KING) {
            if (G.rc.canAttack(attackTarget.getLocation())) {
                G.rc.attack(attackTarget.getLocation(), Math.max(2, G.rc.getRawCheese()));
                return;
            }
            for (Direction dir : G.ALL_DIRECTIONS) {
                MapLocation adjacentLoc = attackTarget.getLocation().add(dir);
                if (G.rc.canAttack(adjacentLoc)) {
                    G.rc.attack(adjacentLoc);
                    return;
                }
            }
        }

        // Defensive trap placement
        if (G.round < 35) {
            MapLocation kingLoc = getKingLocation();
            if (kingLoc != null) {
                int opponentsNearKing = 0;
                for (int i = 0; i < G.opponentRobots.length; i++) {
                    if (G.opponentRobots.get(i).getLocation().distanceSquaredTo(kingLoc) <= 100) {
                        opponentsNearKing++;
                    }
                }

                if (opponentsNearKing >= 3) {
                    for (int i = 0; i < G.opponentRobots.length; i++) {
                        RobotInfo opp = G.opponentRobots.get(i);
                        if (opp.getLocation().distanceSquaredTo(kingLoc) <= 100) {
                            MapLocation oppLoc = opp.getLocation();
                            Direction dirToKing = oppLoc.directionTo(kingLoc);
                            for (int j = 0; j < 3; j++) {
                                Direction trapDir = dirToKing.rotateRight().rotateRight();
                                MapLocation trapLoc = oppLoc.add(trapDir);
                                if (Motion.getChebyshevDistance(oppLoc, trapLoc) <= 2 && G.rc.canPlaceCatTrap(trapLoc)) {
                                    G.rc.placeCatTrap(trapLoc);
                                    return; // Trap placed, action for this turn is done
                                }
                            }
                        }
                    }
                }
            }
        }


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
        MapLocation[] negativeTargets = new MapLocation[] {targetLoc.add(counterDirection), targetLoc.add(counterDirection.rotateLeft()), targetLoc.add(counterDirection.rotateRight())};

        MapLocation[] positiveTargets;

        if (G.rc.getHealth() > attackTarget.getHealth() || G.rc.getHealth() > attackTarget.getHealth() - 12 && G.rc.isActionReady() || G.rc.getRawCheese() >= 100 && G.rc.isMovementReady() && G.rc.isActionReady() && (G.rc.getHealth() > attackTarget.getHealth() - 18)) {
            positiveTargets = new MapLocation[] {targetLoc.add(counterDirection), targetLoc.add(counterDirection.rotateLeft()), targetLoc.add(counterDirection.rotateRight()), targetLoc.add(counterDirection.opposite()),
                    targetLoc.add(counterDirection.opposite().rotateLeft()), targetLoc.add(counterDirection.opposite().rotateRight()), targetLoc.add(counterDirection.opposite().rotateLeft().rotateLeft()),
                    targetLoc.add(counterDirection.opposite().rotateRight().rotateRight())};
        } else {
            positiveTargets = new MapLocation[] {targetLoc.add(counterDirection.opposite()), targetLoc.add(counterDirection.opposite().rotateLeft()), targetLoc.add(counterDirection.opposite().rotateRight()),
                    targetLoc.add(counterDirection.opposite().rotateLeft().rotateLeft()), targetLoc.add(counterDirection.opposite().rotateRight().rotateRight())};
        }

        if (ENABLE_THROW_MICRO_INDICATORS) {
            G.rc.setIndicatorLine(G.me, targetLoc, mode.r, mode.g, mode.b);
            for (MapLocation neg : negativeTargets) {
                G.setIndicatorDotSafe(neg, 255, 0, 0);
            }
            for (MapLocation pos : positiveTargets) {
                G.setIndicatorDotSafe(pos, 0, 255, 0);
            }
        }

        // CASE 1: WE CAN MOVE THIS TURN
        // boolean turnAvailable = false;
        boolean strafeLocationFound = false;
        if (G.rc.isMovementReady()) {
            if (ENABLE_THROW_MICRO_INDICATORS) {
                for (MapLocation pos : positiveTargets) {
                    if (Motion.getChebyshevDistance(G.me, pos) == 1) {
                        G.setIndicatorLineSafe(G.me, pos, 0, 255, 0);
                    }
                }
            }
            // for (MapLocation pos : positiveTargets) {
            // if (G.getMapData(pos))
            // }
            for (MapLocation pos : positiveTargets) {
                // Direction strafeDirection = G.me.directionTo(pos);
                if (Motion.getChebyshevDistance(G.me, pos) == 1 && G.rc.canMove(G.me.directionTo(pos))) {
                    strafeLocationFound = true;
                    // if (G.rc.getDirection() == strafeDirection) {
                        // turnAvailable = true;
                    // }
                    Motion.move(G.me.directionTo(pos)); // force move, even if it means strafing
                    if (!G.rc.canSenseRobot(attackTarget.getID())) {
                        if (Motion.turn(G.me.directionTo(targetLoc))) {
                            if (G.rc.canCarryRat(targetLoc)) {
                                G.rc.carryRat(targetLoc);
                                doThrowMicro();
                            } else {
                                handleThrowAttack(targetLoc, attackTarget);
                                if (G.rc.canTurn()) {
                                    Motion.turn(G.me.directionTo(targetLoc));
                                }
                            }
                        }
                    }  else {
                        if (G.rc.canCarryRat(targetLoc)) {
                            G.rc.carryRat(targetLoc);
                            doThrowMicro();
                        } else {
                            handleThrowAttack(targetLoc, attackTarget);
                            if (G.rc.canTurn()) {
                                Motion.turn(G.me.directionTo(targetLoc));
                            }
                        }
                    }
                    
                }
            }

            if (strafeLocationFound) {
                Motion.bugnavTowards(targetLoc);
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

    private static void runCombatCat() throws GameActionException {
        if (G.cats.length > 0) {
            RobotInfo cat = G.cats.get(0);
            MapLocation catLoc = cat.getLocation();

            // if already in a blind spot and can attack, do it
            if (!G.rc.isActionReady() || G.rc.canAttack(catLoc)) {
                Direction catDir = cat.getDirection();
                Direction dirToMe = cat.getLocation().directionTo(G.me);
                Motion.turn(dirToMe.opposite());
                int angle = Math.abs(catDir.ordinal() - dirToMe.ordinal());
                if (ENABLE_INDICATORS)
                    G.rc.setIndicatorLine(G.me, catLoc, mode.r, mode.g, mode.b);
                if (angle > 2 && angle < 6 && G.rc.canAttack(catLoc)) { // cat is facing away
                    G.rc.attack(catLoc);
                    return;
                }
            }

            // Move to a blind spot
            Direction behindCatDir = cat.getDirection().opposite();
            MapLocation targetLoc = cat.getLocation().add(behindCatDir);

            // find a bordering tile that is a blind spot
            MapLocation[] catBody = new MapLocation[4];
            catBody[0] = cat.getLocation();
            catBody[1] = new MapLocation(cat.getLocation().x + 1, cat.getLocation().y);
            catBody[2] = new MapLocation(cat.getLocation().x, cat.getLocation().y + 1);
            catBody[3] = new MapLocation(cat.getLocation().x + 1, cat.getLocation().y + 1);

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
        }
    }

    private static void runBaitCat() throws GameActionException {
        MapLocation kingLocation = getKingLocation();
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

            MapLocation[] trapSpocs = new MapLocation[] {new MapLocation(catLoc.x - 1, catLoc.y - 1), new MapLocation(catLoc.x, catLoc.y - 1), new MapLocation(catLoc.x + 1, catLoc.y - 1), new MapLocation(catLoc.x + 2, catLoc.y - 1),
                    new MapLocation(catLoc.x - 1, catLoc.y), new MapLocation(catLoc.x + 2, catLoc.y), new MapLocation(catLoc.x - 1, catLoc.y + 1), new MapLocation(catLoc.x + 2, catLoc.y + 1), new MapLocation(catLoc.x - 1, catLoc.y + 2),
                    new MapLocation(catLoc.x, catLoc.y + 2), new MapLocation(catLoc.x + 1, catLoc.y + 2), new MapLocation(catLoc.x + 2, catLoc.y + 2)};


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
                G.rc.squeak(-1); // Original squeak message from Alfa
                return; // Action taken, return
            }
        }
        // --- End of existing Alfa-ported trap placement logic ---

        // --- New baiting logic ---
        if (G.me.distanceSquaredTo(kingLocation) > catLoc.distanceSquaredTo(kingLocation)) {
            if (baitCatMoveAwayCounter == 0) { // Only set counter and squeak once
                baitCatMoveAwayCounter = 5;
                G.rc.squeak(Comms.constructMessage(Comms.MessageType.CAT, Comms.packLocation12(catLoc))); // Generic cat baiting message
            }
            if (baitCatMoveAwayCounter > 0) {
                Motion.bugnavAway(kingLocation, Motion.lookbackMicro);
                baitCatMoveAwayCounter--;
            }
        } else {
            // Reset counter if condition is no longer met
            baitCatMoveAwayCounter = 0;

            // MapLocation awayFromKingTarget = Motion.translateByStepsCount(kingLocation,
            // kingLocation.directionTo(catLoc), 2 * Motion.getChebyshevDistance(kingLocation, catLoc));
            Motion.bugnavAround(catLoc, 4, 81, Motion.lookbackMicro);
            if (ENABLE_INDICATORS) {
                G.rc.setIndicatorLine(G.me, catLoc, mode.r, mode.g, mode.b);
            }
            // G.rc.setIndicatorLine(G.me, awayFromKingTarget, 255, 0, 255); // prio target
            // Motion.bugnavAround(catLoc, 4, 81, awayFromKingTarget); // bugnavAround with prioritization
        }
    }

    private static void runDefend() throws GameActionException {}

    private static void runSpamKing() throws GameActionException {

    }

    // post

    private static void runPost() throws GameActionException {
        if (G.roundSpawned < 35) {
            if (enemyKingLocation != null) {
                broadcastEnemyKingLocation();
            } else {
                broadcastSymmetryState();
            }
        }
        tryPickupCheese();
        
        Comms.broadcastCombatInfo();
        Comms.spreadPOIInfo();
        // previousHealth = G.rc.getHealth();
        // Set mode indicators AFTER moving
        if (ENABLE_INDICATORS) {
            G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);
        }
    }

    // pre stuff

    private static void tryPickupCheese() throws GameActionException {
        for (MapInfo mapInfo : G.visibleMapInfos) {
            if (mapInfo.getCheeseAmount() > 0) {
                if (G.rc.canPickUpCheese(mapInfo.getMapLocation())) {
                    G.rc.pickUpCheese(mapInfo.getMapLocation());
                }
            }
        }
    }

    // explore

    private static int eastCloser() {
        return (G.mapWidth - 1 - G.me.x) <= G.me.x ? 1 : -1;
    }

    private static int northCloser() {
        return (G.mapHeight - 1 - G.me.y) <= G.me.y ? 1 : -1;
    }

    private static boolean isExploreOnMap(Direction d) {
        return G.rc.onTheMap(Motion.translateByStepsCount(G.me, exploreDir, 4));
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

    private static void forceGenerateAlfaExplore() {
        turnsSinceLastAlfaExploreTarget = 0;
        int randomX = ZRandom.rand() % G.mapWidth;
        int randomY = ZRandom.rand() % G.mapHeight;
        alfaExploreTarget = new MapLocation(randomX, randomY);
    }

    // gather/collect/econ

    private static void resetGatherCollectState() {
        lastVisitedMine = gatherTargetMine;
        gatherTargetMine = null;
        collectStartedTurn = -1;
    }

    private static MapLocation getBestCheeseLocation() {
        MapLocation bestLoc = null;
        int maxCheese = 0;
        for (MapInfo info : G.visibleMapInfos) {
            if (info.getCheeseAmount() > maxCheese) {
                maxCheese = info.getCheeseAmount();
                bestLoc = info.getMapLocation();
            }
        }
        return bestLoc;
    }

    private static MapLocation findFarthestCheese(boolean includeMines) {
        MapLocation farthestCheese = null;
        int maxDistSq = -1;

        for (MapInfo info : G.visibleMapInfos) {
            // Check for cheese, and optionally exclude cheese mines
            if (info.getCheeseAmount() > 0 && (includeMines || !info.hasCheeseMine())) {
                int distSq = G.me.distanceSquaredTo(info.getMapLocation());
                if (distSq > maxDistSq) {
                    maxDistSq = distSq;
                    farthestCheese = info.getMapLocation();
                }
            }
        }
        return farthestCheese;
    }

    // combat

    private static void doThrowMicro() throws GameActionException {
        // if (!G.rc.isActionReady()) {
        // return;
        // }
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
                        // G.rc.setIndicatorLine(G.me, scanLoc, 0, 0, 0);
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

    // etc

    private static MapLocation getKingLocation() throws GameActionException {
        // check for a nearby king in the allyRobots list
        for (int i = G.allyRobots.size(); --i >= 0;) {
            RobotInfo robot = G.allyRobots.get(i);
            if (robot != null && robot.type == UnitType.RAT_KING) {
                G.indicatorString.append(robot.getLocation()).append(" ");
                return robot.getLocation();
            }
        }
        int encodedLocation = G.rc.readSharedArray(Comms.ArrayLocation.KING_LOCATION_SHARED_ARRAY_IDX);
        if (encodedLocation != 0) {
            return G.mapLocationFromInt(encodedLocation, 4);
        }

        // if no king is nearby, get the location from the shared array
        return Comms.unpackLocation8(G.rc.readSharedArray(Comms.ArrayLocation.KING_LOCATION_START));
    }

    private static java.util.ArrayList<MapLocation> getLine(MapLocation start, MapLocation end) throws GameActionException {
        java.util.ArrayList<MapLocation> line = new java.util.ArrayList<>();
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
            if (ENABLE_CAT_MICRO_INDICATORS)
                G.setIndicatorDotSafe(new MapLocation(x0, y0), mode.r, mode.g, mode.b);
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
}
