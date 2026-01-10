package Bravo;

import battlecode.common.*;

import java.util.Map;

public class RatSoldier {
    public static final boolean ENABLE_INDICATORS = true;

    /**
     * State machine of rat soldier. Documentation here!!!
     */
    private enum Mode {
        /**
         * Initial explore mode
         */
        EXPLORE_CARDINAL(100, 255, 100, "EXP_C"),
        /**
         * Return to the king after exploring a cardinal direction
         */
        RETURN_CARDINAL(0, 180, 0, "RET"),
        /**
         * General exploration, e.g., following diagonals, searching for features
         */
        EXPLORE(0, 255, 0, "EXP"),
        /**
         * Go to a cheese mine
         */
        GATHER(0, 255, 255, "G_ECON"),
        /**
         * Collect cheese around a mine
         */
        COLLECT(0, 180, 180, "C_ECON"),
        /**
         * Temporarily scout for cheese when found during exploration
         */
        SCOUTING_CHEESE(255, 255, 150, "S_CHEESE"),
        /**
         * Return to the king after exploring or gathering cheese
         */
        RETURN_KING(0, 100, 255, "RET"),
        /**
         * Suicide mission to bait the cat away from allies and towards opponents
         */
        BAIT_CAT(255, 0, 255, "BAIT"),
        /**
         * Aggressive combat
         */
        ATTACK(255, 0, 0, "ATK"),
        /**
         * Defend the king with trap spam
         */
        DEFEND(255, 255, 0, "DEF");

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

    // normal explore
    private static Direction exploreDir = null;
    private static MapLocation exploreTarget = null;
    private static int turnStartedExploring = -1;

    // scouting cheese
    private static MapLocation scoutingTarget = null;
    private static int scoutingStartedTurn = -1;

    // attack condition thing
    private static int previousHealth = 20;
    private static RobotInfo attackTarget = null;

    // gather/collect/econ stuff
    private static MapLocation gatherTargetMine = null;
    private static MapLocation lastVisitedMine = null;
    private static boolean econFinishedBy10Turns = false;
    private static int collectStartedTurn = -1;

    public static void run() throws Exception {
        runPre();
        G.indicatorString.append("CHK_").append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE_CARDINAL -> checkExploreCardinal();
            case RETURN_CARDINAL -> checkReturnCardinal();
            case EXPLORE -> checkExplore();
            case GATHER -> checkGather();
            case COLLECT -> checkCollect();
            case SCOUTING_CHEESE -> checkScoutingCheese();
            case RETURN_KING -> checkReturnKing();
            case BAIT_CAT -> checkBaitCat();
            case ATTACK -> checkAttack();
            case DEFEND -> checkDefend();
        }
        G.indicatorString.append(mode.shortname).append(" ");
        switch (mode) {
            case EXPLORE_CARDINAL -> runExploreCardinal();
            case RETURN_CARDINAL -> runReturnCardinal();
            case EXPLORE -> runExplore();
            case GATHER -> runGather();
            case COLLECT -> runCollect();
            case SCOUTING_CHEESE -> runScoutingCheese();
            case RETURN_KING -> runReturnKing();
            case BAIT_CAT -> runBaitCat();
            case ATTACK -> runAttack();
            case DEFEND -> runDefend();
        }
        runPost();
    }

    // pre

    private static void runPre() throws Exception {
        checkAttackConditions();
        tryPickupCheese();
        if (G.round == G.roundSpawned) {
            previousHealth = G.rc.getHealth();
        }


        int mineData = G.rc.readSharedArray(1);
        if (mineData > 0) { // King adds 1 to avoid 0
            MapLocation mineLocation = Comms.unpackLocation8(mineData - 1);

            // Check if we already know about this mine
            if (!G.visitedMines.contains(mineLocation)) {
                G.visitedMines.add(mineLocation);
                G.cheeseMines.add(mineLocation);
            }
        }
    }

