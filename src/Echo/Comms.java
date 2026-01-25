package Echo;

import battlecode.common.*;

public class Comms {
    public static final boolean ENABLE_INDICATORS = false;
    public static final boolean ENABLE_SQUEAK_SOURCE_INDICATORS = false;

    public static class MessageType {
        /** Used in cat baiting and communication of cats */
        public static final int CAT = 0;
        /** Transfer and sync POIs for mines - also contains symmetry information */
        public static final int MINE = 1;
        /** Sync POIs for opponent tracking */
        public static final int OPPONENT = 2;
        /** Rats that mark themselves as the center of a new king spam this every round */
        public static final int KING_NUCLEUS = 3;
        /** For rat soldiers to communicate their location and the unit carrying them if being carried */
        public static final int CARRIED = 4;
        /** Broadcast the opponent king location when found during a rush */
        public static final int OPPONENT_KING_LOCATION = 5;
        /** For units to broadcast the location of the opponent they are fighting */
        public static final int IN_COMBAT_TARGET = 6;
    }

    public static class ArrayLocation {
        /**
         * King locations. Kings will automatically allocate themselves. DON'T READ THIS MANUALLY!!!<br>
         * - 1 bit distress flag, 8 bit location (coords shouldn't be 0 anyway)
         */
        public static final int KING_LOCATION_START = 0;
        /**
         * Number of king locations and mine broadcasts
         */
        public static final int KING_LOCATION_LENGTH = 5;
        /**
         * Rotating mine broadcasts.<br>
         * - stride of 2: 6 bit location x / 6 bit location y (coords shouldn't be 0 anyway)
         */
        public static final int KING_MINE_BROADCAST_START = 5;
        /**
         * Rotating opponent sector broadcasts. All kings merge their info. Counts are divided by 4.<br>
         * - stride of 5: 5 bit row / 5 bit count (5 bit count, 5 bit count)x2
         */
        public static final int KING_OPP_BROADCAST_START = 15;
        /**
         * Symmetry flag. Kings write and sync their symmetry with this<br>
         * - 2 bits known symmetry (0 being unknown, 1-3 being symmetry types), 3 bits possible symmetry
         */
        public static final int SYMMETRY_FLAG = 18;
        /**
         * Target location to create new king near.<br>
         * - stride of 2: 1 bit presence flag, 6 bit location x / 6 bit location y
         */
        public static final int NEW_KING_LOCATION = 19;
        /**
         * How many rats the kings are currently targeting. All kings write the same number, but it can be
         * useful to judge the economy status.
         */
        public static final int TARGET_RAT_COUNT = 21;
    }

    // stuff from global array

    public static final MapLocation[] kings = new MapLocation[ArrayLocation.KING_LOCATION_LENGTH];
    public static final boolean[] kingDistressed = new boolean[ArrayLocation.KING_LOCATION_LENGTH];
    public static int kingCount = 0;
    public static Message[] squeaks;
    final static public ZLocationSet nearbyKingNuclei = new ZLocationSet();
    public static MapLocation inCombatTarget = null;

    // avoid double-reading squeaks
    private static final StringBuilder processedSqueaks = new StringBuilder();

    /** The number of squeaks processed this round - useful for counting allies */
    public static int heardSqueaks = 0;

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
                    kingDistressed[i] = (locInt & 0b100000000) != 0;
                    kingCount++;
                } else {
                    kings[i] = null;
                    kingDistressed[i] = false;
                }
            }
        }

        // cheese mines get rotated through array each turn (rat king reads from it too)
        for (int i = Comms.ArrayLocation.KING_LOCATION_LENGTH; --i >= 0;) {
            int rIndex = Comms.ArrayLocation.KING_MINE_BROADCAST_START + i * 2;
            int mineX = G.rc.readSharedArray(rIndex);
            if (mineX > 0) { // can't have 0 coordinate
                int mineY = G.rc.readSharedArray(rIndex + 1);
                POI.addCheeseMine(new MapLocation(mineX, mineY), false);
            }
        }

        // sync symmetry from array
        int currentSymmetrySync = G.rc.readSharedArray(Comms.ArrayLocation.SYMMETRY_FLAG);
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

        // sync opponent locations every 3 rounds
        if (G.round % 2 == 1) {
            int opponentA = G.rc.readSharedArray(Comms.ArrayLocation.KING_OPP_BROADCAST_START);
            int opponentB = G.rc.readSharedArray(Comms.ArrayLocation.KING_OPP_BROADCAST_START + 1);
            int opponentC = G.rc.readSharedArray(Comms.ArrayLocation.KING_OPP_BROADCAST_START + 2);
            int row = (opponentA >> 5) * 5;
            int d;
            if ((d = (opponentA & 0b11111) * 4) > POI.opponentSectors[row])
                POI.opponentSectors[row] = d;
            if ((d = ((opponentB >> 5) & 0b11111) * 4) > POI.opponentSectors[row + 1])
                POI.opponentSectors[row + 1] = d;
            if ((d = ((opponentB >> 10) & 0b11111) * 4) > POI.opponentSectors[row + 2])
                POI.opponentSectors[row + 2] = d;
            if ((d = ((opponentC >> 15) & 0b11111) * 4) > POI.opponentSectors[row + 3])
                POI.opponentSectors[row + 3] = d;
            if ((d = ((opponentC >> 20) & 0b11111) * 4) > POI.opponentSectors[row + 4])
                POI.opponentSectors[row + 4] = d;
        }

        // read a bunch of squeaks
        heardSqueaks = 0;
        nearbyKingNuclei.clear();
        squeaks = G.rc.readSqueaks(-1);
        int roundCutoff = G.round - 1;
        String squeakHash;
        for (Message squeak : squeaks) {
            squeakHash = "^" + squeak.getSenderID() + '-' + squeak.getRound();
            if (squeak.getRound() >= roundCutoff && processedSqueaks.lastIndexOf(squeakHash) == -1) {
                processedSqueaks.append(squeakHash);
                int message = squeak.getBytes();
                switch (extractMessageType(message)) {
                    case MessageType.CAT -> {
                        // idk
                    }
                    case MessageType.MINE -> {
                        int data = extractMessageData(message);
                        POI.addCheeseMine(unpackLocation12(data), isBabyRat);
                        POI.mergeSymmetryBitmask(data >> 12);
                    }
                    case MessageType.OPPONENT -> {
                        POI.mergeOpponentTracking(extractMessageData(message));
                    }
                    case MessageType.KING_NUCLEUS -> {
                        nearbyKingNuclei.add(squeak.getSource());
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
                    case MessageType.OPPONENT_KING_LOCATION -> {
                        MapLocation opponentKingLoc = unpackLocation12(extractMessageData(message));
                        RatSoldierRush.rushTarget = opponentKingLoc;
                        RatSoldierRush.kingFound = true;
                    }
                    case MessageType.IN_COMBAT_TARGET -> {
                        inCombatTarget = unpackLocation12(extractMessageData(message));
                    }
                }
                if (ENABLE_SQUEAK_SOURCE_INDICATORS) {
                    G.rc.setIndicatorLine(G.me, squeak.getSource(), 255, 255, 255 - extractMessageType(message) * 64);
                }
                heardSqueaks++;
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
