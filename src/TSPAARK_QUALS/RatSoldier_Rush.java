package TSPAARK_QUALS;

import battlecode.common.*;

public class RatSoldier_Rush {
    public static int RUSH_THRESHOLD = 100;
    public static final int FOCUS_THRESHOLD = 10;
    public static MapLocation rushTarget;
    public static int TRAP_MODIFIER = 10;

    private enum Mode {
        RUSH,
        COMBAT
    }

    private static Mode mode = Mode.RUSH;

    private static RobotInfo attackTarget = null;
    private static RobotInfo previousAttackTarget = null;
    // private static int lastOpponentSeenTurn = 0;
    private static int[] opponentRatHistory = new int[3];
    private static int historyIndex = 0;
    public static MapLocation kingLocation;
    public static boolean kingFound = false;

    public static void run() throws GameActionException {
        runPre();
        switch (mode) {
            case RUSH:
                checkRush();
                runRush();
                break;
            case COMBAT:
                checkCombat();
                if (attackTarget != null && attackTarget.getType() == UnitType.RAT_KING || G.rc.getID() % 2 == 1) {
                    runCombat();
                } else {
                    runCombatThrow();
                }
                break;
        }
    }

    private static void runPre() throws GameActionException {

        for (MapInfo mapInfo : G.visibleMapInfos) {
            if (mapInfo.getCheeseAmount() > 0) {
                if (G.rc.canPickUpCheese(mapInfo.getMapLocation())) {
                    G.rc.pickUpCheese(mapInfo.getMapLocation());
                }
            }
        }

        opponentRatHistory[historyIndex] = G.opponentRobots.length;
        historyIndex = (historyIndex + 1) % 3;

        G.spawn = G.spawn.translate((G.spawn.x - G.mapCenter.x) / 4, (G.spawn.y - G.mapCenter.y) / 4);
        kingLocation = G.spawn;
        // check for a nearby king in the allyRobots list
        for (int i = G.allyRobots.size(); --i >= 0;) {
            RobotInfo robot = G.allyRobots.get(i);
            if (robot.type == UnitType.RAT_KING) {
                kingLocation = robot.getLocation();
                break;
            }
        }
        checkCombatConditions();

        for (RobotInfo robot : G.opponentRobots) {
            if (robot.getType() == UnitType.RAT_KING) {
                if (Comms.canSqueak()) {
                    Comms.squeak(Comms.constructMessage(Comms.MessageType.OPPONENT_KING_LOCATION, Comms.packLocation12(robot.getLocation())));
                }
                rushTarget = robot.getLocation();
                RUSH_THRESHOLD = Integer.MAX_VALUE;
                kingFound = true;
                break; // Assume only one opponent king
            }
        }
    }

    private static void checkRush() throws GameActionException {
        Motion.allowDigging = true;
    }

    private static void runRush() throws GameActionException {
        if (rushTarget != null && G.getChebyshevDistance(G.me, rushTarget) <= 3) {
            boolean kingVisible = false;
            for (RobotInfo robot : G.opponentRobots) {
                if (robot.getType() == UnitType.RAT_KING) {
                    kingVisible = true;
                    break;
                }
            }
            if (!kingVisible) {
                RatSoldier.run();
                return;
            }
        }

        if (rushTarget == null) {
            // Initial target is rotational symmetry
            rushTarget = getSymmetricalLocation(G.spawn, 2); // 2 for rotational
        } else if (!kingFound) {
            // Update target as symmetries are disqualified
            if (POI.knownSymmetry != -1) {
                rushTarget = getSymmetricalLocation(G.spawn, POI.knownSymmetry);
            } else if (!POI.symmetry[2]) { // Rotational disqualified
                if (POI.symmetry[0]) { // Horizontal
                    rushTarget = getSymmetricalLocation(G.spawn, 0);
                } else if (POI.symmetry[1]) { // Vertical
                    rushTarget = getSymmetricalLocation(G.spawn, 1);
                }
            }
        }

        if (rushTarget != null) {
            int distanceToTarget = G.getChebyshevDistance(G.me, rushTarget);
            if (distanceToTarget + G.rc.getRoundNum() > RUSH_THRESHOLD) {
                RatSoldier.run();
                return;
            }

            // Rush towards the target
            if (G.getChebyshevDistance(G.me, rushTarget) <= FOCUS_THRESHOLD) {
                Motion.bugnavTowards(rushTarget, Motion.defaultMicro);
            } else {
                Motion.bugnavTowards(rushTarget, Motion.lookbackMicro);
            }
            if (RatSoldier.ENABLE_INDICATORS) {
                G.setIndicatorLineClamped(G.me, rushTarget, 255, 100, 100);
            }
        } else {
            RatSoldier.run();
            return;
        }
    }

