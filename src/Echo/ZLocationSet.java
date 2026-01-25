package Echo;

import java.util.Iterator;
import battlecode.common.MapLocation;

/**
 * Stringbuilder location set. Fast add/remove/contains with slow indexing/iteration.
 */
public class ZLocationSet implements Iterable<MapLocation> {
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

    public MapLocation get(int index) {
        return new MapLocation(keys.charAt(index * 3 + 1), keys.charAt(index * 3 + 2));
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
            add(s.keys.charAt(i), s.keys.charAt(i + 1));
        }
    }

    public MapLocation[] getKeys() {
        MapLocation[] locs = new MapLocation[size];
        for (int i = keys.length() - 2; i > 0; i -= 3) {
            locs[i / 3] = new MapLocation(keys.charAt(i), keys.charAt(i + 1));
        }
        return locs;
    }

    public ZLocationSet clone() {
        ZLocationSet newSet = new ZLocationSet();
        newSet.keys.append(keys);
        newSet.size = size;
        return newSet;
    }

    @Override
    public Iterator<MapLocation> iterator() {
        return new ZLocationSetIterator(this);
    }

    public class ZLocationSetIterator implements Iterator<MapLocation> {
        public final ZLocationSet set;
        private final StringBuilder keys;
        private int index = 0;
        private int length;

        public ZLocationSetIterator(ZLocationSet set) {
            this.set = set;
            keys = set.keys;
            length = set.keys.length() / 3;
        }

        @Override
        public boolean hasNext() {
            return index < length;
        }

        @Override
        public MapLocation next() {
            return new MapLocation(keys.charAt(index * 3 + 1), keys.charAt(index++ * 3 + 2));
        }

    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        int stop = keys.length() - 3;
        for (int i = 1; i < stop; i += 3) {
            sb.append('[').append((int) keys.charAt(i)).append(", ").append((int) keys.charAt(i + 1)).append("], ");
        }
        if (size > 0) {
            sb.append('[').append((int) keys.charAt(stop + 1)).append(", ").append((int) keys.charAt(stop + 2)).append(']');
        }
        sb.append("]");
        return sb.toString();
    }
}
