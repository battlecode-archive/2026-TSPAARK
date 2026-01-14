package Charlie_Stable;

import java.util.Iterator;

import Charlie.ZLinkedList;
import Charlie.ZLocationSet;
import battlecode.common.MapLocation;

/**
 * StringBuilder location set with fast iteration. Fast contains/add/iteration with slow remove/indexing.
 */
public class ZIterableLocationSet extends Charlie.ZLocationSet {
    public final Charlie.ZLinkedList<MapLocation> list;

    public ZIterableLocationSet() {
        super();
        list = new Charlie.ZLinkedList<>();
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
            Charlie.ZLinkedList<MapLocation>.Node curr = list.first.next;
            Charlie.ZLinkedList<MapLocation>.Node prev = list.first;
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
            Charlie.ZLinkedList<MapLocation>.Node curr = list.first.next;
            Charlie.ZLinkedList<MapLocation>.Node prev = list.first;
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
    public Iterator<MapLocation> iterator() {
        return list.iterator();
    }
}