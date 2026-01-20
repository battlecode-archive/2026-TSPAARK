package DeltaCharlie;

import Charlie.G;
import Charlie.POI;
import Charlie.ZLocationSet;
import battlecode.common.*;

public class Comms {
    public static final boolean ENABLE_INDICATORS = false;
    public static final boolean ENABLE_SQUEAK_SOURCE_INDICATORS = false;

    public static class MessageType {
        /** Used in cat baiting and communication of cats */
        public static final int CAT = 0;
        /** Transfer POIs for mines - also contains symmetry information */
        public static final int MINE = 1;
        /** Warn of opponent bots - also contains symmetry information */
        public static final int OPPONENT = 2;
        /** Rats that mark themselves as the center of a new king spam this every round */
        public static final int KING_NUCLEUS = 3;
        /** For rat soldiers to communicate large cheese finds to the king */
        public static final int DUAL_MINE_LOCATION = 4;
    }

    public static class ArrayLocation {
        /**
         * King locations. Kings will automatically allocate themselves. DON'T READ THIS MANUALLY!!!<br>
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
         * Rotating opponent sector broadcasts. All kings merge their info. Counts are divided by 2.<br>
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
         * Flag to indicate if spawning a second king was triggered (set and never resets)
         */
        public static final int NEW_KING_SPAWN_IN_PROGRESS = 21;
        /**
         * Target soldier count broadcast by the king.
         */
        public static final int TARGET_SOLDIER_COUNT = 22;
    }

    // global array helpers

    public final static MapLocation[] kings = new MapLocation[ArrayLocation.KING_LOCATION_LENGTH];
    public static int kingCount = 0;
    public static Message[] squeaks;
    public final static ZLocationSet nearbyKingNuclei = new ZLocationSet();

