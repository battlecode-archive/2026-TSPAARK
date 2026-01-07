package Vesta_v0_nav;

import battlecode.common.*;

public class $Comms extends $Motion {
    public static int intFromMapLocation(MapLocation loc, int accuracy) {
        int scaledX = loc.x / accuracy;
        int scaledY = loc.y / accuracy;
        int scaledWidth = mapWidth / accuracy;
        return scaledX * scaledWidth + scaledY;
    }

    public static MapLocation mapLocationFromInt(int data, int accuracy) {
        int scaledWidth = mapWidth / accuracy;
        int scaledX = data / scaledWidth;
        int scaledY = data % scaledWidth;
        return new MapLocation(scaledX * accuracy, scaledY * accuracy);
    }

}
