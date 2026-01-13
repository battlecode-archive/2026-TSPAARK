package Tester_rush;

import battlecode.common.*;
import java.util.ArrayList;

public class RatSoldier extends $Motion {

    private static boolean myIsHSYM = true, myIsVSYM = true, myIsRSYM = true;
    private static int targetSymmetryId = -1;
    private static MapLocation currentTargetLocation;
    private static MapLocation mySpawnLocation;
    
    // Role state
    private static boolean isGuard = false;

    public static void run(RobotController rc) throws Exception {
        updateGlobals();
        tryPickupCheese();
        
        if (mySpawnLocation == null) {
            mySpawnLocation = me;
            if (roundSpawned > 20) {
                isGuard = true;
            }
            // Attacker-specific init
            if (!isGuard) {
                int initialSymmetryBits = rc.readSharedArray(SYMMETRY_STATE_SHARED_ARRAY_IDX);
                myIsRSYM = (initialSymmetryBits & (1 << 2)) != 0;
                myIsVSYM = (initialSymmetryBits & (1 << 1)) != 0;
                myIsHSYM = (initialSymmetryBits & (1 << 0)) != 0;
            }
        }

        if (isGuard) {
            runGuard();
        } else {
            runAttacker();
        }
    }

    // --- GUARD LOGIC ---

    private static void runGuard() throws Exception {
        rc.setIndicatorString("Guard Duty");

        // 1. High-priority combat against any nearby rats
        if (rc.isActionReady()) {
            boolean action = guardTryThrow();
            guardTryCarry();
            guardTryAttack();
            guardTryCarry();
            if (action) {
                return;
            }
        }

        // 2. Place defensive traps
        if (rc.isActionReady()) {
            if (tryPlaceDefensiveTrap()) {
                return; // Action taken
            }
        }

        // --- Distress Call Response ---
        int distressSignal = rc.readSharedArray(KING_DISTRESS_SHARED_ARRAY_IDX);
        if (distressSignal == 1) {
            rc.setIndicatorString("Responding to King's Distress!");
            MapLocation kingLoc = getKingLocation();
            if (kingLoc != null && rc.isMovementReady()) {
                bugnavTowards(kingLoc);
            }
            return; // Prioritize helping king over building/patrolling
        }

        // 2. Multi-turn build/position logic
        MapLocation kingLoc = getKingLocation();
        if (kingLoc == null) return;

        // Find a target location on the wall perimeter
        MapLocation wallTarget = findWallLocationToBuild(kingLoc);

        if (wallTarget != null) {
            // We have a construction job. Move to position and build.
            MapLocation buildSpot = findAdjacentPassable(wallTarget);
            if (buildSpot != null) {
                if (me.equals(buildSpot)) {
                    // In position. Build if possible.
                    if (rc.isActionReady() && rc.canPlaceDirt(wallTarget)) {
                        rc.placeDirt(wallTarget);
                        return; // Action taken.
                    }
                } else {
                    // Not in position. Move towards it.
                    if (rc.isMovementReady()) {
                        bugnavTowards(buildSpot);
                    }
                    return; // Prioritize getting into build position.
                }
            }
        }
        
        // 3. If no construction job, just position self relative to king
        if (rc.isMovementReady()) {
            positionAsGuard(kingLoc);
        }
    }

    private static boolean guardTryThrow() throws GameActionException {
        if (rc.getCarrying() != null) {
            doThrowMicro();
            return true;
        }
        return false;
    }

    private static boolean guardTryAttack() throws GameActionException {
        for (RobotInfo opp : opponentRobots) {
            if (opp.getType() == UnitType.BABY_RAT && rc.canAttack(opp.getLocation())) {
                rc.attack(opp.getLocation());
                return true;
            }
        }
        return false;
    }

    private static boolean guardTryCarry() throws GameActionException {
        for (RobotInfo opp : opponentRobots) {
            if (opp.getType() == UnitType.BABY_RAT && rc.canCarryRat(opp.getLocation())) {
                rc.carryRat(opp.getLocation());
                return true;
            }
        }
        return false;
    }

    private static boolean tryPlaceDefensiveTrap() throws GameActionException {
        if (opponentRobots.length == 0) {
            return false;
        }

        for (RobotInfo opp : opponentRobots) {
            if (opp.getType() == UnitType.BABY_RAT) {
                Direction dirToOpp = opp.getLocation().directionTo(getKingLocation());
                if (dirToOpp == Direction.CENTER) continue;

                MapLocation trapLoc = opp.getLocation().add(dirToOpp);
                if (rc.canPlaceRatTrap(trapLoc)) {
                    rc.placeRatTrap(trapLoc);
                    return true;
                }
                
                trapLoc = opp.getLocation().add(dirToOpp.rotateLeft());
                if (rc.canPlaceRatTrap(trapLoc)) {
                    rc.placeRatTrap(trapLoc);
                    return true;
                }

                trapLoc = opp.getLocation().add(dirToOpp.rotateRight());
                if (rc.canPlaceRatTrap(trapLoc)) {
                    rc.placeRatTrap(trapLoc);
                    return true;
                }
            }
        }
        return false;
    }

