package Vesta_v0_3;

import battlecode.common.*;

public class RatSoldier extends $Motion {

    private enum State {
        EXPLORE,
        GATHER,
        DELIVER,
        DECONSTRUCT,
        COLLECT,
        DEFEND
    }

    private static State currentState = State.EXPLORE;
    private static int bugnavAroundCount = 0;
    private static int gatherTurnCounter = 0;
    private static int exploreTurnsLeft = 0;
    private static MapLocation delayedGatherLocation = null;
    private static int lastCatSightingTurn = -100;
    private static MapLocation lastCatSightingLocation = null;
    private static MapLocation targetTrapLocation = null;
    private static MapLocation targetMine = null;
    private static java.util.Random rng;
    private static RobotInfo targetEnemyRat = null;

    public static void tryBiteCat() throws GameActionException {
        for (RobotInfo cat : cats) {
            if (cat.getHealth() > 0 && rc.canAttack(cat.getLocation(), 5)) {
                rc.attack(cat.getLocation(), 5);
                break; // Bite one cat per turn
            }
        }
    }

    public static void run(RobotController rc) throws Exception {
        if (rng == null) {
            rng = new java.util.Random(rc.getID());
        }

        RobotInfo firstHealthyCat = null;
        for (RobotInfo cat : cats) {
            if (cat.getHealth() > 0) {
                firstHealthyCat = cat;
                break;
            }
        }
        if (firstHealthyCat != null) {
            lastCatSightingTurn = rc.getRoundNum();
            MapLocation catLocation = firstHealthyCat.getLocation();
            lastCatSightingLocation = catLocation;
            int locationData = intFromMapLocation(catLocation, 1);
            int squeakType = 0; // 0 for cat
            int encodedMessage = (locationData << 3) | squeakType;
            rc.squeak(encodedMessage);
            doCombat(firstHealthyCat);
        }

        Message[] squeaks = rc.readSqueaks(-1);
        for (Message squeak : squeaks) {
            int message = squeak.getBytes();
            int squeakType = message & 0b111;
            if (squeakType == 0) { // Cat squeak
                int locationData = message >>> 3;
                MapLocation catLocation = mapLocationFromInt(locationData, 1);
                if (me.distanceSquaredTo(catLocation) < 81 && rc.getRawCheese() < 100) { // 6 squared
                    bugnavAway(catLocation);
                    return; // Prioritize fleeing
                } else {
                    handleCatSighting(catLocation);
                }
            }
        }

        for (RobotInfo cat : cats) {
            if (cat.getHealth() > 0) {
                doCombat(cat);
                lastCatSightingTurn = round;
                return;
            }
        }

        if (rc.getRoundNum() - lastCatSightingTurn >= 10) {
            MapLocation closestTrap = findClosestTrap();
//            if (closestTrap != null) {
//                targetTrapLocation = closestTrap;
//                currentState = State.DECONSTRUCT;
//            }
        } else {
            if (rc.getRawCheese() < 100) {
                bugnavAway(spawn);
            } else {
                handleCatSighting(lastCatSightingLocation);
            }
        }

        if(checkForDefenseCondition()){
            currentState = State.DEFEND;
        }

//        tryBiteCat();

        switch (currentState) {
            case EXPLORE:
                rc.setIndicatorString("EXPLORING");
                doExplore();
                break;
            case GATHER:
                rc.setIndicatorString("GATHERING");
                doGather();
                break;
            case DELIVER:
                rc.setIndicatorString("DELIVERING");
                doDeliver();
                break;
            case DECONSTRUCT:
                rc.setIndicatorString("DECONSTRUCTING");
                doDeconstruct();
                break;
            case DEFEND:
                rc.setIndicatorString("DEFENDING");
                doDefend();
                break;
            case COLLECT:
                rc.setIndicatorString("COLLECTING");
                doCollect();
                break;
        }
    }

    private static State getScoutingState() {
        boolean isOdd = rc.getID() % 2 != 0;
        int currentRound = rc.getRoundNum();
        if ((isOdd && currentRound > 400) || (!isOdd && currentRound > 200)) {
            return State.COLLECT;
        }
        return State.EXPLORE;
    }

