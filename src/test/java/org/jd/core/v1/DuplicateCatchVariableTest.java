/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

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

/** Minimal fixture for Material.getNewData(byte) duplicate variable in catch block. */
public class DuplicateCatchVariableTest {

    @Test
    public void testCatchVariableDoesNotCollideWithPreviousCatchLocal() throws Exception {
        String name = "DuplicateCatchVariableSample";
        String source = """
                public class DuplicateCatchVariableSample {
                    public static Object invoke(java.lang.reflect.Constructor<?> ctor, byte raw) {
                        try {
                            return ctor.newInstance(raw);
                        } catch (InstantiationException ex) {
                            Throwable t = ex.getCause();
                            if (t instanceof RuntimeException) {
                                throw (RuntimeException) t;
                            }
                            if (t instanceof Error) {
                                throw (Error) t;
                            }
                            throw new AssertionError(t);
                        } catch (Throwable t) {
                            throw new AssertionError(t);
                        }
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(List.of(), CompilerUtil.compileWithJavac("1.8", original, new InMemoryJavaSourceFileObject(name, source)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, name, Map.of());
        String decompiled = printer.toString();

        assertTrue(decompiled, CompilerUtil.compile("1.8", new InMemoryJavaSourceFileObject(name, decompiled)));
    }

    @Test
    public void testNestedCatchDoesNotCollideWithCatchParameter() throws Exception {
        String name = "NestedCatchVariableSample";
        String source = """
                public class NestedCatchVariableSample {
                    public static Object invoke(java.lang.reflect.Constructor<?> ctor, byte raw) {
                        try {
                            try {
                                return ctor.newInstance(raw);
                            } catch (InstantiationException ex) {
                                Throwable t = ex.getCause();
                                if (t instanceof RuntimeException) {
                                    throw (RuntimeException) t;
                                }
                                throw new AssertionError(t);
                            }
                        } catch (Throwable t) {
                            throw new AssertionError(t);
                        }
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(List.of(), CompilerUtil.compileWithJavac("1.8", original, new InMemoryJavaSourceFileObject(name, source)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, name, Map.of());
        String decompiled = printer.toString();

        assertTrue(decompiled, CompilerUtil.compile("1.8", new InMemoryJavaSourceFileObject(name, decompiled)));
    }

    @Test
    public void testSameNameVariableAfterCatchIsStillHoisted() throws Exception {
        String name = "PostCatchHoistSample";
        String source = """
                public class PostCatchHoistSample {
                    public static Throwable pick(boolean flag, Runnable r) {
                        try {
                            r.run();
                        } catch (Throwable t) {
                            if (t instanceof Error) {
                                throw (Error) t;
                            }
                        }
                        Throwable t;
                        if (flag) {
                            t = new RuntimeException();
                        } else {
                            t = new IllegalStateException();
                        }
                        return t;
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(List.of(), CompilerUtil.compileWithJavac("1.8", original, new InMemoryJavaSourceFileObject(name, source)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, name, Map.of());
        String decompiled = printer.toString();

        assertTrue(decompiled, CompilerUtil.compile("1.8", new InMemoryJavaSourceFileObject(name, decompiled)));
    }
}
