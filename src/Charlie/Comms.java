package Charlie;

import battlecode.common.*;

public class Comms {

    public static class MessageType {
        /** Used in cat baiting and communication of cats */
        public static final int CAT = 0;
        /** Transfer POIs for mines */
        public static final int MINE = 1;
        /** Warn of opponent bots */
        public static final int OPPONENT = 2;
        /** We can only have 4 types with the current system */
        public static final int FOURTH_TYPE = 3;
    }

    public static class ArrayLocation {
        // TODO: kings automatically allocate themselves a space through some rotating flag
        // maybe do a %3 system where on 0 kings write their locations sequentially
        // on 1 rat soldiers read
        // on 2 the array is cleared to set up for another write
        // rat kings dont move or spawn/die enough for the slowness to be a problem
        public static final int KING_LOCATION_START = 0;
        public static final int KING_LOCATION_LENGTH = 5;
        public static final int MINE_BROADCAST_X = 5;
        public static final int MINE_BROADCAST_Y = 6;
        public static final int KING_SPAM_X = 7;
        public static final int KING_SPAM_Y = 8;
    }

    // global array helpers

    public final static MapLocation[] kings = new MapLocation[5];

    public static void updateSoldier() throws GameActionException {

    }

    private static int mineWriteIndex = 0;
    public static void updateKing() throws GameActionException {
        // TODO: see Comms.java
        if (G.roundSpawned == 1) {
            int encodedLocation = Comms.packLocation8(G.me);
            G.rc.writeSharedArray(Comms.ArrayLocation.KING_LOCATION_START, encodedLocation);
        }

        // squeaks still from Alfa
        Message[] squeaks = G.rc.readSqueaks(-1);
        for (Message squeak : squeaks) {
            int message = squeak.getBytes();
            int squeakType = message & 0b111;
            if (squeakType == Comms.MessageType.MINE) { // Cheese mine squeak
                int mineData = message >>> 3;
                MapLocation mineLocation = Comms.unpackLocation12(mineData);

                boolean knownMine = false;
                for (int i = 0; i < G.cheeseMines.size(); i++) {
                    if (G.cheeseMines.get(i).equals(mineLocation)) {
                        knownMine = true;
                        break;
                    }
                }
                if (!knownMine) {
                    G.cheeseMines.add(mineLocation);
                }
            }
        }

        // rotating cheese mines!!!
        if (!G.cheeseMines.isEmpty()) {
            if (mineWriteIndex >= G.cheeseMines.size()) {
                mineWriteIndex = 0; // Wrap around
            }
            MapLocation mineLocation = G.cheeseMines.get(mineWriteIndex);
            G.rc.writeSharedArray(Comms.ArrayLocation.MINE_BROADCAST_X, mineLocation.x + 1); // +1 to show that it's there
            G.rc.writeSharedArray(Comms.ArrayLocation.MINE_BROADCAST_Y, mineLocation.y);
            mineWriteIndex++;
        } else {
            G.rc.writeSharedArray(Comms.ArrayLocation.MINE_BROADCAST_X, 0);
        }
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