    public static MapLocation getSymmetricalLocation(MapLocation loc, int symmetry) {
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
            default: // Rotational
                return new MapLocation(
                    Math.max(1, Math.min(G.mapWidth - 2, G.mapWidth - loc.x - 1)),
                    Math.max(1, Math.min(G.mapHeight - 2, G.mapHeight - loc.y - 1))
                );
        }
    }

    private static void checkCombatConditions() throws GameActionException {
        if (G.rc.getCarrying() != null) {
            doThrowMicro();
        }
        if (G.opponentRobots.length > 0) {
            // lastOpponentSeenTurn = G.round;
            mode = Mode.COMBAT;
            // Find the closest enemy
            int minPlayerDistSq = Integer.MAX_VALUE;
            RobotInfo closestEnemy = null;
            for (int i = -1; ++i < G.opponentRobots.length;) {
                RobotInfo enemy = G.opponentRobots.get(i);
                Direction dir = G.me.directionTo(enemy.getLocation());
                if (rushTarget != null && dir != G.me.directionTo(rushTarget) && dir != G.me.directionTo(rushTarget).rotateLeft() && dir != G.me.directionTo(rushTarget).rotateRight() && G.getChebyshevDistance(G.me, enemy.getLocation()) > 1) {
                    continue;
                }
                int distSq = G.getChebyshevDistance(G.me, enemy.getLocation());
                if (enemy.getType() == UnitType.RAT_KING) {
                    distSq--;
                }
                if (distSq < minPlayerDistSq) {
                    minPlayerDistSq = distSq;
                    closestEnemy = enemy;
                } else if (distSq == minPlayerDistSq) {
                    // Tie-breaker: distance to king
                    if (closestEnemy != null && enemy.getLocation().distanceSquaredTo(kingLocation) > closestEnemy.getLocation().distanceSquaredTo(kingLocation)) {
                        closestEnemy = enemy;
                    }
                }
            }
            if (attackTarget != null) {
                previousAttackTarget = attackTarget;
            }
            attackTarget = closestEnemy;
        } else {
            mode = Mode.RUSH;
        }

        if (attackTarget == null) {
            mode = Mode.RUSH;
        }
    }

    private static void checkCombat() throws GameActionException {
        if (attackTarget == null || !G.rc.canSenseRobot(attackTarget.getID())) {
            mode = Mode.RUSH;
            attackTarget = null;
            runRush();
            return;
        }

        Motion.treatDirtAsPassable = false;
        Motion.allowDigging = true;
    }

    private static void runCombat() throws GameActionException {
        if (attackTarget == null) {
            runRush();
            return;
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
                if (G.rc.isMovementReady() && G.rc.isActionReady() && G.rc.getCarrying() == null) {
                    if (G.opponentRobots.length == 1) {
                        Motion.turn(toTarget);
                        attemptPlaceRatTrap();
                        Motion.fuzzyMove(toTarget);
                    } else {
                        Motion.fuzzyMove(toTarget);
                        Motion.turn(toTarget);
                        toTarget = G.me.directionTo(targetLoc);
                        if (G.rc.canAttack(G.me.add(toTarget))) {
                            G.rc.attack(G.me.add(toTarget));
                        }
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
                Motion.bugnavTowards(targetLoc, Motion.defaultMicro);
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
                    if (G.rc.isActionReady() && (attackTarget.getHealth() > TRAP_MODIFIER || attackTarget.getHealth() - 10 > G.rc.getHealth()) && !hasTrapBetween(G.me, targetLoc) && G.isInViewSectorOf(attackTarget)) {
                        attemptPlaceRatTrap();
                    }
                }
            } else if (G.getChebyshevDistance(G.me, targetLoc) == 2) {
                if (G.rc.isActionReady()) {
                    boolean canBeSeen = G.isInViewSectorOf(attackTarget);
                    if (attackTarget.getHealth() > TRAP_MODIFIER && !hasTrapBetween(G.me, targetLoc) && canBeSeen) {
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
                    if (attackTarget.getHealth() > TRAP_MODIFIER && G.isInViewSectorOf(attackTarget)) {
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
        if (G.rc.isActionReady() && G.getChebyshevDistance(G.me, targetLoc) < 4 && attackTarget.getType() == UnitType.RAT_KING) {
            if (G.rc.canPlaceRatTrap(G.me.add(toTarget))) {
                G.rc.placeRatTrap(G.me.add(toTarget));
            }
        }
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
        if (attackTarget == null) {
            runRush();
            return;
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

        boolean dangerFlag = false;
        for (MapLocation neg : negativeTargets) {
            if (G.me == neg) {
                dangerFlag = true;
                break;
            }
        }

        boolean strafeLocationFound = false;
        if (G.rc.isMovementReady()) {
            for (MapLocation pos : positiveTargets) {
                // Direction strafeDirection = G.me.directionTo(pos);
                if (G.getChebyshevDistance(G.me, pos) == 1 && G.rc.canMove(G.me.directionTo(pos))) {
                    strafeLocationFound = true;
                    Motion.move(G.me.directionTo(pos)); 
                    if (!G.rc.canSenseRobot(attackTarget.getID())) {
                        if (Motion.turn(G.me.directionTo(targetLoc))) {
                            if (G.rc.canCarryRat(targetLoc)) {
                                G.rc.carryRat(targetLoc);
                                doThrowMicro();
                            } else {
                                handleAttack(attackTarget);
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
                            handleAttack(attackTarget);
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
        Direction bestDir = null;
        int closestTargetDist = 6; 
        boolean opponentBonus = false;

        for (Direction dir : G.DIRECTIONS) {
            MapLocation oneStep = G.me.add(dir);

            if (!G.rc.onTheMap(oneStep) || G.getMapData(oneStep) != null && !G.getMapData(oneStep).isPassable()) {
                continue;
            }
            MapInfo mi = G.getMapData(oneStep);
            if (mi != null && (mi.isWall() || mi.isDirt())) {
                continue;
            } else if (mi == null) {
                continue;
            }

            boolean isBlocked = false;
            for (int i = -1; ++i < G.allyRobots.size();) {
                RobotInfo ri = G.allyRobots.get(i);
                if (ri.location.equals(oneStep)) {
                    isBlocked = true;
                    break;
                }
            }
            if(isBlocked) continue;

            for (int i = -1; ++i < G.opponentRobots.size();) {
                RobotInfo ri = G.opponentRobots.get(i);
                if (ri.location.equals(oneStep) && G.rc.getCarrying().getID() != ri.getID()) {
                    isBlocked = true;
                    break;
                }
            }

            if (isBlocked) continue;

            boolean allyInTheWay = false;
            for (int j = -1; ++j < G.allyRobots.size();) {
                RobotInfo ri = G.allyRobots.get(j);
                int dx = ri.location.x - G.me.x;
                int dy = ri.location.y - G.me.y;
                int dist = Math.max(Math.abs(dx), Math.abs(dy));
                if (dist > 0 && dist <= 3) {
                    if (dx * dir.dy == dy * dir.dx && Integer.signum(dx) == dir.dx && Integer.signum(dy) == dir.dy) {
                        allyInTheWay = true;
                        break;
                    }
                }
            }
            if (allyInTheWay) {
                continue;
            }

            for (int i = 2; i <= 5; i++) {
                MapLocation scanLoc = G.me.translate(dir.dx * i, dir.dy * i);
                if (!G.rc.onTheMap(scanLoc)) {
                    if (!opponentBonus) {
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                        }
                    }
                    break;
                }

                MapInfo info = G.getMapData(scanLoc);

                boolean currentHasOpponentBonus = false;
                for (int j = -1; ++j < G.opponentRobots.size();) {
                    RobotInfo robot = G.opponentRobots.get(j);
                    if (robot.getType() == UnitType.RAT_KING) {
                        if (G.getChebyshevDistance(robot.getLocation(), scanLoc) <= 1) {
                            closestTargetDist = i;
                            bestDir = dir;
                            opponentBonus = true;
                            break;
                        }
                    }
                    if (robot.location.equals(scanLoc)) {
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
                    break;
                }

                if (info != null && (info.isWall() || info.isDirt())) {
                    if (currentHasOpponentBonus == opponentBonus) {
                        if (i < closestTargetDist) {
                            closestTargetDist = i;
                            bestDir = dir;
                        }
                    }
                    break; 
                }
            }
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

    @SuppressWarnings("unused")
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
    }
}