    private static void doCollect() throws Exception {
        if (findClosestCheese() != null) {
            currentState = State.GATHER;
            return;
        }

        if (targetMine == null || me.distanceSquaredTo(targetMine) < 5) {
            if (!cheeseMines.isEmpty()) {
                targetMine = cheeseMines.get(rng.nextInt(cheeseMines.size()));
            } else {
                currentState = State.EXPLORE; // Fallback
                return;
            }
        }
        
        if (targetMine != null) {
            bugnavTowards(targetMine);
        } else {
            currentState = State.EXPLORE; // Fallback
        }
    }

    private static MapLocation findClosestCheese() {
        MapLocation closestCheese = null;
        int closestDist = Integer.MAX_VALUE;
        for (MapInfo mapInfo : nearbyMapInfos) {
            if (mapInfo.getCheeseAmount() > 0) {
                int dist = me.distanceSquaredTo(mapInfo.getMapLocation());
                if (dist < closestDist) {
                    closestDist = dist;
                    closestCheese = mapInfo.getMapLocation();
                }
            }
        }
        return closestCheese;
    }

    private static MapLocation findClosestTrap() {
        MapLocation closestTrap = null;
        int closestDist = Integer.MAX_VALUE;
        for (MapInfo info : nearbyMapInfos) {
            TrapType trap = info.getTrap();
            if (trap == TrapType.CAT_TRAP) {
                int dist = me.distanceSquaredTo(info.getMapLocation());
                if (dist < closestDist) {
                    closestDist = dist;
                    closestTrap = info.getMapLocation();
                }
            }
        }
        return closestTrap;
    }

    private static void doDeconstruct() throws Exception {
        if (targetTrapLocation == null) {
            currentState = getScoutingState();
            rc.setIndicatorString("Could not remove cat trap");
            return;
        }

        if (rc.canRemoveCatTrap(targetTrapLocation)) {
            rc.removeCatTrap(targetTrapLocation);
            rc.setIndicatorString("Removed cat trap");
            targetTrapLocation = null;
            currentState = getScoutingState();
        } else {
            rc.setIndicatorString("Navigating to trap location");
            bugnavTowards(targetTrapLocation);
        }
    }

    private static void doDefend() throws Exception {
        if (targetEnemyRat == null || !rc.canSenseRobot(targetEnemyRat.getID())) {
            currentState = State.EXPLORE;
            return;
        }

        MapLocation enemyRatLocation = targetEnemyRat.getLocation();
        MapLocation kingLocation = getKingLocation();

        // Check if we are between king and enemy
        Direction dirToKing = me.directionTo(kingLocation);
        Direction dirToEnemy = me.directionTo(enemyRatLocation);

        boolean amBetween = false;
        if (dirToKing != Direction.CENTER && dirToEnemy != Direction.CENTER) {
            int ord1 = dirToKing.ordinal();
            int ord2 = dirToEnemy.ordinal();
            int diff = Math.abs(ord1 - ord2);
            int angle_dist = Math.min(diff, 8 - diff);
            if (angle_dist >= 3) { // 135 or 180 degrees apart
                amBetween = true;
            }
        }

        if (amBetween) {
            // Try to place a trap
            Direction dirFromEnemyToKing = enemyRatLocation.directionTo(kingLocation);
            MapLocation trapLoc = enemyRatLocation.add(dirFromEnemyToKing);

            if (rc.canPlaceRatTrap(trapLoc)) {
                rc.placeRatTrap(trapLoc);
                rc.squeak(-1);
                return;
            }
            // Try adjacent locations if ideal is blocked
            trapLoc = enemyRatLocation.add(dirFromEnemyToKing.rotateLeft());
            if (rc.canPlaceRatTrap(trapLoc)) {
                rc.placeRatTrap(trapLoc);
                rc.squeak(-1);
                return;
            }
            trapLoc = enemyRatLocation.add(dirFromEnemyToKing.rotateRight());
            if (rc.canPlaceRatTrap(trapLoc)) {
                rc.placeRatTrap(trapLoc);
                rc.squeak(-1);
                return;
            }
        }

        // Default action: move and attack
        bugnavTowards(enemyRatLocation);
        rc.squeak(-1);
        attackEnemyRat(enemyRatLocation);
    }

