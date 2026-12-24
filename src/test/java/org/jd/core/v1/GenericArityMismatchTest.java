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
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.TypeArguments;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable.ObjectLocalVariable;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.junit.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;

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

    @Test
    public void testObjectLocalVariableTypeArgumentArityBranches() {
        TypeMaker typeMaker = new TypeMaker();
        Map<String, org.jd.core.v1.model.javasyntax.type.BaseType> bounds = Collections.emptyMap();

        ObjectType rawMap = typeMaker.makeFromInternalTypeName("java/util/Map");
        ObjectType hashMapTwoArgs = typeMaker.makeFromInternalTypeName("java/util/HashMap")
                .createType(new TypeArguments(List.of(ObjectType.TYPE_STRING, ObjectType.TYPE_OBJECT)));
        ObjectType hashMapOneArg = typeMaker.makeFromInternalTypeName("java/util/HashMap")
                .createType(ObjectType.TYPE_STRING);
        ObjectType mapTwoArgs = rawMap.createType(new TypeArguments(List.of(ObjectType.TYPE_STRING, ObjectType.TYPE_OBJECT)));

        // typeOnRight: matching arity copies type arguments
        ObjectLocalVariable matchingRight = new ObjectLocalVariable(typeMaker, 0, 0, rawMap, "m");
        matchingRight.typeOnRight(bounds, hashMapTwoArgs);
        assertEquals(mapTwoArgs, matchingRight.getType());

        // typeOnRight: mismatched arity leaves variable raw
        ObjectLocalVariable mismatchRight = new ObjectLocalVariable(typeMaker, 0, 0, rawMap, "m");
        mismatchRight.typeOnRight(bounds, hashMapOneArg);
        assertEquals(rawMap, mismatchRight.getType());

        // typeOnRight: non-generic subtype (getTypeParameters() == null) leaves variable raw
        ObjectType rawComparable = typeMaker.makeFromInternalTypeName("java/lang/Comparable");
        ObjectLocalVariable nonGenericRight = new ObjectLocalVariable(typeMaker, 0, 0, ObjectType.TYPE_STRING, "s");
        nonGenericRight.typeOnRight(bounds, rawComparable.createType(ObjectType.TYPE_STRING));
        assertEquals(ObjectType.TYPE_STRING, nonGenericRight.getType());

        // typeOnLeft: matching arity copies type arguments
        ObjectType rawHashMap = typeMaker.makeFromInternalTypeName("java/util/HashMap");
        ObjectLocalVariable matchingLeft = new ObjectLocalVariable(typeMaker, 0, 0, rawHashMap, "hm");
        matchingLeft.typeOnLeft(bounds, mapTwoArgs);
        assertEquals(hashMapTwoArgs, matchingLeft.getType());

        // typeOnLeft: mismatched arity leaves variable raw
        ObjectType mapOneArg = rawMap.createType(ObjectType.TYPE_STRING);
        ObjectLocalVariable mismatchLeft = new ObjectLocalVariable(typeMaker, 0, 0, rawHashMap, "hm");
        mismatchLeft.typeOnLeft(bounds, mapOneArg);
        assertEquals(rawHashMap, mismatchLeft.getType());

        // typeOnLeft: non-generic subtype (getTypeParameters() == null) leaves variable raw
        ObjectLocalVariable nonGenericLeft = new ObjectLocalVariable(typeMaker, 0, 0, ObjectType.TYPE_STRING, "s");
        nonGenericLeft.typeOnLeft(bounds, rawComparable.createType(ObjectType.TYPE_STRING));
        assertEquals(ObjectType.TYPE_STRING, nonGenericLeft.getType());

        // typeOnRight: non-generic Object vs generic ObjectType
        ObjectLocalVariable objectRight = new ObjectLocalVariable(typeMaker, 0, 0, ObjectType.TYPE_OBJECT, "o");
        objectRight.typeOnRight(bounds, hashMapTwoArgs);
        assertEquals(ObjectType.TYPE_OBJECT, objectRight.getType());

        // typeOnRight / typeOnLeft: unknown type (makeTypeTypes() == null) leaves variable raw
        ObjectType unknownRaw = new ObjectType("com/example/Unknown", "com.example.Unknown", "Unknown");
        TypeMaker stubMaker = new TypeMaker() {
            @Override
            public boolean isAssignable(Map<String, org.jd.core.v1.model.javasyntax.type.BaseType> b, ObjectType left, ObjectType right) {
                return true;
            }
        };
        ObjectLocalVariable nullTypesRight = new ObjectLocalVariable(stubMaker, 0, 0, unknownRaw, "u");
        nullTypesRight.typeOnRight(bounds, mapTwoArgs);
        assertEquals(unknownRaw, nullTypesRight.getType());

        ObjectLocalVariable nullTypesLeft = new ObjectLocalVariable(stubMaker, 0, 0, unknownRaw, "u");
        nullTypesLeft.typeOnLeft(bounds, mapTwoArgs);
        assertEquals(unknownRaw, nullTypesLeft.getType());
    }
}
