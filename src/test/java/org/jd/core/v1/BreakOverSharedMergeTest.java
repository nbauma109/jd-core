/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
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
 * A labeled block whose conditions leave it by a 'break' while other conditions skip some of its statements, and the code after the block holds
 * something which cannot be copied (a loop). The decompiled source must compile and give the same results as the original class.
 */
public class BreakOverSharedMergeTest extends AbstractJdTest {

    /** Compiles with javac, with the Eclipse compiler as the IDE does and as a build does in turn, decompiles, compiles again and compares the results of the two versions */
    private String roundTripSame(String name, String source) throws Exception {
        String printed = null;

        for (String compiler : new String[] {"javac", "ecj", "ecj-build"}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);
            List<String> errors = switch (compiler) {
                case "javac" -> CompilerUtil.compileWithJavac("17", original, file);
                case "ecj" -> CompilerUtil.compileWithEclipse("17", original, file);
                default -> CompilerUtil.compileWithEclipseDiscardingUnusedValues("17", original, file);
            };

            assertEquals(List.of(), errors);

            printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            assertFalse(compiler + "\n" + printed, printed.contains("Decompilation failed"));

            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertTrue(compiler + "\n" + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            assertEquals(printed, original.findClassByInternalName(name).getMethod("run").invoke(null), rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
        }
        return printed;
    }

    /** @return a class whose method 'run' calls 'trace' with every combination of the parameters */
    private static String inClass(String name, String body) {
        return """
                public class %s {
                    Object binding = new Object();
                    int kind;
                    boolean a;
                    boolean b;
                    boolean c;
                    StringBuilder s = new StringBuilder();
                    Object late() {
                        return s;
                    }
                    boolean p(Object o) {
                        return a;
                    }
                    Object trace(Object ctx, int mode) {
                        Object result;
                %s
                        return result.toString() + s;
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (int mode = 0; mode < 3; mode++) {
                            for (int kind = 0; kind < 4; kind++) {
                                for (int i = 0; i < 8; i++) {
                                    %s t = new %s();
                                    t.kind = kind;
                                    t.a = (i & 1) != 0;
                                    t.b = (i & 2) != 0;
                                    t.c = (i & 4) != 0;
                                    if (i == 7 && kind == 1) {
                                        t.binding = null;
                                    }
                                    all.append(t.trace("x", mode)).append(' ');
                                }
                            }
                        }
                        return all.toString();
                    }
                }
                """.formatted(name, body, name, name);
    }

    /** A condition leaves the block before statements which reach the code which ends it, and that code is also reached by a condition which skips them */
    @Test
    public void testBreakBeforeStatementsWhichReachTheMerge() throws Exception {
        roundTripSame("BreakBeforeStatements", inClass("BreakBeforeStatements", """
                        Object lc = late();
                        boolean h = this.a && this.kind > 1;
                        if (mode == 1) {
                            result = ctx;
                        } else {
                            checked: {
                                Object cb;
                                if ((cb = this.binding) == null) break checked;
                                if (this.kind != 3) {
                                    Object sc = cb.toString();
                                    if (sc.hashCode() == 5) break checked;
                                    cb.getClass();
                                }
                                s.append('m');
                            }
                            result = "o";
                            if (h) return s;
                        }
                        s.append(result.hashCode() != 0);"""));
    }

    /** The Eclipse compiler leaves a jump to the next instruction for the ternary operator whose result is unused: it has no two arms to print */
    @Test
    public void testTernaryOperatorWithAnUnusedResult() throws Exception {
        roundTripSame("UnusedTernary", inClass("UnusedTernary", """
                        if (mode == 1) {
                            result = ctx;
                        } else {
                            checked: {
                                Object cb = this.binding;
                                if (cb == null) break checked;
                                Object d = cb.hashCode() > 0 ? cb : null;
                                if (p(cb)) break checked;
                                s.append('m');
                            }
                            result = "o";
                        }
                        result.hashCode();"""));
    }

    /**
     * A chain of conditions which leave a block, after a condition which skips them, followed by a condition with a loop: the code of the loop is written
     * once, so the conditions leave the block by a 'break'. The first statement of the method (the call is not used) is how the Eclipse compiler left it.
     */
    @Test
    public void testConditionsSkippingTheCodeWhichHoldsABreak() throws Exception {
        roundTripSame("SkippedBreak", """
                public class SkippedBreak {
                    static class B {
                        boolean pub;
                        int[] parameters = new int[0];
                        B2 declaringClass = new B2();
                        boolean isPublic() {
                            return pub;
                        }
                    }
                    static class B2 {
                        boolean st;
                        Object found;
                        boolean isStatic() {
                            return st;
                        }
                        Object find(int i, boolean b) {
                            return found;
                        }
                    }
                    B binding;
                    Object call;
                    Object[] tps;
                    boolean syntax;
                    int kind;
                    StringBuilder s = new StringBuilder();
                    void rep() {
                        s.append('r');
                    }
                    void rep(Object o) {
                        s.append('p');
                    }
                    String trace(int mode, Object ctx) {
                        Object c;
                        try {
                            boolean h = this.call != null && this.call.hashCode() > 0;
                            if (mode == 1) {
                                c = ctx;
                            } else {
                                checkUnused: {
                                    B cb;
                                    if ((cb = this.binding) == null) break checkUnused;
                                    if (this.kind != 3) {
                                        B2 dc = cb.declaringClass;
                                        if (cb.isPublic() && cb.parameters.length == 0 && dc.isStatic() && dc.find(1, false) != null)
                                            break checkUnused;
                                    }
                                    rep();
                                }
                                if (this.tps != null && !this.syntax) {
                                    for (Object tp : this.tps) {
                                        if (tp.hashCode() == 0) {
                                            rep(tp);
                                        }
                                    }
                                }
                                c = "o";
                            }
                            c.hashCode();
                        } catch (IllegalStateException e) {
                            this.syntax = true;
                        }
                        return s.toString();
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (int mode = 0; mode < 2; mode++) {
                            for (int kind = 0; kind < 4; kind++) {
                                for (int i = 0; i < 64; i++) {
                                    SkippedBreak t = new SkippedBreak();
                                    t.kind = kind;
                                    if ((i & 1) != 0) {
                                        t.binding = new B();
                                        t.binding.pub = (i & 2) != 0;
                                        t.binding.declaringClass.st = (i & 4) != 0;
                                        t.binding.declaringClass.found = (i & 8) != 0 ? "f" : null;
                                    }
                                    t.call = (i & 16) != 0 ? "c" : null;
                                    t.tps = (i & 32) != 0 ? new Object[] {"a", 0} : null;
                                    t.syntax = kind == 1;
                                    all.append(t.trace(mode, "x")).append(' ');
                                }
                            }
                        }
                        return all.toString();
                    }
                }
                """);
    }

    /** A loop whose update follows a condition which skips statements: the update must still run for every iteration */
    @Test
    public void testLoopUpdateAfterASkippedMerge() throws Exception {
        roundTripSame("LoopUpdate", inClass("LoopUpdate", """
                        Object[] args = new Object[] {"a", "b", "c"};
                        boolean changed = false;
                        for (int t = 0, length = args.length; t < length; t++) {
                            Object resolved = t == this.kind ? "z" : args[t];
                            if (resolved != args[t]) {
                                if (!changed) {
                                    args = (Object[]) args.clone();
                                    changed = true;
                                }
                                args[t] = resolved;
                            }
                        }
                        result = String.valueOf(changed) + args[this.kind % 3];
                        if (this.a) {
                            s.append('a');
                        }"""));
    }

    /** An ordinary chain of conditions needs no label: no 'break' is introduced for a plain 'if' */
    @Test
    public void testPlainConditionsNeedNoLabel() throws Exception {
        String printed = roundTripSame("PlainConditions", inClass("PlainConditions", """
                        if (this.a) {
                            s.append('a');
                        } else if (this.b) {
                            s.append('b');
                        } else if (this.kind == 2) {
                            s.append('k');
                        }
                        s.append('m');
                        result = ctx;"""));

        assertFalse(printed, printed.contains("break"));
    }
}
