package dev.zukisa.taxiroutes.ds;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class MinHeapTest {

    @Test
    void popsInPriorityOrder() {
        MinHeap<String> h = new MinHeap<>();
        h.push("c", 3);
        h.push("a", 1);
        h.push("d", 4);
        h.push("b", 2);
        assertEquals("a", h.peek());
        assertEquals(List.of("a", "b", "c", "d"), List.of(h.pop(), h.pop(), h.pop(), h.pop()));
        assertTrue(h.isEmpty());
    }

    @Test
    void decreaseKeyMovesAnItemUp() {
        MinHeap<String> h = new MinHeap<>();
        h.push("a", 5);
        h.push("b", 6);
        h.push("c", 7);
        h.decreaseKey("c", 1);
        assertEquals("c", h.pop());
        assertEquals("a", h.pop());
    }

    @Test
    void pushOrDecreaseOnlyEverLowers() {
        MinHeap<String> h = new MinHeap<>();
        h.pushOrDecrease("a", 5);
        h.pushOrDecrease("a", 9); // ignored: higher
        h.pushOrDecrease("a", 2);
        assertEquals(2, h.peekPriority());
        assertEquals(1, h.size());
    }

    @Test
    void sortsRandomNumbersLikeASort() {
        Random rnd = new Random(42);
        MinHeap<Integer> h = new MinHeap<>();
        List<Integer> values = new ArrayList<>();
        for (int i = 0; i < 2000; i++) {
            int v = rnd.nextInt(1_000_000);
            if (!h.contains(v)) {
                h.push(v, v);
                values.add(v);
            }
        }
        values.sort(null);
        List<Integer> popped = new ArrayList<>();
        while (!h.isEmpty()) popped.add(h.pop());
        assertEquals(values, popped);
    }

    @Test
    void rejectsBadOperations() {
        MinHeap<String> h = new MinHeap<>();
        assertThrows(NoSuchElementException.class, h::pop);
        h.push("a", 1);
        assertThrows(IllegalArgumentException.class, () -> h.push("a", 2));
        assertThrows(IllegalArgumentException.class, () -> h.decreaseKey("a", 5));
        assertThrows(NoSuchElementException.class, () -> h.decreaseKey("zzz", 0));
    }
}
