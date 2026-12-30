package net.voxelyn.entitymodels.anim;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

/**
 * Reads one animation formula of a resource pack, such as {@code clamp(sin(age/8)*0.2, -0.1, 0.1)}, into something
 * that can be worked out for an entity. True is 1 and false is 0. Written for Voxelyn Entity Models from OptiFine's
 * published description of the format; the order of the operators and {@code random} follow Entity Model Features.
 */
public final class Formula {
    // Far more than a real formula needs. A server can send a pack, so a formula has to have an end.
    private static final int MAX_LENGTH = 50_000;
    private static final int MAX_DEPTH = 200;

    /** A part of a formula. */
    public interface Num {
        float get(Live live);

        /** The same value for every entity: worked out once, when the pack is read. */
        record Const(float value) implements Num {
            @Override
            public float get(Live live) {
                return value;
            }
        }
    }

    /** Finds what a name such as {@code limb_speed}, {@code var.hop} or {@code head.rx} stands for. */
    public interface Names {
        /** Throws {@link IllegalArgumentException} for a name that can't be read. */
        Num find(String name);
    }

    private final String text;
    private final Names names;
    private int at;
    private int depth;

    private Formula(String text, Names names) {
        this.text = text;
        this.names = names;
    }

    /** Throws {@link IllegalArgumentException} saying what is wrong with a formula that can't be read. */
    public static Num read(String text, Names names) {
        if (text.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("a formula over " + MAX_LENGTH + " characters long");
        }
        Formula f = new Formula(text, names);
        Num num = f.logic();
        if (f.peek() != 0) {
            throw f.wrong("unexpected '" + f.peek() + "'");
        }
        return num;
    }

    static boolean is(float value) {
        return value != 0 && value == value;
    }

    static float bool(boolean value) {
        return value ? 1 : 0;
    }

    private IllegalArgumentException wrong(String what) {
        return new IllegalArgumentException(what + " at character " + (at + 1) + " of \"" + text + "\"");
    }

    /** The next character that isn't a space, or 0 at the end. */
    private char peek() {
        while (at < text.length() && Character.isWhitespace(text.charAt(at))) {
            at++;
        }
        return at < text.length() ? text.charAt(at) : 0;
    }

    private boolean take(String token) {
        peek();
        if (text.startsWith(token, at)) {
            at += token.length();
            return true;
        }
        return false;
    }

    private void need(char c) {
        if (peek() != c) {
            throw wrong("expected '" + c + "'");
        }
        at++;
    }

    /** {@code &&} and {@code ||}: one level, left to right, as OptiFine has them. */
    private Num logic() {
        if (++depth > MAX_DEPTH) {
            throw new IllegalArgumentException("a formula nested over " + MAX_DEPTH + " deep");
        }
        Num left = compare();
        while (true) {
            if (take("&&")) {
                Num a = left, b = compare();
                left = fold(l -> bool(is(a.get(l)) && is(b.get(l))), a, b);
            } else if (take("||")) {
                Num a = left, b = compare();
                left = fold(l -> bool(is(a.get(l)) || is(b.get(l))), a, b);
            } else {
                depth--;
                return left;
            }
        }
    }

    private Num compare() {
        Num left = sum();
        while (true) {
            Num a = left;
            if (take("==")) {
                Num b = sum();
                left = fold(l -> bool(a.get(l) == b.get(l)), a, b);
            } else if (take("!=")) {
                Num b = sum();
                left = fold(l -> bool(a.get(l) != b.get(l)), a, b);
            } else if (take("<=")) {
                Num b = sum();
                left = fold(l -> bool(a.get(l) <= b.get(l)), a, b);
            } else if (take(">=")) {
                Num b = sum();
                left = fold(l -> bool(a.get(l) >= b.get(l)), a, b);
            } else if (take("<")) {
                Num b = sum();
                left = fold(l -> bool(a.get(l) < b.get(l)), a, b);
            } else if (take(">")) {
                Num b = sum();
                left = fold(l -> bool(a.get(l) > b.get(l)), a, b);
            } else {
                return left;
            }
        }
    }

    private Num sum() {
        Num left = product();
        while (true) {
            Num a = left;
            if (take("+")) {
                Num b = product();
                left = fold(l -> a.get(l) + b.get(l), a, b);
            } else if (take("-")) {
                Num b = product();
                left = fold(l -> a.get(l) - b.get(l), a, b);
            } else {
                return left;
            }
        }
    }

