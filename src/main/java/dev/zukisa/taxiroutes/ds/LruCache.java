package dev.zukisa.taxiroutes.ds;

import java.util.Objects;

/**
 * A least-recently-used cache with a fixed capacity.
 *
 * <p>Two structures work together:
 * <ul>
 *   <li>a {@link HashTable} from key to list node, for O(1) lookup, and</li>
 *   <li>a doubly linked list ordered from most to least recently used, for O(1)
 *       "move to front" and "evict from the back".</li>
 * </ul>
 * Sentinel head and tail nodes remove every null check from the list operations.
 *
 * <p>Thread safety: methods are {@code synchronized}, because the web server
 * handles requests on several threads.
 */
public final class LruCache<K, V> {

    private static final class Node<K, V> {
        K key;
        V value;
        Node<K, V> prev;
        Node<K, V> next;
    }

    private final int capacity;
    private final HashTable<K, Node<K, V>> index;
    private final Node<K, V> head = new Node<>(); // most recently used side
    private final Node<K, V> tail = new Node<>(); // least recently used side
    private long hits;
    private long misses;
    private long evictions;

    public LruCache(int capacity) {
        if (capacity < 1) throw new IllegalArgumentException("capacity must be positive");
        this.capacity = capacity;
        this.index = new HashTable<>(capacity * 2);
        head.next = tail;
        tail.prev = head;
    }

    public synchronized V get(K key) {
        Node<K, V> node = index.get(key);
        if (node == null) {
            misses++;
            return null;
        }
        hits++;
        moveToFront(node);
        return node.value;
    }

    public synchronized void put(K key, V value) {
        Objects.requireNonNull(value, "values may not be null");
        Node<K, V> node = index.get(key);
        if (node != null) {
            node.value = value;
            moveToFront(node);
            return;
        }
        if (index.size() == capacity) {
            Node<K, V> lru = tail.prev;
            unlink(lru);
            index.remove(lru.key);
            evictions++;
        }
        node = new Node<>();
        node.key = key;
        node.value = value;
        linkAfterHead(node);
        index.put(key, node);
    }

    private void moveToFront(Node<K, V> node) {
        unlink(node);
        linkAfterHead(node);
    }

    private void unlink(Node<K, V> node) {
        node.prev.next = node.next;
        node.next.prev = node.prev;
    }

    private void linkAfterHead(Node<K, V> node) {
        node.next = head.next;
        node.prev = head;
        head.next.prev = node;
        head.next = node;
    }

    public synchronized int size() {
        return index.size();
    }

    public int capacity() {
        return capacity;
    }

    public synchronized Stats stats() {
        return new Stats(index.size(), capacity, hits, misses, evictions);
    }

    /** Keys from most to least recently used (for tests and the stats page). */
    public synchronized java.util.List<K> keysByRecency() {
        java.util.List<K> out = new java.util.ArrayList<>();
        for (Node<K, V> n = head.next; n != tail; n = n.next) out.add(n.key);
        return out;
    }

    public record Stats(int size, int capacity, long hits, long misses, long evictions) {
        public double hitRate() {
            long total = hits + misses;
            return total == 0 ? 0 : (double) hits / total;
        }
    }
}
