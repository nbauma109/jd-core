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
 * Statements which the two branches of an 'if' share inside a labeled block, which one of them leaves early by a 'break': the code after the block
 * has a condition, so that it cannot be copied into the branch which leaves. The source which is decompiled must compile, and give the same results.
 */
public class LabeledBlockSharedTailTest extends AbstractJdTest {

    /** Compiles the source with javac and with the Eclipse compiler in turn, then decompiles, compiles again and runs the two versions */
    private void roundTrip(String name, String source, String expected) throws Exception {
        for (boolean eclipse : new boolean[] {false, true}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);

            assertEquals(List.of(), eclipse ? CompilerUtil.compileWithEclipse("17", original, file) : CompilerUtil.compileWithJavac("17", original, file));

            String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertFalse(printed, printed.contains("throw null"));
            assertTrue((eclipse ? "ecj\n" : "javac\n") + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            assertEquals(printed, expected, original.findClassByInternalName(name).getMethod("run").invoke(null));
            assertEquals(printed, expected, rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
        }
    }

    /** @return a class whose method 'run' calls 'trace' with each combination of three booleans */
    private static String inClass(String name, String body) {
        return """
                public class %s {
                    static String trace(boolean a, boolean b, boolean v) {
                        StringBuilder s = new StringBuilder();
                %s
                        return s.toString();
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (int i = 0; i < 8; i++) {
                            all.append(trace((i & 1) != 0, (i & 2) != 0, (i & 4) != 0)).append(' ');
                        }
                        return all.toString();
                    }
                }
                """.formatted(name, body);
    }

    @Test
    public void testConditionAfterTheBlock() throws Exception {
        roundTrip("ConditionAfter", inClass("ConditionAfter", """
                ops: {
                    if (a) {
                        s.append('a');
                        if (b) break ops;
                    } else {
                        s.append('b');
                    }
                    s.append('c');
                }
                if (v) s.append('v'); else s.append('o');
                """), "bco aco bco ao bcv acv bcv av ");
    }

    @Test
    public void testBreakInTheElseBranch() throws Exception {
        roundTrip("ElseBreak", inClass("ElseBreak", """
                ops: {
                    if (a) {
                        s.append('a');
                    } else {
                        s.append('b');
                        if (b) break ops;
                    }
                    s.append('c');
                }
                if (v) s.append('v'); else s.append('o');
                """), "bco aco bo aco bcv acv bv acv ");
    }

    @Test
    public void testSeveralStatementsAfterTheBlock() throws Exception {
        roundTrip("StatementsAfter", inClass("StatementsAfter", """
                ops: {
                    if (a) {
                        s.append('a');
                        if (b) break ops;
                    } else {
                        s.append('b');
                    }
                    s.append('c');
                }
                s.append('-');
                if (v) s.append('v');
                if (b) s.append('w'); else s.append('o');
                """), "bc-o ac-o bc-w a-w bc-vo ac-vo bc-vw a-vw ");
    }

    /** The conditions which share statements by '||' and '&&' leave no block: no 'break' is needed */
    @Test
    public void testSharedConditionsNeedNoBreak() throws Exception {
        roundTrip("SharedConditions", inClass("SharedConditions", """
                if (a || b) s.append('x');
                s.append('-');
                if (a && b) s.append('y'); else s.append('z');
                if (v) s.append('v'); else s.append('o');
                """), "-zo x-zo x-zo x-yo -zv x-zv x-zv x-yv ");
    }
}
