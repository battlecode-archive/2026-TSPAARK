package Echo;

import java.util.Iterator;
import battlecode.common.MapLocation;

/**
 * StringBuilder location set with fast iteration. Fast contains/add/iteration with slow
 * remove/indexing.
 */
public class ZIterableLocationSet extends ZLocationSet {
    public final ZLinkedList<MapLocation> list;

    public ZIterableLocationSet() {
        super();
        list = new ZLinkedList<>();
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
        if (super.remove(loc)) {
            if (list.first.el.equals(loc)) {
                list.first = list.first.next;
                if (list.first == null) {
                    list.last = null;
                }
                return true;
            }
            ZLinkedList<MapLocation>.Node curr = list.first.next;
            ZLinkedList<MapLocation>.Node prev = list.first;
            while (curr != null) {
                if (curr.el.equals(loc)) {
                    prev.next = curr.next;
                    if (list.last == curr) {
                        list.last = prev;
                    }
                    return true;
                }
                prev = curr;
                curr = curr.next;
            }
            // we should never be here!!!
            System.err.println("Illegal ZIterableLocationSet state! Removed element not removed from ZLinkedList!");
        }
        return false;
    }

    @Override
    public boolean remove(int x, int y) {
        if (super.remove(x, y)) {
            MapLocation loc = new MapLocation(x, y);
            if (list.first.el.equals(loc)) {
                list.first = list.first.next;
                if (list.first == null) {
                    list.last = null;
                }
                return true;
            }
            ZLinkedList<MapLocation>.Node curr = list.first.next;
            ZLinkedList<MapLocation>.Node prev = list.first;
            while (curr != null) {
                if (curr.el.equals(loc)) {
                    prev.next = curr.next;
                    if (list.last == curr) {
                        list.last = prev;
                    }
                    return true;
                }
                prev = curr;
                curr = curr.next;
            }
            // we should never be here!!!
            System.err.println("Illegal ZIterableLocationSet state! Removed element not removed from ZLinkedList!");
        }
        return false;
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
        ZLinkedList<MapLocation>.Node curr = list.first;
        int i = 0;
        while (curr != null) {
            locs[i++] = curr.el;
            curr = curr.next;
        }
        return locs;
    }

    @Override
    public ZIterableLocationSet clone() {
        ZIterableLocationSet newSet = new ZIterableLocationSet();
        newSet.keys.append(keys);
        newSet.size = size;
        ZLinkedList<MapLocation>.Node curr = list.first;
        while (curr != null) {
            newSet.list.add(curr.el);
            curr = curr.next;
        }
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
