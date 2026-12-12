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

import java.util.List;

/** 'I.super.get()' calls the default method of an interface which the class implements, whether the class inherits a generic class or not. */
public class QualifiedInterfaceSuperTest extends AbstractJdTest {

    /** The source is compiled by javac and by the Eclipse compiler in turn, decompiled and compiled again: its 'run()' gives the same result */
    private void roundTrip(String name, String source, Object expected) throws Exception {
        for (boolean eclipse : new boolean[] {false, true}) {
            InMemoryClassLoader original = new InMemoryClassLoader();
            InMemoryJavaSourceFileObject file = new InMemoryJavaSourceFileObject(name, source);

            assertEquals(List.of(), eclipse ? CompilerUtil.compileWithEclipse("17", original, file) : CompilerUtil.compileWithJavac("17", original, file));

            String printed = decompileSuccess(original, new NoLineNumberPrinter(), name);
            InMemoryClassLoader rebuilt = new InMemoryClassLoader();

            assertTrue((eclipse ? "ecj\n" : "javac\n") + printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject(name, printed)));
            assertEquals(printed, expected, original.findClassByInternalName(name).getMethod("run").invoke(null));
            assertEquals(printed, expected, rebuilt.findClassByInternalName(name).getMethod("run").invoke(null));
        }
    }

    @Test
    public void testInterfaceDefaultMethodOfAClassWhichExtendsAGenericClass() throws Exception {
        roundTrip("InterfaceSuper", """
                public class InterfaceSuper {
                    static class Base<A, B> {
                        A first;
                    }
                    interface I<X, Y, Z> {
                        default X get() {
                            return null;
                        }
                    }
                    static class C extends Base<Integer, Long> implements I<String, Double, Float> {
                        String call() {
                            String s = I.super.get();
                            return "I:" + s;
                        }
                    }
                    public static Object run() {
                        return new C().call();
                    }
                }
                """, "I:null");
    }

    @Test
    public void testSuperMethodOfAGenericSuperclass() throws Exception {
        roundTrip("ClassSuper", """
                public class ClassSuper {
                    static class Base<A, B> {
                        A get() {
                            return null;
                        }
                    }
                    interface I<X> {
                        default X other() {
                            return null;
                        }
                    }
                    static class C extends Base<Integer, Long> implements I<String> {
                        String call() {
                            Integer i = super.get();
                            return "Base:" + i;
                        }
                    }
                    public static Object run() {
                        return new C().call();
                    }
                }
                """, "Base:null");
    }

    /** The interface is implemented raw: there are no type arguments to bind */
    @Test
    public void testRawInterface() throws Exception {
        roundTrip("RawInterfaceSuper", """
                public class RawInterfaceSuper {
                    interface I<X> {
                        default X get() {
                            return null;
                        }
                    }
                    @SuppressWarnings("rawtypes")
                    static class C implements I {
                        String call() {
                            return "raw:" + I.super.get();
                        }
                    }
                    public static Object run() {
                        return new C().call();
                    }
                }
                """, "raw:null");
    }

    /** The arguments are the ones of the interface which is named, not the ones of another interface of the class */
    @Test
    public void testSeveralInterfaces() throws Exception {
        roundTrip("SeveralInterfaces", """
                public class SeveralInterfaces {
                    interface A<T> {
                        default T first() {
                            return null;
                        }
                    }
                    interface B<T, U> {
                        default U second() {
                            return null;
                        }
                    }
                    static class C implements A<String>, B<Integer, Long> {
                        String call() {
                            String s = first();
                            Long l = B.super.second();
                            return "B:" + s + l;
                        }
                    }
                    public static Object run() {
                        return new C().call();
                    }
                }
                """, "B:nullnull");
    }
}
