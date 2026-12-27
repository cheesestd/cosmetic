package dev.cheesecosmetic.model;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.DoubleSupplier;

public final class Molang {
    public static final class Clock {
        public double animTime;
        public double lifeTime;
        public Map<String, Double> vars;
        public DoubleSupplier random;
    }

    @FunctionalInterface
    public interface Expr {
        double eval(Clock clock);
    }

    private static final double DEG = Math.PI / 180.0;

    private interface MathFn {
        double apply(double... args);
    }

    private interface LiveRandom {
        double apply(DoubleSupplier roll, double... args);
    }

    private static final Map<String, MathFn> MATH = new HashMap<>();
    private static final Map<String, LiveRandom> LIVE_RANDOM = new HashMap<>();
    private static final Map<String, Double> CONSTANTS = new HashMap<>();
    private static final Map<String, Expr> QUERIES = new HashMap<>();
    private static final Map<String, String> ALIASES = Map.of("q", "query", "v", "variable", "t", "temp", "c", "context");

    static {
        MATH.put("abs", a -> Math.abs(v(a, 0)));
        MATH.put("sin", a -> Math.sin(v(a, 0) * DEG));
        MATH.put("cos", a -> Math.cos(v(a, 0) * DEG));
        MATH.put("asin", a -> Math.asin(v(a, 0)) / DEG);
        MATH.put("acos", a -> Math.acos(v(a, 0)) / DEG);
        MATH.put("atan", a -> Math.atan(v(a, 0)) / DEG);
        MATH.put("atan2", a -> Math.atan2(v(a, 0), v(a, 1)) / DEG);
        MATH.put("clamp", a -> Math.min(Math.max(v(a, 0), v(a, 1)), v(a, 2)));
        MATH.put("lerp", a -> v(a, 0) + (v(a, 1) - v(a, 0)) * v(a, 2));
        MATH.put("min", a -> Math.min(v(a, 0), v(a, 1)));
        MATH.put("max", a -> Math.max(v(a, 0), v(a, 1)));
        MATH.put("pow", a -> Math.pow(v(a, 0), v(a, 1)));
        MATH.put("sqrt", a -> Math.sqrt(v(a, 0)));
        MATH.put("exp", a -> Math.exp(v(a, 0)));
        MATH.put("ln", a -> Math.log(v(a, 0)));
        MATH.put("floor", a -> Math.floor(v(a, 0)));
        MATH.put("ceil", a -> Math.ceil(v(a, 0)));
        MATH.put("round", a -> Math.round(v(a, 0)));
        MATH.put("trunc", a -> (double) (long) v(a, 0));
        MATH.put("mod", a -> v(a, 0) % (a.length > 1 ? v(a, 1) : 1.0));
        MATH.put("random", a -> (v(a, 0) + (a.length > 1 ? v(a, 1) : 1.0)) / 2.0);
        MATH.put("random_integer", a -> Math.round((v(a, 0) + (a.length > 1 ? v(a, 1) : 1.0)) / 2.0));
        MATH.put("die_roll", a -> (v(a, 0) * (v(a, 1) + (a.length > 2 ? v(a, 2) : 1.0))) / 2.0);
        MATH.put("die_roll_integer", a -> Math.round((v(a, 0) * (v(a, 1) + (a.length > 2 ? v(a, 2) : 1.0))) / 2.0));

        LIVE_RANDOM.put("random", (roll, a) -> v(a, 0) + ((a.length > 1 ? v(a, 1) : 1.0) - v(a, 0)) * roll.getAsDouble());
        LIVE_RANDOM.put("random_integer", (roll, a) -> Math.floor(v(a, 0) + ((a.length > 1 ? v(a, 1) : 1.0) - v(a, 0) + 1.0) * roll.getAsDouble()));
        LIVE_RANDOM.put("die_roll", (roll, a) -> {
            double sum = 0;
            int count = (int) v(a, 0);
            double low = v(a, 1);
            double high = a.length > 2 ? v(a, 2) : 1.0;
            for (int i = 0; i < count; i++) sum += low + (high - low) * roll.getAsDouble();
            return sum;
        });
        LIVE_RANDOM.put("die_roll_integer", (roll, a) -> {
            double sum = 0;
            int count = (int) v(a, 0);
            double low = v(a, 1);
            double high = a.length > 2 ? v(a, 2) : 1.0;
            for (int i = 0; i < count; i++) sum += Math.floor(low + (high - low + 1.0) * roll.getAsDouble());
            return sum;
        });

        CONSTANTS.put("math.pi", Math.PI);
        CONSTANTS.put("true", 1.0);
        CONSTANTS.put("false", 0.0);

        QUERIES.put("query.anim_time", c -> c.animTime);
        QUERIES.put("query.life_time", c -> c.lifeTime);
    }

