/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.Attribute;
import org.apache.bcel.classfile.Code;
import org.apache.bcel.classfile.ConstantPool;
import org.apache.bcel.classfile.Method;
import org.apache.bcel.generic.ConstantPoolGen;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.ControlFlowGraph;
import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;

/** The control flow graph of a method is made whatever the constant pool is: a switch which follows operand bytes that look like an invocation is an integer switch. */
public class ControlFlowGraphMakerConstantPoolTest {

    /**
     * 'sipush 182; iload 0; tableswitch': the opcode 182 is 'invokevirtual', and the two bytes which follow it, 5376, would be its index: it is
     * the unused slot which follows the long at 5375, so the pool has no constant there.
     */
    @Test
    public void testIntegerSwitchWhichFollowsOperandsOfAnInvocationOfAnUnusedSlot() {
        ConstantPoolGen pool = new ConstantPoolGen();
        int name = pool.addUtf8("run");
        int descriptor = pool.addUtf8("(I)V");
        int attributeName = pool.addUtf8("Code");

        for (int i = pool.getSize(); i < 5375; i++) {
            pool.addInteger(100000 + i);
        }
        assertEquals(5375, pool.addLong(1L));

        ConstantPool constants = pool.getFinalConstantPool();
        byte[] bytecode = {
                (byte) Const.SIPUSH, 0, (byte) Const.INVOKEVIRTUAL,         // 0: sipush 182
                (byte) Const.ILOAD, 0,                                       // 3: iload 0 (the index 0 is the operand, not the compact form)
                (byte) Const.TABLESWITCH, 0, 0,                              // 5: tableswitch, then the padding
                0, 0, 0, 21,                                                 // 8: default: 26
                0, 0, 0, 0,                                                  // 12: low
                0, 0, 0, 0,                                                  // 16: high
                0, 0, 0, 19,                                                 // 20: case 0: 24
                (byte) Const.POP, (byte) Const.RETURN,                       // 24
                (byte) Const.POP, (byte) Const.RETURN                        // 26
        };
        Code code = new Code(attributeName, bytecode.length, 2, 1, bytecode, null, null, constants);
        Method method = new Method(Const.ACC_STATIC, name, descriptor, new Attribute[] {code}, constants);

        ControlFlowGraph cfg = new ControlFlowGraphMaker().make(method);

        assertNotNull(cfg);
        assertTrue(cfg.getBasicBlocks().stream().anyMatch(block -> block.getType() == BasicBlock.TYPE_SWITCH_DECLARATION));
    }

    /** A jump with a wide offset ('goto_w') ends a block like 'goto' does */
    @Test
    public void testWideGoto() {
        ConstantPoolGen pool = new ConstantPoolGen();
        int name = pool.addUtf8("run");
        int descriptor = pool.addUtf8("(I)V");
        int attributeName = pool.addUtf8("Code");
        ConstantPool constants = pool.getFinalConstantPool();
        byte[] bytecode = {
                (byte) Const.ILOAD_0,                                        // 0
                (byte) Const.IFEQ, 0, 10,                                    // 1: to 11
                (byte) Const.ICONST_1, (byte) Const.POP,                     // 4
                (byte) Const.GOTO_W, 0, 0, 0, 6,                             // 6: to 12
                (byte) Const.RETURN,                                         // 11
                (byte) Const.RETURN                                          // 12
        };
        Code code = new Code(attributeName, bytecode.length, 1, 1, bytecode, null, null, constants);
        Method method = new Method(Const.ACC_STATIC, name, descriptor, new Attribute[] {code}, constants);

        ControlFlowGraph cfg = new ControlFlowGraphMaker().make(method);

        assertNotNull(cfg);
        assertTrue(cfg.getBasicBlocks().stream().anyMatch(block -> block.getType() == BasicBlock.TYPE_GOTO));
    }
}
