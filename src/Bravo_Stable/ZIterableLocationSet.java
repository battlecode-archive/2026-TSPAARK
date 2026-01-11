package Bravo_Stable;

import battlecode.common.MapLocation;

import java.util.Iterator;

public class ZIterableLocationSet implements Iterable<MapLocation> {
    public StringBuilder keys;
    public final ZLinkedList<MapLocation> list;

    public ZIterableLocationSet() {
        keys = new StringBuilder();
        list = new ZLinkedList<>();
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

    public boolean remove(int x, int y) {
        String key = "^" + (char) x + (char) y;
        int index;
        if ((index = keys.indexOf(key)) >= 0) {
            keys.delete(index, index + 3);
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