    private Num product() {
        Num left = single();
        while (true) {
            Num a = left;
            if (take("*")) {
                Num b = single();
                left = fold(l -> a.get(l) * b.get(l), a, b);
            } else if (take("/")) {
                Num b = single();
                left = fold(l -> a.get(l) / b.get(l), a, b);
            } else if (take("%")) {
                Num b = single();
                left = fold(l -> a.get(l) % b.get(l), a, b);
            } else {
                return left;
            }
        }
    }

    private Num single() {
        // A loop, not a call to itself: thousands of signs in a row must not run out of stack.
        boolean negative = false;
        boolean not = false;
        while (true) {
            char c = peek();
            if (c == '-') {
                negative = !negative;
            } else if (c == '!') {
                not = !not;
            } else if (c != '+') {
                break;
            }
            at++;
        }
        Num value = value();
        if (not) {
            Num v = value;
            value = fold(l -> bool(!is(v.get(l))), v);
        }
        if (negative) {
            Num v = value;
            value = fold(l -> -v.get(l), v);
        }
        return value;
    }

    private Num value() {
        if (peek() == '(') {
            at++;
            Num inner = logic();
            need(')');
            return inner;
        }
        int start = at;
        while (at < text.length() && (Character.isLetterOrDigit(text.charAt(at)) || "_.:".indexOf(text.charAt(at)) >= 0)) {
            at++;
        }
        if (at == start) {
            throw wrong(peek() == 0 ? "the formula stops too early" : "unexpected '" + peek() + "'");
        }
        String word = text.substring(start, at);
        if (peek() == '(') {
            at++;
            List<Num> args = new ArrayList<>();
            if (peek() != ')') {
                do {
                    args.add(logic());
                } while (take(","));
            }
            need(')');
            return function(word, args.toArray(Num[]::new));
        }
        char first = word.charAt(0);
        if (Character.isDigit(first) || first == '.') {
            try {
                return new Num.Const(Float.parseFloat(word));
            } catch (NumberFormatException e) {
                // a part's name can start with a digit
            }
        }
        return switch (word) {
            case "pi" -> new Num.Const((float) Math.PI);
            case "e" -> new Num.Const((float) Math.E);
            case "true" -> new Num.Const(1);
            case "false" -> new Num.Const(0);
            default -> names.find(word);
        };
    }

    /** Works a piece out now when everything in it is constant. */
    private static Num fold(Num num, Num... parts) {
        for (Num part : parts) {
            if (!(part instanceof Num.Const)) {
                return num;
            }
        }
        return new Num.Const(num.get(null));
    }

