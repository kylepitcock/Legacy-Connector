package org.kylepitcock.legacyconnector.core.pack;

import java.util.Collection;
import java.util.Map;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** A prefix-factored regular expression matching exactly one of a set of literal strings. */
final class ExactRegexAlternation {
    private static final class Node {
        final Map<Character, Node> children = new TreeMap<>();
        boolean terminal;
    }

    private ExactRegexAlternation() {}

    static String of(Collection<String> values) {
        Node root = new Node();
        for (String value : values) {
            // Avoid deep regex/Java recursion for adversarial prefix chains and preserve
            // Pattern.quote's handling of supplementary characters in unexpected file names.
            if (value.length() > 128 || value.chars().anyMatch(c -> Character.isSurrogate((char) c))) return null;
            Node node = root;
            for (int i = 0; i < value.length(); i++) node = node.children.computeIfAbsent(value.charAt(i), k -> new Node());
            node.terminal = true;
        }
        StringBuilder out = new StringBuilder();
        append(root, out);
        return out.toString();
    }

    private static void append(Node node, StringBuilder out) {
        StringBuilder literal = new StringBuilder();
        while (!node.terminal && node.children.size() == 1) {
            var next = node.children.entrySet().iterator().next();
            literal.append(next.getKey());
            node = next.getValue();
        }
        if (!literal.isEmpty()) out.append(Pattern.quote(literal.toString()));
        if (node.children.isEmpty()) return;
        out.append("(?:");
        boolean first = true;
        for (var entry : node.children.entrySet()) {
            if (!first) out.append('|');
            first = false;
            out.append(Pattern.quote(entry.getKey().toString()));
            append(entry.getValue(), out);
        }
        out.append(')');
        if (node.terminal) out.append('?');
    }
}
