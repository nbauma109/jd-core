package org.jd.core.v1;

import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.PlainTextPrinter;
import org.junit.Test;

import java.util.List;
import java.util.Map;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class WideStackBranchTest {
    @Test
    public void distinguishesWideAssignmentsFromTernaryValues() throws Exception {
        String name = "WideBranches";
        String source = """
                public class WideBranches {
                    long first, second;
                    double decimal;
                    int tag;
                    public long mark(int id, int max) {
                        if (id != -1) {
                            tag |= 4;
                            long mask;
                            int position;
                            if ((position = id + max) < 64) {
                                first |= (mask = 1L << position);
                                second &= (mask = ~mask);
                            } else {
                                first |= (mask = 1L << position % 64);
                                second |= (mask = ~mask);
                            }
                        }
                        return first ^ second ^ tag;
                    }
                    public double decimal(boolean positive) {
                        double value;
                        if (positive) {
                            decimal += (value = 2.5);
                            decimal *= value;
                        } else {
                            decimal -= (value = 3.5);
                            decimal *= value;
                        }
                        return decimal;
                    }
                    public long ternary(boolean positive, long a, long b) {
                        return positive ? a + b : a - b;
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(List.of(), CompilerUtil.compileWithEclipse("17", original, new InMemoryJavaSourceFileObject(name, source)));
        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, name, Map.of());
        InMemoryClassLoader rebuilt = new InMemoryClassLoader();
        assertTrue(printer.toString(), CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printer.toString())));
        Class<?> before = original.findClassByInternalName(name);
        Class<?> after = rebuilt.findClassByInternalName(name);
        Object a = before.getConstructor().newInstance();
        Object b = after.getConstructor().newInstance();
        for (int id : new int[] {-1, 0, 12, 64, 127}) {
            assertEquals(before.getMethod("mark", int.class, int.class).invoke(a, id, 3),
                    after.getMethod("mark", int.class, int.class).invoke(b, id, 3));
        }
        for (boolean positive : new boolean[] {false, true, false}) {
            assertEquals(before.getMethod("decimal", boolean.class).invoke(a, positive),
                    after.getMethod("decimal", boolean.class).invoke(b, positive));
            assertEquals(before.getMethod("ternary", boolean.class, long.class, long.class).invoke(a, positive, 8L, 3L),
                    after.getMethod("ternary", boolean.class, long.class, long.class).invoke(b, positive, 8L, 3L));
        }
    }
}
