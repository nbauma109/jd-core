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
 * 'holder.field instanceof T t': the Eclipse compiler reads the field again to bind the variable (javac keeps the value in a temporary), so the test and the
 * binding are no 'aload; instanceof; aload; checkcast; astore' of a local variable. The decompiled source must compile and give the same results.
 */
public class InstanceOfFieldOperandTest extends AbstractJdTest {

    /** Compiles with javac, with the Eclipse compiler as the IDE and as a build run it, decompiles, compiles again and compares the results of the two versions */
    private String roundTrip(String name, String source) throws Exception {
        return roundTrip(name, source, "javac", "ecj", "ecj-build");
    }

    private String roundTrip(String name, String source, String... compilers) throws Exception {
        String printed = null;

        for (String compiler : compilers) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);
            List<String> errors = switch (compiler) {
                case "javac" -> CompilerUtil.compileWithJavac("17", original, file);
                case "ecj" -> CompilerUtil.compileWithEclipse("17", original, file);
                default -> CompilerUtil.compileWithEclipseDiscardingUnusedValues("17", original, file);
            };

            assertEquals(List.of(), errors);

            printed = decompileSuccess(original, new NoLineNumberPrinter(), name);

            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertTrue(compiler + "\n" + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            assertEquals(printed, original.findClassByInternalName(name).getMethod("run").invoke(null), rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
        }
        return printed;
    }

    private static final String HOLDER = """
            static class Holder {
                Object expression;
                static Object shared;
                Holder(Object expression) {
                    this.expression = expression;
                }
            }
            static Object[] values() {
                return new Object[] {null, "text", new StringBuilder(" b "), 5, Integer.valueOf(7)};
            }
            """;

    /** The Eclipse compiler reads the field again; javac keeps it in a variable of its own (the pattern in the arm of a ternary operator is another matter) */
    @Test
    public void testFieldOfAParameter() throws Exception {
        String printed = roundTrip("OfParameter", """
                public class OfParameter {
                %s
                    static String describe(Holder h) {
                        return h.expression instanceof StringBuilder sb ? sb.toString().trim() : String.valueOf(h.expression);
                    }
                    static int length(Holder h) {
                        if (h.expression instanceof Integer) {
                            return -1;
                        }
                        if (h.expression instanceof String s && !s.isEmpty()) {
                            return s.length();
                        }
                        return 0;
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (Object value : values()) {
                            Holder h = new Holder(value);
                            all.append(describe(h)).append(':').append(length(h)).append(' ');
                        }
                        return all.toString();
                    }
                }
                """.formatted(HOLDER), "ecj", "ecj-build");

        assertTrue(printed, printed.replaceAll("\\s+", " ").contains("h.expression instanceof StringBuilder"));
    }

    @Test
    public void testStaticField() throws Exception {
        roundTrip("OfStatic", """
                public class OfStatic {
                %s
                    static String describe() {
                        return Holder.shared instanceof String s ? s.trim() : String.valueOf(Holder.shared);
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (Object value : values()) {
                            Holder.shared = value;
                            all.append(describe()).append(' ');
                        }
                        return all.toString();
                    }
                }
                """.formatted(HOLDER), "ecj", "ecj-build");
    }

    /** The field of the owner of the method, in a loop and in a condition which another test shares */
    @Test
    public void testFieldOfThisInALoop() throws Exception {
        roundTrip("OfThis", """
                public class OfThis {
                    Object expression;
                    String walk(Object[] values) {
                        StringBuilder out = new StringBuilder();
                        for (Object value : values) {
                            this.expression = value;
                            if (this.expression instanceof Integer) {
                                continue;
                            }
                            out.append(this.expression instanceof StringBuilder sb ? new String(sb.toString().trim()) : String.valueOf(this.expression)).append(',');
                        }
                        return out.toString();
                    }
                    public static Object run() {
                        return new OfThis().walk(new Object[] {null, "text", new StringBuilder(" b "), 5});
                    }
                }
                """, "ecj", "ecj-build");
    }

    /** Boundary: the field has the tested type already, so a pattern is no legal source before Java 21 (the test and the cast stay), and a generic field keeps its cast */
    @Test
    public void testFieldWhichIsNoPattern() throws Exception {
        roundTrip("NoPattern", """
                import java.util.ArrayList;
                import java.util.List;
                public class NoPattern {
                    static class Holder {
                        String text = "abc";
                        List<String> items = new ArrayList<>(List.of("x"));
                    }
                    static String describe(Holder h) {
                        if (h.text instanceof String) {
                            String t = (String) h.text;
                            return t.toUpperCase();
                        }
                        if (h.items instanceof ArrayList) {
                            ArrayList<String> list = (ArrayList<String>) h.items;
                            return list.get(0);
                        }
                        return "";
                    }
                    public static Object run() {
                        return describe(new Holder());
                    }
                }
                """);
    }

    /** The tests of a field which are no ternary operator, for every compiler */
    @Test
    public void testFieldInConditions() throws Exception {
        roundTrip("InConditions", """
                public class InConditions {
                %s
                    static int length(Holder h) {
                        if (h.expression instanceof Integer) {
                            return -1;
                        }
                        if (h.expression instanceof String s && !s.isEmpty()) {
                            return s.length();
                        }
                        return 0;
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (Object value : values()) {
                            all.append(length(new Holder(value))).append(' ');
                        }
                        return all.toString();
                    }
                }
                """.formatted(HOLDER));
    }

    /** The variable which holds the owner of the field has an index which 'aload_n' cannot load */
    @Test
    public void testFieldOfAVariableWithAHighIndex() throws Exception {
        roundTrip("HighIndex", """
                public class HighIndex {
                %s
                    static String describe(int a, int b, int c, int d, Holder h) {
                        return h.expression instanceof StringBuilder sb ? sb.toString().trim() : String.valueOf(h.expression) + a + b + c + d;
                    }
                    public static Object run() {
                        StringBuilder all = new StringBuilder();
                        for (Object value : values()) {
                            all.append(describe(1, 2, 3, 4, new Holder(value))).append(' ');
                        }
                        return all.toString();
                    }
                }
                """.formatted(HOLDER), "ecj", "ecj-build");
    }

    /** Boundary: the cast reads another field than the test, so the binding is no part of the test */
    @Test
    public void testCastOfAnotherField() throws Exception {
        roundTrip("AnotherField", """
                public class AnotherField {
                    static class Holder {
                        Object first = "one";
                        Object second = "two";
                    }
                    static String describe(Holder h) {
                        if (h.first instanceof String) {
                            String t = (String) h.second;
                            return t.toUpperCase();
                        }
                        return "";
                    }
                    public static Object run() {
                        return describe(new Holder());
                    }
                }
                """);
    }
}
