package Echo;

import battlecode.common.*;

// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
// NEVER FORMAT THIS FILE ITS GOING TO BE SO BAD
public class Codegen {
    public static void updateMap() throws GameActionException {
        if (G.rc.getType() == UnitType.RAT_KING && G.round > G.roundSpawned + 1) {
            MapLocation loc; MapInfo info; 
            if (G.rc.canSenseLocation(loc = G.me.translate(-5, 0))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-4, -3))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-4, -2))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-4, -1))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-4, 0))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-4, 1))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-4, 2))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-4, 3))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-3, 3))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(5, 0))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(4, -3))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(4, -2))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(4, -1))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(4, 0))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(4, 1))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(4, 2))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(4, 3))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(3, -3))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(0, 5))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-3, 4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-2, 4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-1, 4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(0, 4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(1, 4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(2, 4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(3, 4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(3, 3))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(0, -5))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-3, -4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-2, -4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-1, -4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(0, -4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(1, -4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(2, -4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(3, -4))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
            if (G.rc.canSenseLocation(loc = G.me.translate(-3, -3))) {
                G.mapData[loc.y * G.mapWidth + loc.x] = info = G.rc.senseMapInfo(loc);
                if (info.hasCheeseMine()) POI.addCheeseMine(loc, false);
                if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                POI.explored[loc.y] |= 0b1L << loc.x;
                POI.seenLocs.add(loc);
                POI.exploredArea++;
            }
        } else {
            MapLocation loc; MapInfo info;
            switch (G.visibleMapInfos.length) {
                case 22:
                    G.mapData[(loc = G.visibleMapInfos[21].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[21];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 21:
                    G.mapData[(loc = G.visibleMapInfos[20].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[20];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 20:
                    G.mapData[(loc = G.visibleMapInfos[19].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[19];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 19:
                    G.mapData[(loc = G.visibleMapInfos[18].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[18];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 18:
                    G.mapData[(loc = G.visibleMapInfos[17].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[17];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 17:
                    G.mapData[(loc = G.visibleMapInfos[16].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[16];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 16:
                    G.mapData[(loc = G.visibleMapInfos[15].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[15];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 15:
                    G.mapData[(loc = G.visibleMapInfos[14].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[14];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 14:
                    G.mapData[(loc = G.visibleMapInfos[13].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[13];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 13:
                    G.mapData[(loc = G.visibleMapInfos[12].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[12];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 12:
                    G.mapData[(loc = G.visibleMapInfos[11].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[11];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 11:
                    G.mapData[(loc = G.visibleMapInfos[10].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[10];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 10:
                    G.mapData[(loc = G.visibleMapInfos[9].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[9];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 9:
                    G.mapData[(loc = G.visibleMapInfos[8].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[8];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 8:
                    G.mapData[(loc = G.visibleMapInfos[7].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[7];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 7:
                    G.mapData[(loc = G.visibleMapInfos[6].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[6];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 6:
                    G.mapData[(loc = G.visibleMapInfos[5].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[5];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 5:
                    G.mapData[(loc = G.visibleMapInfos[4].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[4];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 4:
                    G.mapData[(loc = G.visibleMapInfos[3].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[3];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 3:
                    G.mapData[(loc = G.visibleMapInfos[2].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[2];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 2:
                    G.mapData[(loc = G.visibleMapInfos[1].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[1];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
                case 1:
                    G.mapData[(loc = G.visibleMapInfos[0].getMapLocation()).y * G.mapWidth + loc.x] = info = G.visibleMapInfos[0];
                    if (info.hasCheeseMine()) POI.addCheeseMine(loc, true);
                    if (info.isWall()) POI.walls[loc.y] |= 0b1L << loc.x;
                    POI.explored[loc.y] |= 0b1L << loc.x;
                    POI.seenLocs.add(loc);
                    POI.exploredArea++;
            }
        }
    }

    public static ZLocationSet getNewKingLocationCodegen() {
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
        if (!G.rc.onTheMap(G.me.translate(-3, -4)) || G.mapData[m + -4 * w + -3].isWall()) {locs.remove(1, 0);}
        if (!G.rc.onTheMap(G.me.translate(-2, -4)) || G.mapData[m + -4 * w + -2].isWall()) {locs.remove(1, 0);locs.remove(2, 0);}
        if (!G.rc.onTheMap(G.me.translate(-1, -4)) || G.mapData[m + -4 * w + -1].isWall()) {locs.remove(1, 0);locs.remove(2, 0);locs.remove(3, 0);}
        if (!G.rc.onTheMap(G.me.translate(0, -4)) || G.mapData[m + -4 * w].isWall()) {locs.remove(2, 0);locs.remove(3, 0);locs.remove(4, 0);}
        if (!G.rc.onTheMap(G.me.translate(1, -4)) || G.mapData[m + -4 * w + 1].isWall()) {locs.remove(3, 0);locs.remove(4, 0);locs.remove(5, 0);}
        if (!G.rc.onTheMap(G.me.translate(2, -4)) || G.mapData[m + -4 * w + 2].isWall()) {locs.remove(4, 0);locs.remove(5, 0);}
        if (!G.rc.onTheMap(G.me.translate(3, -4)) || G.mapData[m + -4 * w + 3].isWall()) {locs.remove(5, 0);}
        if (!G.rc.onTheMap(G.me.translate(-4, -3)) || G.mapData[m + -3 * w + -4].isWall()) {locs.remove(0, 1);}
        if (!G.rc.onTheMap(G.me.translate(-3, -3)) || G.mapData[m + -3 * w + -3].isWall()) {locs.remove(1, 0);locs.remove(0, 1);}
        if (!G.rc.onTheMap(G.me.translate(-2, -3)) || G.mapData[m + -3 * w + -2].isWall()) {locs.remove(1, 0);locs.remove(2, 0);locs.remove(0, 1);}
        if (!G.rc.onTheMap(G.me.translate(-1, -3)) || G.mapData[m + -3 * w + -1].isWall()) {locs.remove(1, 0);locs.remove(2, 0);locs.remove(3, 0);}
        if (!G.rc.onTheMap(G.me.translate(0, -3)) || G.mapData[m + -3 * w].isWall()) {locs.remove(2, 0);locs.remove(3, 0);locs.remove(4, 0);}
        if (!G.rc.onTheMap(G.me.translate(1, -3)) || G.mapData[m + -3 * w + 1].isWall()) {locs.remove(3, 0);locs.remove(4, 0);locs.remove(5, 0);}
        if (!G.rc.onTheMap(G.me.translate(2, -3)) || G.mapData[m + -3 * w + 2].isWall()) {locs.remove(6, 1);locs.remove(4, 0);locs.remove(5, 0);}
        if (!G.rc.onTheMap(G.me.translate(3, -3)) || G.mapData[m + -3 * w + 3].isWall()) {locs.remove(6, 1);locs.remove(5, 0);}
        if (!G.rc.onTheMap(G.me.translate(4, -3)) || G.mapData[m + -3 * w + 4].isWall()) {locs.remove(6, 1);}
        if (!G.rc.onTheMap(G.me.translate(-4, -2)) || G.mapData[m + -2 * w + -4].isWall()) {locs.remove(0, 1);locs.remove(0, 2);}
        if (!G.rc.onTheMap(G.me.translate(-3, -2)) || G.mapData[m + -2 * w + -3].isWall()) {locs.remove(1, 0);locs.remove(0, 1);locs.remove(0, 2);}
        if (!G.rc.onTheMap(G.me.translate(-2, -2)) || G.mapData[m + -2 * w + -2].isWall()) {locs.remove(1, 0);locs.remove(2, 0);locs.remove(0, 1);locs.remove(0, 2);}
        if (!G.rc.onTheMap(G.me.translate(-1, -2)) || G.mapData[m + -2 * w + -1].isWall()) {locs.remove(1, 0);locs.remove(2, 0);locs.remove(3, 0);}
        if (!G.rc.onTheMap(G.me.translate(0, -2)) || G.mapData[m + -2 * w].isWall()) {locs.remove(2, 0);locs.remove(3, 0);locs.remove(4, 0);}
        if (!G.rc.onTheMap(G.me.translate(1, -2)) || G.mapData[m + -2 * w + 1].isWall()) {locs.remove(3, 0);locs.remove(4, 0);locs.remove(5, 0);}
        if (!G.rc.onTheMap(G.me.translate(2, -2)) || G.mapData[m + -2 * w + 2].isWall()) {locs.remove(6, 1);locs.remove(6, 2);locs.remove(4, 0);locs.remove(5, 0);} 
        if (!G.rc.onTheMap(G.me.translate(3, -2)) || G.mapData[m + -2 * w + 3].isWall()) {locs.remove(6, 1);locs.remove(6, 2);locs.remove(5, 0);}
        if (!G.rc.onTheMap(G.me.translate(4, -2)) || G.mapData[m + -2 * w + 4].isWall()) {locs.remove(6, 1);locs.remove(6, 2);}
        if (!G.rc.onTheMap(G.me.translate(-4, -1)) || G.mapData[m + -1 * w + -4].isWall()) {locs.remove(0, 1);locs.remove(0, 2);locs.remove(0, 3);}
        if (!G.rc.onTheMap(G.me.translate(-3, -1)) || G.mapData[m + -1 * w + -3].isWall()) {locs.remove(0, 1);locs.remove(0, 2);locs.remove(0, 3);}
        if (!G.rc.onTheMap(G.me.translate(-2, -1)) || G.mapData[m + -1 * w + -2].isWall()) {locs.remove(0, 1);locs.remove(0, 2);locs.remove(0, 3);}
        if (!G.rc.onTheMap(G.me.translate(2, -1)) || G.mapData[m + -1 * w + 2].isWall()) {locs.remove(6, 1);locs.remove(6, 2);locs.remove(6, 3);}
        if (!G.rc.onTheMap(G.me.translate(3, -1)) || G.mapData[m + -1 * w + 3].isWall()) {locs.remove(6, 1);locs.remove(6, 2);locs.remove(6, 3);}
        if (!G.rc.onTheMap(G.me.translate(4, -1)) || G.mapData[m + -1 * w + 4].isWall()) {locs.remove(6, 1);locs.remove(6, 2);locs.remove(6, 3);}
        if (!G.rc.onTheMap(G.me.translate(-4, 0)) || G.mapData[m + -4].isWall()) {locs.remove(0, 2);locs.remove(0, 3);locs.remove(0, 4);}
        if (!G.rc.onTheMap(G.me.translate(-3, 0)) || G.mapData[m + -3].isWall()) {locs.remove(0, 2);locs.remove(0, 3);locs.remove(0, 4);}
        if (!G.rc.onTheMap(G.me.translate(-2, 0)) || G.mapData[m + -2].isWall()) {locs.remove(0, 2);locs.remove(0, 3);locs.remove(0, 4);}
        if (!G.rc.onTheMap(G.me.translate(2, 0)) || G.mapData[m + 2].isWall()) {locs.remove(6, 2);locs.remove(6, 3);locs.remove(6, 4);}
        if (!G.rc.onTheMap(G.me.translate(3, 0)) || G.mapData[m + 3].isWall()) {locs.remove(6, 2);locs.remove(6, 3);locs.remove(6, 4);}
        if (!G.rc.onTheMap(G.me.translate(4, 0)) || G.mapData[m + 4].isWall()) {locs.remove(6, 2);locs.remove(6, 3);locs.remove(6, 4);}
        if (!G.rc.onTheMap(G.me.translate(-4, 1)) || G.mapData[m + 1 * w + -4].isWall()) {locs.remove(0, 3);locs.remove(0, 4);locs.remove(0, 5);}
        if (!G.rc.onTheMap(G.me.translate(-3, 1)) || G.mapData[m + 1 * w + -3].isWall()) {locs.remove(0, 3);locs.remove(0, 4);locs.remove(0, 5);}
        if (!G.rc.onTheMap(G.me.translate(-2, 1)) || G.mapData[m + 1 * w + -2].isWall()) {locs.remove(0, 3);locs.remove(0, 4);locs.remove(0, 5);}
        if (!G.rc.onTheMap(G.me.translate(2, 1)) || G.mapData[m + 1 * w + 2].isWall()) {locs.remove(6, 3);locs.remove(6, 4);locs.remove(6, 5);}
        if (!G.rc.onTheMap(G.me.translate(3, 1)) || G.mapData[m + 1 * w + 3].isWall()) {locs.remove(6, 3);locs.remove(6, 4);locs.remove(6, 5);}
        if (!G.rc.onTheMap(G.me.translate(4, 1)) || G.mapData[m + 1 * w + 4].isWall()) {locs.remove(6, 3);locs.remove(6, 4);locs.remove(6, 5);}
        if (!G.rc.onTheMap(G.me.translate(-4, 2)) || G.mapData[m + 2 * w + -4].isWall()) {locs.remove(0, 4);locs.remove(0, 5);}
        if (!G.rc.onTheMap(G.me.translate(-3, 2)) || G.mapData[m + 2 * w + -3].isWall()) {locs.remove(1, 6);locs.remove(0, 4);locs.remove(0, 5);}
        if (!G.rc.onTheMap(G.me.translate(-2, 2)) || G.mapData[m + 2 * w + -2].isWall()) {locs.remove(1, 6);locs.remove(2, 6);locs.remove(0, 4);locs.remove(0, 5);} 
        if (!G.rc.onTheMap(G.me.translate(-1, 2)) || G.mapData[m + 2 * w + -1].isWall()) {locs.remove(1, 6);locs.remove(2, 6);locs.remove(3, 6);}
        if (!G.rc.onTheMap(G.me.translate(0, 2)) || G.mapData[m + 2 * w].isWall()) {locs.remove(2, 6);locs.remove(3, 6);locs.remove(4, 6);}
        if (!G.rc.onTheMap(G.me.translate(1, 2)) || G.mapData[m + 2 * w + 1].isWall()) {locs.remove(3, 6);locs.remove(4, 6);locs.remove(5, 6);}
        if (!G.rc.onTheMap(G.me.translate(2, 2)) || G.mapData[m + 2 * w + 2].isWall()) {locs.remove(4, 6);locs.remove(5, 6);locs.remove(6, 4);locs.remove(6, 5);}   
        if (!G.rc.onTheMap(G.me.translate(3, 2)) || G.mapData[m + 2 * w + 3].isWall()) {locs.remove(5, 6);locs.remove(6, 4);locs.remove(6, 5);}
        if (!G.rc.onTheMap(G.me.translate(4, 2)) || G.mapData[m + 2 * w + 4].isWall()) {locs.remove(6, 4);locs.remove(6, 5);}
        if (!G.rc.onTheMap(G.me.translate(-4, 3)) || G.mapData[m + 3 * w + -4].isWall()) {locs.remove(0, 5);}
        if (!G.rc.onTheMap(G.me.translate(-3, 3)) || G.mapData[m + 3 * w + -3].isWall()) {locs.remove(1, 6);locs.remove(0, 5);}
        if (!G.rc.onTheMap(G.me.translate(-2, 3)) || G.mapData[m + 3 * w + -2].isWall()) {locs.remove(1, 6);locs.remove(2, 6);locs.remove(0, 5);}
        if (!G.rc.onTheMap(G.me.translate(-1, 3)) || G.mapData[m + 3 * w + -1].isWall()) {locs.remove(1, 6);locs.remove(2, 6);locs.remove(3, 6);}
        if (!G.rc.onTheMap(G.me.translate(0, 3)) || G.mapData[m + 3 * w].isWall()) {locs.remove(2, 6);locs.remove(3, 6);locs.remove(4, 6);}
        if (!G.rc.onTheMap(G.me.translate(1, 3)) || G.mapData[m + 3 * w + 1].isWall()) {locs.remove(3, 6);locs.remove(4, 6);locs.remove(5, 6);}
        if (!G.rc.onTheMap(G.me.translate(2, 3)) || G.mapData[m + 3 * w + 2].isWall()) {locs.remove(4, 6);locs.remove(5, 6);locs.remove(6, 5);}
        if (!G.rc.onTheMap(G.me.translate(3, 3)) || G.mapData[m + 3 * w + 3].isWall()) {locs.remove(5, 6);locs.remove(6, 5);}
        if (!G.rc.onTheMap(G.me.translate(4, 3)) || G.mapData[m + 3 * w + 4].isWall()) {locs.remove(6, 5);}
        if (!G.rc.onTheMap(G.me.translate(-3, 4)) || G.mapData[m + 4 * w + -3].isWall()) {locs.remove(1, 6);}
        if (!G.rc.onTheMap(G.me.translate(-2, 4)) || G.mapData[m + 4 * w + -2].isWall()) {locs.remove(1, 6);locs.remove(2, 6);}
        if (!G.rc.onTheMap(G.me.translate(-1, 4)) || G.mapData[m + 4 * w + -1].isWall()) {locs.remove(1, 6);locs.remove(2, 6);locs.remove(3, 6);}
        if (!G.rc.onTheMap(G.me.translate(0, 4)) || G.mapData[m + 4 * w].isWall()) {locs.remove(2, 6);locs.remove(3, 6);locs.remove(4, 6);}
        if (!G.rc.onTheMap(G.me.translate(1, 4)) || G.mapData[m + 4 * w + 1].isWall()) {locs.remove(3, 6);locs.remove(4, 6);locs.remove(5, 6);}
        if (!G.rc.onTheMap(G.me.translate(2, 4)) || G.mapData[m + 4 * w + 2].isWall()) {locs.remove(4, 6);locs.remove(5, 6);}
        if (!G.rc.onTheMap(G.me.translate(3, 4)) || G.mapData[m + 4 * w + 3].isWall()) {locs.remove(5, 6);}
        return locs;
    }

    public static ZLocationSet getNewKingNucleusLocationCodegen() {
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
        if (!G.rc.onTheMap(G.me.translate(-2, -2)) || (G.mapData[(i = m + -2 * w + -2)] != null && G.mapData[i].isWall())) {locs.remove(0, 0);}
        if (!G.rc.onTheMap(G.me.translate(-1, -2)) || (G.mapData[(i = m + -2 * w + -1)] != null && G.mapData[i].isWall())) {locs.remove(0, 0);locs.remove(1, 0);}
        if (!G.rc.onTheMap(G.me.translate(0, -2)) || (G.mapData[(i = m + -2 * w)] != null && G.mapData[i].isWall())) {locs.remove(0, 0);locs.remove(1, 0);locs.remove(2, 0);}
        if (!G.rc.onTheMap(G.me.translate(1, -2)) || (G.mapData[(i = m + -2 * w + 1)] != null && G.mapData[i].isWall())) {locs.remove(1, 0);locs.remove(2, 0);}
        if (!G.rc.onTheMap(G.me.translate(2, -2)) || (G.mapData[(i = m + -2 * w + 2)] != null && G.mapData[i].isWall())) {locs.remove(2, 0);}
        if (!G.rc.onTheMap(G.me.translate(-2, -1)) || (G.mapData[(i = m + -1 * w + -2)] != null && G.mapData[i].isWall())) {locs.remove(0, 0);locs.remove(0, 1);}
        if (!G.rc.onTheMap(G.me.translate(-1, -1)) || (G.mapData[(i = m + -1 * w + -1)] != null && G.mapData[i].isWall())) {locs.remove(0, 0);locs.remove(0, 1);locs.remove(1, 0);locs.remove(1, 1);}
        if (!G.rc.onTheMap(G.me.translate(0, -1)) || (G.mapData[(i = m + -1 * w)] != null && G.mapData[i].isWall())) {locs.remove(0, 0);locs.remove(0, 1);locs.remove(1, 0);locs.remove(1, 1);locs.remove(2, 0);locs.remove(2, 1);}
        if (!G.rc.onTheMap(G.me.translate(1, -1)) || (G.mapData[(i = m + -1 * w + 1)] != null && G.mapData[i].isWall())) {locs.remove(1, 0);locs.remove(1, 1);locs.remove(2, 0);locs.remove(2, 1);}
        if (!G.rc.onTheMap(G.me.translate(2, -1)) || (G.mapData[(i = m + -1 * w + 2)] != null && G.mapData[i].isWall())) {locs.remove(2, 0);locs.remove(2, 1);}
        if (!G.rc.onTheMap(G.me.translate(-2, 0)) || (G.mapData[(i = m + -2)] != null && G.mapData[i].isWall())) {locs.remove(0, 0);locs.remove(0, 1);locs.remove(0, 2);}
        if (!G.rc.onTheMap(G.me.translate(-1, 0)) || (G.mapData[(i = m + -1)] != null && G.mapData[i].isWall())) {locs.remove(0, 0);locs.remove(0, 1);locs.remove(0, 2);locs.remove(1, 0);locs.remove(1, 1);locs.remove(1, 2);}
        if (!G.rc.onTheMap(G.me.translate(0, 0)) || (G.mapData[(i = m)] != null && G.mapData[i].isWall())) {locs.remove(0, 0);locs.remove(0, 1);locs.remove(0, 2);locs.remove(1, 0);locs.remove(1, 1);locs.remove(1, 2);locs.remove(2, 0);locs.remove(2, 1);locs.remove(2, 2);}
        if (!G.rc.onTheMap(G.me.translate(1, 0)) || (G.mapData[(i = m + 1)] != null && G.mapData[i].isWall())) {locs.remove(1, 0);locs.remove(1, 1);locs.remove(1, 2);locs.remove(2, 0);locs.remove(2, 1);locs.remove(2, 2);}
        if (!G.rc.onTheMap(G.me.translate(2, 0)) || (G.mapData[(i = m + 2)] != null && G.mapData[i].isWall())) {locs.remove(2, 0);locs.remove(2, 1);locs.remove(2, 2);}
        if (!G.rc.onTheMap(G.me.translate(-2, 1)) || (G.mapData[(i = m + 1 * w + -2)] != null && G.mapData[i].isWall())) {locs.remove(0, 1);locs.remove(0, 2);}     
        if (!G.rc.onTheMap(G.me.translate(-1, 1)) || (G.mapData[(i = m + 1 * w + -1)] != null && G.mapData[i].isWall())) {locs.remove(0, 1);locs.remove(0, 2);locs.remove(1, 1);locs.remove(1, 2);}
        if (!G.rc.onTheMap(G.me.translate(0, 1)) || (G.mapData[(i = m + 1 * w)] != null && G.mapData[i].isWall())) {locs.remove(0, 1);locs.remove(0, 2);locs.remove(1, 1);locs.remove(1, 2);locs.remove(2, 1);locs.remove(2, 2);}
        if (!G.rc.onTheMap(G.me.translate(1, 1)) || (G.mapData[(i = m + 1 * w + 1)] != null && G.mapData[i].isWall())) {locs.remove(1, 1);locs.remove(1, 2);locs.remove(2, 1);locs.remove(2, 2);}
        if (!G.rc.onTheMap(G.me.translate(2, 1)) || (G.mapData[(i = m + 1 * w + 2)] != null && G.mapData[i].isWall())) {locs.remove(2, 1);locs.remove(2, 2);}       
        if (!G.rc.onTheMap(G.me.translate(-2, 2)) || (G.mapData[(i = m + 2 * w + -2)] != null && G.mapData[i].isWall())) {locs.remove(0, 2);}
        if (!G.rc.onTheMap(G.me.translate(-1, 2)) || (G.mapData[(i = m + 2 * w + -1)] != null && G.mapData[i].isWall())) {locs.remove(0, 2);locs.remove(1, 2);}     
        if (!G.rc.onTheMap(G.me.translate(0, 2)) || (G.mapData[(i = m + 2 * w)] != null && G.mapData[i].isWall())) {locs.remove(0, 2);locs.remove(1, 2);locs.remove(2, 2);}
        if (!G.rc.onTheMap(G.me.translate(1, 2)) || (G.mapData[(i = m + 2 * w + 1)] != null && G.mapData[i].isWall())) {locs.remove(1, 2);locs.remove(2, 2);}       
        if (!G.rc.onTheMap(G.me.translate(2, 2)) || (G.mapData[(i = m + 2 * w + 2)] != null && G.mapData[i].isWall())) {locs.remove(2, 2);}
        return locs;
    }
}