    private static double v(double[] args, int index) {
        return index >= 0 && index < args.length ? args[index] : 0.0;
    }

    private Molang() {
    }

    private enum Kind {NUMBER, NAME, OP}

    private record Token(Kind kind, double number, String text) {
    }

    private static final String[] OPERATORS = {"&&", "||", "==", "!=", "<=", ">=", "??", "+", "-", "*", "/", "(", ")", ",", "?", ":", "<", ">", "!"};

    private static List<Token> tokenize(String source) {
        List<Token> tokens = new ArrayList<>();
        int i = 0;
        while (i < source.length()) {
            char ch = source.charAt(i);
            if (Character.isWhitespace(ch)) {
                i++;
                continue;
            }

            if (Character.isDigit(ch) || (ch == '.' && i + 1 < source.length() && Character.isDigit(source.charAt(i + 1)))) {
                int start = i;
                while (i < source.length() && Character.isDigit(source.charAt(i))) i++;
                if (i < source.length() && source.charAt(i) == '.') {
                    i++;
                    while (i < source.length() && Character.isDigit(source.charAt(i))) i++;
                }
                int end = i;
                if (i < source.length() && (source.charAt(i) == 'f' || source.charAt(i) == 'F')) i++;
                double value;
                try {
                    value = Double.parseDouble(source.substring(start, end));
                } catch (NumberFormatException ignored) {
                    return null;
                }
                tokens.add(new Token(Kind.NUMBER, value, source.substring(start, end)));
                continue;
            }
            if (Character.isLetter(ch) || ch == '_') {
                int start = i;
                while (i < source.length() && (Character.isLetterOrDigit(source.charAt(i)) || source.charAt(i) == '_')) i++;

                while (i + 1 < source.length() && source.charAt(i) == '.'
                    && (Character.isLetter(source.charAt(i + 1)) || source.charAt(i + 1) == '_')) {
                    i++;
                    while (i < source.length() && (Character.isLetterOrDigit(source.charAt(i)) || source.charAt(i) == '_')) i++;
                }
                String raw = source.substring(start, i).toLowerCase(Locale.ROOT);
                String[] parts = raw.split("\\.");
                parts[0] = ALIASES.getOrDefault(parts[0], parts[0]);
                tokens.add(new Token(Kind.NAME, 0, String.join(".", parts)));
                continue;
            }
            String matched = null;
            for (String op : OPERATORS) {
                if (source.startsWith(op, i)) {
                    matched = op;
                    break;
                }
            }
            if (matched == null) return null;
            tokens.add(new Token(Kind.OP, 0, matched));
            i += matched.length();
        }
        return tokens;
    }

    private static final class Parser {
        private final List<Token> tokens;
        private int at = 0;

        Parser(List<Token> tokens) {
            this.tokens = tokens;
        }

        Expr parse() {
            Expr expr = ternary();
            return at == tokens.size() ? expr : null;
        }

        private boolean peek(String value) {
            if (at >= tokens.size()) return false;
            Token token = tokens.get(at);
            return token.kind == Kind.OP && token.text.equals(value);
        }

        private boolean take(String value) {
            if (!peek(value)) return false;
            at++;
            return true;
        }

        private void expect(String value) {
            if (!take(value)) throw new SyntaxError("expected " + value);
        }

        private Expr ternary() {
            Expr condition = coalesce();
            if (!take("?")) return condition;
            Expr yes = ternary();
            if (!take(":")) return clock -> condition.eval(clock) != 0 ? yes.eval(clock) : 0.0;
            Expr no = ternary();
            return clock -> condition.eval(clock) != 0 ? yes.eval(clock) : no.eval(clock);
        }

        private Expr coalesce() {
            Expr left = or();
            while (take("??")) left = or();
            return left;
        }

        private Expr or() {
            Expr left = and();
            while (take("||")) {
                Expr a = left;
                Expr b = and();
                left = clock -> (a.eval(clock) != 0 || b.eval(clock) != 0) ? 1.0 : 0.0;
            }
            return left;
        }

        private Expr and() {
            Expr left = compare();
            while (take("&&")) {
                Expr a = left;
                Expr b = compare();
                left = clock -> (a.eval(clock) != 0 && b.eval(clock) != 0) ? 1.0 : 0.0;
            }
            return left;
        }

