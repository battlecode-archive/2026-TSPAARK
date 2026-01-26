package TSPAARK_QUALS;

import battlecode.common.*;

public class Comms {
    public static final boolean ENABLE_INDICATORS = true;
    public static final boolean ENABLE_SQUEAK_SOURCE_INDICATORS = false;

    public static class MessageType {
        /** Used in cat baiting and communication of cats */
        public static final int CAT = 0;
        /** Transfer POIs for mines */
        public static final int MINE = 1;
        /** Warn of opponent bots */
        public static final int OPPONENT = 2;
        /** Rats that mark themselves as the center of a new king spam this every round */
        public static final int KING_NUCLEUS = 3;
        /** For rat soldiers to communicate large cheese finds to the king */
        public static final int DUAL_MINE_LOCATION = 4;
        /** For rat soldiers to communicate their location and the unit carrying them if being carried */
        public static final int CARRIED = 5;
        /** For units to broadcast the location of the opponent king */
        public static final int OPPONENT_KING_LOCATION = 6;
        /** For units to broadcast the location of the opponent they are fighting */
        public static final int IN_COMBAT_TARGET = 7;
    }

    public static class ArrayLocation {
        /**
         * King locations.<br>
         * - 1 bit flag, 8 bit location
         */
        public static final int KING_LOCATION_START = 0;
        /**
         * Number of king locations and mine broadcasts
         */
        public static final int KING_LOCATION_LENGTH = 5;
        /**
         * Rotating mine broadcasts.<br>
         * - stride of 2: 1 bit flag, 6 bit location x / 6 bit location y
         */
        public static final int KING_MINE_BROADCAST_START = 5;
        /**
         * Target location to create new king near.<br>
         * - stride of 2: 1 bit presence flag, 6 bit location x / 6 bit location y
         */
        public static final int NEW_KING_LOCATION = 15;
        /**
         * Flag to indicate if spawning a second king was triggered (set and never resets)
         */
        public static final int NEW_KING_SPAWN_IN_PROGRESS = 17;
        /**
         * Target soldier count broadcast by the king.
         */
        public static final int TARGET_SOLDIER_COUNT = 18;
        /**
         * Symmetry flag. Kings write and sync their symmetry with this<br>
         * - 2 bits known symmetry (0 being unknown, 1-3 being symmetry types), 3 bits possible symmetry
         */
        public static final int SYMMETRY_FLAG = 19;
    }

    // global array helpers

    public final static MapLocation[] kings = new MapLocation[ArrayLocation.KING_LOCATION_LENGTH];
    public static int kingCount = 0;
    public static Message[] squeaks;
    public final static ZLocationSet nearbyKingNuclei = new ZLocationSet();
    public static MapLocation inCombatTarget = null;

