package Vesta_v0_nav;

import java.util.Iterator;

/**
 * Cheap-ish array list implementation. You can mess directly with its array or use its extra stuff
 */
public class ZArrayList<T> implements Iterable<T> {
    public T[] arr;
    public int length = 0;

    public ZArrayList() {
        this(16);
    }

    @SuppressWarnings("unchecked")
    public ZArrayList(int initialCapacity) {
        this.arr = (T[]) new Object[initialCapacity];
    }

    public boolean isEmpty() {
        return length == 0;
    }

    public T get(int index) {
        return arr[index];
    }

    public void set(int index, T el) {
        arr[index] = el;
    }

    public boolean add(T el) {
        if (length == arr.length) {
            @SuppressWarnings("unchecked")
            T[] newArr = (T[]) new Object[arr.length * 2];
            for (int i = length - 1; i >= 0; --i) {
                newArr[i] = arr[i];
            }
            arr = newArr;
        }
        arr[length++] = el;
        return true;
    }

    public boolean remove(Object o) {
        for (int i = length - 1; i >= 0; --i) {
            if (arr[i] == o) {
                for (int j = i; j < length - 1; ++j) {
                    arr[j] = arr[j + 1];
                }
                length--;
                return true;
            }
        }
        return false;
    }

    public void add(int index, T el) {
        if (length == arr.length) {
            @SuppressWarnings("unchecked")
            T[] newArr = (T[]) new Object[arr.length * 2];
            for (int i = length - 1; i >= index; --i) {
                newArr[i + 1] = arr[i];
            }
            arr[index] = el;
            arr = newArr;
            length++;
            return;
        }
        for (int i = length - 1; i >= index; --i) {
            arr[i + 1] = arr[i];
        }
        arr[index] = el;
        length++;
    }

    public T remove(int index) {
        T ret = arr[index];
        length--;
        for (int i = index; i < length; ++i) {
            arr[i] = arr[i + 1];
        }
        return ret;
    }

    public int lastIndexOf(Object o) {
        for (int i = length - 1; i >= 0; --i) {
            if (arr[i] == o)
                return i;
        }
        return -1;
    }

    public boolean contains(Object o) {
        for (int i = length - 1; i >= 0; --i) {
            if (arr[i] == o)
                return true;
        }
        return false;
    }

    public void clear() {
        length = 0;
    }

    public int size() {
        return length;
    }

    public int capacity() {
        return arr.length;
    }

    public Iterator<T> iterator() {
        return new ZArrayListIterator(this);
    }
    
    public class ZArrayListIterator implements Iterator<T> {
        public T[] arr;
        public int index = 0;

        public ZArrayListIterator(ZArrayList<T> list) {
            arr = list.arr;
        }

        @Override
        public boolean hasNext() {
            return index < arr.length;
        }

        @Override
        public T next() {
            return arr[index++];
        }
    }
}
