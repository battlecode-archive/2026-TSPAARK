package Charlie_Stable;

import battlecode.common.MapLocation;

/**
 * Stringbuilder location set. Can only add and query membership of elements: removing and iteration
 * is not allowed, however querying the distance (number of subsequent "add" calls) from the most
 * recent "add" of an element is allowed. Offers faster add than ZLocationSet.
 */
public class ZMonotonicLocationSet {
    public final StringBuilder keys = new StringBuilder();

    public ZMonotonicLocationSet() {}

    public void add(MapLocation loc) {
        keys.append("^" + (char) (loc.x) + (char) (loc.y));
    }

    public void add(int x, int y) {
        keys.append("^" + (char) x + (char) y);
    }

    public boolean contains(MapLocation loc) {
        return keys.lastIndexOf("^" + (char) (loc.x) + (char) (loc.y)) >= 0;
    }

    public boolean contains(int x, int y) {
        return keys.lastIndexOf("^" + (char) x + (char) y) >= 0;
    }

    public int distanceSince(MapLocation loc) {
        int i = (keys.lastIndexOf("^" + (char) (loc.x) + (char) (loc.y)) + 3) / 3 - 1;
        return i >= 0 ? keys.length() / 3 - i : -1;
    }

    public int distanceSince(int x, int y) {
        int i = (keys.lastIndexOf("^" + (char) (x) + (char) (y)) + 3) / 3 - 1;
        return i >= 0 ? keys.length() / 3 - i : -1;
    }

    public void clear() {
        keys.delete(0, 2147483647);
    }
}
