package Bravo;

import battlecode.common.*;

public class Comms {
    /** Bitshift pack a location into 8 bits, with 4x quantization */
    public static int packLocation8(MapLocation loc) {
        return (loc.y / 4) << 4 | (loc.x / 4);
    }

    /** Bitshift unpack a location from 8 bits, with 4x quantization */
    public static MapLocation unpackLocation8(int n) {
        return new MapLocation((n & 0b1111) * 4, ((n >> 4) & 0b1111) * 4);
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
