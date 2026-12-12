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

import java.util.ArrayList;
import java.util.List;

/**
 * A local which the class file does not declare with type arguments stays raw: the arguments of its calls are not its type arguments (a later value of
 * another type would contradict them). The source which is decompiled must compile, and give the same results.
 */
public class RawLocalTest extends AbstractJdTest {

    /** @return the source which is decompiled from the class of the source, compiled by javac and by the Eclipse compiler in turn; it is compiled again, and run if a result is expected */
    private List<String> roundTrip(String name, String source, Object expected) throws Exception {
        List<String> printedSources = new ArrayList<>();

        for (boolean eclipse : new boolean[] {false, true}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);

            assertEquals(List.of(), eclipse ? CompilerUtil.compileWithEclipse("17", original, file) : CompilerUtil.compileWithJavac("17", original, file));

            String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertTrue((eclipse ? "ecj\n" : "javac\n") + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            printedSources.add(printed);
            if (expected != null) {
                assertEquals(expected, rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
                assertEquals(expected, original.findClassByInternalName(name).getMethod("run").invoke(null));
            }
        }
        return printedSources;
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void testValueReadFromARawLocal() throws Exception {
        roundTrip("ReadRaw", """
                import java.util.ArrayList;
                public class ReadRaw {
                    public static Object run() {
                        ArrayList xs = new ArrayList();
                        xs.add("a");
                        int before = xs.size();
                        String s = (String) xs.get(0);
                        return s + before + xs.size();
                    }
                }
                """, "a11");
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void testValuesOfSeveralTypes() throws Exception {
        roundTrip("Heterogeneous", """
                import java.util.ArrayList;
                public class Heterogeneous {
                    public static Object run() {
                        ArrayList xs = new ArrayList();
                        xs.add("a");
                        xs.add(Integer.valueOf(1));
                        return xs.get(0) + "" + xs.get(1);
                    }
                }
                """, "a1");
    }

    @Test
    @SuppressWarnings({"rawtypes", "unchecked"})
    public void testValuesOfOneType() throws Exception {
        roundTrip("Homogeneous", """
                import java.util.ArrayList;
                public class Homogeneous {
                    public static Object run() {
                        ArrayList xs = new ArrayList();
                        xs.add("a");
                        xs.add("b");
                        String s = (String) xs.get(0);
                        return s + xs.get(1);
                    }
                }
                """, "ab");
    }

    /** A parameter keeps the type of the signature which it implements */
    @Test
    public void testParameterIsNotWidened() throws Exception {
        for (String printed : roundTrip("ParameterBox", """
                public class ParameterBox {
                    static class Box<E> {
                        <E> void accept(E value) {
                        }
                    }
                    interface Task {
                        void run(Box<String> box);
                    }
                    static class Impl implements Task {
                        @Override
                        public void run(Box<String> box) {
                            box.accept(Integer.valueOf(1));
                        }
                    }
                }
                """, null)) {
            assertTrue(printed, printed.contains("Box<String> box"));
            assertFalse(printed, printed.contains("Box<Object>"));
        }
    }

    /** A local whose type the class file declares is not widened, and a type variable of the method is not the one of the class which has the same name */
    @Test
    public void testTypeVariableOfTheMethodDoesNotWiden() throws Exception {
        for (String printed : roundTrip("MethodVariable", """
                public class MethodVariable {
                    static class Box<E> {
                        E last;
                        void put(E value) {
                            last = value;
                        }
                        <E> void other(E value) {
                        }
                    }
                    static void use(Box<String> box) {
                    }
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        Box raw = new Box();
                        raw.put("a");
                        raw.other(Integer.valueOf(1));
                        Box<String> declared = new Box<>();
                        declared.other(Integer.valueOf(1));
                        use(declared);
                        return raw.last;
                    }
                }
                """, null)) {
            assertFalse(printed, printed.contains("Box<Object>"));
            assertTrue(printed, printed.contains("Box<String> declared"));
        }
    }

    /** Calls whose arguments are not of the type variable, or are null, or have two parameters */
    @Test
    public void testCallsWhichDoNotWiden() throws Exception {
        roundTrip("NoWidening", """
                import java.util.ArrayList;
                public class NoWidening {
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        ArrayList xs = new ArrayList();
                        xs.add("a");
                        // not the type variable: Object
                        boolean has = xs.contains(Integer.valueOf(1));
                        // a null value fits any type
                        xs.add(null);
                        // two parameters
                        xs.add(1, "b");
                        return has + "" + xs.size();
                    }
                }
                """, "false3");
    }

    /** A raw local whose class has a bounded type variable, or a method with a type variable of its own */
    @Test
    public void testBoundedAndUnrelatedTypeVariables() throws Exception {
        roundTrip("BoundedVariable", """
                public class BoundedVariable {
                    static class Numbers<E extends Number> {
                        E last;
                        void put(E value) {
                            last = value;
                        }
                    }
                    static class Box<E> {
                        E last;
                        <T> void put(E value) {
                            last = value;
                        }
                    }
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        Numbers numbers = new Numbers();
                        numbers.put(Integer.valueOf(1));
                        Box box = new Box();
                        box.put("a");
                        box.put(Integer.valueOf(1));
                        return box.last;
                    }
                }
                """, null);
    }

    /** The call which returns an array which the first value was keeps its cast: the result of a raw receiver is an Object */
    @Test
    public void testArrayValueReadFromARawLocal() throws Exception {
        roundTrip("ArrayRaw", """
                import java.util.ArrayList;
                public class ArrayRaw {
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        ArrayList xs = new ArrayList();
                        xs.add(new Object[] {"a"});
                        Object[] first = (Object[]) xs.get(0);
                        return first.length + "" + xs.size();
                    }
                }
                """, "11");
    }

    /** A field of the type variable's class which a raw local reads: no type argument was given to the local, so there is nothing to keep consistent when another value arrives */
    @Test
    public void testFieldReadFromARawLocalBeforeAValueOfAnotherType() throws Exception {
        roundTrip("FieldRaw", """
                import java.util.ArrayList;
                import java.util.List;
                public class FieldRaw {
                    static class Box<E> {
                        List<E> values = new ArrayList<>();
                        void put(E value) {
                            values.add(value);
                        }
                    }
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        Box b = new Box();
                        b.put("a");
                        List<String> saved = b.values;
                        b.put(Integer.valueOf(1));
                        return saved.size() + "" + b.values.size();
                    }
                }
                """, "22");
    }

    /** The members of a raw type are erased, the type variables of a generic method too: the result of a call is an Object, or the bound of the variable */
    @Test
    public void testGenericMethodOfARawLocal() throws Exception {
        roundTrip("GenericMethodRaw", """
                public class GenericMethodRaw {
                    static class Box<E> {
                        <T> T choose(E ignored, T value) {
                            return value;
                        }
                        <N extends Number> N number(E ignored, N value) {
                            return value;
                        }
                    }
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        Box b = new Box();
                        String s = (String) b.choose("a", "b");
                        Number n = b.number("a", Integer.valueOf(3));
                        return s + n;
                    }
                }
                """, "b3");
    }

    /** The members of a raw type are erased: a method which returns 'List<E>' returns a raw list, whose elements are Objects */
    @Test
    public void testParameterizedReturnOfARawLocal() throws Exception {
        roundTrip("ParameterizedReturnRaw", """
                import java.util.ArrayList;
                import java.util.List;
                public class ParameterizedReturnRaw {
                    static class Box<E> {
                        List<E> one(E value) {
                            List<E> list = new ArrayList<>();
                            list.add(value);
                            return list;
                        }
                    }
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        Box b = new Box();
                        String first = (String) b.one("a").get(0);
                        return first + b.one("b").size();
                    }
                }
                """, "a1");
    }

    /** The type variable which an inherited method returns is the one of the class which declares it, whatever the name of the variable of the class of the receiver */
    @Test
    public void testInheritedTypeVariableWithTheNameOfAnother() throws Exception {
        roundTrip("InheritedVariable", """
                import java.io.Serializable;
                public class InheritedVariable {
                    static class Parent<T> {
                        T get() {
                            return null;
                        }
                    }
                    @SuppressWarnings("rawtypes")
                    static class Child<T extends Number> extends Parent {
                    }
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        Child c = new Child();
                        Serializable s = (Serializable) c.get();
                        return String.valueOf(s);
                    }
                }
                """, "null");
    }

    /** A generic method which returns a parameterized type, on a raw instance: what its caller expects does not type it */
    @Test
    public void testGenericMethodReceiverOfAChainOnARawLocal() throws Exception {
        roundTrip("GenericChainRaw", """
                import java.util.Collections;
                import java.util.List;
                public class GenericChainRaw {
                    static class Box<E> {
                        <T> List<T> one(E ignored, T value) {
                            return Collections.singletonList(value);
                        }
                    }
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    static String first() {
                        Box b = new Box();
                        return (String) b.one("x", "a").get(0);
                    }
                    public static Object run() {
                        return first();
                    }
                }
                """, "a");
    }

    /** Each call of a chain on a raw local returns an erased type: the result of the last one is an Object, whatever its caller expects */
    @Test
    public void testChainOfSeveralCallsOnARawLocal() throws Exception {
        roundTrip("LongChainRaw", """
                public class LongChainRaw {
                    static class Box<E> {
                        E value;
                        Box<E> set(E x) {
                            value = x;
                            return this;
                        }
                        E get() {
                            return value;
                        }
                    }
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    static String first() {
                        Box b = new Box();
                        return (String) b.set("a").set("b").get();
                    }
                    public static Object run() {
                        return first();
                    }
                }
                """, "b");
    }

    /** The call which is used as a receiver is erased before the type of the call which uses it is looked at */
    @Test
    public void testCallOnTheResultOfAnErasedCall() throws Exception {
        roundTrip("ErasedThenCalled", """
                import java.util.ArrayList;
                import java.util.List;
                public class ErasedThenCalled {
                    static class Box<E> {
                        List<E> one(E value) {
                            List<E> list = new ArrayList<>();
                            list.add(value);
                            return list;
                        }
                    }
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        Box b = new Box();
                        if (((String) b.one("a").get(0)).isEmpty()) {
                            return "empty";
                        }
                        return "full";
                    }
                }
                """, "full");
    }

    /** A generic method of a raw receiver returns its erasure: the cast to a parameterized type is needed, though a parameterized receiver would infer it */
    @Test
    public void testCastOfAGenericCallOnARawLocal() throws Exception {
        roundTrip("GenericCallCast", """
                import java.util.List;
                public class GenericCallCast {
                    static class Box<E> {
                        void put(E value) {
                        }
                        <T> T make() {
                            return null;
                        }
                    }
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    static List<String> make() {
                        Box b = new Box();
                        b.put("a");
                        return (List<String>) b.make();
                    }
                    public static Object run() {
                        return String.valueOf(make());
                    }
                }
                """, "null");
    }

    /** The parameter of a lambda has the erased type of its synthetic method, but it is not raw */
    @Test
    public void testLambdaParameterIsNotRaw() throws Exception {
        roundTrip("LambdaReceivers", """
                import java.util.ArrayList;
                import java.util.List;
                import java.util.function.Function;
                public class LambdaReceivers {
                    static class Box<T> {
                        T value;
                        Box<T> self() {
                            return this;
                        }
                        Box<T> with(T t) {
                            value = t;
                            return this;
                        }
                        T get() {
                            return value;
                        }
                    }
                    static <X> int apply(X x, Function<X, Integer> f) {
                        return f.apply(x);
                    }
                    public static Object run() {
                        List<Box<String>> boxes = new ArrayList<>();
                        boxes.add(new Box<String>().with("abc"));
                        StringBuilder out = new StringBuilder();
                        boxes.forEach(b -> out.append(b.self().get().length()));
                        boxes.forEach(b -> out.append(b.self().self().get().length()));
                        Box<Integer> number = new Box<Integer>().with(7);
                        out.append(apply(number, b -> b.self().get().intValue() + b.self().self().get()));
                        Function<Box<String>, String> f = b -> b.self().get().trim();
                        out.append(f.apply(boxes.get(0)));
                        return out.toString();
                    }
                }
                """, "3314abc");
    }

    /** A parameter which the code declares raw stays raw: what its calls return needs the casts of the source */
    @Test
    public void testRawParameter() throws Exception {
        roundTrip("RawParameter", """
                public class RawParameter {
                    static class Box<T> {
                        T value;
                        Box<T> self() {
                            return this;
                        }
                        T get() {
                            return value;
                        }
                    }
                    @SuppressWarnings("rawtypes")
                    static int length(Box raw) {
                        return ((String) raw.self().get()).length() + ((String) raw.self().self().get()).length();
                    }
                    public static Object run() {
                        Box<String> box = new Box<>();
                        box.value = "ab";
                        return length(box);
                    }
                }
                """, 4);
    }

    /** In the body of a lambda, a raw field and a raw local stay raw, and the parameter of the lambda is not raw */
    @Test
    public void testChainsOfCallsInALambda() throws Exception {
        roundTrip("LambdaChains", """
                import java.util.function.Function;
                import java.util.function.Supplier;
                public class LambdaChains {
                    static class Box<T> {
                        T value;
                        Box<T> self() {
                            return this;
                        }
                        Box<?> next() {
                            return this;
                        }
                        T get() {
                            return value;
                        }
                    }
                    @SuppressWarnings("rawtypes")
                    static Box field;
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        Box<String> box = new Box<>();
                        box.value = "ab";
                        field = box;
                        Function<Box<String>, String> onParameter = b -> b.self().self().get();
                        Supplier<String> onField = () -> (String) field.self().self().self().get();
                        Supplier<String> onLocal = () -> {
                            Box local = field;
                            return (String) local.next().self().next().get();
                        };
                        return onParameter.apply(box) + onField.get() + onLocal.get();
                    }
                }
                """, "ababab");
    }

    /** A raw local which is declared alone and assigned afterwards: its calls do not give it type arguments */
    @Test
    public void testRawLocalAssignedAfterItsDeclaration() throws Exception {
        for (String printed : roundTrip("LateAssignment", """
                public class LateAssignment {
                    static class Box<T> {
                        Object last;
                        void put(T t) {
                            last = t;
                        }
                    }
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        Box raw;
                        raw = new Box();
                        raw.put("a");
                        raw.put(Integer.valueOf(1));
                        return raw.last;
                    }
                }
                """, 1)) {
            assertTrue(printed, printed.contains("Box raw"));
        }
    }
}
