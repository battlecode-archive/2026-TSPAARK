package Alfa;

import battlecode.common.*;

import java.util.ArrayList;

public class RatKing extends $Motion {
    private static boolean isFleeing = false;
    private static MapLocation originalLocation = null;
    private static int turnsWithoutCat = 0;
    private static Direction lastCatDirection = null;
    private static int lastCatSightingTurn = 0;
    private static int initialTrapsBuilt = 0;
    private static int initDistressTurn = 0;
    private static int nextMineToWriteIndex = 0;
    private static Direction spawnDirection = Direction.NORTH;

    public static void run(RobotController rc) throws Exception {
        updateGlobals();

        if (opponentRobots.length > 0) {
            initDistressTurn = round;
            rc.writeSharedArray(2, 1);
        }

        if (opponentRobots.length == 0 && round - initDistressTurn >= 3) {
            rc.writeSharedArray(2, 0);
        }

        if (initialTrapsBuilt < 8 && rc.getRoundNum() < 50 && rc.getRoundNum() % 2 == 1 && rc.getRoundNum() > 5) {
            if (rc.isActionReady()) {
                for (Direction dir : DIRECTIONS) {
                    MapLocation trapLoc = me.add(dir).add(dir);
                    if (rc.canPlaceCatTrap(trapLoc)) {
                        rc.placeCatTrap(trapLoc);
                        initialTrapsBuilt++;
                        break;
                    }
                }
            }
        }

        int encodedLocation = intFromMapLocation(me, 3);
        rc.writeSharedArray(0, encodedLocation);

        Message[] squeaks = rc.readSqueaks(-1);
        for (Message squeak : squeaks) {
            int message = squeak.getBytes();
            int squeakType = message & 0b111;
            if (squeakType == 1) { // Cheese mine squeak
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

        if (!cheeseMines.isEmpty()) {
            if (nextMineToWriteIndex >= cheeseMines.size()) {
                nextMineToWriteIndex = 0; // Wrap around
            }
            MapLocation mineLocation = cheeseMines.get(nextMineToWriteIndex);
            int encodedMineLocation = intFromMapLocation(mineLocation, 2);
            rc.writeSharedArray(1, encodedMineLocation + 1); // Add 1 to avoid 0
            nextMineToWriteIndex++;
        }



        ArrayList<RobotInfo> enemyRatsList = new ArrayList<>();
        for (RobotInfo robot : opponentRobots) {
            if (robot.getType() == UnitType.BABY_RAT && robot.getHealth() > 0) {
                enemyRatsList.add(robot);
            }
        }

        if (cats.length > 0) {
            // Cat is visible
            turnsWithoutCat = 0;
            lastCatSightingTurn = rc.getRoundNum();
            lastCatDirection = me.directionTo(cats[0].getLocation());

            if (!isFleeing) {
                isFleeing = true;
                if (originalLocation == null) {
                    originalLocation = me;
                }
            }

            MapLocation catLocation = cats[0].getLocation();
            // Spawn one rat towards the cat, 2 squares away
            Direction dirToCat = me.directionTo(catLocation);
            Direction dirAway = catLocation.directionTo(me);

            // Move away from the cat
            if (rc.canMove(dirAway)) {
                rc.move(dirAway);
            } else {
            bugnavAway(catLocation);
            }
            Direction spawnDir = dirToCat;
            MapLocation spawnLoc = me.add(spawnDir).add(spawnDir);
            spawnDir = spawnDir.rotateRight();
            rc.setIndicatorDot(spawnLoc, 255, 0, 0);
            if (rc.canPlaceCatTrap(spawnLoc)) {
                rc.placeCatTrap(spawnLoc);
            } else if (rc.canPlaceDirt(spawnLoc) && rc.senseMapInfo(spawnLoc).isPassable()) {
                rc.placeDirt(spawnLoc);
            } else if (getChebyshevDistance(spawnLoc.add(Direction.NORTH), me) == 2 && rc.canPlaceDirt(spawnLoc.add(Direction.NORTH)) && rc.senseMapInfo(spawnLoc.add(Direction.NORTH)).isPassable()) {
                rc.placeDirt(spawnLoc.add(Direction.NORTH));
            } else if (getChebyshevDistance(spawnLoc.add(Direction.NORTH), me) == 2 && rc.canPlaceDirt(spawnLoc.add(Direction.SOUTH)) && rc.senseMapInfo(spawnLoc.add(Direction.SOUTH)).isPassable()) {
                rc.placeDirt(spawnLoc.add(Direction.SOUTH));
            } else if (getChebyshevDistance(spawnLoc.add(Direction.NORTH), me) == 2 && rc.canPlaceDirt(spawnLoc.add(Direction.EAST)) && rc.senseMapInfo(spawnLoc.add(Direction.EAST)).isPassable()) {
                rc.placeDirt(spawnLoc.add(Direction.EAST));
            } else if (getChebyshevDistance(spawnLoc.add(Direction.NORTH), me) == 2 && rc.canPlaceDirt(spawnLoc.add(Direction.WEST)) && rc.senseMapInfo(spawnLoc.add(Direction.WEST)).isPassable()) {
                rc.placeDirt(spawnLoc.add(Direction.WEST));
            } else {
                spawnLoc = me.add(spawnDir).add(spawnDir);
                rc.setIndicatorDot(spawnLoc, 255, 0, 0);
                if (rc.canPlaceCatTrap(spawnLoc)) {
                    rc.placeCatTrap(spawnLoc);
                } else {
                    spawnDir = spawnDir.rotateLeft().rotateLeft();
                    spawnLoc = me.add(spawnDir).add(spawnDir);
                    if (rc.canPlaceCatTrap(spawnLoc)) {
                        rc.placeCatTrap(spawnLoc);
                    }
                }
            }
//            if (rc.canPlaceDirt(spawnLoc)) {
//                rc.placeDirt(spawnLoc);
//            }


        } else if (!enemyRatsList.isEmpty()) {
            RobotInfo targetRat = null;
            int closestDistSq = Integer.MAX_VALUE;
            for (RobotInfo r : enemyRatsList) {
                int distSq = me.distanceSquaredTo(r.getLocation());
                if (distSq < closestDistSq) {
                    closestDistSq = distSq;
                    targetRat = r;
                }
            }

            // Late game spawning: use 16-tile search logic
            ArrayList<MapLocation> spawnRing = new ArrayList<>();
            for (int x = -2; x <= 2; x++) {
                for (int y = -2; y <= 2; y++) {
                    if (Math.max(Math.abs(x), Math.abs(y)) == 2) {
                        spawnRing.add(new MapLocation(me.x + x, me.y + y));
                    }
                }
            }

            MapLocation bestLoc = null;
            int bestDist = 9999;
            Direction dirToCenter = me.directionTo(mapCenter);

            for (MapLocation loc : spawnRing) {
                if (rc.canBuildRat(loc)) {
                    Direction dirToLoc = me.directionTo(loc);
                    int dist = Math.abs(dirToLoc.ordinal() - dirToCenter.ordinal());
                    dist = Math.min(dist, 8 - dist); // angular distance
                    if (dist < bestDist) {
                        bestDist = dist;
                        bestLoc = loc;
                    }
                }
            }

            if (bestLoc != null) {
                rc.buildRat(bestLoc);
            }

            if (targetRat != null) {
                MapLocation enemyRatLocation = targetRat.getLocation();

                bugnavAway(enemyRatLocation);

                if (rc.isActionReady()) {
                    // boolean actionTaken = false;
                    if (getNumSoldiers() < enemyRatsList.size() / 2) {
                        for (Direction dir : DIRECTIONS) {
                            MapLocation spawnLoc = me.add(dir).add(dir);
                            if (rc.canBuildRat(spawnLoc)) {
                                rc.buildRat(spawnLoc);
                                // actionTaken = true;
                                break;
                            }
                        }
                    }

                    for (Direction dir : DIRECTIONS) {
                        MapLocation trapLoc = enemyRatLocation.add(dir);
                        if (rc.canPlaceRatTrap(trapLoc)) {
                            rc.placeRatTrap(trapLoc);
                            break;
                        }
                    }
                }
            }
        } else {
            // No cat is visible
            if (isFleeing) {
                turnsWithoutCat++;
                if (turnsWithoutCat >= 3) {
                    isFleeing = false;
                }
            }
            if (!isFleeing) {
                // Not fleeing anymore, or never was.
                // At home base
                if (lastCatDirection != null && rc.getRoundNum() - lastCatSightingTurn <= 50) {
                    // Build a dirt wall
                    Direction wallDir = lastCatDirection.rotateLeft().rotateLeft(); // Perpendicular
                    MapLocation centerWall = me.add(lastCatDirection).add(lastCatDirection); // 2 units away

                    MapLocation[] wallLocs = {
                            centerWall.add(wallDir.opposite()),
                            centerWall,
                            centerWall.add(wallDir)
                    };

                    for (MapLocation loc : wallLocs) {
                        if (rc.canPlaceDirt(loc)) {
                            rc.placeDirt(loc);
                            break;
                        }
                    }
                }
                if (rc.isMovementReady()) {
                    if (round > 200 && getChebyshevDistance(me, mapCenter) >= (mapHeight + mapWidth) / 8) {
                        bugnavTowards(mapCenter);
                    }
                }
            }
        }

        // Normal operation: spawn rats
        int targetSoldierCount;
        if (rc.getRawCheese() >= 400) {
            targetSoldierCount = 20;
        } else {
            targetSoldierCount = 8;
        }

        if (getNumSoldiers(true) < targetSoldierCount || opponentRobots.length >= 2) {
            if (rc.isActionReady()) {
                if (rc.getRoundNum() <= 20) {
                    // Early game spawning: use rotating spawnDirection
                    MapLocation spawnLoc = me.add(spawnDirection).add(spawnDirection); // 2 units away from King
                    if (rc.canBuildRat(spawnLoc)) {
                        rc.buildRat(spawnLoc);
                        spawnDirection = spawnDirection.rotateRight().rotateRight().rotateRight(); // Rotate 3 times to the right
                    }
                } else {
                    // Late game spawning: use 16-tile search logic
                    ArrayList<MapLocation> spawnRing = new ArrayList<>();
                    for (int x = -2; x <= 2; x++) {
                        for (int y = -2; y <= 2; y++) {
                            if (Math.max(Math.abs(x), Math.abs(y)) == 2) {
                                spawnRing.add(new MapLocation(me.x + x, me.y + y));
                            }
                        }
                    }

                    MapLocation bestLoc = null;
                    int bestDist = 9999;
                    Direction dirToCenter = me.directionTo(mapCenter);

                    for (MapLocation loc : spawnRing) {
                        if (rc.canBuildRat(loc)) {
                            Direction dirToLoc = me.directionTo(loc);
                            int dist = Math.abs(dirToLoc.ordinal() - dirToCenter.ordinal());
                            dist = Math.min(dist, 8 - dist); // angular distance
                            if (dist < bestDist) {
                                bestDist = dist;
                                bestLoc = loc;
                            }
                        }
                    }

                    if (bestLoc != null) {
                        rc.buildRat(bestLoc);
                    }
                }
            }
        }

        for (MapLocation mine : cheeseMines) {
            // Center dot (greenest)
            rc.setIndicatorDot(mine, 0, 255, 0);

            // Surrounding dots (paler green)
            for (Direction dir : DIRECTIONS) { // DIRECTIONS is the 8 cardinal/intercardinal directions
                rc.setIndicatorDot(mine.add(dir), 152, 251, 152);
            }
        }
    }
}
