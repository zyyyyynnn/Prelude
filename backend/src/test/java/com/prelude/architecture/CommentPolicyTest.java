package com.prelude.architecture;

import com.github.javaparser.ParserConfiguration;
import com.github.javaparser.Range;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.comments.Comment;
import com.github.javaparser.ast.comments.JavadocComment;
import com.github.javaparser.ast.comments.LineComment;
import com.github.javaparser.ast.expr.AnnotationExpr;
import org.junit.jupiter.api.Test;
import com.fasterxml.jackson.annotation.JsonProperty;
import tools.jackson.databind.ObjectMapper;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

class CommentPolicyTest {

    private static final ObjectMapper JSON = new ObjectMapper();

    @Test
    void everyJavaCommentIsAnExplicitPolicyException() throws Exception {
        Path root = repositoryRoot();
        Policy policy = JSON.readValue(root.resolve("comment-policy.json").toFile(), Policy.class);
        Map<String, PolicyEntry> allowed = new HashMap<>();
        for (PolicyEntry entry : policy.allowed()) {
            if (entry.file().endsWith(".java") || entry.file().endsWith(".sql")) {
                allowed.put(key(entry.file(), entry.kind(), entry.textHash()), entry);
            }
        }

        List<String> violations = new ArrayList<>();
        Set<String> observed = new HashSet<>();
        StaticJavaParser.setConfiguration(new ParserConfiguration()
            .setLanguageLevel(ParserConfiguration.LanguageLevel.JAVA_21));
        try (Stream<Path> paths = Files.walk(root.resolve("backend/src"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".java")).sorted().toList()) {
                String source = Files.readString(path, StandardCharsets.UTF_8);
                int[] lineStarts = lineStarts(source);
                String file = root.relativize(path).toString().replace('\\', '/');
                CompilationUnit unit = StaticJavaParser.parse(path);
                List<Item> comments = new ArrayList<>();
                for (Comment comment : unit.getAllComments()) {
                    Range range = comment.getRange().orElseThrow();
                    String kind = comment instanceof JavadocComment ? "doc"
                        : comment instanceof LineComment ? "line" : "block";
                    comments.add(new Item(range.begin.line, range.end.line, kind, comment.getContent()));
                }
                comments.sort(Comparator.comparingInt(Item::startLine).thenComparingInt(Item::endLine));
                List<Item> merged = new ArrayList<>();
                for (Item current : comments) {
                    if (!merged.isEmpty()) {
                        Item previous = merged.getLast();
                        if (previous.kind().equals("line") && current.kind().equals("line")
                            && current.startLine() == previous.endLine() + 1
                            && source.substring(lineStarts[previous.endLine()],
                                lineStarts[current.startLine() - 1]).isBlank()) {
                            merged.set(merged.size() - 1, new Item(previous.startLine(), current.endLine(),
                                "line", previous.text() + "\n" + current.text()));
                            continue;
                        }
                    }
                    merged.add(current);
                }
                for (Item item : merged) {
                    String normalized = normalize(item.text());
                    checkComment(file, item.kind(), normalized, allowed, observed, violations);
                }
                for (AnnotationExpr annotation : unit.findAll(AnnotationExpr.class)) {
                    if (!annotation.getNameAsString().equals("SuppressWarnings")) {
                        continue;
                    }
                    String normalized = normalize(annotation.toString());
                    if (file.contains("/test/") && normalized.contains("unchecked")) {
                        checkComment(file, "suppression", normalized, allowed, observed, violations);
                    } else {
                        violations.add(file + " " + normalized + " is a forbidden suppression");
                    }
                }
            }
        }
        try (Stream<Path> paths = Files.walk(root.resolve("backend/src"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".sql")).sorted().toList()) {
                String file = root.relativize(path).toString().replace('\\', '/');
                for (Item item : sqlComments(Files.readString(path, StandardCharsets.UTF_8))) {
                    checkComment(file, item.kind(), item.text(), allowed, observed, violations);
                }
            }
        }
        for (String key : allowed.keySet()) {
            if (!observed.contains(key)) {
                violations.add("stale policy entry " + key);
            }
        }
        assertThat(violations).isEmpty();
    }

    private void checkComment(
        String file,
        String kind,
        String text,
        Map<String, PolicyEntry> allowed,
        Set<String> observed,
        List<String> violations
    ) throws Exception {
        if (text.matches("(?s).*\\b(TODO|FIXME|XXX|HACK)\\b.*")) {
            violations.add(file + " contains a forbidden marker: " + text);
        }
        String key = key(file, kind, sha256(text));
        PolicyEntry entry = allowed.get(key);
        if (entry == null) {
            violations.add(file + " has no comment-policy exception: " + text);
            return;
        }
        if (entry.exception() < 1 || entry.exception() > 5 || entry.proof() == null || entry.proof().isBlank()) {
            violations.add(file + " has an invalid exception proof");
        }
        observed.add(key);
    }

    private List<Item> sqlComments(String source) {
        List<Item> comments = new ArrayList<>();
        int index = 0;
        while (index < source.length()) {
            if (source.startsWith("--", index)) {
                int end = source.indexOf('\n', index);
                end = end == -1 ? source.length() : end;
                comments.add(new Item(0, 0, "line", normalize(source.substring(index + 2, end))));
                index = end;
            } else if (source.startsWith("/*", index)) {
                int end = source.indexOf("*/", index + 2);
                if (end == -1) {
                    throw new IllegalStateException("unterminated SQL block comment");
                }
                comments.add(new Item(0, 0, "block", normalize(source.substring(index + 2, end))));
                index = end + 2;
            } else if (source.charAt(index) == '#') {
                int end = source.indexOf('\n', index);
                end = end == -1 ? source.length() : end;
                comments.add(new Item(0, 0, "line", normalize(source.substring(index + 1, end))));
                index = end;
            } else if (source.charAt(index) == '\'' || source.charAt(index) == '"'
                || source.charAt(index) == '`') {
                char quote = source.charAt(index++);
                while (index < source.length()) {
                    if (source.charAt(index) == '\\') {
                        index += 2;
                    } else if (source.charAt(index) == quote) {
                        if (index + 1 < source.length() && source.charAt(index + 1) == quote) {
                            index += 2;
                        } else {
                            index++;
                            break;
                        }
                    } else {
                        index++;
                    }
                }
            } else {
                index++;
            }
        }
        return comments;
    }

    private Path repositoryRoot() {
        Path parent = Path.of("..").toAbsolutePath().normalize();
        return Files.exists(parent.resolve("comment-policy.json")) ? parent : Path.of("").toAbsolutePath();
    }

    private int[] lineStarts(String source) {
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        for (int index = 0; index < source.length(); index++) {
            if (source.charAt(index) == '\n') {
                starts.add(index + 1);
            }
        }
        return starts.stream().mapToInt(Integer::intValue).toArray();
    }

    private String normalize(String text) {
        return text.replaceAll("\\s+", " ").trim();
    }

    private String sha256(String text) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
            .digest(text.getBytes(StandardCharsets.UTF_8)));
    }

    private String key(String file, String kind, String hash) {
        return file + "\t" + kind + "\t" + hash;
    }

    private record Item(int startLine, int endLine, String kind, String text) {
    }

    private record Policy(List<PolicyEntry> allowed) {
        private Policy {
            allowed = allowed == null ? List.of() : List.copyOf(allowed);
        }
    }

    private record PolicyEntry(
        String file,
        String kind,
        @JsonProperty("text_hash") String textHash,
        int exception,
        String proof
    ) {
    }
}
