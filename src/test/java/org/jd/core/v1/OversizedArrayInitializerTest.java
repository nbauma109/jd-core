/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1;

import org.apache.bcel.Const;
import org.apache.bcel.generic.ArrayType;
import org.apache.bcel.generic.ClassGen;
import org.apache.bcel.generic.ConstantPoolGen;
import org.apache.bcel.generic.InstructionConst;
import org.apache.bcel.generic.InstructionFactory;
import org.apache.bcel.generic.InstructionList;
import org.apache.bcel.generic.MethodGen;
import org.apache.bcel.generic.PUSH;
import org.apache.bcel.generic.Type;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

/**
 * The elements which the Eclipse compiler leaves out of an initializer are added back from the length of the array. A class file
 * can declare any length: the work which the length causes is bounded.
 */
public class OversizedArrayInitializerTest extends AbstractJdTest {

    private static final String NAME = "jd/core/test/SparseArray";

    /** class SparseArray { static int[] create() { int[] a = new int[length]; a[0] = 1; return a; } } with the array duplicated, as for an initializer */
    private static byte[] createClass(int length, boolean variableLength) throws Exception {
        return createClass(length, variableLength, false);
    }

    /** @param nested the array is the single element of an array of arrays */
    private static byte[] createClass(int length, boolean variableLength, boolean nested) throws Exception {
        return createClass(length, variableLength, nested, 0);
    }

    /** @param storeIndex the index of the element which is stored */
    private static byte[] createClass(int length, boolean variableLength, boolean nested, int storeIndex) throws Exception {
        ClassGen cg = new ClassGen(NAME.replace('/', '.'), "java.lang.Object", "SparseArray.java", Const.ACC_PUBLIC | Const.ACC_SUPER, new String[0]);
        ConstantPoolGen cp = cg.getConstantPool();
        InstructionList il = new InstructionList();
        InstructionFactory factory = new InstructionFactory(cg, cp);

        if (nested) {
            il.append(new PUSH(cp, 1));
            il.append(factory.createNewArray(new ArrayType(Type.INT, 1), (short)1));
            il.append(InstructionConst.DUP);
            il.append(new PUSH(cp, 0));
        }
        if (variableLength) {
            il.append(InstructionFactory.createLoad(Type.INT, 0));
        } else {
            il.append(new PUSH(cp, length));
        }
        il.append(factory.createNewArray(Type.INT, (short)1));
        il.append(InstructionConst.DUP);
        il.append(new PUSH(cp, storeIndex));
        il.append(new PUSH(cp, 1));
        il.append(InstructionConst.IASTORE);
        if (nested) {
            il.append(InstructionConst.AASTORE);
        }
        il.append(InstructionConst.ARETURN);

        MethodGen method = new MethodGen(Const.ACC_PUBLIC | Const.ACC_STATIC, new ArrayType(Type.INT, nested ? 2 : 1), variableLength ? new Type[] { Type.INT } : Type.NO_ARGS, variableLength ? new String[] { "length" } : new String[0], "create", NAME.replace('/', '.'), il, cp);

        method.setMaxStack();
        method.setMaxLocals();
        cg.addMethod(method.getMethod());

        return cg.getJavaClass().getBytes();
    }

    private String decompile(int length, boolean variableLength) throws Exception {
        return decompile(createClass(length, variableLength));
    }

    private String decompile(byte[] bytes) throws Exception {
        Loader loader = new Loader() {
            @Override
            public boolean canLoad(String internalName) {
                return NAME.equals(internalName);
            }

            @Override
            public byte[] load(String internalName) {
                return bytes;
            }
        };

        return decompile(loader, new NoLineNumberPrinter(), NAME);
    }

    @Test
    public void testSmallArrayIsAnInitializer() throws Exception {
        String printed = decompile(3, false).replaceAll("\\s+", " ");

        assertTrue(printed, printed.contains("{ 1, 0, 0 }"));
    }

    @Test
    public void testArrayWithAVariableLengthIsNotAnInitializer() throws Exception {
        String printed = decompile(0, true).replaceAll("\\s+", " ");

        assertFalse(printed, printed.contains("{ 1 }"));
        assertTrue(printed, printed.matches(".*new int\\[\\w+\\].*"));
    }

    @Test
    public void testHugeArrayInASmallOneIsNotExpanded() throws Exception {
        String printed = decompile(createClass(100_000_000, false, true));

        assertTrue(printed, printed.length() < 2000);
        assertFalse(printed, printed.contains("{ 1, 0, 0"));
    }

    @Test
    public void testSmallArrayInASmallOneIsAnInitializer() throws Exception {
        String printed = decompile(createClass(3, false, true)).replaceAll("\\s+", " ");

        assertTrue(printed, printed.contains("{ 1, 0, 0 }"));
    }

    @Test
    public void testNegativeIndexIsNotExpanded() throws Exception {
        String printed = decompile(createClass(1, false, false, -Integer.MAX_VALUE));

        assertTrue(printed, printed.length() < 2000);
    }

    @Test
    public void testIndexBeyondTheLengthIsNotExpanded() throws Exception {
        String printed = decompile(createClass(3, false, false, 5)).replaceAll("\\s+", " ");

        assertTrue(printed, printed.length() < 2000);
        assertFalse(printed, printed.contains("{ 1,"));
    }

    @Test
    public void testLastIndexIsAnInitializer() throws Exception {
        String printed = decompile(createClass(3, false, false, 2)).replaceAll("\\s+", " ");

        assertTrue(printed, printed.contains("{ 0, 0, 1 }"));
    }

    @Test
    public void testHugeArrayIsNotExpanded() throws Exception {
        String printed = decompile(100_000_000, false);

        assertTrue(printed, printed.length() < 2000);
        assertFalse(printed, printed.contains("{ 1, 0, 0"));
    }
}
