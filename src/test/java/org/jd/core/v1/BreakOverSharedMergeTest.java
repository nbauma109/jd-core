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

    /** @return a class whose method 'run' calls 'h' with every combination of the flags and prints what it does */
    private static String leavingALoop(String name, String body) {
        return """
                public class %s {
                    static class Ctx {
                        Ctx parent;
                    }
                    StringBuilder out = new StringBuilder();
                    Object tracker;
                    Object other;
                    Ctx tc;
                    Object analyse(Object a) {
                        out.append('a');
                        return a;
                    }
                    void mark(Object o) {
                        out.append('m');
                    }
                    void h(Object rhs, Ctx flow, boolean ann, boolean pre) {
                %s
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (int i = 0; i < 64; i++) {
                            %s t = new %s();
                            Ctx deep = new Ctx();
                            deep.parent = new Ctx();
                            deep.parent.parent = new Ctx();
                            t.tc = (i & 8) != 0 ? ((i & 16) != 0 ? deep.parent : new Ctx()) : null;
                            t.tracker = (i & 4) != 0 ? "t" : null;
                            t.other = (i & 32) != 0 ? "o" : null;
                            t.h("r", deep, (i & 1) != 0, (i & 2) != 0);
                            all.append(t.out).append(' ');
                        }
                        return all.toString();
                    }
                }
                """.formatted(name, body, name, name);
    }

    /** A 'break' out of a loop leaves the whole method: it is a 'return', there is no label which could end where the method does */
    @Test
    public void testBreakOutOfALoopToTheEndOfTheMethod() throws Exception {
        roundTripSame("LoopToEnd", leavingALoop("LoopToEnd", """
                        if (pre) {
                            this.tracker = rhs;
                        } else if (this.tracker != null) {
                            Ctx cur = flow;
                            check: {
                                if (tc != null) {
                                    while (cur != null) {
                                        if (tc == cur) {
                                            break check;
                                        }
                                        cur = cur.parent;
                                    }
                                }
                                this.tracker = analyse(rhs);
                            }
                        } else {
                            if (!ann) {
                                mark(rhs);
                            }
                        }"""));
    }

    /** The code which follows is copied into another branch which returns, and a 'break' out of a loop goes to the copy which every path reaches */
    @Test
    public void testBreakOutOfALoopToCopiedCode() throws Exception {
        roundTripSame("LoopToCopy", """
                public class LoopToCopy {
                    static class Ctx {
                        Ctx parent;
                    }
                    static class T {
                        Object cur;
                        boolean owned;
                        Ctx tc;
                        int st;
                    }
                    StringBuilder out = new StringBuilder();
                    Object closeTracker;
                    T rt;
                    void attach(T t, Object o) {
                        out.append('t');
                    }
                    void markNull(T t) {
                        out.append('n');
                    }
                    void report(Object o) {
                        out.append('r');
                    }
                    Object analyse(Object a, T prev) {
                        out.append('a');
                        return a;
                    }
                    void h(Object rhs, Object loc, Object location, T prevTracker, T disc, boolean ann, Ctx flow) {
                        rhsAnalysis:
                        if (rhs != null) {
                            T t = rt;
                            if (t != null) {
                                if (this.closeTracker == null) {
                                    if (t.cur == location) {
                                        t.st &= 5;
                                    }
                                } else {
                                    if (rhs instanceof String || rhs instanceof Integer || rhs instanceof Long || rhs instanceof Number) {
                                        if (t == disc)
                                            return;
                                        if (this.closeTracker == t && t.owned) {
                                            break rhsAnalysis;
                                        }
                                    }
                                    attach(t, loc);
                                }
                            } else if (prevTracker != null) {
                                Ctx cur = flow;
                                check: {
                                    if (prevTracker.tc != null) {
                                        while (cur != null) {
                                            if (prevTracker.tc == cur) {
                                                break check;
                                            }
                                            cur = cur.parent;
                                        }
                                    }
                                    this.closeTracker = analyse(rhs, prevTracker);
                                }
                            } else {
                                if (rt != null) {
                                    if (!ann) {
                                        if ((rt.st & 7) == 0)
                                            markNull(rt);
                                    }
                                }
                            }
                        }
                        if (disc != null) {
                            if (disc.cur != null && disc.cur == flow) {
                                report(disc);
                            } else {
                                out.append(disc.st);
                            }
                        }
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (int i = 0; i < 1024; i++) {
                            LoopToCopy x = new LoopToCopy();
                            Ctx deep = new Ctx();
                            deep.parent = new Ctx();
                            T disc = new T();
                            T prev = new T();
                            T cur = new T();
                            cur.owned = (i & 2) != 0;
                            cur.cur = (i & 4) != 0 ? "loc" : null;
                            disc.cur = (i & 8) != 0 ? deep : null;
                            prev.tc = (i & 16) != 0 ? ((i & 32) != 0 ? deep.parent : new Ctx()) : null;
                            x.rt = (i & 64) != 0 ? cur : null;
                            x.closeTracker = (i & 128) != 0 ? ((i & 1) != 0 ? cur : "c") : null;
                            Object rhs = (i & 256) != 0 ? "r" : ((i & 512) != 0 ? Integer.valueOf(1) : null);
                            x.h(rhs, "l", "loc", (i & 16) != 0 || (i & 64) == 0 ? prev : null, (i & 1) != 0 && (i & 128) != 0 ? cur : disc, (i & 256) != 0 && (i & 2) != 0, deep);
                            all.append(x.out).append(' ');
                        }
                        return all.toString();
                    }
                }
                """);
    }

    /**
     * The statement which follows a chain of conditions is reached by the first of them and by the last, whose other arm leaves the block by a 'break':
     * it follows the whole 'if', it is not part of it
     */
    @Test
    public void testStatementAfterAnIfWhoseLastConditionBreaks() throws Exception {
        roundTripSame("AfterIf", """
                public class AfterIf {
                    static class T {
                        Object owned;
                        int st;
                        T inner;
                        Object binding;
                    }
                    StringBuilder out = new StringBuilder();
                    Object closeTracker;
                    T rt;
                    void attach(Object o) {
                        out.append('t');
                    }
                    void record(int s) {
                        out.append('r').append(s);
                    }
                    void h(Object rhs, T disc, Object scope, Object other) {
                        rhsAnalysis:
                        if (rhs != other) {
                            T t = rt;
                            if (this.closeTracker != null) {
                                if (rhs instanceof String || rhs instanceof Integer || rhs instanceof Long || rhs instanceof Number) {
                                    if (t == disc)
                                        return;
                                    if (this.closeTracker == t && t.owned != null) {
                                        this.closeTracker = new Object();
                                        break rhsAnalysis;
                                    }
                                }
                                attach(rhs);
                            }
                        }
                        if (disc != null) {
                            if (disc.inner != null && disc.inner.binding == scope) {
                                attach(scope);
                            } else {
                                int s = disc.st;
                                if (s != 0)
                                    record(s);
                            }
                        }
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (int i = 0; i < 512; i++) {
                            AfterIf x = new AfterIf();
                            T disc = new T();
                            T t = new T();
                            disc.st = (i & 1) != 0 ? 3 : 0;
                            disc.inner = (i & 2) != 0 ? new T() : null;
                            if (disc.inner != null) {
                                disc.inner.binding = (i & 4) != 0 ? "s" : null;
                            }
                            t.owned = (i & 8) != 0 ? "o" : null;
                            x.rt = t;
                            x.closeTracker = (i & 16) != 0 ? ((i & 32) != 0 ? t : "c") : null;
                            Object rhs = (i & 64) != 0 ? "r" : ((i & 128) != 0 ? Integer.valueOf(1) : new Object());
                            x.h(rhs, (i & 256) != 0 ? t : disc, (i & 4) != 0 ? "s" : "z", (i & 1) != 0 ? "q" : null);
                            all.append(x.out).append(' ');
                        }
                        return all.toString();
                    }
                }
                """);
    }

    /**
     * Several jumps leave a block for the code which ends it (a condition, a statement and a condition in an arm), over merges which others reach: the
     * code which ends the block is written once, after it
     */
    @Test
    public void testJumpsOverMergesToTheEndOfABlock() throws Exception {
        roundTripSame("OverMerges", """
                public class OverMerges {
                    static class B {
                        int pos;
                        Object type;
                        boolean pv;
                        boolean arr;
                    }
                    StringBuilder out = new StringBuilder();
                    B binding;
                    Object init;
                    Object konst;
                    int bits;
                    void generateCode() {
                        if (this.binding.pos != -1) {
                            out.append('v');
                        }
                        if ((this.bits & 1) == 0) {
                            return;
                        }
                        int pc = out.length();
                        generateInit: {
                            if (this.init == null && !this.binding.pv)
                                break generateInit;
                            if (this.init != null) {
                                if (this.binding.pos < 0) {
                                    if (this.init != this.konst)
                                        break generateInit;
                                    out.append('g');
                                    break generateInit;
                                }
                                out.append('G');
                                if (this.binding.arr && ((this.init instanceof String) && (this.init.hashCode() == 0))) {
                                    out.append('c');
                                }
                            }
                            out.append('s');
                            if ((this.bits & 8) != 0) {
                                out.append('r');
                            }
                        }
                        out.append(pc);
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (int i = 0; i < 512; i++) {
                            OverMerges x = new OverMerges();
                            x.binding = new B();
                            x.binding.pos = (i & 1) != 0 ? -1 : ((i & 2) != 0 ? 3 : -2);
                            x.binding.pv = (i & 4) != 0;
                            x.binding.arr = (i & 8) != 0;
                            x.init = (i & 16) != 0 ? ((i & 32) != 0 ? "" : "s") : null;
                            x.konst = (i & 64) != 0 ? x.init : "k";
                            x.bits = ((i & 128) != 0 ? 1 : 0) | ((i & 256) != 0 ? 8 : 0);
                            x.generateCode();
                            all.append(x.out).append(' ');
                        }
                        return all.toString();
                    }
                }
                """);
    }
}
