package Vesta_v0_3;

import battlecode.common.*;

public class RatKing extends $Motion {
    private static boolean isFleeing = false;
    private static MapLocation originalLocation = null;
    private static int turnsWithoutCat = 0;
    private static Direction lastCatDirection = null;
    private static int lastCatSightingTurn = 0;
    private static int initialTrapsBuilt = 0;

    public static void run(RobotController rc) throws Exception {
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

        int encodedLocation = intFromMapLocation(me, 4);
        rc.writeSharedArray(0, encodedLocation);

        java.util.List<RobotInfo> enemyRatsList = new java.util.ArrayList<>();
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

            // Move away from the cat
            bugnavAway(catLocation);
            Direction spawnDir = dirToCat;
            MapLocation spawnLoc = me.add(spawnDir).add(spawnDir);
            spawnDir = spawnDir.rotateRight();
            rc.setIndicatorDot(spawnLoc, 255, 0, 0);
            if (rc.canPlaceCatTrap(spawnLoc)) {
                rc.placeCatTrap(spawnLoc);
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
            if (rc.canPlaceDirt(spawnLoc)) {
                rc.placeDirt(spawnLoc);
            }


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

            if (targetRat != null) {
                MapLocation enemyRatLocation = targetRat.getLocation();

                bugnavAway(enemyRatLocation);

                if (rc.isActionReady()) {
                    boolean actionTaken = false;
                    if (getNumSoldiers() < enemyRatsList.size() / 2) {
                        for (Direction dir : DIRECTIONS) {
                            MapLocation spawnLoc = me.add(dir).add(dir);
                            if (rc.canBuildRat(spawnLoc)) {
                                rc.buildRat(spawnLoc);
                                actionTaken = true;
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
                if (originalLocation != null) {
                    if (me.distanceSquaredTo(originalLocation) > 2) {
                        bugnavTowards(originalLocation);
                    } else {
                        originalLocation = null; // We are back.
                    }
                } else {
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
                    } else {
                        // Normal operation: spawn rats
                        lastCatDirection = null; // Forget old cat direction
                        if (getNumSoldiers() < 4) {
                            for (Direction dir : DIRECTIONS) {
                                MapLocation spawnLoc = me.add(dir).add(dir);
                                if (rc.canBuildRat(spawnLoc)) {
                                    rc.buildRat(spawnLoc);
                                    break;
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
