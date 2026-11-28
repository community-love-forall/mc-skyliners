package dev.skyliners.lint;

import com.sun.source.tree.ClassTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.MemberReferenceTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.VariableTree;
import com.sun.source.util.TreeScanner;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class Protocol {
    public static final String CODEC = "STREAM_CODEC";
    private static final String CONSTANTS = "<constants>";
    private static final Pattern REGISTRAR = Pattern.compile("\\.registrar\\(\"([^\"]+)\"\\)");

    private final Map<String, List<Declared>> classes = new HashMap<>();

    private record Declared(JavaSources.Unit unit, ClassTree tree, Map<String, List<Tree>> members) {
        String text(Tree node) {
            long start = unit.positions().getStartPosition(unit.tree(), node);
            long end = unit.positions().getEndPosition(unit.tree(), node);
            return source().substring((int) start, (int) end).replaceAll("\\s+", " ");
        }

        String header() {
            int start = (int) unit.positions().getStartPosition(unit.tree(), tree);
            return source().substring(start, source().indexOf('{', start)).replaceAll("\\s+", " ");
        }

        private String source() {
            try {
                return unit.tree().getSourceFile().getCharContent(true).toString();
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        }
    }

    private Protocol(List<JavaSources.Unit> units) {
        for (JavaSources.Unit unit : units) {
            new TreeScanner<Void, Void>() {
                @Override
                public Void visitClass(ClassTree node, Void unused) {
                    classes.computeIfAbsent(node.getSimpleName().toString(), name -> new ArrayList<>())
                        .add(new Declared(unit, node, membersOf(node)));
                    return super.visitClass(node, unused);
                }
            }.scan(unit.tree(), null);
        }
    }

    public static Set<String> payloads(List<JavaSources.Unit> units) {
        return new TreeSet<>(new Protocol(units).payloadNames());
    }

    public static String fingerprint(List<JavaSources.Unit> units) {
        Protocol protocol = new Protocol(units);
        Map<String, String> payloads = new TreeMap<>();
        protocol.payloadNames().forEach(name -> payloads.put(name, protocol.wireOf(name)));
        return sha256(payloads.toString());
    }

    private List<String> payloadNames() {
        return classes.entrySet().stream()
            .filter(entry -> entry.getValue().stream().anyMatch(declared -> isPayload(declared.tree())))
            .map(Map.Entry::getKey)
            .toList();
    }

    public static String version(String registering) {
        Matcher registrar = REGISTRAR.matcher(registering);
        return registrar.find() ? registrar.group(1) : "";
    }

    public static Optional<String> problem(String version, String fingerprint, String lock) {
        Map<String, String> locked = new HashMap<>();
        for (String line : lock.strip().split("\n")) {
            String[] entry = line.strip().split("\\s+");
            if (entry.length == 2 && locked.put(entry[0], entry[1]) != null) {
                return Optional.of("Protocol version " + entry[0] + " appears twice in lint/protocol.lock");
            }
        }
        if (fingerprint.equals(locked.get(version))) {
            return Optional.empty();
        }
        if (locked.containsKey(version)) {
            return Optional.of("A payload's wire format changed since protocol version " + version
                + ": bump event.registrar in Skyliners.onRegisterPayloads and add the line \"<new version> " + fingerprint
                + "\" to lint/protocol.lock");
        }
        return Optional.of("Add the line \"" + version + " " + fingerprint + "\" to lint/protocol.lock");
    }

    private static boolean isPayload(ClassTree tree) {
        return tree.getImplementsClause().stream().anyMatch(type -> type.toString().endsWith("CustomPacketPayload"));
    }

    private static Map<String, List<Tree>> membersOf(ClassTree tree) {
        Map<String, List<Tree>> members = new HashMap<>();
        for (Tree member : tree.getMembers()) {
            String name = member instanceof VariableTree field ? field.getName().toString()
                : member instanceof MethodTree method ? method.getName().toString() : null;
            if (name != null && !name.equals("handle")) {
                members.computeIfAbsent(name, key -> new ArrayList<>()).add(member);
            }
        }
        return members;
    }

    private String wireOf(String payload) {
        StringBuilder wire = new StringBuilder();
        classes.get(payload).stream().filter(declared -> isPayload(declared.tree()))
            .forEach(declared -> wire.append(declared.header()));
        Set<String> seen = new HashSet<>();
        Deque<String[]> pending = new ArrayDeque<>();
        pending.add(new String[]{payload, CODEC});
        while (!pending.isEmpty()) {
            String[] next = pending.poll();
            if (seen.add(next[0] + "." + next[1])) {
                classes.getOrDefault(next[0], List.of()).forEach(owner -> follow(owner, next, wire, pending));
            }
        }
        return wire.toString();
    }

    private void follow(Declared owner, String[] reference, StringBuilder wire, Deque<String[]> pending) {
        if (reference[1].equals(CONSTANTS) && owner.tree().getKind() == Tree.Kind.ENUM) {
            wire.append('|').append(reference[0]).append(':').append(constantsOf(owner.tree()));
            return;
        }
        owner.members().getOrDefault(reference[1], List.of())
            .forEach(member -> include(owner, reference[0], member, wire, pending));
    }

    private static List<String> constantsOf(ClassTree enumTree) {
        return enumTree.getMembers().stream()
            .filter(member -> member instanceof VariableTree field && field.getInitializer() instanceof NewClassTree made
                && made.getIdentifier().toString().equals(enumTree.getSimpleName().toString()))
            .map(member -> ((VariableTree) member).getName().toString())
            .toList();
    }

    private void include(Declared owner, String ownerName, Tree member, StringBuilder wire, Deque<String[]> pending) {
        wire.append('|').append(ownerName).append(':').append(owner.text(member));
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitIdentifier(IdentifierTree node, Void unused) {
                pending.add(new String[]{ownerName, node.getName().toString()});
                pending.add(new String[]{node.getName().toString(), CONSTANTS});
                return null;
            }

            @Override
            public Void visitMemberSelect(MemberSelectTree node, Void unused) {
                String qualifier = node.getExpression().toString();
                pending.add(new String[]{qualifier.equals("this") ? ownerName : qualifier, node.getIdentifier().toString()});
                return super.visitMemberSelect(node, unused);
            }

            @Override
            public Void visitMemberReference(MemberReferenceTree node, Void unused) {
                pending.add(new String[]{node.getQualifierExpression().toString(), node.getName().toString()});
                return super.visitMemberReference(node, unused);
            }
        }.scan(member, null);
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
