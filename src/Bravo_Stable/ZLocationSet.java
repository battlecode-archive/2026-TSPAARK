package Bravo_Stable;

import battlecode.common.MapLocation;

public class ZLocationSet {
    public final StringBuilder keys = new StringBuilder();
    public int size = 0;

    public ZLocationSet() {}

    public boolean isEmpty() {
        return size == 0;
    }

    public int size() {
        return size;
    }

    public boolean add(MapLocation loc) {
        String key = "^" + (char) (loc.x) + (char) (loc.y);
        if (keys.indexOf(key) == -1) {
            keys.append(key);
            size++;
            return true;
        }
        return false;
    }

    public boolean add(int x, int y) {
        String key = "^" + (char) x + (char) y;
        if (keys.indexOf(key) == -1) {
            keys.append(key);
            size++;
            return true;
        }
        return false;
    }

    public boolean remove(MapLocation loc) {
        String key = "^" + (char) (loc.x) + (char) (loc.y);
        int index;
        if ((index = keys.indexOf(key)) >= 0) {
            keys.delete(index, index + 3);
            size--;
            return true;
        }
        return false;
    }

    public boolean remove(int x, int y) {
        String key = "^" + (char) x + (char) y;
        int index;
        if ((index = keys.indexOf(key)) >= 0) {
            keys.delete(index, index + 3);
            size--;
            return true;
        }
        return false;
    }

    public boolean contains(MapLocation loc) {
        return keys.indexOf("^" + (char) (loc.x) + (char) (loc.y)) >= 0;
    }

    public boolean contains(int x, int y) {
        return keys.indexOf("^" + (char) x + (char) y) >= 0;
    }

    public int indexOf(MapLocation loc) {
        return (keys.indexOf("^" + (char) (loc.x) + (char) (loc.y)) + 3) / 3 - 1;
    }

    public int indexOf(int x, int y) {
        return (keys.indexOf("^" + (char) (x) + (char) (y)) + 3) / 3 - 1;
    }

    public int lastIndexOf(MapLocation loc) {
        return (keys.lastIndexOf("^" + (char) (loc.x) + (char) (loc.y)) + 3) / 3 - 1;
    }

    public int lastIndexOf(int x, int y) {
        return (keys.lastIndexOf("^" + (char) (x) + (char) (y)) + 3) / 3 - 1;
    }

    public void clear() {
        keys.delete(0, 2147483647);
        size = 0;
    }

    public void union(ZLocationSet s) {
        for (int i = s.keys.length() - 2; i > 0; i -= 3) {
            add((int) s.keys.charAt(i), (int) s.keys.charAt(i + 1));
        }
    }

    public MapLocation[] getKeys() {
        MapLocation[] locs = new MapLocation[size];
        for (int i = keys.length() - 2; i > 0; i -= 3) {
            locs[i / 3] = new MapLocation((int) keys.charAt(i), (int) keys.charAt(i + 1));
        }
        return locs;
    }
}
