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

import java.util.List;

/**
 * Only a constructor whose field assignments are appended by the compiler can be written in the compact form, and the parameters
 * of a canonical constructor have the names of the record components, with or without debug information.
 */
public class RecordCanonicalConstructorTest extends AbstractJdTest {

    private void assertRoundTrip(String name, String source, String... expected) throws Exception {
        for (String compiler : new String[] {"javac", "javac without variables", "ecj"}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);
            List<String> errors = switch (compiler) {
                case "javac" -> CompilerUtil.compileWithJavac("17", original, file);
                case "ecj" -> CompilerUtil.compileWithEclipse("17", original, file);
                default -> CompilerUtil.compileWithJavacWithoutLocalVariables("17", original, file);
            };

            assertEquals(compiler + " compile original", List.of(), errors);

            String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            String message = compiler + "\n" + printed;

            for (String fragment : expected) {
                assertTrue(message, printed.contains(fragment));
            }

            InMemoryClassLoader rebuilt = new InMemoryClassLoader();
            assertEquals(message, List.of(), CompilerUtil.compileWithJavac("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));

            Object before = original.findClassByInternalName(name).getMethod("run").invoke(null);
            Object after = rebuilt.findClassByInternalName(name).getMethod("run").invoke(null);
            assertEquals(message, before, after);
        }
    }

    @Test
    public void testCompactConstructorUsesComponentNames() throws Exception {
        assertRoundTrip("Range", """
                public record Range(int low, int high) {
                    public Range {
                        if (low > high) {
                            throw new IllegalArgumentException("low > high");
                        }
                    }

                    public static Object run() {
                        return new Range(1, 2).toString();
                    }
                }
                """, "low > high)");
    }

    @Test
    public void testCompactConstructorWhichReassignsParameters() throws Exception {
        assertRoundTrip("Clamp", """
                public record Clamp(long low, double high, String label) {
                    public Clamp {
                        if (low < 0) {
                            low = 0;
                        }
                        label = label + high;
                    }

                    public static Object run() {
                        return new Clamp(-5L, 2.5, "a").toString();
                    }
                }
                """, "low < 0L");
    }

    @Test
    public void testExplicitCanonicalConstructorKeepsItsParameters() throws Exception {
        assertRoundTrip("Span", """
                public record Span(int low, int high) {
                    public Span(int low, int high) {
                        this.low = Math.min(low, high);
                        this.high = Math.max(low, high);
                    }

                    public static Object run() {
                        return new Span(7, 3).toString();
                    }
                }
                """, "Span(int low, int high)");
    }

    @Test
    public void testExplicitAssignmentWhichEndsLikeTheCompactOne() throws Exception {
        assertRoundTrip("Sign", """
                public record Sign(int value) {
                    public Sign(int value) {
                        if (value < 0) {
                            this.value = -1;
                        } else {
                            this.value = value;
                        }
                    }

                    public static Object run() {
                        return new Sign(-7).value() + " " + new Sign(7).value();
                    }
                }
                """, "Sign(int value)");
    }

    @Test
    public void testExplicitCanonicalConstructorWithGenericAndVarargsComponents() throws Exception {
        assertRoundTrip("Bag", """
                import java.util.ArrayList;
                import java.util.List;

                public record Bag<T>(List<T> items, int... counts) {
                    public Bag(List<T> items, int... counts) {
                        this.items = new ArrayList<>(items);
                        this.counts = counts.clone();
                    }

                    public static Object run() {
                        Bag<String> bag = new Bag<>(List.of("a"), 1, 2);
                        return bag.items() + " " + bag.counts().length;
                    }
                }
                """, "List<T> items, int... counts");
    }

    @Test
    public void testNonCanonicalConstructorKeepsItsParameters() throws Exception {
        assertRoundTrip("Point", """
                public record Point(int x, int y) {
                    public Point(int both) {
                        this(both, both + 1);
                    }

                    public static Object run() {
                        return new Point(4).toString();
                    }
                }
                """, "this(");
    }

    @Test
    public void testCompactConstructorWhichAssignsTheFieldOfAnotherObject() throws Exception {
        assertRoundTrip("Store", """
                public record Store(int value) {
                    static class Box {
                        int content;
                    }

                    static final Box BOX = new Box();

                    public Store {
                        BOX.content = value;
                    }

                    public static Object run() {
                        return new Store(5).value() + BOX.content;
                    }
                }
                """, "public Store {");
    }

    @Test
    public void testVarargsMethodDoesNotMakeTheComponentVarargs() throws Exception {
        assertRoundTrip("Total", """
                public record Total(int[] values) {
                    static int sum(int... numbers) {
                        int sum = 0;
                        for (int number : numbers) {
                            sum += number;
                        }
                        return sum;
                    }

                    public static Object run() {
                        Total total = new Total(new int[] {1, 2});
                        return sum(total.values());
                    }
                }
                """, "record Total(int[] values)");
    }
}
