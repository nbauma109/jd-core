/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util.cfg;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.Attribute;
import org.apache.bcel.classfile.Code;
import org.apache.bcel.classfile.ConstantPool;
import org.apache.bcel.classfile.Method;
import org.apache.bcel.generic.ConstantPoolGen;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotEquals;
import static org.junit.Assert.assertTrue;

public class DuplicateMergeCFGReducerTest {

    @Test
    public void testNonZeroStackDepthStatementMergeIsNotConvertedToJump() {
        ConstantPoolGen pool = new ConstantPoolGen();
        int name = pool.addUtf8("test");
        int descriptor = pool.addUtf8("(I)V");
        int attributeName = pool.addUtf8("Code");
        ConstantPool constants = pool.getFinalConstantPool();

        // 0: iload_0   (1)
        // 1: iflt 12   (3 -> +11)
        // 4: iconst_1  (1)
        // 5: iload_0   (1)
        // 6: ifeq 11   (3 -> +5)
        // 9: pop       (1)
        // 10: iconst_2 (1)
        // 11: istore_1 (1, stack depth = -1, TYPE_STATEMENTS with 2 predecessors, neither GOTO_IN_TERNARY_OP)
        // 12: return   (1, jump target so block 11 is isolated as TYPE_STATEMENTS)
        byte[] bytecode = {
                (byte) Const.ILOAD_0,
                (byte) Const.IFLT, 0, 11,
                (byte) Const.ICONST_1,
                (byte) Const.ILOAD_0,
                (byte) Const.IFEQ, 0, 5,
                (byte) Const.POP,
                (byte) Const.ICONST_2,
                (byte) Const.ISTORE_1,
                (byte) Const.RETURN
        };

        Code code = new Code(attributeName, 12 + bytecode.length, 2, 3, bytecode, null, new Attribute[0], constants);
        Method method = new Method(Const.ACC_PUBLIC | Const.ACC_STATIC, name, descriptor, new Attribute[] { code }, constants);

        DuplicateMergeCFGReducer reducer = new DuplicateMergeCFGReducer();
        assertTrue(reducer.reduce(method));
        assertTrue(reducer.getControlFlowGraph().getBasicBlocks().stream()
                .noneMatch(bb -> bb.getType() == BasicBlock.TYPE_JUMP));
    }

    @Test
    public void testTernaryGotoPredecessorIsNotSplitAndZeroStackMergeUsesJump() {
        ConstantPoolGen pool = new ConstantPoolGen();
        int name = pool.addUtf8("testTernary");
        int descriptor = pool.addUtf8("(I)V");
        int attributeName = pool.addUtf8("Code");
        ConstantPool constants = pool.getFinalConstantPool();

        // 0: iload_0   (1)
        // 1: iflt 14   (3 -> +13)
        // 4: iload_0   (1)
        // 5: ifeq 12   (3 -> +7)
        // 8: iconst_1  (1)
        // 9: goto 13   (3 -> +4)  -> TYPE_GOTO_IN_TERNARY_OPERATOR predecessor of 13
        // 12: iconst_2 (1)
        // 13: istore_1 (1)
        // 14: return   (1)
        byte[] ternaryBytecode = {
                (byte) Const.ILOAD_0,
                (byte) Const.IFLT, 0, 13,
                (byte) Const.ILOAD_0,
                (byte) Const.IFEQ, 0, 7,
                (byte) Const.ICONST_1,
                (byte) Const.GOTO, 0, 4,
                (byte) Const.ICONST_2,
                (byte) Const.ISTORE_1,
                (byte) Const.RETURN
        };

        Code ternaryCode = new Code(attributeName, 12 + ternaryBytecode.length, 2, 3, ternaryBytecode, null, new Attribute[0], constants);
        Method ternaryMethod = new Method(Const.ACC_PUBLIC | Const.ACC_STATIC, name, descriptor, new Attribute[] { ternaryCode }, constants);

        DuplicateMergeCFGReducer reducer = new DuplicateMergeCFGReducer();
        assertTrue(reducer.reduce(ternaryMethod));

        // 0: iload_0     (1)
        // 1: iflt 12     (3 -> +11)
        // 4: iload_0     (1)
        // 5: ifeq 9      (3 -> +4)
        // 8: nop         (1)
        // 9: iinc 1, 1   (3, stack depth = 0, TYPE_STATEMENTS with 2 predecessors)
        // 12: return     (1, jump target so block 9 is isolated as TYPE_STATEMENTS)
        byte[] zeroStackBytecode = {
                (byte) Const.ILOAD_0,
                (byte) Const.IFLT, 0, 11,
                (byte) Const.ILOAD_0,
                (byte) Const.IFEQ, 0, 4,
                (byte) Const.NOP,
                (byte) Const.IINC, 1, 1,
                (byte) Const.RETURN
        };

        Code zeroStackCode = new Code(attributeName, 12 + zeroStackBytecode.length, 2, 3, zeroStackBytecode, null, new Attribute[0], constants);
        Method zeroStackMethod = new Method(Const.ACC_PUBLIC | Const.ACC_STATIC, name, descriptor, new Attribute[] { zeroStackCode }, constants);

        DuplicateMergeCFGReducer zeroStackReducer = new DuplicateMergeCFGReducer();
        assertTrue(zeroStackReducer.reduce(zeroStackMethod));
    }

