package Bravo_Stable;

import java.util.Iterator;
import battlecode.common.MapLocation;

public class ZIndexableLocationSet extends ZLocationSet implements Iterable<MapLocation> {
    public final ZArrayList<MapLocation> list;

    public ZIndexableLocationSet() {
        this(32);
    }

    public ZIndexableLocationSet(int initialCapacity) {
        super();
        list = new ZArrayList<>(initialCapacity);
    }

    public boolean add(MapLocation loc) {
        return super.add(loc) && list.add(loc);
    }

    public boolean add(int x, int y) {
        return super.add(x, y) && list.add(new MapLocation(x, y));
    }

    public boolean remove(MapLocation loc) {
        String key = "^" + (char) (loc.x) + (char) (loc.y);
        int index;
        if ((index = keys.indexOf(key)) >= 0) {
            keys.delete(index, index + 3);
            list.remove(index / 3);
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
            list.remove(index / 3);
            size--;
            return true;
        }
        return false;
    }

    public MapLocation get(int index) {
        // me when i cast my class until it exceptions
        // return list.arr[index];
        return list.get(index);
    }

    public void clear() {
        super.clear();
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

    @Override
    public Iterator<MapLocation> iterator() {
        return list.iterator();
    }
}