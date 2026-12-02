package dev.zukisa.taxiroutes.ds;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;

/**
 * A hash table using separate chaining.
 *
 * <p>Each bucket holds a singly linked list of entries. When the number of entries
 * exceeds {@code capacity * LOAD_FACTOR}, the bucket array doubles and every entry is
 * rehashed, which keeps chains short. Capacity is always a power of two so the bucket
 * index is a cheap bit mask instead of a modulo.
 *
 * <p>Complexity: get / put / remove are O(1) on average, O(n) in the worst case
 * (every key in one bucket). Resizing is O(n) but happens rarely enough that put is
 * amortised O(1).
 */
public final class HashTable<K, V> {

    private static final int DEFAULT_CAPACITY = 16;
    private static final double LOAD_FACTOR = 0.75;

    private static final class Node<K, V> {
        final K key;
        final int hash;
        V value;
        Node<K, V> next;

        Node(K key, int hash, V value, Node<K, V> next) {
            this.key = key;
            this.hash = hash;
            this.value = value;
            this.next = next;
        }
    }

    private Node<K, V>[] buckets;
    private int size;

    public HashTable() {
        this(DEFAULT_CAPACITY);
    }

    public HashTable(int initialCapacity) {
        if (initialCapacity < 1) throw new IllegalArgumentException("capacity must be positive");
        int capacity = 1;
        while (capacity < initialCapacity) capacity <<= 1;
        buckets = newArray(capacity);
    }

    @SuppressWarnings("unchecked")
    private static <K, V> Node<K, V>[] newArray(int capacity) {
        return (Node<K, V>[]) new Node[capacity];
    }

    /** Spread the high bits into the low bits, so keys whose hashes differ only in high bits still spread out. */
    private static int hash(Object key) {
        int h = Objects.requireNonNull(key, "keys may not be null").hashCode();
        return h ^ (h >>> 16);
    }

    private int indexFor(int hash, int capacity) {
        return hash & (capacity - 1);
    }

    public V get(K key) {
        int h = hash(key);
        for (Node<K, V> n = buckets[indexFor(h, buckets.length)]; n != null; n = n.next) {
            if (n.hash == h && n.key.equals(key)) return n.value;
        }
        return null;
    }

    public V getOrDefault(K key, V fallback) {
        V v = get(key);
        return v != null ? v : fallback;
    }

    public boolean containsKey(K key) {
        return get(key) != null;
    }

    /** Insert or replace. Returns the previous value, or null. Null values are not allowed. */
    public V put(K key, V value) {
        Objects.requireNonNull(value, "values may not be null");
        int h = hash(key);
        int i = indexFor(h, buckets.length);
        for (Node<K, V> n = buckets[i]; n != null; n = n.next) {
            if (n.hash == h && n.key.equals(key)) {
                V old = n.value;
                n.value = value;
                return old;
            }
        }
        buckets[i] = new Node<>(key, h, value, buckets[i]);
        if (++size > buckets.length * LOAD_FACTOR) resize();
        return null;
    }

    public V remove(K key) {
        int h = hash(key);
        int i = indexFor(h, buckets.length);
        Node<K, V> prev = null;
        for (Node<K, V> n = buckets[i]; n != null; prev = n, n = n.next) {
            if (n.hash == h && n.key.equals(key)) {
                if (prev == null) buckets[i] = n.next;
                else prev.next = n.next;
                size--;
                return n.value;
            }
        }
        return null;
    }

    private void resize() {
        Node<K, V>[] old = buckets;
        Node<K, V>[] grown = newArray(old.length * 2);
        for (Node<K, V> head : old) {
            for (Node<K, V> n = head; n != null; ) {
                Node<K, V> next = n.next;
                int i = indexFor(n.hash, grown.length);
                n.next = grown[i];
                grown[i] = n;
                n = next;
            }
        }
        buckets = grown;
    }

    public int size() {
        return size;
    }

    public boolean isEmpty() {
        return size == 0;
    }

    /** Current number of buckets (exposed for tests of the resize behaviour). */
    int capacity() {
        return buckets.length;
    }

    public void forEach(BiConsumer<K, V> action) {
        for (Node<K, V> head : buckets) {
            for (Node<K, V> n = head; n != null; n = n.next) action.accept(n.key, n.value);
        }
    }

    public List<K> keys() {
        List<K> out = new ArrayList<>(size);
        forEach((k, v) -> out.add(k));
        return out;
    }

    public List<V> values() {
        List<V> out = new ArrayList<>(size);
        forEach((k, v) -> out.add(v));
        return out;
    }
}
