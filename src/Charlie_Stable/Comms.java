package Charlie_Stable;

import Charlie.G;
import Charlie.ZLocationSet;
import battlecode.common.*;

public class Comms {
    public static class MessageType {
        /** Used in cat baiting and communication of cats */
        public static final int CAT = 0;
        /** Transfer POIs for mines */
        public static final int MINE = 1;
        /** Warn of opponent bots */
        public static final int OPPONENT = 2;
        /** Rats that mark themselves as the center of a new king spam this every round */
        public static final int KING_NUCLEUS = 3;
    }

    public static class ArrayLocation {
        /**
         * King locations<br>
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
    }

    // global array helpers

    public final static MapLocation[] kings = new MapLocation[ArrayLocation.KING_LOCATION_LENGTH];
    public static int kingCount = 0;
    public static Message[] squeaks;
    public final static ZLocationSet nearbyKingNuclei = new ZLocationSet();

    public static void updateTurn() throws GameActionException {
        squeakCount = 0;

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

        nearbyKingNuclei.clear();
        squeaks = Charlie.G.rc.readSqueaks(-1);
        int thisId = Charlie.G.rc.getID(), roundCutoff = Charlie.G.round - 1;
        for (Message squeak : squeaks) {
            if (squeak.getSenderID() != thisId && squeak.getRound() >= roundCutoff) {
                int message = squeak.getBytes();
                switch (extractMessageType(message)) {
                    case MessageType.CAT -> {
                        // idk
                    }
                    case MessageType.MINE -> {
                        MapLocation loc = unpackLocation12(extractMessageData(message));
                        if (Charlie.G.cheeseMines.add(loc) && Charlie.G.rc.getType() == UnitType.BABY_RAT) {
                            Charlie.G.newCheeseMineQueue.offer(loc);
                        }
                    }
                    case MessageType.OPPONENT -> {
                        // TODO: opponent grid
                    }
                    case MessageType.KING_NUCLEUS -> {
                        nearbyKingNuclei.add(squeak.getSource());
                    }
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
        return G.rc.squeak(message);
    }

    public static int constructMessage(int type, int data) {
        return data << 3 | type;
    }

    public static int extractMessageType(int message) {
        return message & 0b111;
    }

    public static int extractMessageData(int message) {
        return message >>> 3;
    }

    // bitpacking utilities (NOT SAME AS SERIALIZING IN G.java)

    /** Bitshift pack a location into 8 bits, with 4x quantization */
    public static int packLocation8(MapLocation loc) {
        return (loc.y / 4) << 4 | (loc.x / 4);
    }

    /** Bitshift unpack a location from 8 bits, with 4x quantization and adjustment shift */
    public static MapLocation unpackLocation8(int n) {
        // location is shifted to be closer to the "center" of the 4x4 "tile" because packing is lossy
        return new MapLocation((n & 0b1111) * 4 + 1, ((n >>> 4) & 0b1111) * 4 + 1);
    }

    /** Bitshift pack a location into 12 bits */
    public static int packLocation12(MapLocation loc) {
        return loc.y << 6 | loc.x;
    }

    /** Bitshift unpack a location from 12 bits */
    public static MapLocation unpackLocation12(int n) {
        return new MapLocation(n & 0b111111, (n >>> 6) & 0b111111);
    }

    /** Helper for comparing locations with lossy compressed 8-bit locations */
    public static MapLocation quantizeToLocation8(MapLocation loc) {
        return new MapLocation((loc.x / 4) * 4, (loc.y / 4) * 4);
    }
}
