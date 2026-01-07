package Vesta_v0_nav;

import java.util.Iterator;

/**
 * Cheap-ish linked list implementation. You can mess directly with its nodes or use the extra stuff
 */
public class ZLinkedList<T> implements Iterable<T> {
    /** Internal node (just use these if you need to optimize bytecode) */
    public class Node {
        public T el;
        public Node next;

        public Node(T obj) {
            el = obj;
        }
    }

    public Node first;
    public Node last;
    public int length;

    /** Empty? */
    public boolean isEmpty() {
        return first == null;
    }

    /** Reset the list to contain only this element */
    public void init(T el) {
        first = last = new Node(el);
        length = 1;
    }

    /** Append element to the end of the list (will bork if empty) */
    public void append(T el) {
        last.next = new Node(el);
        last = last.next;
        length++;
    }

    /** Add element to the end of the list (doesn't bork but more bytecode) */
    public void add(T el) {
        if (last == null) {
            first = last = new Node(el);
            length = 1;
        } else {
            last.next = new Node(el);
            last = last.next;
            length++;
        }
    }

    /** Empty the list */
    public void clear() {
        first = last = null;
        length = 0;
    }

    /**Its the length */
    public int size() {
        return length;
    }

    @Override
    public Iterator<T> iterator() {
        return new ZLinkedListIterator(this);
    }

    public class ZLinkedListIterator implements Iterator<T> {
        public Node next;

        public ZLinkedListIterator(ZLinkedList<T> list) {
            next = list.first;
        }

        @Override
        public boolean hasNext() {
            return next != null;
        }

        @Override
        public T next() {
            T ret = next.el;
            next = next.next;
            return ret;
        }
    }
}
