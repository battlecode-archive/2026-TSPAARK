package stresstest_rush;

import battlecode.common.*;

public class RatSoldier_Economy extends $Motion {

    private enum State {
        EXPLORE,
        GATHER,
        DELIVER,
        DECONSTRUCT,
        COLLECT,
        DEFEND,
        REPORT_MINES,
        PREPARE_THROW
    }

    private static State currentState = State.EXPLORE;
    private static java.util.ArrayList<MapLocation> newlyFoundMines = new java.util.ArrayList<>();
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
    private static boolean shouldPickNewMine = true;
    private static State preCombatState = null;
    private static boolean inCombat = false;

    public static void tryBiteCat() throws Exception {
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

        if (RobotPlayer.turnCount == 2) {
            if (rc.isActionReady()) {
                MapLocation kingLocation = getKingLocation();
                if (kingLocation != null) {
                    Direction dirAwayFromKing = kingLocation.directionTo(me);
                    if (dirAwayFromKing != Direction.CENTER) {
                        MapLocation trapLoc = me.add(dirAwayFromKing);
                        if (rc.canPlaceCatTrap(trapLoc)) {
                            rc.placeCatTrap(trapLoc);
                        }
                    }
                }
            }
        }

        if (currentState == State.EXPLORE) {
            currentState = getScoutingState();
        }

        tryPickupCheese();
        updateGlobals();
        checkForNewMines();

        if (!newlyFoundMines.isEmpty() && rc.getRawCheese() > 0 && currentState != State.GATHER) {
            currentState = State.DELIVER;
        }

        RobotInfo firstHealthyCat = null;
        for (RobotInfo cat : cats) {
            if (cat.getHealth() > 0) {
                firstHealthyCat = cat;
                break;
            }
        }
        if (firstHealthyCat != null) {
            if (!inCombat) {
                preCombatState = currentState;
                inCombat = true;
            }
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
                if (!inCombat) {
                    preCombatState = currentState;
                    inCombat = true;
                }
                int locationData = message >>> 3;
                MapLocation catLocation = mapLocationFromInt(locationData, 1);
                if (me.distanceSquaredTo(catLocation) < 81 && rc.getRawCheese() < 100) { // 6 squared
                    bugnavAway(catLocation);
                    return; // Prioritize fleeing
                } else {
                    handleCatSighting(catLocation);
                }
            } else if (squeakType == 1) { // Cheese mine squeak
                long locationData = message >>> 3;
                while (locationData > 0) {
                    int mineData = (int) (locationData % mapArea);
                    MapLocation mineLocation = mapLocationFromInt(mineData, 1);

                    boolean knownMine = false;
                    for (MapLocation mine : cheeseMines) {
                        if (mapLocationFromInt(intFromMapLocation(mine, 2), 2).equals(mapLocationFromInt(intFromMapLocation(mineLocation, 2), 2))) {
                            knownMine = true;
                            break;
                        }
                    }
                    if (!knownMine) {
                        cheeseMines.add(mineLocation);
                    }

                    locationData /= mapArea;
                }
            }
        }

        try {
            int data = rc.readSharedArray(1);
            if (data > 0) {
                int encodedMineLocation = data - 1; // Subtract 1
                MapLocation mineLocation = mapLocationFromInt(encodedMineLocation, 2);
                boolean knownMine = false;
                for (MapLocation mine : cheeseMines) {
                    if (mapLocationFromInt(intFromMapLocation(mine, 2), 2).equals(mapLocationFromInt(intFromMapLocation(mineLocation, 2), 2))) {
                        knownMine = true;
                        break;
                    }
                }
                if (!knownMine) {
                    cheeseMines.add(mineLocation);
                }
            }
        } catch (GameActionException e) {
            // ignore
        }

        for (RobotInfo cat : cats) {
            if (cat.getHealth() > 0) {
                doCombat(cat);
                lastCatSightingTurn = round;
                lastCatSightingLocation = cat.getLocation();
                return;
            }
        }