    public static void updateTurn() throws GameActionException {
        inCombatTarget = null;
        squeakCount = 0;
        final boolean isBabyRat = G.rc.getType() == UnitType.BABY_RAT;

        // read king locations every 3 rounds
        if (G.round % 3 == 1) {
            kingCount = 0;
            for (int i = ArrayLocation.KING_LOCATION_LENGTH; --i >= 0;) {
                int locInt = G.rc.readSharedArray(i + ArrayLocation.KING_LOCATION_START);
                if (locInt > 0) {
                    kings[i] = unpackLocation8(locInt);
                    kingCount++;
                } else {
                    kings[i] = null;
                }
            }
        }

        // update cheese mines from global array only if baby rat
        if (isBabyRat) {
            // cheese mines get rotated through array each turn
            for (int i = ArrayLocation.KING_LOCATION_LENGTH; --i >= 0;) {
                int rIndex = ArrayLocation.KING_MINE_BROADCAST_START + i * 2;
                int mineX = G.rc.readSharedArray(rIndex);
                if (mineX > 0) { // 0 is no position
                    int mineY = G.rc.readSharedArray(rIndex + 1);
                    POI.addCheeseMine(new MapLocation(mineX & 0b111111, mineY), false);
                    // Do NOT add to G.newCheeseMineQueue as it came from the king
                }
            }
        }

        // sync symmetry from array
        int currentSymmetrySync = G.rc.readSharedArray(ArrayLocation.SYMMETRY_FLAG);
        if (currentSymmetrySync > 0 && POI.knownSymmetry == -1) {
            // if it's 0 it's probably uninitialized
            int knownSymmetry = (currentSymmetrySync >> 3) - 1;
            if (knownSymmetry > 0) {
                POI.onKnownSymmetry(knownSymmetry);
                G.indicatorString.append("!ARR_SYM! ");
            } else {
                if (POI.symmetry[0] != (POI.symmetry[0] = (currentSymmetrySync & 0b100) > 0))
                    POI.predictedCheeseMines[0].clear();
                if (POI.symmetry[1] != (POI.symmetry[1] = (currentSymmetrySync & 0b010) > 0))
                    POI.predictedCheeseMines[1].clear();
                if (POI.symmetry[2] != (POI.symmetry[2] = (currentSymmetrySync & 0b001) > 0))
                    POI.predictedCheeseMines[2].clear();
            }
        }

        nearbyKingNuclei.clear();
        squeaks = G.rc.readSqueaks(-1);
        int roundCutoff = G.round - 1;
        for (Message squeak : squeaks) {
            if (squeak.getRound() >= roundCutoff) {
                int message = squeak.getBytes();
                switch (extractMessageType(message)) {
                    case MessageType.OPPONENT_KING_LOCATION -> {
                        MapLocation opponentKingLoc = unpackLocation12(extractMessageData(message));
                        RatSoldier_Rush.rushTarget = opponentKingLoc;
                        RatSoldier_Rush.RUSH_THRESHOLD = Integer.MAX_VALUE;
                        RatSoldier_Rush.kingFound = true;
                    }
                    case MessageType.CAT -> {
                        // idk
                    }
                    case MessageType.MINE -> {
                        int data = extractMessageData(message);
                        MapLocation loc = unpackLocation12(data);
                        POI.addCheeseMine(loc, isBabyRat);
                        // encoded symmetry data in all infos
                        readSymmetryInfo(data);
                    }
                    case MessageType.OPPONENT -> {
                        // TODO: opponent grid
                    }
                    case MessageType.KING_NUCLEUS -> {
                        nearbyKingNuclei.add(squeak.getSource());
                    }
                    case MessageType.DUAL_MINE_LOCATION -> {
                        if (!isBabyRat) {
                            if (G.rc.readSharedArray(ArrayLocation.NEW_KING_SPAWN_IN_PROGRESS) == 0) {
                                G.rc.writeSharedArray(ArrayLocation.NEW_KING_SPAWN_IN_PROGRESS, 1);
                                MapLocation loc = unpackLocation12(extractMessageData(message));
                                G.rc.writeSharedArray(ArrayLocation.NEW_KING_LOCATION, loc.x);
                                G.rc.writeSharedArray(ArrayLocation.NEW_KING_LOCATION + 1, loc.y);
                            }
                        }
                    }
                    case MessageType.CARRIED -> {
                        if (G.opponentRobotLocationString.indexOf(squeak.getSource().toString()) == -1) {
                            int data = extractMessageData(message);
                            G.opponentRobotLocationString.append(squeak.getSource().toString());
                            Direction direction = G.DIRECTIONS[data & 0b1111];
                            int health = (data >>> 4) & 0b1111111;
                            int cheeseAmount = (data >>> 11) & 0b11111111;
                            boolean addOpponent = true;
                            for (RobotInfo opponentRobot : G.opponentRobots) {
                                if (opponentRobot.getHealth() == health && opponentRobot.getRawCheeseAmount() == cheeseAmount) {
                                    addOpponent = false;
                                    break;
                                }
                            }
                            if (addOpponent && (!G.rc.canSenseLocation(squeak.getSource()) || G.rc.senseRobotAtLocation(squeak.getSource()) != null && G.rc.senseRobotAtLocation(squeak.getSource()).getTeam() == G.opponentTeam)) {
                                RobotInfo generatedOpponent = new RobotInfo(0, G.opponentTeam, UnitType.BABY_RAT, health, squeak.getSource(), direction, 0, cheeseAmount, null);
                                G.opponentRobots.add(generatedOpponent);
                            }
                        }
                    }
                    case MessageType.IN_COMBAT_TARGET -> {
                        inCombatTarget = unpackLocation12(extractMessageData(message));
                    }
                }
                if (ENABLE_SQUEAK_SOURCE_INDICATORS) {
                    G.rc.setIndicatorLine(G.me, squeak.getSource(), 255, 255, 255 - extractMessageType(message) * 64);
                }
            }
        }
    }

