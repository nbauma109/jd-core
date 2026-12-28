/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.6.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.PlainTextPrinter;
import org.junit.Test;

/** Decompiling the same class again gives the same local variable names. */
public class DeterministicLocalVariableNamesTest extends AbstractJdTest {

    /**
     * Without debug information, the loops of a method share their local variable slots and the variable of each one is
     * split from the others: the order of the splits, which gives the names, must not depend on identity hash codes.
     */
    @Test
    public void testForLoopsSharingSlots() throws Exception {
        String source = """
                public class Loops {
                    static void successive(int[] a, long[] b) {
                        for (int i = 0; i < a.length; i++) {
                            System.out.println(a[i]);
                        }
                        for (int i = 0; i < a.length; i++) {
                            System.out.println(a[i]);
                        }
                        for (long l = 0; l < b.length; l++) {
                            System.out.println(l);
                        }
                        for (long l = 0; l < b.length; l++) {
                            System.out.println(l);
                        }
                        for (char c = 'a'; c < 'z'; c++) {
                            System.out.println(c);
                        }
                        for (char c = 'a'; c < 'z'; c++) {
                            System.out.println(c);
                        }
                    }

                    static void nested(int[][] a) {
                        for (int i = 0; i < a.length; i++) {
                            for (int j = 0; j < i; j++) {
                                System.out.println(a[i][j]);
                            }
                            for (int j = 0; j < i; j++) {
                                System.out.println(a[j][i]);
                            }
                        }
                        for (int i = 0; i < a.length; i++) {
                            for (int j = 0; j < i; j++) {
                                System.out.println(a[i][j]);
                            }
                        }
                    }
                }
                """;
        InMemoryClassLoader classLoader = new InMemoryClassLoader();
        assertEquals("[]", CompilerUtil.compileWithJavacWithoutLocalVariables("17", classLoader,
                new InMemoryJavaSourceFileObject("Loops", source)).toString());

        String expected = decompile(classLoader, new PlainTextPrinter(), "Loops");

        // identity hash codes differ from one decompilation to the next, in the same JVM too
        for (int i = 0; i < 50; i++) {
            assertEquals(expected, decompile(classLoader, new PlainTextPrinter(), "Loops"));
        }
    }
}