    private static MapLocation findWallLocationToBuild(MapLocation kingLoc) throws GameActionException {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dy = -3; dy <= 3; dy++) {
                if (Math.max(Math.abs(dx), Math.abs(dy)) == 3) { // Perimeter at distance 3
                    MapLocation wallLoc = kingLoc.translate(dx, dy);
                    if (rc.onTheMap(wallLoc) && rc.canPlaceDirt(wallLoc)) {
                        return wallLoc;
                    }
                }
            }
        }
        return null;
    }

    private static MapLocation findAdjacentPassable(MapLocation target) throws GameActionException {
         for (Direction dir : DIRECTIONS) {
            MapLocation adj = target.add(dir);
            if (rc.canSenseLocation(adj) && rc.sensePassability(adj)) {
                return adj;
            }
        }
        return null;
    }

    private static void positionAsGuard(MapLocation kingLoc) throws Exception {
        if (getChebyshevDistance(me, getKingLocation()) > 5) {
            bugnavTowards(kingLoc); // Move closer
        } else {
            // We are close. Turn to scan
            if (rc.canTurn()) {
                 rc.turn(rc.getDirection().rotateRight().rotateRight());
            }
            bugnavAround(kingLoc, 18, 25);
        }
    }

    private static void doThrowMicro() throws GameActionException {
        // Ported from Bravo team. I will assume the rat is already being carried.

        Direction bestDir = null;
        int closestTargetDist = 6; // max search distance + 1
        boolean opponentBonus = false;

        for (Direction dir : DIRECTIONS) {
            MapLocation oneStep = me.add(dir);

            // Disqualify if the tile in that direction next to our unit is blocked
            boolean isBlocked = false;
            if (!rc.onTheMap(oneStep) || !rc.sensePassability(oneStep)) {
                isBlocked = true;
            }

            if (!isBlocked) {
                for (int i = 0; i < allyRobots.length; i++) {
                    RobotInfo ri = allyRobots[i];
                    if (ri.getLocation().equals(oneStep)) {
                        isBlocked = true;
                        break;
                    }
                }
            }

            if (!isBlocked) {
                for (int i = 0; i < opponentRobots.length; i++) {
                    RobotInfo ri = opponentRobots[i];
                    if (ri.getLocation().equals(oneStep) && rc.getCarrying().getID() != ri.getID()) {
                        isBlocked = true;
                        break;
                    }
                }
            }

            if (isBlocked)
                continue;


            boolean allyInTheWay = false;
            for (int j = 0; j < allyRobots.length; j++) {
                RobotInfo ri = allyRobots[j];
                int dx = ri.getLocation().x - me.x;
                int dy = ri.getLocation().y - me.y;
                int dist = Math.max(Math.abs(dx), Math.abs(dy));
                if (dist > 0 && dist <= 3) {
                    // Check if it is in the same direction as dir
                    if (dx * dir.dy == dy * dir.dx && Integer.signum(dx) == dir.dx && Integer.signum(dy) == dir.dy) {
                        allyInTheWay = true;
                        break;
                    }
                }
            }
            if (allyInTheWay) {
                continue;
            }

            // Now find the closest wall/dirt in this valid direction
            for (int i = 2; i <= 5; i++) {
                MapLocation scanLoc = me.translate(dir.dx * i, dir.dy * i);
                if (!rc.onTheMap(scanLoc)) {
                    if (!opponentBonus) {
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                        }
                    }
                    break; // Found the first wall/dirt, so stop scanning further in this direction
                }

                // Check for opponents
                boolean currentHasOpponentBonus = false;
                for (int j = 0; j < opponentRobots.length; j++) {
                    RobotInfo robot = opponentRobots[j];
                    if (robot.getLocation().equals(scanLoc)) {
                        currentHasOpponentBonus = true;
                        break;
                    }
                }
                if (currentHasOpponentBonus) {
                    if (!opponentBonus) {
                        closestTargetDist = i;
                        bestDir = dir;
                        opponentBonus = true;
                    } else {
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                        }
                    }
                    break; // found opponent, so stop scan
                }

                if (rc.canSenseLocation(scanLoc)) {
                    MapInfo info = rc.senseMapInfo(scanLoc);
                    if (info.isWall() || info.isDirt()) {
                        if (!opponentBonus) {
                            if (i < closestTargetDist) {
                                closestTargetDist = i;
                                bestDir = dir;
                            }
                        }
                        break; // Found the first wall/dirt, so stop scanning further in this direction
                    }
                }
            }
        }

        if (bestDir != null) {
            if (rc.getDirection() != bestDir && rc.canTurn()) {
                rc.turn(bestDir);
            }
            if (rc.getDirection() == bestDir) {
                if (rc.canThrowRat()) {
                    rc.throwRat();
                }
            }
        }
    }


    // --- ATTACKER LOGIC ---

    private static void runAttacker() throws Exception {
        // --- Communications and State Updates ---
        Message[] squeaks = rc.readSqueaks(-1);
        // boolean symmetriesJustChanged = handleComms(squeaks);
        handleComms(squeaks);

        // --- Combat Actions ---
        if (!tryThrowing()) {
            if (enemyKingLocation != null && !enemyKingLocation.equals(me) && getChebyshevDistance(me, enemyKingLocation) <= 2) {
                Direction dirToKing = me.directionTo(enemyKingLocation);
                if (dirToKing != Direction.CENTER && rc.canTurn()) {
                    rc.turn(dirToKing);
                }
            }
            tryCarryingSoldier();
            tryAttackingKing();
            tryCarryingSoldier();
        }

        // --- High Priority: Swarm Logic ---
        if (enemyKingLocation != null) {
            currentTargetLocation = enemyKingLocation;
        } else {
            // --- Normal Symmetry Logic (if not swarming) ---
            rc.setIndicatorString("Symmetry Rush to " + currentTargetLocation);
            if (opponentRobots.length > 0) {
                if (rc.canPlaceRatTrap(me.add(rc.getDirection()))) {
                    rc.placeRatTrap(me.add(rc.getDirection()));
                }
            }
            scout();
            updateSymm();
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
        if (currentTargetLocation != null && rc.isMovementReady()) {
            rc.setIndicatorLine(me, currentTargetLocation, 255, 255, 0);
            bugnavTowards(currentTargetLocation);
        }
    }

    private static boolean tryThrowing() throws GameActionException {
        if (rc.getCarrying() != null) {
            doThrowMicro();
            return true;
        }
        return false;
    }

    private static boolean tryAttackingKing() throws GameActionException {
        for (RobotInfo opp : opponentRobots) {
            if (opp.getType() == UnitType.RAT_KING) {
                if (rc.canAttack(opp.getLocation(), Math.max(2, rc.getRawCheese()))) {
                    rc.attack(opp.getLocation(), Math.max(2, rc.getRawCheese()));
                    return true;
                }
                for (Direction dir : ALL_DIRECTIONS) {
                    MapLocation adjacentLoc = opp.getLocation().add(dir);
                    if (rc.canAttack(adjacentLoc)) {
                        rc.attack(adjacentLoc);
                        return true;
                    }
                }
            }
        }
        for (RobotInfo opp : opponentRobots) {
            if (rc.canAttack(opp.getLocation(), Math.max(2, rc.getRawCheese()))) {
                rc.attack(opp.getLocation(), Math.max(2, rc.getRawCheese()));
                return true;
            }
        }
        return false;
    }

    private static boolean tryCarryingSoldier() throws GameActionException {
        for (RobotInfo opp : opponentRobots) {
            if (opp.getType() == UnitType.BABY_RAT && rc.canCarryRat(opp.getLocation())) {
                rc.carryRat(opp.getLocation());
                return true;
            }
        }
        return false;
    }

    private static void invalidateSymmetryIfTargetEmpty() throws GameActionException {
        if (currentTargetLocation != null && me.distanceSquaredTo(currentTargetLocation) <= 2) { // Arrived
            if (opponentRobots.length == 0) { // No enemies in sight
                int numSymmetries = (myIsRSYM ? 1 : 0) + (myIsVSYM ? 1 : 0) + (myIsHSYM ? 1 : 0);
                if (numSymmetries > 1) {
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
            int swarmCommCode = (message >>> 23); 
            if (swarmCommCode == ENEMY_KING_LOCATION_COMM_CODE) {
                int receivedTurn = (message >> 12) & 0x7FF;
                if (receivedTurn > enemyKingSightingTurn) {
                    enemyKingSightingTurn = receivedTurn;
                    enemyKingLocation = mapLocationFromInt(message & 0xFFF, 1);
                }
            } else {
                int symmCommCode = (message >>> 5);
                if (symmCommCode == SOLDIER_SYMMETRY_STATE_COMM_CODE) {
                    int receivedSymmetryBits = (message & 0b11111);
                    myIsRSYM = myIsRSYM && (receivedSymmetryBits & (1 << 2)) != 0;
                    myIsVSYM = myIsVSYM && (receivedSymmetryBits & (1 << 1)) != 0;
                    myIsHSYM = myIsHSYM && (receivedSymmetryBits & (1 << 0)) != 0;
                }
            }
        }
        myIsHSYM = myIsHSYM && isHSYM;
        myIsVSYM = myIsVSYM && isVSYM;
        myIsRSYM = myIsRSYM && isRSYM;
        for (RobotInfo opp : opponentRobots) {
            if (opp.getType() == UnitType.RAT_KING) {
                enemyKingSightingTurn = rc.getRoundNum();
                enemyKingLocation = opp.getLocation();
            }
        }
        return oldRSYM != myIsRSYM || oldVSYM != myIsVSYM || oldHSYM != myIsHSYM;
    }

    private static void broadcastEnemyKingLocation() throws GameActionException {
        int message = (ENEMY_KING_LOCATION_COMM_CODE << 23) 
                    | ((enemyKingSightingTurn & 0x7FF) << 12) 
                    | (intFromMapLocation(enemyKingLocation, 1) & 0xFFF);
        rc.squeak(message);
    }
    
    private static void broadcastSymmetryState() throws GameActionException {
        int message = (SOLDIER_SYMMETRY_STATE_COMM_CODE << 5) | ((myIsRSYM ? 4:0) | (myIsVSYM ? 2:0) | (myIsHSYM ? 1:0));
        rc.squeak(message);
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
        if (kingLocation == null || kingLocation.equals(me)) {
            currentTargetLocation = null;
            return;
        }
                // Direction dirToMe = kingLocation.directionTo(me);
        float angleToMe = getAngleBetween(kingLocation, me);
        ArrayList<Integer> bestSymmetryIds = new ArrayList<>();
        float minAngleDiff = Float.MAX_VALUE; // Use float for angular diff

        if (myIsRSYM) {
            MapLocation rSymLoc = getRSym(kingLocation);
            float angleToTarget = getAngleBetween(kingLocation, rSymLoc);
            float angleDiff = Math.abs(angleToMe - angleToTarget);
            if (angleDiff > Math.PI) angleDiff = (float)(2 * Math.PI - angleDiff);

            if (angleDiff < minAngleDiff) {
                minAngleDiff = angleDiff;
                bestSymmetryIds.clear();
                bestSymmetryIds.add(0);
            } else if (angleDiff == minAngleDiff) bestSymmetryIds.add(0);
        }
        if (myIsVSYM) {
            MapLocation vSymLoc = getVSym(kingLocation);
            float angleToTarget = getAngleBetween(kingLocation, vSymLoc);
            float angleDiff = Math.abs(angleToMe - angleToTarget);
            if (angleDiff > Math.PI) angleDiff = (float)(2 * Math.PI - angleDiff);
            
            if (angleDiff < minAngleDiff) {
                minAngleDiff = angleDiff;
                bestSymmetryIds.clear();
                bestSymmetryIds.add(1);
            } else if (angleDiff == minAngleDiff) bestSymmetryIds.add(1);
        }
        if (myIsHSYM) {
            MapLocation hSymLoc = getHSym(kingLocation);
            float angleToTarget = getAngleBetween(kingLocation, hSymLoc);
            float angleDiff = Math.abs(angleToMe - angleToTarget);
            if (angleDiff > Math.PI) angleDiff = (float)(2 * Math.PI - angleDiff);

            if (angleDiff < minAngleDiff) {
                minAngleDiff = angleDiff;
                bestSymmetryIds.clear();
                bestSymmetryIds.add(2);
            } else if (angleDiff == minAngleDiff) bestSymmetryIds.add(2);
        }
                if (bestSymmetryIds.isEmpty()) {
            currentTargetLocation = null;
            targetSymmetryId = -1;
        } else {
            targetSymmetryId = bestSymmetryIds.get(Random.rand() % bestSymmetryIds.size());
            if (targetSymmetryId == 0) currentTargetLocation = getRSym(kingLocation);
            else if (targetSymmetryId == 1) currentTargetLocation = getVSym(kingLocation);
            else if (targetSymmetryId == 2) currentTargetLocation = getHSym(kingLocation);
        }
    }

    public static MapLocation getKingLocation() throws GameActionException {
        for (RobotInfo robot : allyRobots) {
            if (robot.getType() == UnitType.RAT_KING) return robot.getLocation();
        }
        int encodedLocation = rc.readSharedArray(KING_LOCATION_SHARED_ARRAY_IDX);
        if (encodedLocation != 0) return mapLocationFromInt(encodedLocation, 4);
        return mySpawnLocation;
    }

    private static void tryPickupCheese() throws Exception {
        for (MapInfo mapInfo : nearbyMapInfos) {
            if (mapInfo.getCheeseAmount() > 0) {
                if (rc.canPickUpCheese(mapInfo.getMapLocation())) {
                    rc.pickUpCheese(mapInfo.getMapLocation());
                }
            }
        }
    }
}