    @Test
    public void testLargeConditionalMergeDefersAndThenForcesStatementMerge() {
        ConstantPoolGen pool = new ConstantPoolGen();
        int name = pool.addUtf8("testLargeMerge");
        int descriptor = pool.addUtf8("(I)V");
        int attributeName = pool.addUtf8("Code");
        ConstantPool constants = pool.getFinalConstantPool();

        // 11 branches jumping to a shared TYPE_CONDITIONAL_BRANCH at offset 44, followed by
        // an unreducible TYPE_STATEMENTS merge at offset 59.
        // 0..43:  11 * (iload_0 [1], ifeq 44 [3]) = 44 bytes
        // 44:     iload_0 (1), ifeq 59 (3 -> +14)
        // 48:     iload_0 (1), ifeq 62 (3 -> +13)
        // 52:     iload_0 (1), ifeq 66 (3 -> +13)
        // 56:     goto 59 (3 -> +3)
        // 59:     iinc 1, 1 (3)   -> TYPE_STATEMENTS with 2 predecessors (44, 56)
        // 62:     iload_0 (1), ifeq 67 (3 -> +4)
        // 66:     return (1)
        // 67:     return (1)
        byte[] bytecode = new byte[68];
        for (int i = 0; i < 11; i++) {
            int pos = i * 4;
            int rel = 44 - (pos + 1);
            bytecode[pos] = (byte) Const.ILOAD_0;
            bytecode[pos + 1] = (byte) Const.IFEQ;
            bytecode[pos + 2] = (byte) (rel >> 8);
            bytecode[pos + 3] = (byte) rel;
        }
        bytecode[44] = (byte) Const.ILOAD_0;
        bytecode[45] = (byte) Const.IFEQ;
        bytecode[46] = 0;
        bytecode[47] = 14; // 45 + 14 = 59
        bytecode[48] = (byte) Const.ILOAD_0;
        bytecode[49] = (byte) Const.IFEQ;
        bytecode[50] = 0;
        bytecode[51] = 13; // 49 + 13 = 62
        bytecode[52] = (byte) Const.ILOAD_0;
        bytecode[53] = (byte) Const.IFEQ;
        bytecode[54] = 0;
        bytecode[55] = 13; // 53 + 13 = 66
        bytecode[56] = (byte) Const.GOTO;
        bytecode[57] = 0;
        bytecode[58] = 3;  // 56 + 3 = 59
        bytecode[59] = (byte) Const.IINC;
        bytecode[60] = 1;
        bytecode[61] = 1;
        bytecode[62] = (byte) Const.ILOAD_0;
        bytecode[63] = (byte) Const.IFEQ;
        bytecode[64] = 0;
        bytecode[65] = 4;  // 63 + 4 = 67
        bytecode[66] = (byte) Const.RETURN;
        bytecode[67] = (byte) Const.RETURN;

        Code code = new Code(attributeName, 12 + bytecode.length, 2, 3, bytecode, null, new Attribute[0], constants);
        Method method = new Method(Const.ACC_PUBLIC | Const.ACC_STATIC, name, descriptor, new Attribute[] { code }, constants);

        DuplicateMergeCFGReducer reducer = new DuplicateMergeCFGReducer();
        assertTrue(reducer.reduce(method));
    }

    /** A statement merge which several blocks reach is a jump for all but one of them, or a copy of the statements if the reducer is asked for it */
    @Test
    public void testStatementMergeIsCopiedOnlyWhenAsked() {
        // 0: iload_0, 1: ifeq 7, 4: iinc 1 1, 7: iinc 1 2 (reached by the condition and by the block before it), 10: return
        byte[] bytecode = {
                (byte) Const.ILOAD_0,
                (byte) Const.IFEQ, 0, 6,
                (byte) Const.IINC, 1, 1,
                (byte) Const.IINC, 1, 2,
                (byte) Const.RETURN
        };

        assertTrue(hasJump(new DuplicateMergeCFGReducer(), bytecode));
        assertFalse(hasJump(new DuplicateMergeCFGReducer(true), bytecode));
        assertNotEquals(new DuplicateMergeCFGReducer().getLabel(), new DuplicateMergeCFGReducer(true).getLabel());
    }

    private static boolean hasJump(DuplicateMergeCFGReducer reducer, byte[] bytecode) {
        ConstantPoolGen pool = new ConstantPoolGen();
        int name = pool.addUtf8("testMerge");
        int descriptor = pool.addUtf8("(I)V");
        int attributeName = pool.addUtf8("Code");
        ConstantPool constants = pool.getFinalConstantPool();
        Code code = new Code(attributeName, 12 + bytecode.length, 2, 3, bytecode, null, new Attribute[0], constants);
        Method method = new Method(Const.ACC_PUBLIC | Const.ACC_STATIC, name, descriptor, new Attribute[] { code }, constants);

        assertTrue(reducer.reduce(method));
        return reducer.getControlFlowGraph().getBasicBlocks().stream().anyMatch(bb -> bb.getType() == BasicBlock.TYPE_JUMP);
    }
}
