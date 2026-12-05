/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg;

import org.apache.bcel.classfile.Attribute;
import org.apache.bcel.classfile.Code;
import org.apache.bcel.classfile.Constant;
import org.apache.bcel.classfile.ConstantPool;
import org.apache.bcel.classfile.Method;
import org.junit.Test;

import java.util.Set;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;

public class BasicBlockTest {

    @Test
    public void testFlip() throws Exception {
        byte[] bytecode = { 25, 5, 18, 111, -74, 0, 112, -103, 0, -45 };
        byte[] expected = { 25, 5, 18, 111, -74, 0, 112, -102, -1, -7 };
        testFlip(bytecode, expected);
    }

    @Test
    public void testFlipEmpty() throws Exception {
        byte[] bytecode = {};
        byte[] expected = {};
        testFlip(bytecode, expected);
    }

    @Test
    public void testReplaceSeveralBlocks() {
        ControlFlowGraph cfg = new ControlFlowGraph(null);
        BasicBlock block = cfg.newBasicBlock(BasicBlock.TYPE_CONDITIONAL_BRANCH, 0, 1);
        BasicBlock first = cfg.newBasicBlock(1, 2);
        BasicBlock second = cfg.newBasicBlock(2, 3);
        BasicBlock loop = cfg.newBasicBlock(BasicBlock.TYPE_LOOP, 1, 3);
        block.setNext(first);
        block.setBranch(second);
        block.getPredecessors().add(second);
        block.replace(Set.of(first, second), loop);
        assertEquals(loop, block.getNext());
        assertEquals(loop, block.getBranch());
        assertEquals(Set.of(loop), block.getPredecessors());
    }

    @Test
    public void testDescription() {
        ControlFlowGraph cfg = new ControlFlowGraph(null);
        BasicBlock block = cfg.newBasicBlock(BasicBlock.TYPE_STATEMENTS, 3, 5);
        assertEquals("BasicBlock{index=0, from=3, to=5, type=STATEMENTS, inverseCondition=true}", block.toString());
        block.getPredecessors().add(cfg.newBasicBlock(BasicBlock.TYPE_START, 0, 3));
        assertEquals("BasicBlock{index=0, from=3, to=5, type=STATEMENTS, inverseCondition=true, predecessors=[1]}", block.toString());
    }

    private static void testFlip(byte[] bytecode, byte[] expected) {
        Constant[] constants = {};
        ConstantPool cp = new ConstantPool(constants);
        Code attributeCode = new Code(0, bytecode.length, 0, 0, bytecode, null, null, cp);
        Method method = new Method(0, 0, 0, new Attribute[] { attributeCode }, cp);
        ControlFlowGraph cfg = new ControlFlowGraph(method);
        BasicBlock bb = cfg.newBasicBlock(0, bytecode.length);
        BasicBlock next = cfg.newBasicBlock(bb);
        BasicBlock branch = cfg.newBasicBlock(bb);
        bb.setNext(next);
        bb.setBranch(branch);
        bb.flip();
        assertEquals(next, bb.getBranch());
        assertEquals(branch, bb.getNext());
        assertArrayEquals(expected, bytecode);
    }
}
