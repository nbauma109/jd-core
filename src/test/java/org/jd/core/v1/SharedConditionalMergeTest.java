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
 * A conditional merge (code which starts with an 'if' and which a lot of jumps reach, such as the code which follows a labeled block left by 'break label'
 * from several places) which no 'if' can be built around: it is written once, and the other jumps leave to it with 'break label'. The decompiled source must
 * compile and give the same results as the original class.
 */
public class SharedConditionalMergeTest extends AbstractJdTest {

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
            assertFalse(compiler + "\n" + printed, printed.contains("throw null"));

            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertTrue(compiler + "\n" + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            assertEquals(printed, original.findClassByInternalName(name).getMethod("run").invoke(null), rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
        }
        return printed;
    }

    /** @return a class whose method 'run' calls 'trace' with every value of the selector and of the flags */
    private static String inClass(String name, String body) {
        return """
                public class %s {
                    StringBuilder s = new StringBuilder();
                    int kind;
                    boolean flag;
                    void a(int i) {
                        s.append(i).append(',');
                    }
                    void trace(int type, Object coll) {
                %s
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (int type = 0; type < 7; type++) {
                            for (int i = 0; i < 8; i++) {
                                %s t = new %s();
                                t.kind = i & 3;
                                t.flag = (i & 4) != 0;
                                t.trace(type, (i & 1) != 0 ? "x" : null);
                                all.append(t.s).append(' ');
                            }
                        }
                        return all.toString();
                    }
                }
                """.formatted(name, body, name, name);
    }

    /** A labeled block left from the middle of an 'if', followed by an 'if' which contains a loop and which the jumps over the block reach too */
    @Test
    public void testLabeledBlockBeforeAConditionalWithALoop() throws Exception {
        String printed = roundTripSame("SharedMerge1", inClass("SharedMerge1", """
                        if (coll != null) {
                            lbl: {
                                if (type == 5) {
                                    if (kind > 1) {
                                        break lbl;
                                    }
                                    if (flag) {
                                        a(1);
                                    }
                                }
                                if (type > 2 ) {
                                    a(2);
                                } else {
                                    if (!flag) {
                                        coll = null;
                                    }
                                }
                            }
                        }
                        if (coll != null) {
                            for (int i = 0; i < kind; i++) {
                                a(10 + i);
                            }
                        }
                """));
        assertTrue(printed, printed.contains("labelMerge"));
    }

    /** The code which the jumps reach has an 'else' too */
    @Test
    public void testConditionalWithALoopAndAnElse() throws Exception {
        roundTripSame("SharedMerge2", inClass("SharedMerge2", """
                        if (coll != null) {
                            lbl: {
                                if (type == 5) {
                                    if (kind > 1) {
                                        break lbl;
                                    }
                                    if (flag) {
                                        a(1);
                                    }
                                }
                                if (type > 2 && (kind != 1 || flag)) {
                                    a(2);
                                } else {
                                    if (!flag) {
                                        coll = null;
                                    }
                                }
                            }
                        }
                        if (kind != 0) {
                            for (int i = 0; i < kind; i++) {
                                if (i % 2 == 0) {
                                    a(10 + i);
                                } else {
                                    a(20 + i);
                                }
                            }
                        } else {
                            if (flag) {
                                a(3);
                            }
                        }
                """));
    }

    /** The same inside 'try ... finally' */
    @Test
    public void testInsideTryFinally() throws Exception {
        roundTripSame("SharedMerge3", inClass("SharedMerge3", """
                        try {
                            if (coll != null) {
                                lbl: {
                                    if (type == 5) {
                                        if (kind > 1) {
                                            break lbl;
                                        }
                                        if (flag) {
                                            a(1);
                                        }
                                    }
                                    if (type > 2 ) {
                                        a(2);
                                    } else {
                                        if (!flag) {
                                            coll = null;
                                        }
                                    }
                                }
                            }
                            if (coll != null) {
                                for (int i = 0; i < kind; i++) {
                                    a(10 + i);
                                }
                            } else {
                                if (flag) {
                                    a(3);
                                }
                            }
                        } finally {
                            if (kind != 3) {
                                a(99);
                            }
                        }
                """));
    }

    /** A conditional which only one 'if' reaches is not moved: no label is needed */
    @Test
    public void testSimpleConditionalIsUnchanged() throws Exception {
        String printed = roundTripSame("SharedMerge4", inClass("SharedMerge4", """
                        if (type == 1) {
                            a(1);
                        }
                        if (coll != null) {
                            for (int i = 0; i < kind; i++) {
                                a(10 + i);
                            }
                        } else {
                            a(4);
                        }
                """));
        assertFalse(printed, printed.contains("labelMerge"));
    }

    /** The jumps reach statements followed by a conditional */
    @Test
    public void testStatementsBeforeAConditional() throws Exception {
        roundTripSame("SharedMerge5", inClass("SharedMerge5", """
                        if (coll != null) {
                            lbl: {
                                if (type == 5) {
                                    if (kind > 1) {
                                        break lbl;
                                    }
                                    if (flag) {
                                        a(1);
                                    }
                                }
                                if (type > 2 ) {
                                    a(2);
                                } else {
                                    if (!flag) {
                                        coll = null;
                                    }
                                }
                            }
                        }
                        a(7);
                        if (kind != 0) {
                            for (int i = 0; i < kind; i++) {
                                a(10 + i);
                            }
                        } else {
                            a(3);
                        }
                """));
    }

    /** A labeled block left by a 'break' from inside nested conditions, whose code after the conditions is reached by the conditions which skip them too */
    @Test
    public void testBreakOverAConditionalWhichTheOuterConditionSkips() throws Exception {
        roundTripSame("SharedMerge6", inClass("SharedMerge6", """
                        lbl: {
                            if (kind == 0) {
                                if (flag) {
                                    if (type > 2) {
                                        if (coll != null && type != 6) {
                                            a(1);
                                        } else {
                                            a(2);
                                        }
                                        break lbl;
                                    }
                                }
                                if (type > 4 && (!flag || kind > 1)) {
                                    a(3);
                                }
                            }
                            if (type > 1) {
                                if (flag) {
                                    a(4);
                                }
                            }
                        }
                        if (type > 1 && flag && coll != null) {
                            a(5);
                        }
                """));
    }

    /** Several breaks out of the block, from different depths, over the same conditionals */
    @Test
    public void testSeveralBreaksOverConditionals() throws Exception {
        roundTripSame("SharedMerge7", inClass("SharedMerge7", """
                        lbl: {
                            if (kind != 3) {
                                if (type == 1) {
                                    a(1);
                                    break lbl;
                                }
                                if (flag) {
                                    if (type == 2) {
                                        a(2);
                                        break lbl;
                                    }
                                    if (coll != null && type > 4) {
                                        a(3);
                                    }
                                }
                            }
                            if (type > 2) {
                                if (!flag) {
                                    a(4);
                                }
                            }
                        }
                        if (type > 1 && flag && coll != null) {
                            a(5);
                        }
                """));
    }
}
