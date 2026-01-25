package Echo;

import java.util.Iterator;

/**
 * Cheap-ish array list implementation. You can mess directly with its array or use its extra stuff.
 */
public class ZArrayList<T> implements Iterable<T> {
    public T[] arr;
    public int length = 0;

    /** New array list with default capacity of 16 */
    public ZArrayList() {
        this(16);
    }

    /** New array list with an inital capacity */
    @SuppressWarnings("unchecked")
    public ZArrayList(int initialCapacity) {
        this.arr = (T[]) new Object[initialCapacity];
    }

    /** If the buffer is empty */
    public boolean isEmpty() {
        return length == 0;
    }

    /** Get item at index (unsafe) */
    public T get(int index) {
        return arr[index];
    }

    /** Get item at index, barring out-of-bounds access */
    public T getSafe(int index) {
        if (index >= length) {
            throw new IndexOutOfBoundsException();
        }
        return arr[index];
    }

    /** Set item at index (unsafe) */
    public void set(int index, T el) {
        arr[index] = el;
    }

    /** Set an item at index, barring out-of-bounds access */
    public void setSafe(int index, T el) {
        if (index >= length) {
            throw new IndexOutOfBoundsException();
        }
        arr[index] = el;
    }

    /** Add an item to the end, expanding capacity if needed */
    public boolean add(T el) {
        if (length == arr.length) {
            @SuppressWarnings("unchecked")
            T[] newArr = (T[]) new Object[arr.length * 2];
            for (int i = length; --i >= 0;) {
                newArr[i] = arr[i];
            }
            arr = newArr;
        }
        arr[length++] = el;
        return true;
    }

    /** Insert an item, expanding capacity if needed */
    public boolean add(int index, T el) {
        if (length == arr.length) {
            @SuppressWarnings("unchecked")
            T[] newArr = (T[]) new Object[arr.length * 2];
            for (int i = length; --i >= index;) {
                newArr[i + 1] = arr[i];
            }
            arr[index] = el;
            arr = newArr;
            length++;
            return true;
        }
        for (int i = length; --i >= index;) {
            arr[i + 1] = arr[i];
        }
        arr[index] = el;
        length++;
        return true;
    }

    /** Find and remove an item */
    public boolean remove(Object o) {
        for (int i = length; --i >= 0;) {
            if (o.equals(arr[i])) {
                for (int j = i; ++j < length;) {
                    arr[j - 1] = arr[j];
                }
                length--;
                return true;
            }
        }
        return false;
    }

    /** Remove an item at an index */
    public T remove(int index) {
        T ret = arr[index];
        for (int i = index; ++i < length;) {
            arr[i - 1] = arr[i];
        }
        length--;
        return ret;
    }

    /** Get the first appearance of an item */
    public int indexOf(Object o) {
        for (int i = 0; ++i < length;) {
            if (o.equals(arr[i]))
                return i;
        }
        return -1;
    }

    /** Get the last appearance of an item */
    public int lastIndexOf(Object o) {
        for (int i = length; --i >= 0;) {
            if (o.equals(arr[i]))
                return i;
        }
        return -1;
    }

    /** Check if an item is present */
    public boolean contains(Object o) {
        for (int i = length; --i >= 0;) {
            if (o.equals(arr[i]))
                return true;
        }
        return false;
    }

    /** Empty the list */
    public void clear() {
        length = 0;
    }

    /** The current length of the list */
    public int size() {
        return length;
    }

    /** Get the current capacity (max length before expansion) of the list */
    public int capacity() {
        return arr.length;
    }

    public ZArrayList<T> clone() {
        ZArrayList<T> newList = new ZArrayList<>(arr.length);
        System.arraycopy(arr, 0, newList.arr, 0, length);
        newList.length = length;
        return newList;
    }

    public Iterator<T> iterator() {
        return new ZArrayListIterator(this);
    }

    public class ZArrayListIterator implements Iterator<T> {
        public final ZArrayList<T> list;
        private final T[] arr;
        private int index = 0;
        private int length = 0;

        public ZArrayListIterator(ZArrayList<T> list) {
            this.list = list;
            arr = list.arr;
            length = list.length;
        }

        @Override
        public boolean hasNext() {
            return index < length;
        }

        @Override
        public T next() {
            return arr[index++];
        }
    }

    @Override
    public String toString() {
        StringBuilder sb = new StringBuilder();
        sb.append("[");
        int stop = length - 1;
        for (int i = -1; ++i < stop;) {
            sb.append(arr[i]).append(", ");
        }
        if (length > 0) {
            sb.append(arr[stop]);
        }
        sb.append("]");
        return sb.toString();
    }
}
