package dev.zukisa.taxiroutes.ds;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

/**
 * A prefix tree for autocomplete.
 *
 * <p>Each node maps a character to a child node (using our {@link HashTable}, so
 * any alphabet works: "Khayelitsha", "Bo-Kaap", "Muizenberg"). A word can be
 * reachable from several keys: "Cape Town CBD" is indexed under "cape town cbd"
 * and also under each later word ("town cbd", "cbd"), so typing "cbd" still finds it.
 *
 * <p>Complexity: insert is O(L) for a key of length L; a prefix lookup is O(P) to
 * reach the prefix node plus O(M) to collect the M matches below it.
 */
public final class Trie<V> {

    private static final class Node<V> {
        final HashTable<Character, Node<V>> children = new HashTable<>(4);
        final List<V> values = new ArrayList<>(1);
    }

    private final Node<V> root = new Node<>();
    private int keys;

    private static String normalise(String s) {
        return s.toLowerCase(Locale.ROOT).trim();
    }

    /** Index a value under a key. The same value can be stored under several keys. */
    public void insert(String key, V value) {
        Node<V> node = root;
        for (char c : normalise(key).toCharArray()) {
            Node<V> next = node.children.get(c);
            if (next == null) {
                next = new Node<>();
                node.children.put(c, next);
            }
            node = next;
        }
        if (!node.values.contains(value)) {
            node.values.add(value);
            keys++;
        }
    }

    /** Index a value under its full name and under every word after the first. */
    public void insertAllWords(String name, V value) {
        String[] words = normalise(name).split("[\\s\\-/()]+");
        for (int i = 0; i < words.length; i++) {
            if (words[i].isEmpty()) continue;
            insert(String.join(" ", java.util.Arrays.copyOfRange(words, i, words.length)), value);
        }
    }

    /** Up to {@code limit} distinct values whose key starts with the prefix, in the given order. */
    public List<V> startsWith(String prefix, int limit, Comparator<V> order) {
        Node<V> node = root;
        for (char c : normalise(prefix).toCharArray()) {
            node = node.children.get(c);
            if (node == null) return List.of();
        }
        List<V> found = new ArrayList<>();
        collect(node, found);
        found.sort(order);
        return found.size() > limit ? found.subList(0, limit) : found;
    }

    private void collect(Node<V> node, List<V> out) {
        for (V v : node.values) if (!out.contains(v)) out.add(v);
        node.children.forEach((c, child) -> collect(child, out));
    }

    public boolean containsKey(String key) {
        Node<V> node = root;
        for (char c : normalise(key).toCharArray()) {
            node = node.children.get(c);
            if (node == null) return false;
        }
        return !node.values.isEmpty();
    }

    public int keyCount() {
        return keys;
    }
}
