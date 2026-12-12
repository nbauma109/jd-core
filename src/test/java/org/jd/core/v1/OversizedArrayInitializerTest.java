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
import org.apache.bcel.generic.Instruction;
import org.apache.bcel.generic.InstructionConst;
import org.apache.bcel.generic.InstructionFactory;
import org.apache.bcel.generic.InstructionList;
import org.apache.bcel.generic.MethodGen;
import org.apache.bcel.generic.PUSH;
import org.apache.bcel.generic.Type;
import org.jd.core.v1.api.loader.Loader;
import org.jd.core.v1.compiler.CompilerUtil;
import org.jd.core.v1.compiler.InMemoryJavaSourceFileObject;
import org.jd.core.v1.printer.NoLineNumberPrinter;
import org.junit.Test;

import java.util.regex.Pattern;

/**
 * The elements which the Eclipse compiler leaves out of an initializer are added back from the length of the array. A class file
 * can declare any length and any index: the work which they cause is bounded, and only the stores which a compiler can write
 * (constant indices in increasing order, below the constant length) are read as an initializer.
 */
public class OversizedArrayInitializerTest extends AbstractJdTest {

    private static final String NAME = "jd/core/test/SparseArray";

    /** The static method create() of a class: it returns a new array (the single element of an array of arrays if nested) whose elements are stored through a duplicate of it, as for an initializer */
    private static final class Crafted {
        Type elementType = Type.INT;
        int length = 3;
        /** the length is the parameter of the method */
        boolean variableLength;
        /** the indices of the stores are the parameter of the method */
        boolean variableIndex;
        boolean nested;
        /** the indices of the elements which are stored with 1, in the order of the stores */
        int[] storeIndices = { 0 };
        /** the method returns the length of the array, which is read from the duplicate of it left by the stores */
        boolean readLength;
        /** the length of the array of the array, when nested */
        int outerLength = 1;

        byte[] create() {
            ClassGen cg = new ClassGen(NAME.replace('/', '.'), "java.lang.Object", "SparseArray.java", Const.ACC_PUBLIC | Const.ACC_SUPER, new String[0]);
            ConstantPoolGen cp = cg.getConstantPool();
            InstructionFactory factory = new InstructionFactory(cg, cp);
            InstructionList il = new InstructionList();
            ArrayType arrayType = new ArrayType(elementType, 1);

            if (nested) {
                il.append(new PUSH(cp, outerLength));
                il.append(factory.createNewArray(arrayType, (short)1));
                il.append(InstructionConst.DUP);
                il.append(new PUSH(cp, 0));
            }
            if (variableLength) {
                il.append(InstructionFactory.createLoad(Type.INT, 0));
            } else {
                il.append(new PUSH(cp, length));
            }
            il.append(factory.createNewArray(elementType, (short)1));
            for (int storeIndex : storeIndices) {
                il.append(InstructionConst.DUP);
                if (variableIndex) {
                    il.append(InstructionFactory.createLoad(Type.INT, variableLength ? 1 : 0));
                } else {
                    il.append(new PUSH(cp, storeIndex));
                }
                il.append(one(cp));
                il.append(InstructionFactory.createArrayStore(elementType));
            }
            if (nested) {
                il.append(InstructionConst.AASTORE);
            }
            if (readLength) {
                il.append(InstructionConst.ARRAYLENGTH);
                il.append(InstructionConst.IRETURN);
            } else {
                il.append(InstructionConst.ARETURN);
            }

            Type[] arguments = variableLength && variableIndex ? new Type[] { Type.INT, Type.INT } : variableLength || variableIndex ? new Type[] { Type.INT } : Type.NO_ARGS;
            String[] names = variableLength && variableIndex ? new String[] { "length", "index" } : variableLength ? new String[] { "length" } : variableIndex ? new String[] { "index" } : new String[0];
            MethodGen method = new MethodGen(Const.ACC_PUBLIC | Const.ACC_STATIC, readLength ? Type.INT : nested ? new ArrayType(elementType, 2) : arrayType, arguments, names, "create", NAME.replace('/', '.'), il, cp);

            method.setMaxStack();
            method.setMaxLocals();
            cg.addMethod(method.getMethod());

            return cg.getJavaClass().getBytes();
        }

        private Instruction one(ConstantPoolGen cp) {
            if (elementType.equals(Type.FLOAT)) {
                return new PUSH(cp, 1.0F).getInstruction();
            }
            if (elementType.equals(Type.DOUBLE)) {
                return new PUSH(cp, 1.0D).getInstruction();
            }
            if (elementType.equals(Type.LONG)) {
                return new PUSH(cp, 1L).getInstruction();
            }
            return new PUSH(cp, 1).getInstruction();
        }

        String decompile(OversizedArrayInitializerTest test) throws Exception {
            byte[] bytes = create();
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

            return test.decompile(loader, new NoLineNumberPrinter(), NAME).replaceAll("\\s+", " ");
        }
    }

    private static Crafted crafted(int length, int... storeIndices) {
        Crafted crafted = new Crafted();

        crafted.length = length;
        crafted.storeIndices = storeIndices;
        return crafted;
    }

    /**
     * The store into the new array stays a statement. jd-util parenthesizes the array creation since 1.3.24; before, it
     * printed the two forms alike, and the downstream build of jd-util runs these tests with both.
     */
    private static void assertStoreInNewArray(String printed, int length, int index) {
        String creation = "new int\\[" + length + "\\]";
        String store = "(?:\\(" + creation + "\\)|" + creation + ")\\[" + index + "\\] = 1;";

        assertTrue(printed, Pattern.compile(store).matcher(printed).find());
    }

