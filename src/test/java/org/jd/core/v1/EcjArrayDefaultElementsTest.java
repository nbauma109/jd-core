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
 * The Eclipse compiler creates the array of an initializer with its full length, but stores no element which has the default
 * value of its type: the decompiled initializer must have these elements too.
 */
public class EcjArrayDefaultElementsTest extends AbstractJdTest {

    private static final String NAME = "ArrayGaps";

    private static final String SOURCE = """
        import java.util.Arrays;

        public class ArrayGaps {
            static final int[] CONSTANTS = { 0, 1, 0, 2, 0 };
            static int[] field;
            final String[] names = { null, "a", null, "b", null };

            static int[] returned() {
                return new int[] { 0, 1, 0 };
            }

            static String length(int[] array) {
                return Arrays.toString(array);
            }

            static String primitives(int value) {
                boolean[] booleans = { false, true, false, value > 0, false };
                byte[] bytes = { 0, 1, 0, 2, 0 };
                short[] shorts = { 0, 1, 0, 2, 0 };
                char[] chars = { '\\0', 'a', '\\0', 'b', '\\0' };
                int[] ints = { 0, value, 0, value + 1, 0 };
                long[] longs = { 0L, 1L, 0L, 2L, 0L };
                float[] floats = { 0.0F, 1.5F, 0.0F, -0.0F, 0.0F };
                double[] doubles = { 0.0, 2.5, 0.0, -0.0, 0.0 };
                boolean[] flags = new boolean[] { true, false };
                int[] numbers = new int[] { 14, 0 };
                return Arrays.toString(booleans) + Arrays.toString(bytes) + Arrays.toString(shorts) + new String(chars).chars().boxed().toList()
                        + Arrays.toString(ints) + Arrays.toString(longs) + Arrays.toString(floats) + Arrays.toString(doubles)
                        + Arrays.toString(flags) + Arrays.toString(numbers);
            }

            static String references() {
                Object[] objects = { null, "x", null, null, 1, null };
                int[][] nested = { null, { 1, 0 }, { 0, 0 }, null, { 0, 2, 0 }, {}, null };
                long[][][] deep = { { { 0L, 7L, 0L }, null }, null };
                String[][] strings = { { null, "s", null }, { null }, null };
                Object[] mixed = { new int[] { 0, 9, 0 }, null, new String[] { "t", null } };
                return Arrays.toString(objects) + Arrays.deepToString(nested) + Arrays.deepToString(deep) + Arrays.deepToString(strings)
                        + Arrays.deepToString(mixed);
            }

            static String consumers() {
                field = new int[] { 0, 4, 0 };
                return length(new int[] { 1, 0, 0 }) + new int[] { 1, 0 }.length + new int[] { 1, 0 }[1] + new int[] { 0, 7, 0 }[1] + (new int[] { 0, 5, 0 }[1] += 2)
                + new int[] { 0, 6, 0 }[1]++
                + new Object[] { null, null }[1] + new int[] { 0, 0 }[1] + new String[][] { null, null }[0] + new int[][] { null, null }[1]
                + Arrays.toString(new int[] { 3, 0 }.clone()) + Arrays.toString(returned()) + Arrays.toString(field) + Arrays.toString(CONSTANTS)
                        + Arrays.toString(new ArrayGaps().names) + String.format("%s %s %s", "q", null, null);
            }

            static int calls;

    static int next() {
        return ++calls;
    }

    static String storedIntoALiteral() {
        calls = 0;
        new int[] { next() }[0] = 2;
        new String[] { "a" }[0] = "b";
        int[][] nested = { new int[] { 1 } };
        new int[][] { { next() } }[0][0] = 3;
        int assigned = (new long[] { 0L, next() }[0] = 4L) > 3L ? 1 : 0;
        return calls + Arrays.deepToString(nested) + assigned;
    }

    static String filledLater() {
                int[] later = new int[4];
                later[1] = 5;
                long[] partly = new long[] { 0L, 8L, 0L };
                partly[0] = 6L;
                return Arrays.toString(later) + Arrays.toString(partly);
            }

            public static String run() {
                return primitives(3) + references() + consumers() + filledLater() + storedIntoALiteral();
            }
        }
        """;

    @Test
    public void testEclipseCompiledInitializers() throws Exception {
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(List.of(), CompilerUtil.compileWithEclipse("17", original, new InMemoryJavaSourceFileObject(NAME, SOURCE)));

        checkRoundTrip(original);
    }

    @Test
    public void testJavacCompiledInitializers() throws Exception {
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(List.of(), CompilerUtil.compileWithJavac("17", original, new InMemoryJavaSourceFileObject(NAME, SOURCE)));

        checkRoundTrip(original);
    }

    private void checkRoundTrip(InMemoryClassLoader original) throws Exception {
        String printed = decompileSuccess(original, new NoLineNumberPrinter(), NAME);
        String source = printed.replaceAll("\\s+", " ");

        assertTrue(printed, source.contains("{ true, false }"));
        assertTrue(printed, source.contains("{ 14, 0 }"));
        // an array which is filled by statements is not one with an initializer
        assertTrue(printed, source.contains("new int[4];"));

        InMemoryClassLoader rebuilt = new InMemoryClassLoader();
        assertTrue(printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(NAME, printed)));
        assertEquals(printed, run(original), run(rebuilt));
    }

    private static Object run(InMemoryClassLoader classLoader) throws Exception {
        return classLoader.findClassByInternalName(NAME).getMethod("run").invoke(null);
    }
}
