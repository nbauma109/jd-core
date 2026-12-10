/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.apache.bcel.classfile.ClassParser;
import org.apache.bcel.classfile.ConstantMethodref;
import org.apache.bcel.classfile.ConstantNameAndType;
import org.apache.bcel.classfile.ConstantUtf8;
import org.apache.bcel.classfile.JavaClass;
import org.apache.bcel.generic.ConstantPoolGen;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryClassLoader;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;

/** The 'invokespecial' of a 'super' call may name an ancestor of the superclass: its type arguments are the ones which the hierarchy gives it. */
public class AncestorSuperInvocationTest extends AbstractJdTest {

    @Test
    public void testSuperCallWhichNamesAGenericAncestor() throws Exception {
        checkSuperCallWhichNamesTheAncestor("""
                public class AncestorSuper {
                    static class A<X, Y, Z> {
                        X get() {
                            return null;
                        }
                    }
                    static class B<P, Q> extends A<Integer, P, Q> {
                    }
                    static class C extends B<Double, String> {
                        String call() {
                            Integer first = super.get();
                            return "A:" + first;
                        }
                    }
                    public static Object run() {
                        return new C().call();
                    }
                }
                """);
    }

    /** The superclass extends the ancestor raw: the ancestor has no type arguments, and what it returns is erased */
    @Test
    @SuppressWarnings("rawtypes")
    public void testSuperCallWhichNamesARawAncestor() throws Exception {
        checkSuperCallWhichNamesTheAncestor("""
                public class AncestorSuper {
                    static class A<X, Y, Z> {
                        X get() {
                            return null;
                        }
                    }
                    @SuppressWarnings("rawtypes")
                    static class B<P, Q> extends A {
                    }
                    static class C extends B<Double, String> {
                        String call() {
                            Object first = super.get();
                            return "A:" + first;
                        }
                    }
                    public static Object run() {
                        return new C().call();
                    }
                }
                """);
    }

    private void checkSuperCallWhichNamesTheAncestor(String source) throws Exception {
        InMemoryClassLoader original = new InMemoryClassLoader();
        assertEquals(List.of(), CompilerUtil.compileWithJavac("17", original, new InMemoryJavaSourceFileObject("AncestorSuper", source)));

        // as compiled, the call names 'B', the direct superclass: it is made to name 'A', which declares the method
        String nested = "AncestorSuper$C";
        byte[] patched = nameTheOwner(original.load(nested), nested, "get", "AncestorSuper$A");
        Loader loader = new Loader() {
            @Override
            public boolean canLoad(String internalName) {
                return original.canLoad(internalName);
            }

            @Override
            public byte[] load(String internalName) throws IOException {
                return nested.equals(internalName) ? patched : original.load(internalName);
            }
        };

        String printed = decompileSuccess(loader, new NoLineNumberPrinter(), "AncestorSuper");
        InMemoryClassLoader rebuilt = new InMemoryClassLoader();

        assertTrue(printed, CompilerUtil.compile("17", rebuilt, new InMemoryJavaSourceFileObject("AncestorSuper", printed)));
        assertEquals(printed, "A:null", rebuilt.findClassByInternalName("AncestorSuper").getMethod("run").invoke(null));
    }

    /** @return the class file whose reference of the method names the owner */
    private static byte[] nameTheOwner(byte[] classFile, String name, String method, String owner) throws IOException {
        JavaClass javaClass = new ClassParser(new ByteArrayInputStream(classFile), name).parse();
        ConstantPoolGen pool = new ConstantPoolGen(javaClass.getConstantPool());

        for (int index = 1; index < javaClass.getConstantPool().getLength(); index++) {
            if (pool.getConstant(index) instanceof ConstantMethodref reference
                    && pool.getConstant(((ConstantNameAndType) pool.getConstant(reference.getNameAndTypeIndex())).getNameIndex()) instanceof ConstantUtf8 text
                    && method.equals(text.getBytes())) {
                reference.setClassIndex(pool.addClass(owner));
                javaClass.setConstantPool(pool.getFinalConstantPool());
                return javaClass.getBytes();
            }
        }
        throw new IllegalStateException("No reference of the method " + method);
    }
}
