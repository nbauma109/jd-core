/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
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
 * Verifies that signature-polymorphic calls returning primitive types (such as {@code VarHandle.get}
 * and {@code MethodHandle.invokeExact}) use {@code PrimitiveType} rather than an {@code ObjectType}
 * whose name is a reserved keyword like {@code int} or {@code long}.
 */
public class PolymorphicReturnTypeTest extends AbstractJdTest {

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

            assertEquals(compiler + " compile original", List.of(), errors);

            printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            assertFalse(compiler + "\n" + printed, printed.contains("Decompilation failed"));

            InMemoryClassLoader rebuilt = new InMemoryClassLoader();
            assertTrue(compiler + "\n" + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));

            Object expected = original.findClassByInternalName(name).getMethod("run").invoke(null);
            Object actual = rebuilt.findClassByInternalName(name).getMethod("run").invoke(null);
            assertEquals(compiler + "\n" + printed, expected, actual);
        }
        return printed;
    }

    @Test
    public void testVarHandlePrimitiveLoads() throws Exception {
        String source = """
                import java.lang.invoke.MethodHandles;
                import java.lang.invoke.VarHandle;
                import java.nio.ByteOrder;

                public class VarHandlePrimitives {
                    private static final VarHandle VH_INT = MethodHandles.byteArrayViewVarHandle(int[].class, ByteOrder.LITTLE_ENDIAN);
                    private static final VarHandle VH_LONG = MethodHandles.byteArrayViewVarHandle(long[].class, ByteOrder.LITTLE_ENDIAN);

                    public static long compute(byte[] data, int off, int len) {
                        int h = 0;
                        int roundedEnd = off + (len & -4);
                        for (int i = off; i < roundedEnd; i += 4) {
                            int k1 = (int) VH_INT.get(data, i);
                            k1 *= -862048943;
                            k1 = Integer.rotateLeft(k1, 15);
                            h ^= k1;
                        }
                        int k1 = 0;
                        if ((len & 3) > 0) {
                            k1 = data[roundedEnd] & 0xFF;
                        }
                        long sum = 0L;
                        if (len >= 8) {
                            long v = (long) VH_LONG.get(data, off);
                            sum = v + 1L;
                        }
                        return (h ^ k1) + sum;
                    }

                    public static Object run() {
                        byte[] data = new byte[] {1, 2, 3, 4, 5, 6, 7, 8, 9};
                        return compute(data, 0, data.length) + ":" + compute(data, 0, 5) + ":" + compute(data, 1, 4);
                    }
                }
                """;
        roundTripSame("VarHandlePrimitives", source);
    }

    @Test
    public void testMethodHandleInvokeExactPrimitiveAndObject() throws Throwable {
        String source = """
                import java.lang.invoke.MethodHandle;
                import java.lang.invoke.MethodHandles;
                import java.lang.invoke.MethodType;

                public class MethodHandlePrimitives {
                    private static int add(int a, int b) {
                        return a + b;
                    }

                    private static String join(String a, int b) {
                        return a + ":" + b;
                    }

                    private static final MethodHandle ADD;
                    private static final MethodHandle JOIN;

                    static {
                        try {
                            MethodHandles.Lookup lookup = MethodHandles.lookup();
                            ADD = lookup.findStatic(MethodHandlePrimitives.class, "add",
                                    MethodType.methodType(int.class, int.class, int.class));
                            JOIN = lookup.findStatic(MethodHandlePrimitives.class, "join",
                                    MethodType.methodType(String.class, String.class, int.class));
                        } catch (ReflectiveOperationException e) {
                            throw new ExceptionInInitializerError(e);
                        }
                    }

                    public static Object run() throws Throwable {
                        int sum = (int) ADD.invokeExact(19, 23);
                        String text = (String) JOIN.invokeExact("answer", sum);
                        return text + ":" + (sum * 2);
                    }
                }
                """;
        roundTripSame("MethodHandlePrimitives", source);
    }
}
