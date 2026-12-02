package dev.zukisa.taxiroutes.ds;

import org.junit.jupiter.api.Test;

import java.util.Comparator;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class TrieTest {

    private final Comparator<String> alpha = Comparator.naturalOrder();

    @Test
    void findsByPrefixIgnoringCase() {
        Trie<String> t = new Trie<>();
        t.insert("Khayelitsha", "Khayelitsha");
        t.insert("Kuils River", "Kuils River");
        t.insert("Langa", "Langa");
        assertEquals(List.of("Khayelitsha", "Kuils River"), t.startsWith("k", 10, alpha));
        assertEquals(List.of("Khayelitsha"), t.startsWith("KHAY", 10, alpha));
        assertEquals(List.of(), t.startsWith("x", 10, alpha));
    }

    @Test
    void indexesEveryWordOfAName() {
        Trie<String> t = new Trie<>();
        t.insertAllWords("Cape Town CBD (Station Deck)", "cbd");
        assertEquals(List.of("cbd"), t.startsWith("cbd", 5, alpha));
        assertEquals(List.of("cbd"), t.startsWith("station", 5, alpha));
        assertEquals(List.of("cbd"), t.startsWith("town c", 5, alpha));
    }

    @Test
    void returnsEachValueOnceAndRespectsTheLimit() {
        Trie<String> t = new Trie<>();
        t.insertAllWords("Mitchells Plain Town Centre", "mp");
        t.insert("Mowbray", "mowbray");
        t.insert("Muizenberg", "muizenberg");
        assertEquals(List.of("mowbray", "mp"), t.startsWith("m", 2, alpha));
        assertEquals(1, t.startsWith("mitchells", 10, alpha).size());
    }

    @Test
    void containsKeyMatchesWholeKeysOnly() {
        Trie<String> t = new Trie<>();
        t.insert("bellville", "b");
        assertTrue(t.containsKey("Bellville"));
        assertFalse(t.containsKey("bell"));
    }
}