    private static void checkAttackConditions() throws Exception {
        if (G.opponentRobots.length > 0) {
            mode = Mode.ATTACK;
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
                    MapLocation kingLoc = getKingLocation();
                    if (enemy.getLocation().distanceSquaredTo(kingLoc) < closestEnemy.getLocation().distanceSquaredTo(kingLoc)) {
                        closestEnemy = enemy;
                    }
                }
            }
            attackTarget = closestEnemy;
        }
    }
    
    // state machine mode change

    private static void checkExploreCardinal() throws Exception {
        if (G.roundSpawned > 11) {
            mode =  Mode.EXPLORE;
        }
        // return if really far (its probably safe)
        if (G.me.x <= 2 || G.me.x >= G.mapWidth - 3 || G.me.y <= 2 || G.me.y >= G.mapHeight - 3 || G.round - G.roundSpawned > 80) {
            mode = Mode.RETURN_CARDINAL;
            return;
        }

        // if 3 units out in our mapinfo array in G.java in the direction we're moving we have mapinfo.iswall
        if (directionToExplore == null) {
            directionToExplore = G.rc.getDirection();
        }
        MapLocation loc3 = Motion.translateByStepsCount(G.me, directionToExplore, 3);
        if (G.rc.onTheMap(loc3)) {
            MapInfo info = G.getMapData(loc3);
            if (info != null && info.isWall()) {
                mode = Mode.RETURN_CARDINAL;
//                return;
            }
        }

        // if we see a cheesemine
        for (int i = G.visibleMapInfos.length; --i >= 0;) {
            if (G.visibleMapInfos[i].hasCheeseMine()) {
                mode = Mode.RETURN_CARDINAL;
//                return;
            }
        }

        // if we see a cat
        if (G.cats.length > 0) {
            if (G.rc.isActionReady()) {
                // Find closest cat
                RobotInfo closestCat = G.cats.get(0);
                int minCatDist = G.me.distanceSquaredTo(closestCat.getLocation());
                for (int i = G.cats.length; --i > 0;) {
                    RobotInfo cat = G.cats.get(i);
                    int dist = G.me.distanceSquaredTo(cat.getLocation());
                    if (dist < minCatDist) {
                        minCatDist = dist;
                        closestCat = cat;
                    }
                }

                MapLocation bestTrapLoc = null;
                int bestDistToCat = Integer.MAX_VALUE;

                for (Direction d : G.DIRECTIONS) {
                    MapLocation trapLoc = G.me.add(d);
                    if (G.rc.canPlaceCatTrap(trapLoc)) {
                        int distToCat = trapLoc.distanceSquaredTo(closestCat.getLocation());
                        if (distToCat < bestDistToCat) {
                            bestDistToCat = distToCat;
                            bestTrapLoc = trapLoc;
                        }
                    }
                }

                if (bestTrapLoc != null) {
                    G.rc.placeCatTrap(bestTrapLoc);
                }
            }
            mode = Mode.RETURN_CARDINAL;
        }
    }

    private static void checkReturnCardinal() throws Exception {
        MapLocation kingLoc = getKingLocation();
        if (G.me.distanceSquaredTo(kingLoc) <= 12) {
            if (G.rc.getRawCheese() > 0) {
                if (G.rc.canTransferCheese(kingLoc, G.rc.getRawCheese())) {
                    G.rc.transferCheese(kingLoc, G.rc.getRawCheese());
                    mode = Mode.GATHER;
                    checkGather();
                } else {
                    // spin if we're at the king but can't see it
                    if (G.rc.canTurn(G.me.directionTo(kingLoc))) {
                        G.rc.turn(G.me.directionTo(kingLoc));
                    } else {
                        G.rc.turn(G.rc.getDirection().rotateRight().rotateRight());
                    }
                    if (G.rc.canTransferCheese(kingLoc, G.rc.getRawCheese())) {
                        G.rc.transferCheese(kingLoc, G.rc.getRawCheese());

                        mode = Mode.GATHER;
                        checkGather();
                    }
                }
            } else if (!G.newCheeseMines.isEmpty()) {
                MapLocation mineLoc = G.newCheeseMines.get(0); // Get first mine
                int payload = Comms.packLocation12(mineLoc);
                int message = (payload << 3) | Comms.MINE;
                G.rc.squeak(message);
                G.newCheeseMines.remove(0); // Remove the mine we just squeaked
            } else  {
                mode = Mode.GATHER;
                checkGather();
            }
        }
    }

    private static void checkExplore() throws Exception {
//        if (G.rc.getHealth() < previousHealth) {
//            mode = Mode.ATTACK;
//            return;
//        }

        if (!G.cheeseMines.isEmpty() && (turnStartedExploring != -1 && G.round - turnStartedExploring > 100 || G.round > 250 || G.rc.getID() % 2 == 1 && G.round > 150)) {
            mode = Mode.GATHER;
            checkGather();
            return;
        }

        if (!G.newCheeseMines.isEmpty()) {
            mode = Mode.RETURN_CARDINAL;
        }

        MapLocation farthestCheese = findFarthestCheese(false); // False to exclude cheese mines
        if (farthestCheese != null) {
            mode = Mode.SCOUTING_CHEESE;
            scoutingTarget = farthestCheese;
            scoutingStartedTurn = G.round;
            return;
        }
    }

    private static void checkGather() throws Exception {
        if (gatherTargetMine == null) {
            if (G.cheeseMines.isEmpty()) {
                mode = Mode.EXPLORE;
                return;
            }

            // pick a mine
            if (lastVisitedMine != null && !econFinishedBy10Turns) {
                // must pick a different mine
                do {
                    gatherTargetMine = G.cheeseMines.get(ZRandom.rand() % G.cheeseMines.size());
                } while (gatherTargetMine.equals(lastVisitedMine) && G.cheeseMines.size() > 1);
            } else {
                gatherTargetMine = G.cheeseMines.get(ZRandom.rand() % G.cheeseMines.size());
            }
        }

        if (G.me.distanceSquaredTo(gatherTargetMine) <= 2) {
            mode = Mode.COLLECT;
            collectStartedTurn = G.round;
        }
    }

    private static void checkCollect() throws Exception {
        if (collectStartedTurn != -1) { // if harvesting
            if (G.rc.getRawCheese() >= 250) {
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
    }

    private static void checkScoutingCheese() throws Exception {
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

    private static void checkReturnKing() throws Exception {    }

    private static void checkBaitCat() throws Exception {}

    private static void checkAttack() throws Exception {
        if (attackTarget == null || !G.rc.canSenseRobot(attackTarget.getID())) {
            mode = Mode.EXPLORE;
            attackTarget = null;
            return;
        }
    }

    private static void checkDefend() throws Exception {}

    // state machine execution
    private static MapLocation targetCardinalLocation;
    private static void runExploreCardinal() throws Exception {
        // treat dirt as passable here to open shortcuts through dirt in cardinal directions
        Motion.treatDirtAsPassable = true;

        // Move in the direction opposite to the king.
//        MapLocation kingLoc = getKingLocation();
//        Direction directionToExplore = kingLoc.directionTo(G.me);
        if (directionToExplore == null || targetCardinalLocation == null) {
            directionToExplore = G.rc.getDirection();
            targetCardinalLocation = Motion.translateByStepsCount(G.me, directionToExplore, 100);
        }

        Motion.bugnavTowards(targetCardinalLocation, Motion.lookbackMicro);
        if (ENABLE_INDICATORS) {
            MapLocation loc = G.me.add(directionToExplore);
            if (G.rc.onTheMap(loc)) {
                G.rc.setIndicatorLine(G.me, loc, mode.r, mode.g, mode.b);
            }
        }
        G.indicatorString.append("DIR=").append(directionToExplore).append(" ");
    }

    private static void runReturnCardinal() throws Exception {
        // Squeak new mine locations
        MapLocation kingLoc = getKingLocation();
//        if (Motion.getChebyshevDistance(G.me, kingLoc) > 2) {
            Motion.bugnavTowards(kingLoc, Motion.lookbackMicro);
//        }
        if (ENABLE_INDICATORS) {
            if (G.rc.onTheMap(kingLoc)) {
                G.rc.setIndicatorLine(G.me, kingLoc, mode.r, mode.g, mode.b);
            }
        }
    }

    private static void runExplore() throws Exception {
        if (exploreDir == null) {
            exploreDir = G.CARDINAL_DIRECTIONS[ZRandom.rand() % 4]; // Start with random cardinal
        }

        if (!isExploreOnMap(exploreDir)) {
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
                        if (east == 1) exploreDir = (north == 1) ? Direction.SOUTHWEST : Direction.NORTHWEST;
                        else exploreDir = (north == 1) ? Direction.SOUTHEAST : Direction.NORTHEAST;
                    } else { // EAST or WEST
                        if (north == 1) exploreDir = (east == 1) ? Direction.SOUTHWEST : Direction.SOUTHEAST;
                        else exploreDir = (east == 1) ? Direction.NORTHWEST : Direction.NORTHEAST;
                    }

                    // If the new diagonal is also blocked, then just rotate.
                    if (!isExploreOnMap(exploreDir)) {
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
            if (G.rc.onTheMap(exploreTarget)) {
                G.rc.setIndicatorLine(G.me, exploreTarget, mode.r, mode.g, mode.b);
            }
        }
    }

    private static void runGather() throws Exception {
        if (gatherTargetMine == null) {
            gatherTargetMine = G.cheeseMines.get(ZRandom.rand() % G.cheeseMines.size());
        }
        // move to mine
        Motion.bugnavTowards(gatherTargetMine, Motion.lookbackMicro);
    }

    private static void runCollect() throws Exception {
        // harvest
        MapLocation bestCheese = getBestCheeseLocation();
        if (bestCheese != null) {
            Motion.bugnavTowards(bestCheese, Motion.lookbackMicro);
        } else {
            // move randomly around the mine
            Motion.moveRandomly();
        }
    }

    private static void runScoutingCheese() throws Exception {
        Motion.bugnavTowards(scoutingTarget, Motion.lookbackMicro);
    }

    private static void runReturnKing() throws Exception {
    }

    private static void runBaitCat() throws Exception {}

    private static void runAttack() throws Exception {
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
        MapLocation[] negativeTargets = new MapLocation[] {
                targetLoc.add(counterDirection),
                targetLoc.add(counterDirection.rotateLeft()),
                targetLoc.add(counterDirection.rotateRight())
        };

        MapLocation[] positiveTargets;

        if (G.rc.getHealth() > attackTarget.getHealth()) {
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
        }

        G.rc.setIndicatorLine(G.me, targetLoc, mode.r, mode.g, mode.b);
        for (MapLocation neg : negativeTargets) { G.rc.setIndicatorDot(neg, 255, 0, 0); }
        for (MapLocation pos : positiveTargets) { G.rc.setIndicatorDot(pos, 0, 255, 0); }

        // CASE 1: WE CAN MOVE THIS TURN
        boolean turnAvailable = false;
        boolean strafeLocationFound = false;
        if (G.rc.isMovementReady()) {
            for (MapLocation pos : positiveTargets) { if (Motion.getChebyshevDistance(G.me, pos) == 1) { G.rc.setIndicatorLine(G.me, pos, 0, 255, 0); }}
//            for (MapLocation pos : positiveTargets) {
//                if (G.getMapData(pos))
//            }
            for (MapLocation pos : positiveTargets) {
                Direction strafeDirection = G.me.directionTo(pos);
                if (Motion.getChebyshevDistance(G.me, pos) == 1 && G.rc.canMove(G.me.directionTo(pos))) {
                    strafeLocationFound = true;
                    if (G.rc.getDirection() == strafeDirection) { turnAvailable = true; }
                    Motion.move(G.me.directionTo(pos)); // force move, even if it means strafing
                    if (!G.rc.canSenseRobot(attackTarget.getID())) {
                        if (G.rc.canTurn(G.me.directionTo(targetLoc))) {
                            G.rc.turn(G.me.directionTo(targetLoc));
                            if (G.rc.canCarryRat(targetLoc)) {
                                G.rc.carryRat(targetLoc);
                                doThrowMicro();
                            }
                        }
                    } else {

                        if (G.rc.canCarryRat(targetLoc)) {
                            G.rc.carryRat(targetLoc);
                            doThrowMicro();
                        }
                    }
                }
            }

            if (strafeLocationFound) {
                Motion.bugnavTowards(targetLoc, Motion.lookbackMicro);
            }
        }

        if (G.rc.canAttack(targetLoc)) {
            G.rc.attack(targetLoc);
        } else {
            Motion.bugnavTowards(targetLoc, Motion.lookbackMicro);
            if (G.rc.canAttack(targetLoc)) {
                G.rc.attack(targetLoc);
            }
        }
    }

    private static void doThrowMicro() throws GameActionException {
//        if (!G.rc.isActionReady()) {
//            return;
//        }
        // I will assume the rat is already being carried.

        Direction bestDir = null;
        int closestTargetDist = 6; // max search distance + 1
        MapLocation throwTarget = null;
        boolean opponentBonus = false;

        for (Direction dir : G.DIRECTIONS) {
            MapLocation oneStep = G.me.add(dir);

            // Disqualify if the tile in that direction next to our unit is blocked
            boolean isBlocked = false;
            MapInfo mi = G.getMapData(oneStep);
            if (mi != null && (mi.isWall() || mi.isDirt())){
                isBlocked = true;
                G.indicatorString.append("B").append(dir.ordinal()).append(" ");
                G.rc.setIndicatorDot(oneStep, 0, 0, 0);
            } else if (mi == null) {
                // Can't sense, assume blocked
                G.indicatorString.append("N").append(dir.ordinal()).append(" ");
                isBlocked = true;
            }

            if(!isBlocked) {
                for (int i = -1; ++i < G.allyRobots.size();) {
                    RobotInfo ri =  G.allyRobots.get(i);
                    if (ri.location.equals(oneStep)) {
                        G.rc.setIndicatorDot(oneStep, 255, 255, 255);
                        isBlocked = true;
                        G.indicatorString.append("B").append(dir.ordinal()).append(" ");
                        break;
                    }
                }
            }

            if(!isBlocked) {
                for (int i = -1; ++i < G.opponentRobots.size();) {
                    RobotInfo ri =  G.opponentRobots.get(i);
                    if (ri.location.equals(oneStep) && G.rc.getCarrying().getID() != ri.getID()) {
                        G.rc.setIndicatorDot(oneStep, 255, 150, 150);
                        isBlocked = true;
                        G.indicatorString.append("B").append(dir.ordinal()).append(" ");
                        break;
                    }
                }
            }

            if(isBlocked) continue;


            boolean allyInTheWay = false;
            for (int i = 2; i <= 5; i++) {
                MapLocation scanLoc = G.me.translate(dir.dx * i, dir.dy * i);
                if (!G.rc.onTheMap(scanLoc)) {
                    break;
                }

                for (int j = -1; ++j < G.allyRobots.size();) {
                    RobotInfo ri =  G.allyRobots.get(j);
                    if(ri.location.equals(scanLoc)){
                        allyInTheWay = true;
                        G.indicatorString.append("A").append(dir.ordinal()).append(" ");
                        break;
                    }
                }
                if(allyInTheWay) break;
            }
            if (allyInTheWay) {
                continue;
            }

            // Now find the closest wall/dirt in this valid direction
            for (int i = 2; i <= 5; i++) {
                MapLocation scanLoc = G.me.translate(dir.dx * i, dir.dy * i);
                if (!G.rc.onTheMap(scanLoc)) {
                    if (!opponentBonus) {
                        G.indicatorString.append("M").append(dir.ordinal()).append(" ");
//                        G.rc.setIndicatorLine(G.me, scanLoc, 0, 0, 0);
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                            throwTarget = scanLoc;
                        }
                    }
                    break; // Found the first wall/dirt, so stop scanning further in this direction
                }


                MapInfo info = G.getMapData(scanLoc);

                boolean currentHasOpponentBonus = false;
                // Check for opponents
                for (int j = -1; ++j < G.opponentRobots.size();) {
                    RobotInfo robot =  G.opponentRobots.get(j);
                    if (robot.location.equals(scanLoc)){
                        G.indicatorString.append("V").append(dir.ordinal()).append(" ");
                        G.rc.setIndicatorLine(G.me, scanLoc, 255, 255, 255);
                        currentHasOpponentBonus = true;
                        break;
                    }
                }
                if (currentHasOpponentBonus) {
                    if (!opponentBonus) {
                        closestTargetDist = i;
                        bestDir = dir;
                        throwTarget = scanLoc;
                        opponentBonus = true;
                    } else {
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                            throwTarget = scanLoc;
                        }
                    }
                    break; // found opponent, so stop scan
                }

                if (info != null && (info.isWall() || info.isDirt())) {
                    if (currentHasOpponentBonus == opponentBonus) {
                        G.indicatorString.append("W").append(dir.ordinal()).append(" ");
                        G.rc.setIndicatorLine(G.me, scanLoc, 0, 0, 0);
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                            throwTarget = scanLoc;
                        }
                    }
                    break; // Found the first wall/dirt, so stop scanning further in this direction
                }
            }
        }

        if (bestDir == null) {
            bestDir = getKingLocation().directionTo(G.me);
        }

        if (bestDir != null) {
            if (G.rc.canTurn(bestDir) && G.rc.getDirection() != bestDir) {
                G.rc.turn(bestDir);
            }
            if (G.rc.getDirection() == bestDir) {
                G.rc.throwRat();
            }
        }
    }

    private static void runDefend() throws Exception {}
    // post

    private static void runPost() throws Exception {
        tryPickupCheese();
        previousHealth = G.rc.getHealth();
        // Set mode indicators AFTER moving
        if (ENABLE_INDICATORS) {
            G.rc.setIndicatorDot(G.me, mode.r, mode.g, mode.b);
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
    
    private static void tryPickupCheese() throws Exception {
        for (MapInfo mapInfo : G.visibleMapInfos) {
            if (mapInfo.getCheeseAmount() > 0) {
                if (G.rc.canPickUpCheese(mapInfo.getMapLocation())) {
                    G.rc.pickUpCheese(mapInfo.getMapLocation());
                }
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

        // if no king is nearby, get the location from the shared array
        int kingLocInt = G.rc.readSharedArray(0);
        return Comms.unpackLocation8(kingLocInt);
    }
}
