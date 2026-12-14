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
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** Minimal fixture for the commons-collections PrototypeFactory regression (new InstantiateFactory<?>). */
public class WildcardConstructorTypeArgumentTest {

    @Test
    public void testPrototypeFactoryDoesNotEmitWildcardConstructorTypeArgument() throws Exception {
        String name = "PrototypeFactorySample";
        String source = """
                public class PrototypeFactorySample {
                    public interface Factory<T> {}
                    public static class InstantiateFactory<T> implements Factory<T> {
                        public InstantiateFactory(Class<T> cls) {}
                        public InstantiateFactory(Class<T> cls, Class<?>[] paramTypes, Object[] args) {}
                    }
                    @SuppressWarnings("unchecked")
                    public static <T> Factory<T> create(T prototype) {
                        try {
                            prototype.getClass().getConstructor(new Class<?>[] { prototype.getClass() });
                            return new InstantiateFactory<T>(
                                (Class<T>) prototype.getClass(),
                                new Class<?>[] { prototype.getClass() },
                                new Object[] { prototype });
                        } catch (NoSuchMethodException ex) {
                            throw new IllegalArgumentException();
                        }
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(List.of(), CompilerUtil.compileWithEclipse("1.6", original, new InMemoryJavaSourceFileObject(name, source)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, name, Map.of());
        String decompiled = printer.toString();

        assertFalse(decompiled, decompiled.contains("new InstantiateFactory<?>"));
        assertTrue(decompiled, CompilerUtil.compile("1.8", new InMemoryJavaSourceFileObject(name, decompiled)));
    }

    @Test
    public void testNestedCapturedTypeVariableInConstructorArgument() throws Exception {
        String name = "NestedWildcardBoxSample";
        String source = """
                import java.util.List;
                public class NestedWildcardBoxSample {
                    public static class Box<E> {
                        public Box(Class<E> cls) {}
                    }
                    public static <T> Box<List<T>> create(Class<? extends List<T>> cls) {
                        return new Box<List<T>>((Class<List<T>>) cls);
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(List.of(), CompilerUtil.compileWithJavac("1.8", original, new InMemoryJavaSourceFileObject(name, source)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, name, Map.of());
        String decompiled = printer.toString();

        assertFalse(decompiled, decompiled.contains("new Box<?>"));
        assertTrue(decompiled, CompilerUtil.compile("1.8", new InMemoryJavaSourceFileObject(name, decompiled)));
    }
}
