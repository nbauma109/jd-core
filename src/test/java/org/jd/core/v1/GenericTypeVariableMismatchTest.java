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
import org.junit.runner.RunWith;
import org.junit.runners.Parameterized;

import java.util.Arrays;
import java.util.Collection;
import java.util.Map;

import static org.junit.Assert.assertTrue;

/** Minimal fixtures for jsoup DescendableLinkedList and commons-collections CollectionUtils / AbstractListValuedMap errors. */
@RunWith(Parameterized.class)
public class GenericTypeVariableMismatchTest {

    private final String className;
    private final String source;

    public GenericTypeVariableMismatchTest(String className, String source) {
        this.className = className;
        this.source = source;
    }

    @Parameterized.Parameters(name = "{0}")
    public static Collection<Object[]> cases() {
        return Arrays.asList(new Object[][] {
                {
                        "LowerBoundedForEachSample",
                        """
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
                        """
                },
                {
                        "DescendableLinkedListSample",
                        """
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
                        """
                },
                {
                        "NonShadowingIteratorSample",
                        """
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
                        """
                }
        });
    }

    @Test
    public void testDecompiledCodeCompiles() throws Exception {
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertTrue(CompilerUtil.compile("1.8", original, new InMemoryJavaSourceFileObject(className, source)));

        PlainTextPrinter printer = new PlainTextPrinter();
        new ClassFileToJavaSourceDecompiler().decompile(original, printer, className, Map.of());
        String decompiled = printer.toString();

        assertTrue(decompiled, CompilerUtil.compile("1.8", new InMemoryJavaSourceFileObject(className, decompiled)));
    }
}
