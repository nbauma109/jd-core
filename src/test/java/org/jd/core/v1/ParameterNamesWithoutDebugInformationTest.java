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
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

/** The generated names of parameters are the ones which JD-Core V0 generates for them. */
public class ParameterNamesWithoutDebugInformationTest extends AbstractJdTest {

    @Test
    public void testArraysOfPrimitiveTypesAndHiddenParametersOfEnums() throws Exception {
        String source = """
                public class Names {
                    enum Color {
                        RED(1);

                        Color(int code) {
                            System.out.println(code);
                        }
                    }

                    static void arrays(int[] a, boolean[][] b, String[] c, int[] d) {
                        System.out.println("" + a + b + c + d);
                    }
                }
                """;
        InMemoryClassLoader classLoader = new InMemoryClassLoader();
        assertEquals("[]", CompilerUtil.compileWithJavacWithoutLocalVariables("17", classLoader,
                new InMemoryJavaSourceFileObject("Names", source)).toString());

        String printed = decompile(classLoader, new NoLineNumberPrinter(), "Names");

        assertTrue(printed, printed.contains(
                "static void arrays(int[] paramArrayOfInt1, boolean[][] paramArrayOfBoolean, String[] paramArrayOfString, int[] paramArrayOfInt2)"));
        assertTrue(printed, printed.contains("Color(int param1Int)"));
    }
}
