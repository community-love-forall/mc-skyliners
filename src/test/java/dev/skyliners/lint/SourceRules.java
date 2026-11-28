package dev.skyliners.lint;

import com.sun.source.tree.ArrayAccessTree;
import com.sun.source.tree.BinaryTree;
import com.sun.source.tree.BlockTree;
import com.sun.source.tree.ClassTree;
import com.sun.source.tree.DoWhileLoopTree;
import com.sun.source.tree.EnhancedForLoopTree;
import com.sun.source.tree.ExpressionTree;
import com.sun.source.tree.ForLoopTree;
import com.sun.source.tree.IdentifierTree;
import com.sun.source.tree.IfTree;
import com.sun.source.tree.ImportTree;
import com.sun.source.tree.LambdaExpressionTree;
import com.sun.source.tree.MemberSelectTree;
import com.sun.source.tree.MethodInvocationTree;
import com.sun.source.tree.NewClassTree;
import com.sun.source.tree.PrimitiveTypeTree;
import com.sun.source.tree.Tree;
import com.sun.source.tree.TypeCastTree;
import com.sun.source.tree.VariableTree;
import com.sun.source.tree.WhileLoopTree;
import com.sun.source.util.TreePath;
import com.sun.source.util.TreePathScanner;
import com.sun.source.util.TreeScanner;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.Supplier;
import javax.lang.model.type.TypeKind;

public final class SourceRules {
    public static final int MOST_NESTED = 3;
    private static final Set<String> TAG_READS = Set.of("getInt", "getByte", "getShort");
    private static final List<String> CLIENT_PACKAGES = List.of("net.minecraft.client.", "com.mojang.blaze3d.",
        "dev.skyliners.client.");
    private static final List<String> CLIENT_FILES = List.of("/dev/skyliners/client/", "/dev/skyliners/mixin/",
        "/dev/skyliners/compat/blockpilot/", "/dev/skyliners/SkylinersClient.java",
        "/dev/skyliners/SkylinersClientConfig.java");

    private SourceRules() {
    }

    public static List<Finding> check(JavaSources.Unit unit) {
        List<Finding> findings = new ArrayList<>();
        new Visitor(unit, findings, !isClientFile(unit), clientImports(unit)).scan(unit.tree(), null);
        return findings;
    }

    private static boolean isClientFile(JavaSources.Unit unit) {
        String path = unit.file().toString().replace('\\', '/');
        return CLIENT_FILES.stream().anyMatch(path::contains);
    }

    private static Set<String> clientImports(JavaSources.Unit unit) {
        Set<String> names = new HashSet<>();
        for (ImportTree imported : unit.tree().getImports()) {
            String name = imported.getQualifiedIdentifier().toString();
            if (!imported.isStatic() && isClientName(name)) {
                names.add(name.substring(name.lastIndexOf('.') + 1));
            }
        }
        return names;
    }

    private static boolean isClientName(String name) {
        return CLIENT_PACKAGES.stream().anyMatch(name::startsWith);
    }

    static String nameOf(MethodInvocationTree call) {
        ExpressionTree select = call.getMethodSelect();
        if (select instanceof MemberSelectTree member) {
            return member.getIdentifier().toString();
        }
        return select instanceof IdentifierTree identifier ? identifier.getName().toString() : "";
    }