    // symmetry information is added to most squeak messages
    private static void readSymmetryInfo(int data) {
        int symmetry = (data >> 12) - 1;
        if (symmetry != -1) {
            // if (POI.knownSymmetry != -1 && symmetry != POI.knownSymmetry) {
            // System.err.println("OH NO SYMMETRY MISMATCH");
            // G.rc.setTimelineMarker("Mismatch symmetry: " + POI.knownSymmetry + " v " + symmetry, 255, 255,
            // 0);
            // G.indicatorString.append("Mismatch symmetry ").append(POI.knownSymmetry).append(" v
            // ").append(symmetry).append(' ');
            // }
            if (POI.knownSymmetry == -1) {
                POI.onKnownSymmetry(symmetry);
                G.indicatorString.append("COMM_!SYM! ");
            }
        }
    }

    // squeak helpers (why is squeak count not part of the engine?)

    public static int squeakCount = 0;

    public static boolean canSqueak() {
        return squeakCount < GameConstants.MAX_MESSAGES_SENT_ROBOT;
    }

    public static boolean squeak(int message) {
        squeakCount++;
        return G.rc.squeak(message);
    }

    public static int constructMessage(int type, int data) {
        return data << 4 | type;
    }

    public static int extractMessageType(int message) {
        return message & 0b1111;
    }

    public static int extractMessageData(int message) {
        return message >>> 4;
    }

    // bitpacking utilities (NOT SAME AS SERIALIZING IN G)

    /** Bitshift pack a location into 8 bits, with 4x quantization */
    public static int packLocation8(MapLocation loc) {
        return (loc.y / 4) << 4 | (loc.x / 4);
    }

    /** Bitshift unpack a location from 8 bits, with 4x quantization and adjustment shift */
    public static MapLocation unpackLocation8(int n) {
        // location is shifted to be closer to the "center" of the 4x4 "tile" because packing is lossy
        return new MapLocation((n & 0b1111) * 4 + 1, ((n >>> 4) & 0b1111) * 4 + 1);
    }

    /** Helper for comparing locations with lossy compressed 8-bit locations */
    public static MapLocation quantizeToLocation8(MapLocation loc) {
        return new MapLocation((loc.x / 4) * 4, (loc.y / 4) * 4);
    }

    /** Bitshift pack a location into 12 bits */
    public static int packLocation12(MapLocation loc) {
        return loc.y << 6 | loc.x;
    }

    /** Bitshift unpack a location from 12 bits */
    public static MapLocation unpackLocation12(int n) {
        return new MapLocation(n & 0b111111, (n >>> 6) & 0b111111);
    }

    /** Serialize a location relative to the center and within an 11x11 square around it into 7 bits */
    public static int packRelativeLocation7(MapLocation loc, MapLocation center) {
        return (loc.y - center.y + 5) * 11 + (loc.x - center.x + 5);
    }

    /** Serialize a location relative to the robot and within an 11x11 square around it into 7 bits */
    public static int packRelativeLocation7(MapLocation loc) {
        return (loc.y - G.me.y + 5) * 11 + (loc.x - G.me.x + 5);
    }

    /** Deserialize a location from 7 bits relative to the center */
    public static MapLocation unpackRelativeLocation7(int n, MapLocation center) {
        return new MapLocation((n % 11) + center.x - 5, (n / 11) + center.y - 5);
    }
}
