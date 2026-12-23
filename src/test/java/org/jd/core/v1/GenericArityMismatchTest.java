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
 * Verifies that {@code ObjectLocalVariable} does not copy type arguments from an assignable
 * supertype or subtype onto a generic class with a different type-parameter arity.
 */
public class GenericArityMismatchTest extends AbstractJdTest {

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
    public void testBuilderWithFewerTypeParametersThanSuperBuilder() throws Exception {
        String source = """
                public class BuilderArity {
                    public static class Container<K, V> {
                        final K key;
                        final V value;
                        Container(K key, V value) {
                            this.key = key;
                            this.value = value;
                        }
                    }

                    public static class BasicBuilder<M, K, V> {
                        K key;
                        V value;
                        public BasicBuilder<M, K, V> key(K key) {
                            this.key = key;
                            return this;
                        }
                        public BasicBuilder<M, K, V> value(V value) {
                            this.value = value;
                            return this;
                        }
                    }

                    public static class Builder<K, V> extends BasicBuilder<Container<K, V>, K, V> {
                        @Override
                        public Builder<K, V> key(K key) {
                            super.key(key);
                            return this;
                        }
                        @Override
                        public Builder<K, V> value(V value) {
                            super.value(value);
                            return this;
                        }
                    }

                    public static class Store {
                        public <M, K, V> M open(String name, BasicBuilder<M, K, V> builder) {
                            @SuppressWarnings("unchecked")
                            M result = (M) new Container<>(name + ":" + builder.key, builder.value);
                            return result;
                        }
                    }

                    public static Object run() {
                        Store store = new Store();
                        Builder<String, Integer> builder = new Builder<String, Integer>().key("k").value(42);
                        Container<String, Integer> container = store.open("tmp", builder);
                        return container.key + "=" + container.value;
                    }
                }
                """;
        roundTripSame("BuilderArity", source);
    }

    @Test
    public void testSubtypeWithOneTypeParameterExtendingTwoParameterSupertype() throws Exception {
        String source = """
                public class SubArity {
                    static class Pair<A, B> {
                        final A first;
                        final B second;
                        Pair(A first, B second) {
                            this.first = first;
                            this.second = second;
                        }
                    }

                    static class Tagged<T> extends Pair<T, String> {
                        Tagged(T first, String tag) {
                            super(first, tag);
                        }
                    }

                    static String format(Pair<?, ?> pair) {
                        return pair.first + ":" + pair.second;
                    }

                    public static Object run() {
                        Tagged<Integer> tagged = new Tagged<>(7, "ok");
                        return format(tagged);
                    }
                }
                """;
        roundTripSame("SubArity", source);
    }
}
