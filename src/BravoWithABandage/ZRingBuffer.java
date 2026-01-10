package BravoWithABandage;

import java.util.Iterator;

public class ZRingBuffer<T> implements Iterable<T> {
    public T[] arr;
    public int length = 0;
    public int start = 0;
    public int end = 0;

    public ZRingBuffer() {
        this(16);
    }

    @SuppressWarnings("unchecked")
    public ZRingBuffer(int capacity) {
        this.arr = (T[]) new Object[capacity];
    }

    public boolean isEmpty() {
        return length == 0;
    }

    public T get(int index) {
        return arr[(start + index) % arr.length];
    }

    public T getSafe(int index) {
        if (index >= length) {
            throw new IndexOutOfBoundsException();
        }
        return arr[(start + index) % arr.length];
    }

    public void set(int index, T el) {
        arr[(start + index) % arr.length] = el;
    }

    public void setSafe(int index, T el) {
        if (index >= length) {
            throw new IndexOutOfBoundsException();
        }
        arr[(start + index) % arr.length] = el;
    }

    public void add(T el) {
        addEnd(el);
    }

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

    public T removeStart() {
        if (length == 0) {
            return null;
        }
        T el = arr[start];
        start = (start + 1) % arr.length;
        length--;
        return el;
    }

    public T removeEnd() {
        if (length == 0) {
            return null;
        }
        T el = arr[end];
        end = (end - 1 + arr.length) % arr.length;
        length--;
        return el;
    }

    public T peekStart() {
        return arr[start];
    }

    public T peekEnd() {
        return arr[(end - 1 + arr.length) % arr.length];
    }

    public void push(T el) {
        addEnd(el);
    }

    public T pop() {
        return removeEnd();
    }

    public void offer(T el) {
        addEnd(el);
    }

    public T poll() {
        return removeStart();
    }

    public int size() {
        return length;
    }

    public int capacity() {
        return arr.length;
    }

    public Iterator<T> iterator() {
        return new ZRingBufferIterator(this);
    }

    public class ZRingBufferIterator implements Iterator<T> {
        public T[] arr;
        public int index;
        public int end;

        public ZRingBufferIterator(ZRingBuffer<T> list) {
            arr = list.arr;
            index = list.start;
            end = list.end;
        }

        @Override
        public boolean hasNext() {
            return index != end;
        }

        @Override
        public T next() {
            T el = arr[index];
            index = (index + 1) % arr.length;
            return el;
        }
    }
}
