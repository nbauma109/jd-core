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

import java.util.Map;

import static org.junit.Assert.assertTrue;

/** Minimal fixtures for jsoup DescendableLinkedList and commons-collections CollectionUtils / AbstractListValuedMap errors. */
public class GenericTypeVariableMismatchTest {

    @Test
    public void testForEachOverLowerBoundedIterableUsesObjectLoopVariable() throws Exception {
        String name = "LowerBoundedForEachSample";
        String source = """
                public class LowerBoundedForEachSample {
                    public static <O> int cardinality(O obj, Iterable<? super O> coll) {
                        int count = 0;
                        if (obj == null) {
                            for (Object element : coll) {
                                if (element == null) {
                                    count++;
                                }
                            }
                        } else {
                            for (Object element : coll) {
                                if (obj.equals(element)) {
                                    count++;
                                }
                            }
                        }
                        return count;
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compile("1.8", original, new InMemoryJavaSourceFileObject(name, source)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, name, Map.of());
        String decompiled = printer.toString();

        assertTrue(decompiled, CompilerUtil.compile("1.8", new InMemoryJavaSourceFileObject(name, decompiled)));
    }

    @Test
    public void testInnerClassDoesNotShadowOuterTypeParameter() throws Exception {
        String name = "DescendableLinkedListSample";
        String source = """
                import java.util.Iterator;
                import java.util.LinkedList;
                import java.util.ListIterator;
                public class DescendableLinkedListSample<E> extends LinkedList<E> {
                    @Override
                    public Iterator<E> descendingIterator() {
                        return new DescendingIterator<E>(size());
                    }
                    private class DescendingIterator<E> implements Iterator<E> {
                        private final ListIterator<E> iter;
                        private DescendingIterator(int index) {
                            this.iter = (ListIterator<E>) listIterator(index);
                        }
                        @Override public boolean hasNext() { return iter.hasPrevious(); }
                        @Override public E next() { return iter.previous(); }
                        @Override public void remove() { iter.remove(); }
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compile("1.8", original, new InMemoryJavaSourceFileObject(name, source)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, name, Map.of());
        String decompiled = printer.toString();

        assertTrue(decompiled, CompilerUtil.compile("1.8", new InMemoryJavaSourceFileObject(name, decompiled)));
    }

    @Test
    public void testInnerClassWithDistinctTypeParameterDoesNotAddUnnecessaryCast() throws Exception {
        String name = "NonShadowingIteratorSample";
        String source = """
                import java.util.Iterator;
                import java.util.LinkedList;
                import java.util.ListIterator;
                public class NonShadowingIteratorSample<E> extends LinkedList<E> {
                    @Override
                    public Iterator<E> descendingIterator() {
                        return new NonShadowingIterator<String>(size());
                    }
                    private class NonShadowingIterator<F> implements Iterator<E> {
                        private final ListIterator<E> iter;
                        private NonShadowingIterator(int index) {
                            this.iter = listIterator(index);
                        }
                        @Override public boolean hasNext() { return iter.hasPrevious(); }
                        @Override public E next() { return iter.previous(); }
                        @Override public void remove() { iter.remove(); }
                    }
                }
                """;
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compile("1.8", original, new InMemoryJavaSourceFileObject(name, source)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, name, Map.of());
        String decompiled = printer.toString();

        assertTrue(decompiled, CompilerUtil.compile("1.8", new InMemoryJavaSourceFileObject(name, decompiled)));
    }
}
