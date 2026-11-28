package dev.skyliners.lint;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

public final class CommentScanner {
    private static final Set<String> BEFORE_EXPRESSION = Set.of("return", "typeof", "instanceof", "in", "of", "new",
        "delete", "void", "throw", "case", "do", "else", "yield", "await");
    private static final Pattern PINNED_ACTION = Pattern.compile("^\\s*(-\\s*)?uses:\\s*\\S+@[0-9a-f]{40}\\s+#\\s*v[\\w.-]+\\s*$");

    private final String src;
    private final boolean kotlin;
    private final List<Integer> lines = new ArrayList<>();
    private final Deque<Integer> templates = new ArrayDeque<>();
    private int at;
    private int depth;
    private boolean expressionNext = true;

    private CommentScanner(String src, boolean kotlin) {
        this.src = src;
        this.kotlin = kotlin;
    }

    public static List<Integer> javaScript(String src) {
        return new CommentScanner(src, false).scan();
    }

    public static List<Integer> kotlin(String src) {
        return new CommentScanner(src, true).scan();
    }

    public static List<Integer> hashLines(String src, String markers) {
        List<Integer> found = new ArrayList<>();
        String[] rows = src.split("\n", -1);
        for (int row = 0; row < rows.length; row++) {
            String trimmed = rows[row].strip();
            if (!trimmed.isEmpty() && markers.indexOf(trimmed.charAt(0)) >= 0) {
                found.add(row + 1);
            }
        }
        return found;
    }

    public static List<Integer> yaml(String src) {
        List<Integer> found = new ArrayList<>();
        String[] rows = src.split("\n", -1);
        for (int row = 0; row < rows.length; row++) {
            if (!PINNED_ACTION.matcher(rows[row]).matches() && hashOutsideQuotes(rows[row], new char[]{0}) >= 0) {
                found.add(row + 1);
            }
        }
        return found;
    }

    public static List<Integer> toml(String src) {
        List<Integer> found = new ArrayList<>();
        String[] rows = src.split("\n", -1);
        String open = null;
        for (int row = 0; row < rows.length; row++) {
            String rest = rows[row];
            if (open != null) {
                int close = rest.indexOf(open);
                if (close < 0) {
                    continue;
                }
                rest = rest.substring(close + 3);
                open = null;
            }
            open = multilineOpened(rest);
            if (open == null && hashOutsideQuotes(rest, new char[]{0}) >= 0) {
                found.add(row + 1);
            }
        }
        return found;
    }

    private static String multilineOpened(String row) {
        for (String quotes : List.of("'''", "\"\"\"")) {
            int start = row.indexOf(quotes);
            if (start >= 0 && row.indexOf(quotes, start + 3) < 0) {
                return quotes;
            }
        }
        return null;
    }

    private static int hashOutsideQuotes(String row, char[] quote) {
        for (int index = 0; index < row.length(); index++) {
            char c = row.charAt(index);
            if (quote[0] != 0) {
                quote[0] = c == quote[0] ? 0 : quote[0];
                index += c == '\\' && quote[0] == '"' ? 1 : 0;
            } else if (c == '\'' || c == '"') {
                quote[0] = c;
            } else if (c == '#' && (index == 0 || Character.isWhitespace(row.charAt(index - 1)))) {
                return index;
            }
        }
        return -1;
    }

    private List<Integer> scan() {
        at = src.startsWith("#!") ? Math.max(0, src.indexOf('\n')) : 0;
        while (at < src.length()) {
            step(src.charAt(at));
        }
        return lines;
    }

    private void step(char c) {
        char next = at + 1 < src.length() ? src.charAt(at + 1) : 0;
        if (Character.isWhitespace(c)) {
            at++;
        } else if (c == '/' && (next == '/' || next == '*')) {
            comment(next == '*');
        } else if (c == '/' && expressionNext && !kotlin) {
            regex();
        } else if (c == '"' && kotlin && src.startsWith("\"\"\"", at)) {
            rawString();
        } else if (c == '"' || c == '\'' && !kotlin) {
            string(c);
        } else if (c == '\'') {
            character();
        } else if (c == '`' && !kotlin) {
            at = template(at + 1);
        } else {
            punctuation(c);
        }
    }

    private void comment(boolean block) {
        lines.add(lineAt(at));
        int end = block ? src.indexOf("*/", at + 2) : src.indexOf('\n', at);
        at = end < 0 ? src.length() : end + (block ? 2 : 0);
    }

    private void regex() {
        boolean inClass = false;
        at++;
        while (at < src.length() && (src.charAt(at) != '/' || inClass)) {
            char c = src.charAt(at);
            inClass = c == '[' || (inClass && c != ']');
            at += c == '\\' ? 2 : 1;
        }
        at++;
        while (at < src.length() && Character.isLetter(src.charAt(at))) {
            at++;
        }
        expressionNext = false;
    }

    private void string(char quote) {
        at++;
        while (at < src.length() && src.charAt(at) != quote) {
            if (kotlin && src.startsWith("${", at)) {
                openTemplateExpression(at + 2);
                return;
            }
            at += src.charAt(at) == '\\' ? 2 : 1;
        }
        at++;
        expressionNext = false;
    }

    private void rawString() {
        int end = src.indexOf("\"\"\"", at + 3);
        at = end < 0 ? src.length() : end + 3;
        expressionNext = false;
    }

    private void character() {
        at++;
        while (at < src.length() && src.charAt(at) != '\'') {
            at += src.charAt(at) == '\\' ? 2 : 1;
        }
        at++;
        expressionNext = false;
    }

    private int template(int from) {
        int index = from;
        while (index < src.length() && src.charAt(index) != '`') {
            if (src.startsWith("${", index)) {
                openTemplateExpression(index + 2);
                return at;
            }
            index += src.charAt(index) == '\\' ? 2 : 1;
        }
        expressionNext = false;
        return index + 1;
    }

    private void openTemplateExpression(int after) {
        templates.push(depth);
        depth++;
        at = after;
        expressionNext = true;
    }

    private void punctuation(char c) {
        if (Character.isJavaIdentifierPart(c)) {
            word();
            return;
        }
        if ((c == '+' || c == '-') && at + 1 < src.length() && src.charAt(at + 1) == c) {
            at += 2;
            return;
        }
        at++;
        if (c == '{') {
            depth++;
        } else if (c == '}') {
            closeBrace();
            return;
        }
        expressionNext = c != ')' && c != ']';
    }

    private void closeBrace() {
        depth--;
        if (!templates.isEmpty() && templates.peek() == depth) {
            templates.pop();
            resumeTemplate();
            return;
        }
        expressionNext = true;
    }

    private void resumeTemplate() {
        if (!kotlin) {
            at = template(at);
            return;
        }
        at--;
        string('"');
    }

    private void word() {
        int start = at;
        while (at < src.length() && Character.isJavaIdentifierPart(src.charAt(at))) {
            at++;
        }
        expressionNext = BEFORE_EXPRESSION.contains(src.substring(start, at));
    }

    private int lineAt(int index) {
        int line = 1;
        for (int k = 0; k < index; k++) {
            line += src.charAt(k) == '\n' ? 1 : 0;
        }
        return line;
    }
}
