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
 * Several jumps of a method reach code which starts with a condition and ends by a 'return': each of them gets its own copy of it. A copy which shares the
 * blocks of another one prints an 'if' without its body. The source which is decompiled must compile, and give the same results.
 */
public class SharedTailOfSeveralJumpsTest extends AbstractJdTest {

    /** Compiles the source with javac and with the Eclipse compiler in turn, then decompiles, compiles again and runs the two versions */
    private void roundTrip(String name, String source, String expected) throws Exception {
        for (boolean eclipse : new boolean[] {false, true}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);

            assertEquals(List.of(), eclipse ? CompilerUtil.compileWithEclipse("17", original, file) : CompilerUtil.compileWithJavac("17", original, file));

            String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertTrue((eclipse ? "ecj\n" : "javac\n") + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            assertEquals(printed, expected, original.findClassByInternalName(name).getMethod("run").invoke(null));
            assertEquals(printed, expected, rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
        }
    }

    /** Same as {@link #roundTrip}, with the result of the original class as the expected one */
    private void roundTripSame(String name, String source) throws Exception {
        for (boolean eclipse : new boolean[] {false, true}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);

            assertEquals(List.of(), eclipse ? CompilerUtil.compileWithEclipse("17", original, file) : CompilerUtil.compileWithJavac("17", original, file));

            String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertTrue((eclipse ? "ecj\n" : "javac\n") + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            assertEquals(printed, original.findClassByInternalName(name).getMethod("run").invoke(null), rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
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

    /** Two jumps out of a block, and the way through it, reach a condition and the statements after it */
    @Test
    public void testConditionAfterABlockLeftBySeveralJumps() throws Exception {
        roundTrip("SeveralJumps", inClass("SeveralJumps", """
                if (c) {
                    ops: {
                        if (a) {
                            boolean first = kind != 2;
                            if (first) break ops;
                        } else {
                            boolean second = kind == 1;
                            if (second) break ops;
                        }
                        s.append('g');
                        s.append('r');
                    }
                }
                if (kind != 3) {
                    s.append('m');
                }
                s.append('e');
                """), "me me me me grme me grme me me me me me me me me me me me me me grme grme grme grme e e e e gre e gre e ");
    }

    /** The code which follows holds a condition with an 'else' */
    @Test
    public void testTailWithAnElse() throws Exception {
        roundTrip("TailWithElse", inClass("TailWithElse", """
                if (c) {
                    ops: {
                        if (a) {
                            if (kind != 2) break ops;
                        } else {
                            if (kind == 1) break ops;
                        }
                        s.append('g');
                    }
                }
                if (b) {
                    s.append('p');
                } else {
                    s.append('q');
                }
                s.append('e');
                """), "qe qe pe pe gqe qe gpe pe qe qe pe pe qe qe pe pe qe qe pe pe gqe gqe gpe gpe qe qe pe pe gqe qe gpe pe ");
    }

    private static String sharedTail(String name, String tail) {
        return inClass(name, """
                if (c) {
                    ops: {
                        if (a) {
                            if (kind != 2) break ops;
                        } else {
                            if (kind == 1) break ops;
                        }
                        s.append('g');
                    }
                }
                %s
                """.formatted(tail));
    }

    /** The code which follows holds an 'if' with a body of several blocks, which each jump gets a copy of */
    @Test
    public void testTailWithANestedIf() throws Exception {
        roundTripSame("TailWithNestedIf", sharedTail("TailWithNestedIf", """
                if (b) {
                    s.append('p');
                    if (kind == 0) {
                        s.append('z');
                    }
                    s.append('y');
                } else {
                    s.append('q');
                    if (kind == 3) {
                        s.append('w');
                    }
                }
                s.append('e');"""));
    }

    /** The code which follows holds a loop, which cannot be copied: it is written once */
    @Test
    public void testTailWithALoop() throws Exception {
        roundTripSame("TailWithLoop", sharedTail("TailWithLoop", """
                if (b) {
                    s.append('p');
                }
                for (int n = 0; n < kind; n++) {
                    s.append('f');
                }
                s.append('e');"""));
    }

    private static String sharedBody(String name, String body) {
        return inClass(name, """
                if (c) {
                    ops: {
                        if (a) {
                            boolean first = kind != 2;
                            if (first) break ops;
                        } else {
                            boolean second = kind == 1;
                            if (second) break ops;
                        }
                        s.append('g');
                        s.append('r');
                    }
                }
                if (kind != 3) {
                    %s
                }
                s.append('e');
                """.formatted(body));
    }

    /** The condition which the jumps share has a body with an 'if' and an 'else', each of several blocks */
    @Test
    public void testSharedConditionWithNestedIfElse() throws Exception {
        roundTripSame("SharedNestedIfElse", sharedBody("SharedNestedIfElse", """
                s.append('m');
                if (b) {
                    s.append('x');
                    if (kind == 0) {
                        s.append('k');
                    }
                    s.append('y');
                } else {
                    s.append('z');
                    if (kind == 2) {
                        s.append('l');
                    }
                    s.append('w');
                }
                s.append('n');"""));
    }

    /** The condition which the jumps share has a body with a loop, which cannot be copied */
    @Test
    public void testSharedConditionWithALoop() throws Exception {
        roundTripSame("SharedLoop", sharedBody("SharedLoop", """
                s.append('m');
                for (int n = 0; n < kind; n++) {
                    s.append('f');
                }"""));
    }

    /** The shared tail starts with an 'if' without body, whose condition has to run: its body is the end marker, which is not copied */
    @Test
    public void testTailWithAnEmptyIf() throws Exception {
        roundTripSame("TailWithEmptyIf", """
                public class TailWithEmptyIf {
                    static boolean touch(StringBuilder s, int n) {
                        s.append(n);
                        return n > 1;
                    }
                    static String trace(int kind, boolean a, boolean b, boolean c) {
                        StringBuilder s = new StringBuilder();
                        if (c) {
                            ops: {
                                if (a) {
                                    boolean first = kind != 2;
                                    if (first) break ops;
                                } else {
                                    boolean second = kind == 1;
                                    if (second) break ops;
                                }
                                s.append('g');
                                s.append('r');
                            }
                        }
                        if (touch(s, kind)) {
                        }
                        s.append('e');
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
                """);
    }
}