    @Test
    public void testSmallArrayIsAnInitializer() throws Exception {
        String printed = crafted(3, 0).decompile(this);

        assertTrue(printed, printed.contains("{ 1, 0, 0 }"));
    }

    @Test
    public void testLastIndexIsAnInitializer() throws Exception {
        String printed = crafted(3, 2).decompile(this);

        assertTrue(printed, printed.contains("{ 0, 0, 1 }"));
    }

    @Test
    public void testDefaultValuesOfEveryPrimitiveType() throws Exception {
        assertInitializer(Type.LONG, "{ 0L, 1L, 0L }");
        assertInitializer(Type.FLOAT, "{ 0.0F, 1.0F, 0.0F }");
        assertInitializer(Type.DOUBLE, "{ 0.0D, 1.0D, 0.0D }");
        assertInitializer(Type.BOOLEAN, "{ false, true, false }");
        assertInitializer(Type.BYTE, "{ 0, 1, 0 }");
        assertInitializer(Type.SHORT, "{ 0, 1, 0 }");
        assertInitializer(Type.CHAR, "{ '\\000', '\\001', '\\000' }");
    }

    private void assertInitializer(Type elementType, String initializer) throws Exception {
        Crafted crafted = crafted(3, 1);

        crafted.elementType = elementType;

        String printed = crafted.decompile(this);

        assertTrue(printed, printed.contains(initializer));
        assertTrue(printed, CompilerUtil.compile("17", new InMemoryJavaSourceFileObject(NAME, printed)));
    }

    @Test
    public void testArrayWithAVariableLengthIsNotAnInitializer() throws Exception {
        Crafted crafted = crafted(0, 0);

        crafted.variableLength = true;

        String printed = crafted.decompile(this);

        assertFalse(printed, printed.contains("{ 1 }"));
        assertTrue(printed, Pattern.compile("new int\\[\\w+\\]").matcher(printed).find());
    }

    @Test
    public void testStoreWithAVariableIndexIsNotAnInitializer() throws Exception {
        Crafted crafted = crafted(3, 0);

        crafted.variableIndex = true;

        String printed = crafted.decompile(this);

        assertFalse(printed, printed.contains("{ 1,"));
    }

    @Test
    public void testStoresInDecreasingOrderAreNotAnInitializer() throws Exception {
        String printed = crafted(3, 2, 1).decompile(this);

        // no partial initializer: both stores stay statements
        assertFalse(printed, printed.contains("{ 0,"));
        assertStoreInNewArray(printed, 3, 2);
        assertStoreInNewArray(printed, 3, 1);
    }

    @Test
    public void testStoresInIncreasingOrderAreAnInitializer() throws Exception {
        String printed = crafted(4, 1, 2).decompile(this);

        assertTrue(printed, printed.contains("{ 0, 1, 1, 0 }"));
    }

    @Test
    public void testHugeArrayInASmallOneIsNotExpanded() throws Exception {
        Crafted crafted = crafted(100_000_000, 0);

        crafted.nested = true;

        String printed = crafted.decompile(this);

        // the allocation keeps its length, and its store stays a statement
        assertStoreInNewArray(printed, 100000000, 0);
    }

    @Test
    public void testIndexBeyondTheLengthInASmallOneIsNotExpanded() throws Exception {
        Crafted crafted = crafted(3, 5);

        crafted.nested = true;

        String printed = crafted.decompile(this);

        assertTrue(printed, printed.length() < 2000);
        assertFalse(printed, printed.contains("{ 1,"));
    }

    @Test
    public void testSmallArrayInASmallOneIsAnInitializer() throws Exception {
        Crafted crafted = crafted(3, 0);

        crafted.nested = true;

        String printed = crafted.decompile(this);

        assertTrue(printed, printed.contains("{ 1, 0, 0 }"));
    }

    @Test
    public void testNegativeIndexIsNotExpanded() throws Exception {
        String printed = crafted(1, -Integer.MAX_VALUE).decompile(this);

        assertTrue(printed, printed.length() < 2000);
    }

    @Test
    public void testIndexBeyondTheLengthIsNotExpanded() throws Exception {
        String printed = crafted(3, 5).decompile(this);

        assertTrue(printed, printed.length() < 2000);
        assertFalse(printed, printed.contains("{ 1,"));
    }

    @Test
    public void testLengthOfASmallArrayIsReadFromAnInitializer() throws Exception {
        Crafted crafted = crafted(3, 0);

        crafted.readLength = true;

        String printed = crafted.decompile(this);

        assertTrue(printed, printed.contains("{ 1, 0, 0 }.length"));
    }

    @Test
    public void testLengthOfAHugeArrayIsNotExpanded() throws Exception {
        Crafted crafted = crafted(100_000_000, 0);

        crafted.readLength = true;

        String printed = crafted.decompile(this);

        assertTrue(printed, printed.length() < 2000);
        assertFalse(printed, printed.contains("{ 1, 0, 0"));
    }

    @Test
    public void testHugeArrayIsNotExpanded() throws Exception {
        String printed = crafted(100_000_000, 0).decompile(this);

        // the allocation keeps its length, and its store stays a statement
        assertStoreInNewArray(printed, 100000000, 0);
    }
}
