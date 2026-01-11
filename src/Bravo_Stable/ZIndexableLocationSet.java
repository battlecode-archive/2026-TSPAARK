package Bravo_Stable;

import battlecode.common.MapLocation;

import java.util.Iterator;

public class ZIndexableLocationSet implements Iterable<MapLocation> {
    public StringBuilder keys;
    public final ZArrayList<MapLocation> list;

    public ZIndexableLocationSet() {
        this(32);
    }

    public ZIndexableLocationSet(int initialCapacity) {
        keys = new StringBuilder();
        list = new ZArrayList<>(initialCapacity);
    }

    public boolean isEmpty() {
        return list.size() == 0;
    }

    public int size() {
        return list.length;
    }

    public boolean add(MapLocation loc) {
        String key = "^" + (char) (loc.x) + (char) (loc.y);
        if (keys.indexOf(key) == -1) {
            keys.append(key);
            list.add(loc);
            return true;
        }
        return false;
    }

    public boolean add(int x, int y) {
        String key = "^" + (char) x + (char) y;
        if (keys.indexOf(key) == -1) {
            keys.append(key);
            list.add(new MapLocation(x, y));
            return true;
        }
        return false;
    }

    public boolean remove(MapLocation loc) {
        String key = "^" + (char) (loc.x) + (char) (loc.y);
        int index;
        if ((index = keys.indexOf(key)) >= 0) {
            keys.delete(index, index + 3);
            list.remove(loc);
            return true;
        }
        return false;
    }

    public boolean remove(int x, int y) {
        String key = "^" + (char) x + (char) y;
        int index;
        if ((index = keys.indexOf(key)) >= 0) {
            keys.delete(index, index + 3);
            list.remove(new MapLocation(x, y));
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

    public void clear() {
        keys = new StringBuilder();
        list.clear();
    }

    public void union(ZLocationSet s) {
        for (int i = s.keys.length() - 2; i > 0; i -= 3) {
            add((int) s.keys.charAt(i), (int) s.keys.charAt(i + 1));
        }
    }

    public MapLocation[] getKeys() {
        MapLocation[] locs = new MapLocation[list.length];
        for (int i = list.length; --i >= 0;) {
            locs[i] = list.get(i); // more casting issues
        }
        return locs;
    }

    public MapLocation get(int index) {
        // me when i cast my class until it exceptions
        // return list.arr[index];
        return list.get(index);
    }

    @Override
    public Iterator<MapLocation> iterator() {
        return list.iterator();
    }
}