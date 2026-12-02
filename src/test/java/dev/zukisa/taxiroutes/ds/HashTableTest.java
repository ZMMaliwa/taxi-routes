package dev.zukisa.taxiroutes.ds;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class HashTableTest {

    @Test
    void putGetAndReplace() {
        HashTable<String, Integer> t = new HashTable<>();
        assertNull(t.put("a", 1));
        assertEquals(1, t.put("a", 2));
        assertEquals(2, t.get("a"));
        assertEquals(1, t.size());
        assertNull(t.get("missing"));
        assertEquals(7, t.getOrDefault("missing", 7));
    }

    @Test
    void removeFromTheMiddleOfAChain() {
        // Capacity 1 forces every key into the same bucket chain.
        HashTable<String, Integer> t = new HashTable<>(1);
        t.put("a", 1);
        t.put("b", 2);
        t.put("c", 3);
        assertEquals(2, t.remove("b"));
        assertNull(t.remove("b"));
        assertEquals(1, t.get("a"));
        assertEquals(3, t.get("c"));
        assertEquals(2, t.size());
    }

    @Test
    void growsAndKeepsEveryEntry() {
        HashTable<Integer, Integer> t = new HashTable<>(2);
        for (int i = 0; i < 10_000; i++) t.put(i, i * i);
        assertEquals(10_000, t.size());
        assertTrue(t.capacity() >= 10_000 / 0.75, "should have resized");
        for (int i = 0; i < 10_000; i++) assertEquals(i * i, t.get(i));
    }

    @Test
    void handlesKeysWithCollidingHashCodes() {
        // "Aa" and "BB" famously share a hashCode in Java.
        HashTable<String, String> t = new HashTable<>();
        t.put("Aa", "first");
        t.put("BB", "second");
        assertEquals("first", t.get("Aa"));
        assertEquals("second", t.get("BB"));
    }

    @Test
    void rejectsNulls() {
        HashTable<String, String> t = new HashTable<>();
        assertThrows(NullPointerException.class, () -> t.put(null, "x"));
        assertThrows(NullPointerException.class, () -> t.put("x", null));
    }

    @Test
    void keysAndValuesListEverything() {
        HashTable<String, Integer> t = new HashTable<>();
        t.put("x", 1);
        t.put("y", 2);
        assertEquals(2, t.keys().size());
        assertTrue(t.keys().contains("x") && t.keys().contains("y"));
        assertEquals(3, t.values().stream().mapToInt(Integer::intValue).sum());
    }
}