    private static boolean namesPartial(Tree tree) {
        boolean[] found = {false};
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitIdentifier(IdentifierTree node, Void unused) {
                found[0] |= node.getName().toString().toLowerCase(Locale.ROOT).contains("partial");
                return null;
            }

            @Override
            public Void visitMemberSelect(MemberSelectTree node, Void unused) {
                found[0] |= node.getIdentifier().toString().toLowerCase(Locale.ROOT).contains("partial");
                return super.visitMemberSelect(node, unused);
            }
        }.scan(tree, null);
        return found[0];
    }

    private static boolean callsOrdinal(Tree tree) {
        return calls(tree, Set.of("ordinal"));
    }

    private static boolean calls(Tree tree, Set<String> names) {
        boolean[] found = {false};
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitMethodInvocation(MethodInvocationTree node, Void unused) {
                found[0] |= names.contains(nameOf(node));
                return super.visitMethodInvocation(node, unused);
            }
        }.scan(tree, null);
        return found[0];
    }

    private static boolean holdsWholeTime(Tree tree) {
        boolean[] found = {false};
        new TreeScanner<Void, Void>() {
            @Override
            public Void visitBinary(BinaryTree node, Void unused) {
                return node.getKind() == Tree.Kind.MINUS ? null : super.visitBinary(node, unused);
            }

            @Override
            public Void visitMethodInvocation(MethodInvocationTree node, Void unused) {
                found[0] |= isWholeTime(node);
                return scan(node.getMethodSelect(), unused);
            }
        }.scan(tree, null);
        return found[0];
    }

    private static boolean isWholeTime(MethodInvocationTree call) {
        String name = nameOf(call);
        if (name.equals("getGameTime")) {
            return true;
        }
        boolean axis = name.equals("getX") || name.equals("getZ");
        return axis && call.getMethodSelect() instanceof MemberSelectTree member
            && member.getExpression() instanceof MethodInvocationTree receiver
            && nameOf(receiver).equals("getBlockPos");
    }

    private static boolean isFloat(Tree type) {
        return type instanceof PrimitiveTypeTree primitive && primitive.getPrimitiveTypeKind() == TypeKind.FLOAT;
    }

    private static final class Visitor extends TreePathScanner<Void, Void> {
        private final JavaSources.Unit unit;
        private final List<Finding> findings;
        private final boolean outsideClient;
        private final Set<String> clientImports;
        private int depth;
        private int lambdas;

        Visitor(JavaSources.Unit unit, List<Finding> findings, boolean outsideClient, Set<String> clientImports) {
            this.unit = unit;
            this.findings = findings;
            this.outsideClient = outsideClient;
            this.clientImports = clientImports;
        }

        @Override
        public Void visitImport(ImportTree node, Void unused) {
            return null;
        }

        @Override
        public Void visitIdentifier(IdentifierTree node, Void unused) {
            if (outsideClient && lambdas == 0 && clientImports.contains(node.getName().toString())) {
                report("client-outside-lambda", node);
            }
            return super.visitIdentifier(node, unused);
        }

        private void report(String rule, Tree node) {
            findings.add(new Finding(rule, unit.file(), unit.line(node)));
        }

        private Void nest(Tree node, boolean deeper, Supplier<Void> children) {
            int outer = depth;
            if (deeper) {
                depth++;
            }
            if (deeper && depth == MOST_NESTED + 1) {
                report("nesting", node);
            }
            children.get();
            depth = outer;
            return null;
        }

        private Void fresh(Supplier<Void> children) {
            int outer = depth;
            depth = 0;
            children.get();
            depth = outer;
            return null;
        }

        private Tree parent() {
            return getCurrentPath().getParentPath().getLeaf();
        }

        @Override
        public Void visitIf(IfTree node, Void unused) {
            boolean elseIf = parent() instanceof IfTree outer && outer.getElseStatement() == node;
            return nest(node, !elseIf, () -> super.visitIf(node, unused));
        }

        @Override
        public Void visitForLoop(ForLoopTree node, Void unused) {
            return nest(node, true, () -> super.visitForLoop(node, unused));
        }

        @Override
        public Void visitEnhancedForLoop(EnhancedForLoopTree node, Void unused) {
            return nest(node, true, () -> super.visitEnhancedForLoop(node, unused));
        }

        @Override
        public Void visitWhileLoop(WhileLoopTree node, Void unused) {
            return nest(node, true, () -> super.visitWhileLoop(node, unused));
        }

        @Override
        public Void visitDoWhileLoop(DoWhileLoopTree node, Void unused) {
            return nest(node, true, () -> super.visitDoWhileLoop(node, unused));
        }

        @Override
        public Void visitClass(ClassTree node, Void unused) {
            return fresh(() -> super.visitClass(node, unused));
        }

        @Override
        public Void visitLambdaExpression(LambdaExpressionTree node, Void unused) {
            boolean inCall = parent() instanceof MethodInvocationTree || parent() instanceof NewClassTree;
            if (inCall && node.getBody() instanceof BlockTree block && block.getStatements().size() > 1) {
                report("lambda-in-call", node);
            }
            lambdas++;
            fresh(() -> super.visitLambdaExpression(node, unused));
            lambdas--;
            return null;
        }

        @Override
        public Void visitMethodInvocation(MethodInvocationTree node, Void unused) {
            String name = nameOf(node);
            if (name.equals("getGameTime") && namesPartial(enclosingExpression())) {
                report("game-time-partial", node);
            }
            if (name.equals("printStackTrace")) {
                report("print", node);
            }
            if (name.startsWith("put") && node.getArguments().stream().anyMatch(SourceRules::callsOrdinal)) {
                report("enum-by-ordinal", node);
            }
            return super.visitMethodInvocation(node, unused);
        }

        private Tree enclosingExpression() {
            TreePath path = getCurrentPath();
            while (path.getParentPath().getLeaf() instanceof ExpressionTree) {
                path = path.getParentPath();
            }
            return path.getLeaf();
        }

        @Override
        public Void visitMemberSelect(MemberSelectTree node, Void unused) {
            boolean fullyNamed = isClientName(node.toString()) && !isClientName(node.getExpression().toString());
            if (outsideClient && lambdas == 0 && fullyNamed) {
                report("client-outside-lambda", node);
            }
            boolean stream = node.getIdentifier().contentEquals("out") || node.getIdentifier().contentEquals("err");
            if (stream && node.getExpression() instanceof IdentifierTree owner && owner.getName().contentEquals("System")) {
                report("print", node);
            }
            return super.visitMemberSelect(node, unused);
        }

        @Override
        public Void visitArrayAccess(ArrayAccessTree node, Void unused) {
            boolean values = node.getExpression() instanceof MethodInvocationTree call && nameOf(call).equals("values");
            if (values && calls(node.getIndex(), TAG_READS)) {
                report("enum-by-ordinal", node);
            }
            return super.visitArrayAccess(node, unused);
        }

        @Override
        public Void visitVariable(VariableTree node, Void unused) {
            if (isFloat(node.getType()) && node.getInitializer() != null && holdsWholeTime(node.getInitializer())) {
                report("float-time", node);
            }
            return super.visitVariable(node, unused);
        }

        @Override
        public Void visitTypeCast(TypeCastTree node, Void unused) {
            if (isFloat(node.getType()) && holdsWholeTime(node.getExpression())) {
                report("float-time", node);
            }
            return super.visitTypeCast(node, unused);
        }
    }
}
