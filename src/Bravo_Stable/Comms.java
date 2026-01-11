package Bravo_Stable;

import battlecode.common.MapLocation;

public class Comms {

    public static class MessageType {
        public static final int CAT = 0;
        public static final byte MINE = 1;
        public static final byte SYMMETRY = 2;
        public static final byte OPP_KING = 3;
    }

    public static int constructMessage(int type, int message) {
        return message << 3 | type;
    }

    /** Bitshift pack a location into 8 bits, with 4x quantization */
    public static int packLocation8(MapLocation loc) {
        return (loc.y / 4) << 4 | (loc.x / 4);
    }

    /** Bitshift unpack a location from 8 bits, with 4x quantization and adjustment shift */
    public static MapLocation unpackLocation8(int n) {
        // location is shifted to be closer to the "center" of the 4x4 "tile" because packing is lossy
        return new MapLocation((n & 0b1111) * 4 + 1, ((n >> 4) & 0b1111) * 4 + 1);
    }

    /** Bitshift pack a location into 12 bits */
    public static int packLocation12(MapLocation loc) {
        return loc.y << 6 | loc.x;
    }

    /** Bitshift unpack a location from 12 bits */
    public static MapLocation unpackLocation12(int n) {
        return new MapLocation(n & 0b111111, (n >> 6) & 0b111111);
    }
}
