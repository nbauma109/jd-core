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
}