        if (rc.getRoundNum() - lastCatSightingTurn >= 2) {
            if (inCombat) {
                if (preCombatState != null) {
                    currentState = preCombatState;
                }
                inCombat = false;
                preCombatState = null;
            }
            
            MapLocation closestTrap = findClosestTrap();
//            if (closestTrap != null) {
//                targetTrapLocation = closestTrap;
//                currentState = State.DECONSTRUCT;
//            }
        } else {
            if (rc.getRawCheese() < 100) {
                bugnavTowards(translateByStepsCount(lastCatSightingLocation, lastCatSightingLocation.directionTo(me), 1000));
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
            case REPORT_MINES:
                rc.setIndicatorString("REPORTING MINES");
                doReportMines();
                break;
            case PREPARE_THROW:
                rc.setIndicatorString("PREPARING THROW");
                doPrepareThrow();
                break;
        }
        tryPickupCheese();
    }

    private static int prepareThrowStep = 0;
    private static MapLocation targetWall = null;

    private static void doPrepareThrow() throws Exception {
        rc.setIndicatorString("PREPARING THROW");
        if (rc.getCarrying() == null) {
            currentState = getScoutingState();
            prepareThrowStep = 0;
            targetWall = null;
            return;
        }

        if (rc.isActionReady()) {
            switch (prepareThrowStep) {
                case 0: // Find a wall or start creating one
                    // Find nearest wall in vision
                    int bestDist = 9999;
                    for (MapInfo info : nearbyMapInfos) {
                        if (!info.isPassable()) {
                            int d = me.distanceSquaredTo(info.getMapLocation());
                            if (d < bestDist) {
                                bestDist = d;
                                targetWall = info.getMapLocation();
                            }
                        }
                    }

                    if (targetWall != null) {
                        prepareThrowStep = 1; // Wall found, move towards it.
                        // Fallthrough to execute step 1 in the same turn if possible
                    } else {
                        // No wall in sight. Create one.
                        if (rc.canMove(rc.getDirection())) {
                            rc.move(rc.getDirection()); // Step 1: Move forward
                            prepareThrowStep = 10; // Start of wall creation sequence
                        }
                        return;
                    }

                case 1: // Move towards the wall
                    if (targetWall == null) { // Should not happen
                        prepareThrowStep = 0;
                        return;
                    }
                    if (me.distanceSquaredTo(targetWall) <= 2) {
                        // We are adjacent.
                        prepareThrowStep = 2; // Ready to throw
                        // Fallthrough
                    } else {
                        bugnavTowards(targetWall);
                        return;
                    }

                case 2: // Turn and throw at the wall
                    if (targetWall == null) {
                        prepareThrowStep = 0;
                        return;
                    }
                    Direction dirToWall = me.directionTo(targetWall);
                    if (rc.getDirection() != dirToWall) {
                        if (rc.canTurn()) rc.turn(dirToWall);
                    } else {
                        if (rc.canThrowRat()) {
                            rc.throwRat();
                            // After throwing, reset and go back to scouting/defending
                            currentState = getScoutingState();
                            prepareThrowStep = 0;
                            targetWall = null;
                        }
                    }
                    return;

                // Wall creation sequence
                case 10: // Place dirt
                    MapLocation dirtLoc = me.add(rc.getDirection());
                    if (rc.canPlaceDirt(dirtLoc)) {
                        rc.placeDirt(dirtLoc);
                        targetWall = dirtLoc; // Our new wall
                        prepareThrowStep = 11;
                    }
                    return;

                case 11: // Move backward
                    if (rc.canMove(rc.getDirection().opposite())) {
                        rc.move(rc.getDirection().opposite());
                        prepareThrowStep = 12;
                    }
                    return;

                case 12: // Turn around
                    if (rc.canTurn()) {
                        rc.turn(rc.getDirection().opposite());
                        prepareThrowStep = 2; // Re-join the main sequence to throw
                    }
                    return;
            }
        }
    }

