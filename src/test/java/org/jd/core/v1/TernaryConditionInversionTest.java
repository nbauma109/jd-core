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
 * The code which a condition of the form 'c ? x : y' leaves by a 'break' is executed when the condition does not hold: the 'if' which is written for the
 * code which stays must invert the two operands. The source which is decompiled must compile, and give the same results.
 */
public class TernaryConditionInversionTest extends AbstractJdTest {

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

    @Test
    public void testBreakOutOfTheBranchesOfACondition() throws Exception {
        roundTrip("BranchesBreak", inClass("BranchesBreak", """
                ops: {
                    if (a) {
                        if (b) break ops;
                    } else {
                        if (c) break ops;
                    }
                    s.append('g');
                }
                s.append('e');
                """), "ge ge ge e e ge e e ge ge ge e e ge e e ge ge ge e e ge e e ge ge ge e e ge e e ");
    }

    /** The operands are themselves conditions with '&&' */
    @Test
    public void testOperandsWhichAreCompoundConditions() throws Exception {
        roundTrip("CompoundOperands", inClass("CompoundOperands", """
                ops: {
                    if (a) {
                        if (b && kind > 1) break ops;
                    } else {
                        if (c || kind == 0) break ops;
                    }
                    s.append('g');
                }
                s.append('e');
                """), "e ge e ge e ge e ge ge ge ge ge e ge e ge ge ge ge e e ge e e ge ge ge e e ge e e ");
    }

    /** The operands of a ternary operator which is a value, in a condition, are no conditions: nothing is inverted */
    @Test
    public void testTernaryValueInACondition() throws Exception {
        roundTrip("ValueInCondition", inClass("ValueInCondition", """
                if ((a ? kind : 3 - kind) > 1) {
                    s.append('g');
                } else {
                    s.append('o');
                }
                ops: {
                    if ((b ? kind : 3 - kind) > 1) break ops;
                    s.append('h');
                }
                s.append('e');
                """), "ge oe ghe ohe ge oe ghe ohe ge oe ghe ohe ge oe ghe ohe ohe ghe oe ge ohe ghe oe ge ohe ghe oe ge ohe ghe oe ge ");
    }

    /** The two failed tests of 'a && b' go to the same operand: the ternary operator holds it twice, and it is inverted once */
    @Test
    public void testOperandSharedByTheTwoArms() throws Exception {
        roundTripSame("SharedOperand", inClass("SharedOperand", """
                int n = 0;
                ops: {
                    if (a && b) {
                        if (c) break ops;
                    } else {
                        if (kind > 1) break ops;
                    }
                    n++;
                }
                s.append(n);
                """));
    }
}
