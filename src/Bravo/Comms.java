package Bravo;

import battlecode.common.*;

public class Comms {
    public static int packLocation8(MapLocation loc) {
        return (loc.y / 4) << 4 | (loc.x / 4);
    }
    public static MapLocation unpackLocation8(int n) {
        return new MapLocation(n & 0b1111, (n >> 4) & 0b1111);
    }
}