    public static void updateTurn() throws GameActionException {
        squeakCount = 0;
        final boolean isBabyRat = Charlie.G.rc.getType() == UnitType.BABY_RAT;

        // read king locations every 3 rounds
        if (Charlie.G.round % 3 == 1) {
            kingCount = 0;
            for (int i = ArrayLocation.KING_LOCATION_LENGTH; --i >= 0;) {
                int locInt = Charlie.G.rc.readSharedArray(i + ArrayLocation.KING_LOCATION_START);
                if (locInt > 0) {
                    kings[i] = unpackLocation8(locInt);
                    kingCount++;
                } else {
                    kings[i] = null;
                }
            }
        }

        // cheese mines get rotated through array each turn (rat king reads from it too)
        for (int i = ArrayLocation.KING_LOCATION_LENGTH; --i >= 0;) {
            int rIndex = ArrayLocation.KING_MINE_BROADCAST_START + i * 2;
            int mineX = Charlie.G.rc.readSharedArray(rIndex);
            if (mineX > 0) { // 0 is no position
                int mineY = Charlie.G.rc.readSharedArray(rIndex + 1);
                Charlie.POI.addCheeseMine(new MapLocation(mineX & 0b111111, mineY), false);
            }
        }

        // sync symmetry from array
        int currentSymmetrySync = Charlie.G.rc.readSharedArray(ArrayLocation.SYMMETRY_FLAG);
        if (currentSymmetrySync > 0 && Charlie.POI.knownSymmetry == -1) {
            // if it's 0 it's probably uninitialized
            int knownSymmetry = (currentSymmetrySync >> 3) - 1;
            if (knownSymmetry > 0) {
                Charlie.POI.onKnownSymmetry(knownSymmetry);
                Charlie.G.indicatorString.append("!ARR_SYM! ");
            } else {
                if (Charlie.POI.symmetry[0] != (Charlie.POI.symmetry[0] = (currentSymmetrySync & 0b100) > 0))
                    Charlie.POI.predictedCheeseMines[0].clear();
                if (Charlie.POI.symmetry[1] != (Charlie.POI.symmetry[1] = (currentSymmetrySync & 0b010) > 0))
                    Charlie.POI.predictedCheeseMines[1].clear();
                if (Charlie.POI.symmetry[2] != (Charlie.POI.symmetry[2] = (currentSymmetrySync & 0b001) > 0))
                    Charlie.POI.predictedCheeseMines[2].clear();
            }
        }

        // sync opponent locations every 3 rounds
        if (Charlie.G.round % 2 == 1) {
            int opponentA = Charlie.G.rc.readSharedArray(ArrayLocation.KING_OPP_BROADCAST_START);
            int opponentB = Charlie.G.rc.readSharedArray(ArrayLocation.KING_OPP_BROADCAST_START + 1);
            int opponentC = Charlie.G.rc.readSharedArray(ArrayLocation.KING_OPP_BROADCAST_START + 2);
            int sectorRow = (opponentA >> 5) * 5;
            int sector;
            // im not using the unreadable mess lol
            if ((sector = (opponentA & 0b11111)) > Charlie.POI.opponentSectors[sectorRow])
                Charlie.POI.opponentSectors[sectorRow++] = sector;
            if ((sector = (opponentB >> 5)) > Charlie.POI.opponentSectors[sectorRow])
                Charlie.POI.opponentSectors[sectorRow++] = sector;
            if ((sector = (opponentB & 0b11111)) > Charlie.POI.opponentSectors[sectorRow])
                Charlie.POI.opponentSectors[sectorRow++] = sector;
            if ((sector = (opponentC >> 5)) > Charlie.POI.opponentSectors[sectorRow])
                Charlie.POI.opponentSectors[sectorRow++] = sector;
            if ((sector = (opponentC & 0b11111)) > Charlie.POI.opponentSectors[sectorRow])
                Charlie.POI.opponentSectors[sectorRow++] = sector;
        }

        // read a bunch of squeaks
        nearbyKingNuclei.clear();
        squeaks = Charlie.G.rc.readSqueaks(-1);
        int roundCutoff = Charlie.G.round - 1;
        for (Message squeak : squeaks) {
            if (squeak.getRound() >= roundCutoff) {
                int message = squeak.getBytes();
                switch (extractMessageType(message)) {
                    case MessageType.CAT -> {
                        // idk
                    }
                    case MessageType.MINE -> {
                        int data = extractMessageData(message);
                        MapLocation loc = unpackLocation12(data);
                        Charlie.POI.addCheeseMine(loc, isBabyRat);
                        Charlie.POI.mergeSymmetryBitmask(data >> 12);
                    }
                    case MessageType.OPPONENT -> {
                        POI.mergeOpponentTracking(extractMessageData(message));
                    }
                    case MessageType.KING_NUCLEUS -> {
                        nearbyKingNuclei.add(squeak.getSource());
                    }
                    case MessageType.DUAL_MINE_LOCATION -> {
                        if (!isBabyRat) {
                            if (Charlie.G.rc.readSharedArray(ArrayLocation.NEW_KING_SPAWN_IN_PROGRESS) == 0) {
                                Charlie.G.rc.writeSharedArray(ArrayLocation.NEW_KING_SPAWN_IN_PROGRESS, 1);
                                MapLocation loc = unpackLocation12(extractMessageData(message));
                                Charlie.G.rc.writeSharedArray(ArrayLocation.NEW_KING_LOCATION, loc.x);
                                Charlie.G.rc.writeSharedArray(ArrayLocation.NEW_KING_LOCATION + 1, loc.y);
                            }
                        }
                    }
                }
                if (ENABLE_SQUEAK_SOURCE_INDICATORS) {
                    Charlie.G.rc.setIndicatorLine(Charlie.G.me, squeak.getSource(), 255, 255, 255 - extractMessageType(message) * 64);
                }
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
        return Charlie.G.rc.squeak(message);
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
        return (loc.y - Charlie.G.me.y + 5) * 11 + (loc.x - G.me.x + 5);
    }

    /** Deserialize a location from 7 bits relative to the center */
    public static MapLocation unpackRelativeLocation7(int n, MapLocation center) {
        return new MapLocation((n % 11) + center.x - 5, (n / 11) + center.y - 5);
    }
}
