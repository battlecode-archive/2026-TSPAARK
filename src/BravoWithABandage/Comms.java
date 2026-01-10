package BravoWithABandage;

import battlecode.common.*;

public class Comms {

    // bruh htis isnt even used
    public static final byte CAT = 0;
    public static final byte MINE = 1;
    public static final byte SYMMETRY = 2;
    public static final byte OPP_KING = -1; // UNIMPLEMENTED

    public static int constructMessage(byte COMM_TYPE, int message) {
        return message << 3 | COMM_TYPE;
    }

    /** Bitshift pack a location into 8 bits, with 4x quantization */
    public static int packLocation8(MapLocation loc) {
        return (loc.y / 4) << 4 | (loc.x / 4);
    }

    /** Bitshift unpack a location from 8 bits, with 4x quantization */
    public static MapLocation unpackLocation8(int n) {
        return new MapLocation((n & 0b1111) * 4 + 1, ((n >> 4) & 0b1111) * 4 + 1);
    }

    /** Bitshift pack a location into 8 bits, with custom quantization */
    public static int packLocation(MapLocation loc, int quantization) {
        return (loc.y / quantization) << quantization | (loc.x / quantization);
    }

    /** Bitshift unpack a location from 8 bits, with 4x quantization */
    public static MapLocation unpackLocation(int n, int quantization) {
        return new MapLocation((n & 0b1111) * quantization, ((n >> quantization) & 0b1111) * quantization);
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