    private static void checkForNewMines() throws Exception {
        for (MapInfo mapInfo : nearbyMapInfos) {
            if (mapInfo.hasCheeseMine()) {
                MapLocation mineLocation = mapInfo.getMapLocation();
                boolean knownMine = false;
                for (MapLocation mine : cheeseMines) {
                    if (mapLocationFromInt(intFromMapLocation(mine, 2), 2).equals(mapLocationFromInt(intFromMapLocation(mineLocation, 2), 2))) {
                        knownMine = true;
                        break;
                    }
                }
                if (!knownMine) {
                    cheeseMines.add(mineLocation);
                    newlyFoundMines.add(mineLocation);
                }
            }
        }
    }

    private static void doReportMines() throws Exception {
        if (newlyFoundMines.isEmpty()) {
            currentState = getScoutingState();
            return;
        }

        long encodedMines = 0;
        int minesToSend = Math.min(2, newlyFoundMines.size());

        for (int i = 0; i < minesToSend; i++) {
            encodedMines *= mapArea;
            encodedMines += intFromMapLocation(newlyFoundMines.get(i), 1);
        }

        if (encodedMines > 0) {
            int squeakType = 1; // for mines
            long message = (encodedMines << 3) | squeakType;
            if (message < (1 << 24)) {
                rc.squeak((int) message);
                // Remove sent mines
                for (int i = 0; i < minesToSend; i++) {
                    newlyFoundMines.remove(0);
                }
            }
        }

        if (newlyFoundMines.isEmpty()) {
            currentState = getScoutingState();
        }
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

    private static State getScoutingState() {
        boolean isOdd = rc.getID() % 2 != 0;
        int currentRound = rc.getRoundNum();
        if (rc.getRawCheese() > 30) {
            return State.DELIVER;
        }
        if ((isOdd && currentRound > 250) || (!isOdd && currentRound > 150)) {
            return State.COLLECT;
        }
        return State.EXPLORE;
    }

    private static void doCollect() throws Exception {
        if (targetMine != null && findClosestCheese() != null && me.distanceSquaredTo(targetMine) < 100) {
            currentState = State.GATHER;
            doGather();
            return;
        } else if (rc.getRawCheese() > 30) {
            currentState = State.DELIVER;
            rc.setIndicatorLine(me, getKingLocation(), 255, 0, 0);
            doDeliver();
            return;
        }

        rc.setIndicatorLine(me, getKingLocation(), 255, 215, 102);

        if (shouldPickNewMine || targetMine == null) {
            if (!cheeseMines.isEmpty()) {
                if (cheeseMines.size() > 1 && targetMine != null) { // and we need to pick a different one
                    MapLocation oldMine = targetMine;
                    do {
                        targetMine = cheeseMines.get(Alfa.Random.rand() % cheeseMines.size());
                    } while (targetMine.equals(oldMine));
                } else { // just pick any
                    targetMine = cheeseMines.get(Random.rand() % cheeseMines.size());
                }
            } else {
                bugnavTowards(getKingLocation());
            }
            shouldPickNewMine = false; // reset flag
        }
        
        if (targetMine != null) {
            rc.setIndicatorString("COLLECTING FROM " + targetMine);
            if (me.distanceSquaredTo(targetMine) <= 4 && rc.canTurn()) {
                rc.turn(rc.getDirection().rotateLeft());
            }
            bugnavTowards(targetMine);
        } else {
            currentState = getScoutingState(); // Fallback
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
            currentState = getScoutingState();
            return;
        }

        MapLocation enemyRatLocation = targetEnemyRat.getLocation();

        if (rc.isActionReady()) {
            if (rc.canCarryRat(enemyRatLocation)) {
                rc.carryRat(enemyRatLocation);
                currentState = State.PREPARE_THROW;
                return;
            }
        }
        
        MapLocation kingLocation = getKingLocation();

        // Check if we are between king and enemy
        Direction dirToKing = me.directionTo(kingLocation);
        Direction dirToEnemy = me.directionTo(enemyRatLocation);

        boolean amBetween = true;
        if (dirToKing != Direction.CENTER && dirToEnemy != Direction.CENTER) {
            Direction opposite = dirToKing.opposite();
            if (dirToEnemy == opposite || dirToEnemy == opposite.rotateLeft() || dirToEnemy == opposite.rotateRight()) {
                amBetween = true;
            }
        }

        // Default action: move and attack
        if (rc.getRawCheese() < 30) {
            bugnavTowards(enemyRatLocation);
        } else {
            doDeliver();
        }
        rc.squeak(-1);
        attackEnemyRat(enemyRatLocation);
    }

    private static void attackEnemyRat(MapLocation enemyRatLocation) throws Exception {
        int cheeseToUse = Math.min(1, rc.getRawCheese());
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

        if ((me.distanceSquaredTo(spawn) <= 400 || (me.distanceSquaredTo(spawn) <= 1000 && cat.getHealth() <= cat.getType().health / 2.0)) && isFacingMe && isMovementCooldownLow) {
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


    public static MapLocation getKingLocation() {
        for (RobotInfo robot : allyRobots) {
            if (robot.getType() == UnitType.RAT_KING) {
                return robot.getLocation();
            }
        }
        // Fallback to shared array
        try {
            int encodedLocation = rc.readSharedArray(0);
            if (encodedLocation != 0) {
                return mapLocationFromInt(encodedLocation, 3);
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

        if (dirToKing == dirToCat || dirToKing == dirToCat.rotateLeft() || dirToKing == dirToCat.rotateRight()) { // 0 or 45 degrees
            bugnavAround(catLocation, 4, 25);
        } else {
            bugnavTowards(kingLocation);
        }
    }


    private static void doDeliver() throws Exception {
        if (rc.getRawCheese() <= 0) {
            currentState = getScoutingState();
            return;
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
            if (rc.canTurn() && me.directionTo(kingLocation) != Direction.CENTER) {
                rc.turn(me.directionTo(kingLocation));
            }
            if (rc.canTransferCheese(kingLocation, rc.getRawCheese())) {
                rc.transferCheese(kingLocation, rc.getRawCheese());
                shouldPickNewMine = true;
                if (!newlyFoundMines.isEmpty()) {
                    currentState = State.REPORT_MINES;
                } else {
                    currentState = getScoutingState();
                }
                return; // Go back to exploring after delivery
            } else {
                bugnavTowards(kingLocation); // Go straight to king
            }
        } else {
            int encodedLocation = rc.readSharedArray(0);
            MapLocation kingLocation = mapLocationFromInt(encodedLocation, 3);
            if (me.distanceSquaredTo(kingLocation) <= 2) {
                if (rc.canTurn()) {
                    rc.turn(rc.getDirection().rotateLeft());
                    bugnavTowards(kingLocation);
                }
            } else {
                bugnavTowards(kingLocation);
            }
        }
    }


    private static void doGather() throws Exception {
        if (rc.getRawCheese() >= 60) {
            currentState = State.DELIVER;
            bugnavAroundCount = 0;
            gatherTurnCounter = 0;
            doDeliver();
            return;
        }

        if (rc.getRawCheese() > 30) {
            int totalCheeseInVision = 0;
            for (MapInfo mapInfo : nearbyMapInfos) {
                totalCheeseInVision += mapInfo.getCheeseAmount();
            }

            if (totalCheeseInVision < 10) {
                currentState = State.DELIVER;
                doDeliver();
                bugnavAroundCount = 0;
                gatherTurnCounter = 0; // reset counter
                return;
            }
        }

        MapLocation closestCheese;

        if (delayedGatherLocation != null) {
            closestCheese = delayedGatherLocation;
            delayedGatherLocation = null;
        } else {
            closestCheese = null;
            int bestVal = 0;
            for (MapInfo mapInfo : nearbyMapInfos) {
                if (mapInfo.getCheeseAmount() > 0) {
                    int dist = getChebyshevDistance(me, mapInfo.getMapLocation());
                    if (mapInfo.getCheeseAmount() / dist > bestVal) {
                        bestVal = mapInfo.getCheeseAmount() / dist;
                        closestCheese = mapInfo.getMapLocation();
                    }
                }
            }
        }

        if (closestCheese != null) {
            if (!rc.canPickUpCheese(closestCheese)) {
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
                    currentState = getScoutingState();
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
