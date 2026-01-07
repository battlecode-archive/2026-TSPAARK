package Bravo;

import battlecode.common.*;

public class Comms {
    public static int packLocation8(MapLocation loc) {
        return (loc.y / 4) << 4 | (loc.x / 4);
    }
    public static MapLocation unpackLocation8(int n) {
        return new MapLocation((n & 0b1111) * 4, ((n >> 4) & 0b1111) * 4);
    }
    public static int packLocation12(MapLocation loc) {
        return loc.y << 6 | loc.x;
    }
    public static MapLocation unpackLocation12(int n) {
        return new MapLocation(n & 0b111111, (n >> 6) & 0b111111);
    }
}
