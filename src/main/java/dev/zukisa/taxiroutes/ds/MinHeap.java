package dev.zukisa.taxiroutes.ds;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;

/**
 * An indexed binary min-heap: a priority queue that also supports
 * {@code decreaseKey}, which Dijkstra's algorithm needs.
 *
 * <p>The heap lives in an array where the children of slot {@code i} are
 * {@code 2i + 1} and {@code 2i + 2}. A {@link HashTable} remembers each item's
 * slot, so an item's priority can be lowered in O(log n) instead of searching
 * for it in O(n).
 *
 * <p>Complexity: push, pop and decreaseKey are O(log n); peek and contains are O(1).
 */
public final class MinHeap<T> {

    private record Entry<T>(T item, double priority) {}

    private final List<Entry<T>> heap = new ArrayList<>();
    private final HashTable<T, Integer> position = new HashTable<>();

    public void push(T item, double priority) {
        if (position.containsKey(item)) throw new IllegalArgumentException("already in heap: " + item);
        heap.add(new Entry<>(item, priority));
        position.put(item, heap.size() - 1);
        siftUp(heap.size() - 1);
    }

    /** Insert, or lower the priority if the item is already present with a higher one. */
    public void pushOrDecrease(T item, double priority) {
        Integer i = position.get(item);
        if (i == null) push(item, priority);
        else if (priority < heap.get(i).priority()) decreaseKey(item, priority);
    }

    public void decreaseKey(T item, double priority) {
        Integer i = position.get(item);
        if (i == null) throw new NoSuchElementException("not in heap: " + item);
        if (priority > heap.get(i).priority()) throw new IllegalArgumentException("new priority is higher");
        heap.set(i, new Entry<>(item, priority));
        siftUp(i);
    }

    public T pop() {
        if (heap.isEmpty()) throw new NoSuchElementException("heap is empty");
        T top = heap.get(0).item();
        Entry<T> last = heap.remove(heap.size() - 1);
        position.remove(top);
        if (!heap.isEmpty()) {
            heap.set(0, last);
            position.put(last.item(), 0);
            siftDown(0);
        }
        return top;
    }

    public T peek() {
        if (heap.isEmpty()) throw new NoSuchElementException("heap is empty");
        return heap.get(0).item();
    }

    public double peekPriority() {
        if (heap.isEmpty()) throw new NoSuchElementException("heap is empty");
        return heap.get(0).priority();
    }

    public boolean contains(T item) {
        return position.containsKey(item);
    }

    public int size() {
        return heap.size();
    }

    public boolean isEmpty() {
        return heap.isEmpty();
    }

    private void siftUp(int i) {
        while (i > 0) {
            int parent = (i - 1) / 2;
            if (heap.get(i).priority() >= heap.get(parent).priority()) return;
            swap(i, parent);
            i = parent;
        }
    }

    private void siftDown(int i) {
        int n = heap.size();
        while (true) {
            int left = 2 * i + 1, right = left + 1, smallest = i;
            if (left < n && heap.get(left).priority() < heap.get(smallest).priority()) smallest = left;
            if (right < n && heap.get(right).priority() < heap.get(smallest).priority()) smallest = right;
            if (smallest == i) return;
            swap(i, smallest);
            i = smallest;
        }
    }

    private void swap(int a, int b) {
        Entry<T> ea = heap.get(a), eb = heap.get(b);
        heap.set(a, eb);
        heap.set(b, ea);
        position.put(eb.item(), a);
        position.put(ea.item(), b);
    }
}
