package Bravo_Rush;

import battlecode.common.MapLocation;

public class Comms {

    public static class MessageType {
        /** Used in cat baiting and communication of cats */
        public static final int CAT = 0;
        /** Transfer POIs for mines */
        public static final int MINE = 1;
        /** Warn of opponent bots */
        public static final int OPPONENT = 2;
        /** King to Soldier: assigned symmetry */
        public static final int KING_ASSIGNED_SYMMETRY_COMM_CODE = 3;
        /** Soldier to others: my symmetry knowledge */
        public static final int SOLDIER_SYMMETRY_STATE_COMM_CODE = 4;
        /** General broadcast of enemy king location to trigger swarm */
        public static final int ENEMY_KING_LOCATION_COMM_CODE = 5;
    }

    public static class ArrayLocation {
        // TODO: kings automatically allocate themselves a space through some rotating flag
        // maybe do a %3 system where on 0 kings write their locations sequentially
        // on 1 rat soldiers read
        // on 2 the array is cleared to set up for another write
        // rat kings dont move or spawn/die enough for the slowness to be a problem
        public static final int SYMMETRY_STATE_SHARED_ARRAY_IDX = 0;
        public static final int KING_LOCATION_SHARED_ARRAY_IDX = 1;
        public static final int KING_LOCATION_START = 2;
        public static final int KING_LOCATION_LENGTH = 5;
        public static final int MINE_BROADCAST_X = 7;
        public static final int MINE_BROADCAST_Y = 8;
        public static final int KING_SPAM_X = 9;
        public static final int KING_SPAM_Y = 10;
    }

    // squeak infos

    public static int constructMessage(int type, int message) {
        return message << 3 | type;
    }

    public static void spreadPOIInfo() {

    }

    public static void broadcastCombatInfo() {

    }
    
    // bitpacking utilities (NOT SAME AS SERIALIZING IN G.java)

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
