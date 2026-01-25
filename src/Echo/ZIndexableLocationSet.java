package Echo;

import java.util.Iterator;
import battlecode.common.MapLocation;

/**
 * StringBuilder location set with fast indexed access and iteration. Fast
 * contains/indexing/iteration with add/remove.
 */
public class ZIndexableLocationSet extends ZLocationSet {
    public final ZArrayList<MapLocation> list;

    public ZIndexableLocationSet() {
        this(32);
    }

    public ZIndexableLocationSet(int initialCapacity) {
        super();
        list = new ZArrayList<>(initialCapacity);
    }

    @Override
    public boolean add(MapLocation loc) {
        return super.add(loc) && list.add(loc);
    }

    @Override
    public boolean add(int x, int y) {
        return super.add(x, y) && list.add(new MapLocation(x, y));
    }

    @Override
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

    @Override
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

    @Override
    public MapLocation get(int index) {
        // me when i cast my class until it exceptions
        // return list.arr[index];
        return list.get(index);
    }

    @Override
    public void clear() {
        super.clear();
        list.clear();
    }

    @Override
    public void union(ZLocationSet s) {
        for (int i = s.keys.length() - 2; i > 0; i -= 3) {
            add(s.keys.charAt(i), s.keys.charAt(i + 1));
        }
    }

    @Override
    public MapLocation[] getKeys() {
        MapLocation[] locs = new MapLocation[list.length];
        for (int i = list.length; --i >= 0;) {
            locs[i] = list.get(i); // more casting issues
        }
        return locs;
    }

    @Override
    public ZIndexableLocationSet clone() {
        ZIndexableLocationSet newSet = new ZIndexableLocationSet(list.capacity());
        newSet.keys.append(keys);
        newSet.size = size;
        System.arraycopy(list.arr, 0, newSet.list.arr, 0, list.length);
        newSet.list.length = list.length;
        return newSet;
    }

    @Override
    public Iterator<MapLocation> iterator() {
        return list.iterator();
    }

    @Override
    public String toString() {
        return list.toString();
    }
}