    private static void attackEnemyRat(MapLocation enemyRatLocation) throws GameActionException {
        int cheeseToUse = (int)Math.min(10, rc.getRawCheese());
        if (rc.canAttack(enemyRatLocation, cheeseToUse)) {
            rc.attack(enemyRatLocation, cheeseToUse);
            rc.squeak(-1);
        }
    }

    private static boolean checkForDefenseCondition() {
        MapLocation kingLocation = getKingLocation();
        if (kingLocation == null) return false;

        int defenseRadius;
        if (currentState == State.DEFEND) {
            defenseRadius = Math.max(mapWidth, mapHeight);
        } else {
            defenseRadius = (mapWidth + mapHeight) / 3;
        }
        int defenseRadiusSq = defenseRadius * defenseRadius;

        // Check if current target is still valid
        if(targetEnemyRat != null) {
                            if(rc.canSenseRobot(targetEnemyRat.getID()) && targetEnemyRat.getHealth() > 0 && targetEnemyRat.getLocation().distanceSquaredTo(kingLocation) < defenseRadiusSq) {
                                return true;
                            }        }

        for (RobotInfo enemy : opponentRobots) {
            if (enemy.getType() == UnitType.BABY_RAT && enemy.getHealth() > 0) {
                if (enemy.getLocation().distanceSquaredTo(kingLocation) < defenseRadiusSq) {
                    targetEnemyRat = enemy;
                    return true;
                }
            }
        }
        targetEnemyRat = null;
        return false;
    }

    private static void doCombat(RobotInfo cat) throws Exception {
        Direction catDir = cat.getDirection();
        Direction dirToMe = cat.getLocation().directionTo(me);
        boolean isFacingMe = (dirToMe == catDir || dirToMe == catDir.rotateLeft() || dirToMe == catDir.rotateRight());
        boolean isMovementCooldownLow = true;

        if ((me.distanceSquaredTo(spawn) <= 40 || (me.distanceSquaredTo(spawn) <= 60 && cat.getHealth() <= cat.getType().health / 2.0)) && isFacingMe && isMovementCooldownLow) {
            MapLocation catLoc = cat.getLocation();
            MapLocation bestTrapLoc = null;
            int bestDist = Integer.MAX_VALUE;

            MapLocation[] trapSpocs = new MapLocation[]{
                    new MapLocation(catLoc.x - 1, catLoc.y - 1), new MapLocation(catLoc.x, catLoc.y - 1), new MapLocation(catLoc.x + 1, catLoc.y - 1), new MapLocation(catLoc.x + 2, catLoc.y - 1),
                    new MapLocation(catLoc.x - 1, catLoc.y), new MapLocation(catLoc.x + 2, catLoc.y),
                    new MapLocation(catLoc.x - 1, catLoc.y + 1), new MapLocation(catLoc.x + 2, catLoc.y + 1),
                    new MapLocation(catLoc.x - 1, catLoc.y + 2), new MapLocation(catLoc.x, catLoc.y + 2), new MapLocation(catLoc.x + 1, catLoc.y + 2), new MapLocation(catLoc.x + 2, catLoc.y + 2)
            };

            for (MapLocation trapLoc : trapSpocs) {
                if (rc.canPlaceCatTrap(trapLoc)) {
                    int dist = me.distanceSquaredTo(trapLoc);
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestTrapLoc = trapLoc;
                    }
                }
            }

            if (bestTrapLoc != null) {
                rc.placeCatTrap(bestTrapLoc);
            }
        }

