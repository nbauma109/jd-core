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
 * Statements which several conditions of a branch reach, after the code which a 'break' leaves: they are not the else of any of the conditions, and
 * no block around the branch can end right before them. The source which is decompiled must compile, and give the same results.
 */
public class SharedStatementsOfSeveralConditionsTest extends AbstractJdTest {

    /** Compiles the source with javac and with the Eclipse compiler in turn, then decompiles, compiles again and runs the two versions */
    private void roundTrip(String name, String source, String expected) throws Exception {
        for (boolean eclipse : new boolean[] {false, true}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);

            assertEquals(List.of(), eclipse ? CompilerUtil.compileWithEclipse("17", original, file) : CompilerUtil.compileWithJavac("17", original, file));

            String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertFalse((eclipse ? "ecj\n" : "javac\n") + printed, printed.contains("throw null"));
            assertTrue((eclipse ? "ecj\n" : "javac\n") + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            assertEquals(printed, expected, original.findClassByInternalName(name).getMethod("run").invoke(null));
            assertEquals(printed, expected, rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
        }
    }

    /** @return a class whose method 'run' calls 'trace' with every combination of the parameters */
    private static String inClass(String name, String body) {
        return """
                public class %s {
                    static String trace(int kind, boolean a, boolean b, boolean c) {
                        StringBuilder s = new StringBuilder();
                %s
                        return s.toString();
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (int kind = 0; kind < 4; kind++) {
                            for (int i = 0; i < 8; i++) {
                                all.append(trace(kind, (i & 1) != 0, (i & 2) != 0, (i & 4) != 0)).append(' ');
                            }
                        }
                        return all.toString();
                    }
                }
                """.formatted(name, body);
    }

    /** The code which follows 'm' is reached by the three alternatives of the condition and by the two conditions in its branch */
    @Test
    public void testStatementsAfterAnAlternativeOfConditions() throws Exception {
        roundTrip("SeveralConditions", inClass("SeveralConditions", """
                done: if (a) {
                    if (b) {
                        if (kind == 0) {
                            s.append('1');
                            if (c) s.append('2');
                        } else {
                            if (kind == 1 || kind == 2 || kind == 3) {
                                if (c && kind == 3) return s.append('r').toString();
                                if (a && kind == 2) {
                                    s.append('n');
                                    break done;
                                }
                            }
                            s.append('m');
                        }
                    } else if (c) {
                        s.append('h');
                    } else {
                        s.append('i');
                    }
                }
                if (c) s.append('t');
                """), " i  1 t ht t 12t  i  m t ht t mt  i  n t ht t nt  i  m t ht t r ");
    }
}