        private Expr compare() {
            Expr left = sum();
            for (; ; ) {
                String op = null;
                for (String candidate : new String[]{"==", "!=", "<=", ">=", "<", ">"}) {
                    if (peek(candidate)) {
                        op = candidate;
                        break;
                    }
                }
                if (op == null) return left;
                at++;
                Expr a = left;
                Expr b = sum();
                final String check = op;
                left = clock -> {
                    double x = a.eval(clock);
                    double y = b.eval(clock);
                    boolean ok = switch (check) {
                        case "==" -> x == y;
                        case "!=" -> x != y;
                        case "<=" -> x <= y;
                        case ">=" -> x >= y;
                        case "<" -> x < y;
                        default -> x > y;
                    };
                    return ok ? 1.0 : 0.0;
                };
            }
        }

        private Expr sum() {
            Expr left = product();
            for (; ; ) {
                if (take("+")) {
                    Expr a = left;
                    Expr b = product();
                    left = clock -> a.eval(clock) + b.eval(clock);
                } else if (take("-")) {
                    Expr a = left;
                    Expr b = product();
                    left = clock -> a.eval(clock) - b.eval(clock);
                } else {
                    return left;
                }
            }
        }

        private Expr product() {
            Expr left = unary();
            for (; ; ) {
                if (take("*")) {
                    Expr a = left;
                    Expr b = unary();
                    left = clock -> a.eval(clock) * b.eval(clock);
                } else if (take("/")) {
                    Expr a = left;
                    Expr b = unary();
                    left = clock -> {
                        double by = b.eval(clock);
                        return by == 0 ? 0.0 : a.eval(clock) / by;
                    };
                } else {
                    return left;
                }
            }
        }

        private Expr unary() {
            if (take("-")) {
                Expr inner = unary();
                return clock -> -inner.eval(clock);
            }
            if (take("+")) return unary();
            if (take("!")) {
                Expr inner = unary();
                return clock -> inner.eval(clock) != 0 ? 0.0 : 1.0;
            }
            return primary();
        }

        private Expr primary() {
            if (at >= tokens.size()) throw new SyntaxError("unexpected end");
            Token token = tokens.get(at++);
            if (token.kind == Kind.NUMBER) {
                double value = token.number;
                return clock -> value;
            }
            if (token.kind == Kind.OP) {
                if (!token.text.equals("(")) throw new SyntaxError("unexpected " + token.text);
                Expr inner = ternary();
                expect(")");
                return inner;
            }
            String name = token.text;
            List<Expr> args = new ArrayList<>();
            if (take("(")) {
                if (!take(")")) {
                    do {
                        args.add(ternary());
                    } while (take(","));
                    expect(")");
                }
            }
            boolean isMath = name.startsWith("math.");
            String fnName = isMath ? name.substring(5) : "";
            MathFn fn = isMath ? MATH.get(fnName) : null;
            LiveRandom live = isMath ? LIVE_RANDOM.get(fnName) : null;
            if (fn != null && live != null) {
                return clock -> {
                    double[] values = new double[args.size()];
                    for (int i = 0; i < values.length; i++) values[i] = args.get(i).eval(clock);
                    return clock.random != null ? live.apply(clock.random, values) : fn.apply(values);
                };
            }
            if (fn != null) {
                return clock -> {
                    double[] values = new double[args.size()];
                    for (int i = 0; i < values.length; i++) values[i] = args.get(i).eval(clock);
                    return fn.apply(values);
                };
            }
            Expr query = QUERIES.get(name);
            if (query != null) return query;
            if (name.startsWith("variable.") || name.startsWith("temp.")) {
                return clock -> clock.vars != null ? clock.vars.getOrDefault(name, 0.0) : 0.0;
            }
            double constant = CONSTANTS.getOrDefault(name, 0.0);
            return clock -> constant;
        }
    }

    public static Expr compile(String source) {
        if (source == null) return null;
        String body = source.trim().replaceFirst("(?i)^return\\s+", "");
        body = body.replaceFirst(";\\s*$", "");
        if (body.isEmpty() || body.contains(";")) return null;
        if (java.util.regex.Pattern.compile("(^|[^=!<>])=($|[^=])").matcher(body).find()) return null;
        List<Token> tokens = tokenize(body);
        if (tokens == null) return null;
        try {
            return new Parser(tokens).parse();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    private static final class SyntaxError extends RuntimeException {
        SyntaxError(String message) {
            super(message);
        }
    }
}