    private Num function(String name, Num[] a) {
        return switch (name) {
            case "sin" -> one(name, a, x -> (float) Math.sin(x));
            case "cos" -> one(name, a, x -> (float) Math.cos(x));
            case "tan" -> one(name, a, x -> (float) Math.tan(x));
            case "asin" -> one(name, a, x -> (float) Math.asin(x));
            case "acos" -> one(name, a, x -> (float) Math.acos(x));
            case "atan" -> one(name, a, x -> (float) Math.atan(x));
            case "torad" -> one(name, a, x -> x * (float) (Math.PI / 180));
            case "todeg" -> one(name, a, x -> x * (float) (180 / Math.PI));
            case "abs" -> one(name, a, Math::abs);
            case "floor" -> one(name, a, x -> (float) Math.floor(x));
            case "ceil" -> one(name, a, x -> (float) Math.ceil(x));
            case "round" -> one(name, a, x -> Math.round(x));
            case "frac" -> one(name, a, x -> x - (float) Math.floor(x));
            case "signum" -> one(name, a, Math::signum);
            case "exp" -> one(name, a, x -> (float) Math.exp(x));
            case "log" -> one(name, a, x -> x < 0 ? 0 : (float) Math.log(x));
            case "sqrt" -> one(name, a, x -> x < 0 ? 0 : (float) Math.sqrt(x));
            case "wrapdeg" -> one(name, a, x -> wrap(x, 360));
            case "wraprad" -> one(name, a, x -> wrap(x, (float) (Math.PI * 2)));
            case "atan2" -> two(name, a, (x, y) -> (float) Math.atan2(x, y));
            case "pow" -> two(name, a, (x, y) -> (float) Math.pow(x, y));
            case "fmod" -> two(name, a, (x, y) -> x - (float) Math.floor(x / y) * y);
            case "degdiff" -> two(name, a, (x, y) -> Math.abs(wrap(y - x, 360)));
            case "raddiff" -> two(name, a, (x, y) -> Math.abs(wrap(y - x, (float) (Math.PI * 2))));
            case "max" -> many(name, a, Math::max);
            case "min" -> many(name, a, Math::min);
            case "clamp" -> {
                count(name, a, 3, 3);
                Num x = a[0], lo = a[1], hi = a[2];
                yield fold(l -> {
                    float v = x.get(l), low = lo.get(l);
                    return v < low ? low : Math.min(v, hi.get(l));
                }, a);
            }
            case "lerp" -> {
                count(name, a, 3, 3);
                Num k = a[0], from = a[1], to = a[2];
                yield fold(l -> {
                    float f = from.get(l);
                    return f + k.get(l) * (to.get(l) - f);
                }, a);
            }
            case "between" -> {
                count(name, a, 3, 3);
                Num x = a[0], lo = a[1], hi = a[2];
                yield fold(l -> {
                    float v = x.get(l);
                    return bool(v >= lo.get(l) && v <= hi.get(l));
                }, a);
            }
            case "equals" -> {
                count(name, a, 3, 3);
                Num x = a[0], y = a[1], within = a[2];
                yield fold(l -> bool(Math.abs(x.get(l) - y.get(l)) <= within.get(l)), a);
            }
            case "in" -> {
                count(name, a, 2, Integer.MAX_VALUE);
                yield fold(l -> {
                    float v = a[0].get(l);
                    for (int i = 1; i < a.length; i++) {
                        if (v == a[i].get(l)) {
                            return 1;
                        }
                    }
                    return 0;
                }, a);
            }
            // if(when, then, [when, then, ...] otherwise)
            case "if", "ifb" -> {
                count(name, a, 3, Integer.MAX_VALUE);
                if (a.length % 2 == 0) {
                    throw wrong(name + "() has no last value for when nothing before it is true");
                }
                if (a.length == 3) {
                    Num when = a[0], then = a[1], otherwise = a[2];
                    if (when instanceof Num.Const(float value)) {
                        yield is(value) ? then : otherwise;
                    }
                    yield l -> is(when.get(l)) ? then.get(l) : otherwise.get(l);
                }
                yield fold(l -> {
                    int i = 0;
                    while (i < a.length - 1) {
                        if (is(a[i].get(l))) {
                            return a[i + 1].get(l);
                        }
                        i += 2;
                    }
                    return a[i].get(l);
                }, a);
            }
            case "random" -> {
                count(name, a, 0, 1);
                yield a.length == 0 ? l -> ThreadLocalRandom.current().nextFloat() : fold(l -> random(a[0].get(l)), a);
            }
            case "randomb" -> {
                count(name, a, 0, 1);
                yield a.length == 0 ? l -> bool(ThreadLocalRandom.current().nextBoolean())
                        : fold(l -> bool(random(a[0].get(l)) >= 0.5f), a);
            }
            // The value, or the second one while the first isn't a number.
            case "catch" -> {
                count(name, a, 2, 3);
                yield fold(l -> {
                    float v = a[0].get(l);
                    return Float.isFinite(v) ? v : a[1].get(l);
                }, a);
            }
            // For pack makers: OptiFine writes the last value to the log now and then. Here it is only passed on.
            case "print", "printb" -> {
                count(name, a, 3, 3);
                yield a[2];
            }
            default -> throw wrong("unknown function " + name + "()");
        };
    }

    private static float wrap(float x, float whole) {
        float w = x % whole;
        return w >= whole / 2 ? w - whole : w < -whole / 2 ? w + whole : w;
    }

    /** From 0 to 1, always the same for the same seed. */
    static float random(float seed) {
        int h = Float.floatToIntBits(seed);
        int x = h ^ 61 ^ h >> 16;
        x += x << 3;
        x ^= x >> 4;
        x *= 668265261;
        x ^= x >> 15;
        return Math.abs((float) x) / Integer.MAX_VALUE;
    }

    private interface One {
        float of(float x);
    }

    private interface Two {
        float of(float x, float y);
    }

    private void count(String name, Num[] a, int min, int max) {
        if (a.length < min || a.length > max) {
            throw wrong(name + "() with " + a.length + " values");
        }
    }

    private Num one(String name, Num[] a, One f) {
        count(name, a, 1, 1);
        Num x = a[0];
        return fold(l -> f.of(x.get(l)), a);
    }

    private Num two(String name, Num[] a, Two f) {
        count(name, a, 2, 2);
        Num x = a[0], y = a[1];
        return fold(l -> f.of(x.get(l), y.get(l)), a);
    }

    private Num many(String name, Num[] a, Two f) {
        count(name, a, 1, Integer.MAX_VALUE);
        return fold(l -> {
            float v = a[0].get(l);
            for (int i = 1; i < a.length; i++) {
                v = f.of(v, a[i].get(l));
            }
            return v;
        }, a);
    }
}
