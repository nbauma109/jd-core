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

/** A raw collection which holds values of several types: the source which is decompiled must compile, and give the same results. */
public class RawLocalWideningTest extends AbstractJdTest {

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
    public void testValueReadBeforeALaterValueOfAnotherType() throws Exception {
        roundTrip("ReadThenWiden", """
                import java.util.ArrayList;
                public class ReadThenWiden {
                    public static Object run() {
                        ArrayList xs = new ArrayList();
                        xs.add("a");
                        int before = xs.size();
                        String s = (String) xs.get(0);
                        xs.add(Integer.valueOf(1));
                        return s + before + xs.size();
                    }
                }
                """, "a12");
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

    /** A parameter keeps the type of the signature which it implements: it is not a local which a later value widens */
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
        }
    }

    /** The cases where the type argument is not widened: the call must be the one of a method with one parameter which is the type variable of the class, and a value which is not null */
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

    /** A type variable which has a bound cannot be Object: it is not widened; a method whose own type variable has another name is not the class */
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

    /** The call which returned the array which the first value was keeps its cast when the type argument widens to Object */
    @Test
    public void testArrayValueReadBeforeALaterValueOfAnotherType() throws Exception {
        roundTrip("ArrayThenWiden", """
                import java.util.ArrayList;
                public class ArrayThenWiden {
                    @SuppressWarnings({"rawtypes", "unchecked"})
                    public static Object run() {
                        ArrayList xs = new ArrayList();
                        xs.add(new Object[] {"a"});
                        Object[] first = (Object[]) xs.get(0);
                        xs.add(Integer.valueOf(1));
                        return first.length + "" + xs.size();
                    }
                }
                """, "12");
    }
}
