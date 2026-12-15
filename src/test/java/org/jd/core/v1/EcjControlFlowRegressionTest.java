/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

import java.util.List;

/**
 * Regression tests for general control-flow reduction and statement-making cases
 * exposed while decompiling ECJ 3.44.0 classes.
 */
public class EcjControlFlowRegressionTest extends AbstractJdTest {

    private void roundTrip(String name, String source) throws Exception {
        for (boolean eclipse : new boolean[] { false, true }) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);

            assertEquals(List.of(), eclipse
                    ? CompilerUtil.compileWithEclipse("17", original, file)
                    : CompilerUtil.compileWithJavac("17", original, file));

            String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertFalse(printed, printed.contains("throw null"));
            assertTrue((eclipse ? "ecj\n" : "javac\n") + printed,
                    CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));

            Object expected = original.findClassByInternalName(name).getMethod("run").invoke(null);
            Object actual = rebuilt.findClassByInternalName(name).getMethod("run").invoke(null);
            assertEquals((eclipse ? "ecj\n" : "javac\n") + printed, expected, actual);
        }
    }

    /**
     * An outer 'while (true)' with both a direct 'continue' and a nested 'while (true)' that
     * conditionally continues the outer loop must not be wrapped in a duplicate 'while (true) { ... break; }'.
     */
    @Test
    public void testNestedLoopContinuingToOuterLoop() throws Exception {
        String source = """
                public class NestedLoopOuterContinue {
                    static boolean parse(int[] ops) {
                        int i = 0;
                        try {
                            int act = 10;
                            outer: while (true) {
                                if (act == 0) {
                                    return false;
                                }
                                if (act < 5) {
                                    act = ops[i++];
                                    continue;
                                }
                                act = ops[i++];
                                while (true) {
                                    if (act == 99) {
                                        return true;
                                    }
                                    act = ops[i++];
                                    if (act > 5) {
                                        continue outer;
                                    }
                                }
                            }
                        } catch (Exception e) {
                            return false;
                        }
                    }

                    public static Object run() {
                        return parse(new int[] { 2, 6, 99 }) + ":" + parse(new int[] { 2, 0 });
                    }
                }
                """;
        roundTrip("NestedLoopOuterContinue", source);
    }

    /**
     * A multi-line ternary inside a 'for' loop whose store shares the first line must not be
     * mistaken for the loop's update block.
     */
    @Test
    public void testMultiLineTernaryInsideForLoop() throws Exception {
        String source = """
                public class MultiLineTernaryInFor {
                    static String pickA(int x) { return "A" + x; }
                    static String pickB(int x) { return "B" + x; }

                    static String eval(int[] items, boolean useA) {
                        StringBuilder sb = new StringBuilder();
                        for (int k = 0; k < items.length; k++) {
                            String v = useA ?
                                pickA(items[k]) :
                                pickB(items[k]);
                            if (v.endsWith("0")) {
                                sb.append("Z");
                                continue;
                            }
                            sb.append(v);
                        }
                        return sb.toString();
                    }

                    public static Object run() {
                        return eval(new int[] { 0, 1, 2 }, true) + "/" + eval(new int[] { 1, 0 }, false);
                    }
                }
                """;
        roundTrip("MultiLineTernaryInFor", source);
    }

    /**
     * Multiple switch cases sharing a tail that contains a short-circuit condition must not
     * trigger a false WatchDog cycle across cases.
     */
    @Test
    public void testSwitchCasesSharingShortCircuitTail() throws Exception {
        String source = """
                public class SwitchSharedShortCircuit {
                    static int check(int kind, String s, boolean flag) {
                        String leaf;
                        switch (kind) {
                            case 1:
                            case 2:
                                if (s == null) {
                                    return -1;
                                }
                                leaf = s;
                                break;
                            case 3:
                                leaf = flag ? "ok" : s;
                                break;
                            default:
                                return 0;
                        }
                        if (leaf != null && leaf.length() > 1) {
                            return leaf.length();
                        }
                        return 1;
                    }

                    public static Object run() {
                        return check(1, "abc", false) + ":" + check(3, "x", true) + ":" + check(4, "x", false);
                    }
                }
                """;
        roundTrip("SwitchSharedShortCircuit", source);
    }

    /**
     * Deeply nested 'if' branches converging on a common continuation with a trailing ternary
     * assignment must keep the ternary intact and resolve jumps without 'throw null'.
     */
    @Test
    public void testNestedIfMergeWithTrailingTernary() throws Exception {
        String source = """
                public class NestedIfTrailingTernary {
                    static int compute(boolean a, boolean b, boolean c, boolean used) {
                        int acc = 0;
                        if (a) {
                            if (b) {
                                acc += 1;
                                if (c) {
                                    acc += 2;
                                } else {
                                    acc += 4;
                                }
                            } else if (c) {
                                acc += 8;
                            } else {
                                return -1;
                            }
                        }
                        acc += used ? 10 : 20;
                        return acc;
                    }

                    public static Object run() {
                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < 16; i++) {
                            sb.append(compute((i & 1) != 0, (i & 2) != 0, (i & 4) != 0, (i & 8) != 0)).append(',');
                        }
                        return sb.toString();
                    }
                }
                """;
        roundTrip("NestedIfTrailingTernary", source);
    }

    /**
     * A loop containing a short-circuit boolean assignment where one arm shares a constant push
     * with an outer condition must not turn the shared constant push into a 'TYPE_JUMP'.
     */
    @Test
    public void testLoopWithSharedBooleanMerge() throws Exception {
        String source = """
                public class LoopSharedBooleanMerge {
                    static int eval(int n, boolean a, boolean b, boolean c) {
                        int sum = 0;
                        for (int i = 0; i < n; i++) {
                            boolean ok = a ? (b && (i % 2 == 0)) : (c && (i % 3 == 0));
                            if (ok) {
                                sum += i + 1;
                            }
                        }
                        return sum;
                    }

                    public static Object run() {
                        return eval(6, true, true, false) + ":" + eval(6, false, false, true);
                    }
                }
                """;
        roundTrip("LoopSharedBooleanMerge", source);
    }

    /**
     * A multi-line '||' or '&&' condition with a comment line between operands must still
     * aggregate into a single condition when the operands share a branch target.
     */
    @Test
    public void testMultiLineConditionWithCommentGap() throws Exception {
        String source = """
                public class MultiLineConditionComment {
                    static int dispatch(boolean a, boolean b, boolean c, boolean d, int v) {
                        if (a) {
                            return 1;
                        } else {
                            if (b
                                    || c
                                    // comment between condition operands
                                    || d) {
                                int x = d ? v + 1 : v;
                                return x * 2;
                            } else {
                                return v - 1;
                            }
                        }
                    }

                    public static Object run() {
                        StringBuilder sb = new StringBuilder();
                        for (int i = 0; i < 16; i++) {
                            sb.append(dispatch((i & 1) != 0, (i & 2) != 0, (i & 4) != 0, (i & 8) != 0, i)).append(',');
                        }
                        return sb.toString();
                    }
                }
                """;
        roundTrip("MultiLineConditionComment", source);
    }

    /**
     * A multi-line negated-left disjunction ('!a || b') with a comment line between operands
     * exercises the 'branch'-chain aggregation path as well.
     */
    @Test
    public void testMultiLineNegatedDisjunctionWithCommentGap() throws Exception {
        String source = """
                public class MultiLineNegatedDisjunction {
                    static int check(boolean a, boolean b, int v) {
                        if (!a
                                // comment between operands
                                || b) {
                            return v + 1;
                        }
                        return v - 1;
                    }

                    public static Object run() {
                        return check(false, false, 10) + ":" + check(true, false, 10) + ":" + check(true, true, 10);
                    }
                }
                """;
        roundTrip("MultiLineNegatedDisjunction", source);
    }

    /**
     * Assigning null between two ranges of the same variable must preserve variable identity,
     * while assigning null to a new variable reusing the same slot right after the previous
     * variable's scope ends must not merge the two variables.
     */
    @Test
    public void testNullAssignmentVariableIdentityAndSlotReuse() throws Exception {
        String source = """
                public class NullAssignmentGapAndReuse {
                    static String sameVariableNullGap(boolean a, boolean b) {
                        String s;
                        if (a) {
                            s = "first";
                        } else {
                            s = null;
                        }
                        if (b) {
                            s = "second";
                        }
                        return s == null ? "nil" : s;
                    }

                    static String slotReusedByDifferentVariable(boolean flag) {
                        if (flag) {
                            Integer first = Integer.valueOf(1);
                            if (first.intValue() == 1) {
                                return first.toString();
                            }
                        }
                        String second = null;
                        if (!flag) {
                            second = "second";
                        }
                        return second == null ? "none" : second;
                    }

                    public static Object run() {
                        return sameVariableNullGap(true, false)
                                + ":" + sameVariableNullGap(false, false)
                                + ":" + sameVariableNullGap(false, true)
                                + ":" + slotReusedByDifferentVariable(true)
                                + ":" + slotReusedByDifferentVariable(false);
                    }
                }
                """;
        roundTrip("NullAssignmentGapAndReuse", source);
    }

    /**
     * An outer loop containing a nested inner loop with its own exit and trailing outer-loop
     * statements must still keep the distinct inner loop.
     */
    @Test
    public void testNestedLoopWithDistinctInnerEnd() throws Exception {
        String source = """
                public class NestedLoopDistinctEnd {
                    static int runLoops(int[] ops) {
                        int i = 0;
                        int sum = 0;
                        outer: while (i < ops.length) {
                            int x = ops[i++];
                            if (x < 0) {
                                continue;
                            }
                            while (i < ops.length && ops[i] > 0) {
                                int y = ops[i++];
                                if (y == 99) {
                                    continue outer;
                                }
                                sum += y;
                            }
                            sum += x * 10;
                        }
                        return sum;
                    }

                    public static Object run() {
                        return runLoops(new int[] { -1, 2, 3, 99, 4, 0, 5 });
                    }
                }
                """;
        roundTrip("NestedLoopDistinctEnd", source);
    }
}
