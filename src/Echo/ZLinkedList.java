package Echo;

import java.util.Iterator;

/**
 * Cheap-ish singly linked list implementation. You can mess directly with its nodes or use the
 * extra stuff (which uses more bytecode).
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
    public int length = 0;

    /** New empty linked list */
    public ZLinkedList() {}

    /** If the list is empty */
    public boolean isEmpty() {
        return first == null;
    }

    /** Reset the list to contain only this element */
    public void init(T el) {
        first = last = new Node(el);
        length = 1;
    }

    /** Append element to the end of the list (will bork if empty) */
    public boolean append(T el) {
        last.next = new Node(el);
        last = last.next;
        length++;
        return true;
    }

    /** Add element to the end of the list (doesn't bork but more bytecode) */
    public boolean add(T el) {
        if (last == null) {
            first = last = new Node(el);
            length = 1;
        } else {
            last.next = new Node(el);
            last = last.next;
            length++;
        }
        return true;
    }

    /** Add element to the beginning of the list */
    public boolean addStart(T el) {
        Node newFirst = new Node(el);
        newFirst.next = first;
        first = newFirst;
        if (last == null) {
            last = first;
        }
        length++;
        return true;
    }

    /** Remove the element at the beginning of the list */
    public T removeStart() {
        if (first == null) {
            return null;
        }
        T ret = first.el;
        first = first.next;
        length--;
        if (first == null) {
            last = null;
        }
        return ret;
    }

    /** Get the first element */
    public T peekStart() {
        return first != null ? first.el : null;
    }

    /** Get the last element */
    public T peekEnd() {
        return last != null ? last.el : null;
    }

    /** Add element to the end like a queue */
    public boolean offer(T el) {
        return add(el);
    }

    /** Remove the first element like a queue */
    public T poll() {
        return removeStart();
    }

    /** Add element to the beginning like a stack */
    public boolean push(T el) {
        return addStart(el);
    }

    /** Remove the first element like a stack */
    public T pop() {
        return removeStart();
    }

    /** Empty the list */
    public void clear() {
        first = last = null;
        length = 0;
    }

    /** The current length of the list */
    public int size() {
        return length;
    }

    @Override
    public Iterator<T> iterator() {
        return new ZLinkedListIterator(this);
    }

    public class ZLinkedListIterator implements Iterator<T> {
        public final ZLinkedList<T> list;
        private Node next;

        public ZLinkedListIterator(ZLinkedList<T> list) {
            this.list = list;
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

    @Override
    public String toString() {
        Node curr = first;
        if (curr == null)
            return "[]";
        StringBuilder sb = new StringBuilder();
        sb.append('[');
        for (;;) {
            sb.append(curr.el);
            curr = curr.next;
            if (curr == null)
                break;
            sb.append(", ");
        }
        sb.append(']');
        return sb.toString();
    }
}