        MapLocation catLoc = cat.getLocation();
        MapLocation midpoint = new MapLocation((spawn.x + catLoc.x * 3) / 4, (spawn.y + catLoc.y * 3) / 4);
        if (rc.getRawCheese() < 100) {
            bugnavAway(midpoint);
        } else {
            handleCatSighting(catLoc);
        }
    }


    private static MapLocation getKingLocation() {
        for (RobotInfo robot : allyRobots) {
            if (robot.getType() == UnitType.RAT_KING) {
                return robot.getLocation();
            }
        }
        // Fallback to shared array
        try {
            int encodedLocation = rc.readSharedArray(0);
            if (encodedLocation != 0) {
                return mapLocationFromInt(encodedLocation, 4);
            }
        } catch (GameActionException e) {
            // Fallthrough to spawn
        }
        // returning spawn is a safe bet if we can't find king
        return spawn;
    }

    private static void handleCatSighting(MapLocation catLocation) throws Exception {
        MapLocation kingLocation = getKingLocation();
        if (kingLocation == null) { // Should not happen with the fallback to spawn
            bugnavAround(catLocation, 4, 25);
            return;
        }

        Direction dirToKing = me.directionTo(kingLocation);
        Direction dirToCat = me.directionTo(catLocation);

        if (dirToKing == Direction.CENTER || dirToCat == Direction.CENTER) {
            // If we are on top of the king or cat, the angle is not well-defined.
            // Defaulting to original behavior.
            bugnavAround(catLocation, 4, 25);
            return;
        }

        int ord1 = dirToKing.ordinal();
        int ord2 = dirToCat.ordinal();
        int diff = Math.abs(ord1 - ord2);
        int angle_dist = Math.min(diff, 8 - diff);

        if (angle_dist <= 1) { // 0 or 45 degrees
            bugnavAround(catLocation, 4, 25);
        } else {
            bugnavTowards(kingLocation);
        }
    }


    private static void doDeliver() throws Exception {
        if (handleStuck()) {
            return;
        }

        if (rc.getRawCheese() == 0) {
            currentState = getScoutingState();
            return;
        }

        // Check for pickup-able cheese
        for (MapInfo mapInfo : nearbyMapInfos) {
            if (mapInfo.getCheeseAmount() > 0) {
                if (rc.canPickUpCheese(mapInfo.getMapLocation())) {
                    rc.pickUpCheese(mapInfo.getMapLocation());
                    break; // Pick up one and then continue
                }
            }
        }

        RobotInfo king = null;
        for (RobotInfo robot : allyRobots) {
            if (robot.getType() == UnitType.RAT_KING) {
                king = robot;
                break;
            }
        }

        if (king != null) {
            MapLocation kingLocation = king.getLocation();
            if (rc.canTransferCheese(kingLocation, rc.getRawCheese())) {
                rc.transferCheese(kingLocation, rc.getRawCheese());
                currentState = getScoutingState(); // Go back to exploring after delivery
                return;
            } else {
                bugnavTowards(kingLocation); // Go straight to king
            }
        } else {
            int encodedLocation = rc.readSharedArray(0);
            MapLocation kingLocation = mapLocationFromInt(encodedLocation, 4);
            bugnavTowards(kingLocation);
        }
    }


    private static void doGather() throws Exception {
        if (rc.getRawCheese() >= 100) {
            currentState = State.DELIVER;
            bugnavAroundCount = 0;
            gatherTurnCounter = 0;
            return;
        }

        if (rc.getRawCheese() > 50) {
            int totalCheeseInVision = 0;
            for (MapInfo mapInfo : nearbyMapInfos) {
                totalCheeseInVision += mapInfo.getCheeseAmount();
            }

            if (totalCheeseInVision < 10) {
                currentState = State.DELIVER;
                bugnavAroundCount = 0;
                gatherTurnCounter = 0; // reset counter
                return;
            } else {
                if (gatherTurnCounter < 3) {
                    // Turn left 90 degrees
                    Direction currentDir = lastDir == Direction.CENTER ? Direction.NORTH : lastDir;
                    Direction leftDir = currentDir.rotateLeft().rotateLeft();
                    if(move(leftDir)) { // This is the move from Motion.java
                        gatherTurnCounter++;
                    }
                    rc.setIndicatorString("checking for additional cheese");
                    return;
                } else {
                    // After 3 turns, reset and continue gathering
                    gatherTurnCounter = 0;
                }
            }
        }

        MapLocation closestCheese;

        if (delayedGatherLocation != null) {
            closestCheese = delayedGatherLocation;
            delayedGatherLocation = null;
        } else {
            closestCheese = null;
            int closestDist = Integer.MAX_VALUE;
            for (MapInfo mapInfo : nearbyMapInfos) {
                if (mapInfo.getCheeseAmount() > 0) {
                    int dist = me.distanceSquaredTo(mapInfo.getMapLocation());
                    if (rc.canPickUpCheese(mapInfo.getMapLocation())) {
                        rc.pickUpCheese(mapInfo.getMapLocation());
                        continue;
                    }
                    if (dist < closestDist) {
                        closestDist = dist;
                        closestCheese = mapInfo.getMapLocation();
                    }
                }
            }
        }

        if (closestCheese != null) {
            if (rc.canPickUpCheese(closestCheese)) {
                rc.pickUpCheese(closestCheese);
            } else {
                bugnavTowards(closestCheese);
            }
        } else {
            // No visible cheese, move around a mine
            if (cheeseMines.isEmpty()) {
                if (rc.getRawCheese() < 30) {
                    currentState = getScoutingState();
                    bugnavAroundCount = 0; // Reset counter for new state
                    return; // Exit doGather for this turn
                }
                // If we have cheese > 30 but no mines, we might just keep exploring until we find one or fill up.
                // For now, if no cheeseMines, and we don't switch to EXPLORE, we should probably keep exploring.
                // This case falls through to the existing `explore()` call if no mines exist.
            }

            MapLocation closestMine = null;
            int closestDist = Integer.MAX_VALUE;
            for (MapLocation mine : cheeseMines) {
                int dist = me.distanceSquaredTo(mine);
                if (dist < closestDist) {
                    closestDist = dist;
                    closestMine = mine;
                }
            }

            if (closestMine != null) {
                // New condition: distance to closest mine > 20 squares
                if (me.distanceSquaredTo(closestMine) > 20 * 20 && rc.getRawCheese() < 30) { // 20 squares distance means 400 distanceSquared
                    currentState = State.EXPLORE;
                    bugnavAroundCount = 0; // Reset counter for new state
                    return; // Exit doGather for this turn
                }

                int radius = Math.max(3, (int)Math.sqrt(me.distanceSquaredTo(closestMine)) - 1);
                bugnavAround(closestMine, (radius - 1) * (radius - 1), radius * radius);
                bugnavAroundCount++;
                if (bugnavAroundCount > 5) {
                    currentState = State.DELIVER;
                    bugnavAroundCount = 0;
                }
            } else {
                // If cheeseMines size was > 0 but closestMine is null, this means all mines are unreachable or something is wrong.
                // Fallback to explore.
                explore();
            }
        }
    }


    private static void doExplore() throws Exception {
        if (rc.getID() % 2 != 0 && exploreTurnsLeft > 0) {
            exploreTurnsLeft--;

            MapLocation newCheese = findClosestCheese();
            if (newCheese != null) {
                delayedGatherLocation = newCheese;
            }

            if (exploreTurnsLeft == 0) {
                currentState = State.GATHER;
            } else {
                explore();
            }
            return;
        }

        MapLocation firstCheeseSighting = findClosestCheese();

        if (firstCheeseSighting != null) {
            // Also update cheese mines
            for (MapInfo mapInfo : nearbyMapInfos) {
                if (mapInfo.hasCheeseMine()) {
                    boolean knownMine = false;
                    for (MapLocation mine : cheeseMines) {
                        if (mine.equals(mapInfo.getMapLocation())) {
                            knownMine = true;
                            break;
                        }
                    }
                    if (!knownMine) {
                        cheeseMines.add(mapInfo.getMapLocation());
                    }
                }
            }
            
            if (rc.getID() % 2 != 0 && delayedGatherLocation == null) {
                exploreTurnsLeft = 15;
                delayedGatherLocation = firstCheeseSighting;
                explore();
            } else {
                currentState = State.GATHER;
            }
        } else {
            explore();
        }
    }
}
