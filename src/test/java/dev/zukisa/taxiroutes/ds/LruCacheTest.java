package dev.zukisa.taxiroutes.ds;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class LruCacheTest {

    @Test
    void evictsTheLeastRecentlyUsedEntry() {
        LruCache<String, Integer> c = new LruCache<>(2);
        c.put("a", 1);
        c.put("b", 2);
        c.get("a");      // "a" is now the most recently used
        c.put("c", 3);   // so "b" is evicted
        assertNull(c.get("b"));
        assertEquals(1, c.get("a"));
        assertEquals(3, c.get("c"));
        assertEquals(1, c.stats().evictions());
    }

    @Test
    void updatingAKeyRefreshesIt() {
        LruCache<String, Integer> c = new LruCache<>(2);
        c.put("a", 1);
        c.put("b", 2);
        c.put("a", 10);
        c.put("c", 3);
        assertEquals(10, c.get("a"));
        assertNull(c.get("b"));
    }

    @Test
    void tracksRecencyOrder() {
        LruCache<Integer, String> c = new LruCache<>(3);
        c.put(1, "one");
        c.put(2, "two");
        c.put(3, "three");
        c.get(1);
        assertEquals(List.of(1, 3, 2), c.keysByRecency());
    }

    @Test
    void countsHitsAndMisses() {
        LruCache<String, String> c = new LruCache<>(4);
        c.put("k", "v");
        c.get("k");
        c.get("k");
        c.get("nope");
        LruCache.Stats s = c.stats();
        assertEquals(2, s.hits());
        assertEquals(1, s.misses());
        assertEquals(2.0 / 3, s.hitRate(), 1e-9);
    }

    @Test
    void neverExceedsCapacity() {
        LruCache<Integer, Integer> c = new LruCache<>(50);
        for (int i = 0; i < 1000; i++) c.put(i, i);
        assertEquals(50, c.size());
        assertEquals(999, c.get(999));
        assertNull(c.get(0));
    }
}
