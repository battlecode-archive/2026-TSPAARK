package Echo;

import java.util.Iterator;

/**
 * Cheap-ish implementation of a ring buffer. You can mess with it directly. (but that's unsafe!)
 */
public class ZRingBuffer<T> implements Iterable<T> {
    public T[] arr;
    public int length = 0;
    public int start = 0;
    public int end = 0;

    /** New ring buffer with default capacity of 16 */
    public ZRingBuffer() {
        this(16);
    }

    /** New ring buffer with an inital capacity */
    @SuppressWarnings("unchecked")
    public ZRingBuffer(int capacity) {
        this.arr = (T[]) new Object[capacity];
    }

    /** If the buffer is empty */
    public boolean isEmpty() {
        return length == 0;
    }

    /** Get item at index (unsafe) */
    public T get(int index) {
        return arr[(start + index) % arr.length];
    }

    /** Get item at index, barring out-of-bounds access */
    public T getSafe(int index) {
        if (index >= length) {
            throw new IndexOutOfBoundsException();
        }
        return arr[(start + index) % arr.length];
    }

    /** Set item at index (unsafe) */
    public void set(int index, T el) {
        arr[(start + index) % arr.length] = el;
    }

    /** Set an item at index, barring out-of-bounds access */
    public void setSafe(int index, T el) {
        if (index >= length) {
            throw new IndexOutOfBoundsException();
        }
        arr[(start + index) % arr.length] = el;
    }

    /** Add an item to the end, expanding if needed */
    public void add(T el) {
        addEnd(el);
    }

    /** Add an item to the start, expanding if needed */
    public void addStart(T el) {
        if (length == arr.length) {
            @SuppressWarnings("unchecked")
            T[] newArr = (T[]) new Object[arr.length * 2];
            for (int i = length; --i >= 0;) {
                newArr[i + 1] = arr[(start + i) % arr.length];
            }
            arr = newArr;
            start = 0;
            end = length;
        } else {
            start = (start - 1 + arr.length) % arr.length;
        }
        arr[start] = el;
        length++;
    }

    /** Add an item to the end, expanding if needed */
    public void addEnd(T el) {
        if (length == arr.length) {
            @SuppressWarnings("unchecked")
            T[] newArr = (T[]) new Object[arr.length * 2];
            for (int i = length; --i >= 0;) {
                newArr[i] = arr[(start + i) % arr.length];
            }
            arr = newArr;
            start = 0;
            end = length;
        }
        arr[end] = el;
        end = (end + 1) % arr.length;
        length++;
    }

    /** Get and remove the item at the start */
    public T removeStart() {
        if (length == 0) {
            return null;
        }
        T el = arr[start];
        start = (start + 1) % arr.length;
        length--;
        return el;
    }

    /** Get and remove the item at the end */
    public T removeEnd() {
        if (length == 0) {
            return null;
        }
        T el = arr[end];
        end = (end - 1 + arr.length) % arr.length;
        length--;
        return el;
    }

    /** Get the item at the start */
    public T peekStart() {
        return arr[start];
    }

    /** Get the item at the end */
    public T peekEnd() {
        return arr[(end - 1 + arr.length) % arr.length];
    }

    /** Add an element to the end like a stack */
    public void push(T el) {
        addEnd(el);
    }

    /** Remove an element from the end like a stack */
    public T pop() {
        return removeEnd();
    }

    /** Add an element to the end like a queue */
    public void offer(T el) {
        addEnd(el);
    }

    /** Remove an element from the start like a queue */
    public T poll() {
        return removeStart();
    }

    /** Get the first appearance of an item */
    public int indexOf(Object o) {
        for (int i = 0; ++i < length;) {
            if (o.equals(arr[(start + i) % arr.length]))
                return i;
        }
        return -1;
    }

    /** Get the last appearance of an item */
    public int lastIndexOf(Object o) {
        for (int i = length; --i >= 0;) {
            if (o.equals(arr[(start + i) % arr.length]))
                return i;
        }
        return -1;
    }

    /** Check if an item is present */
    public boolean contains(Object o) {
        for (int i = length; --i >= 0;) {
            if (o.equals(arr[(start + i) % arr.length]))
                return true;
        }
        return false;
    }

    /** Empty the list */
    public void clear() {
        length = 0;
        start = 0;
        end = 0;
    }

    /** The current length of the list */
    public int size() {
        return length;
    }

    /** Get the current capacity (max length before expansion) of the list */
    public int capacity() {
        return arr.length;
    }

    public Iterator<T> iterator() {
        return new ZRingBufferIterator(this);
    }

    public class ZRingBufferIterator implements Iterator<T> {
        public final ZRingBuffer<T> list;
        public final T[] arr;
        private int index = 0;
        private int indexEnd;

        public ZRingBufferIterator(ZRingBuffer<T> list) {
            this.list = list;
            arr = list.arr;
            index = list.start;
            indexEnd = list.length + list.start;
        }

        @Override
        public boolean hasNext() {
            return index < indexEnd;
        }

        @Override
        public T next() {
            T el = arr[index++ % arr.length];
            return el;
        }
    }
}
