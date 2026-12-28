/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.classfile.Attribute;
import org.apache.bcel.classfile.Code;
import org.apache.bcel.classfile.CodeException;
import org.apache.bcel.classfile.Constant;
import org.apache.bcel.classfile.ConstantPool;
import org.apache.bcel.classfile.Method;
import org.apache.bcel.generic.Instruction;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.ControlFlowGraph;
import org.junit.Test;

import java.io.UncheckedIOException;

import static org.apache.bcel.Const.ALOAD;
import static org.apache.bcel.Const.DUP2;
import static org.apache.bcel.Const.GOTO;
import static org.apache.bcel.Const.NOP;
import static org.apache.bcel.Const.SIPUSH;
import static org.apache.bcel.Const.ICONST_0;
import static org.apache.bcel.Const.RETURN;
import static org.apache.bcel.Const.RET;
import static org.apache.bcel.Const.JSR_W;
import static org.apache.bcel.Const.ASTORE_0;
import static org.apache.bcel.Const.IINC;
import static org.apache.bcel.Const.ILOAD;
import static org.apache.bcel.Const.ISTORE;
import static org.apache.bcel.Const.LCONST_0;
import static org.apache.bcel.Const.LOOKUPSWITCH;
import static org.apache.bcel.Const.MULTIANEWARRAY;
import static org.apache.bcel.Const.NEWARRAY;
import static org.apache.bcel.Const.POP2;
import static org.apache.bcel.Const.TABLESWITCH;
import static org.apache.bcel.Const.WIDE;
import static org.apache.bcel.Const.IFEQ;
import static org.apache.bcel.Const.IFGE;
import static org.apache.bcel.Const.IFGT;
import static org.apache.bcel.Const.IFLE;
import static org.apache.bcel.Const.IFLT;
import static org.apache.bcel.Const.IFNE;
import static org.apache.bcel.Const.IFNONNULL;
import static org.apache.bcel.Const.IFNULL;
import static org.apache.bcel.Const.IF_ACMPEQ;
import static org.apache.bcel.Const.IF_ACMPNE;
import static org.apache.bcel.Const.IF_ICMPEQ;
import static org.apache.bcel.Const.IF_ICMPGE;
import static org.apache.bcel.Const.IF_ICMPGT;
import static org.apache.bcel.Const.IF_ICMPLE;
import static org.apache.bcel.Const.IF_ICMPLT;
import static org.apache.bcel.Const.IF_ICMPNE;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertThrows;

public class ByteCodeUtilTest {

    @Test
    public void testGetOppositeOpCode() {
        assertEquals(IFNULL, ByteCodeUtil.getOppositeOpCode(IFNONNULL));
        assertEquals(IFNONNULL, ByteCodeUtil.getOppositeOpCode(IFNULL));
        assertEquals(IF_ACMPNE, ByteCodeUtil.getOppositeOpCode(IF_ACMPEQ));
        assertEquals(IF_ACMPEQ, ByteCodeUtil.getOppositeOpCode(IF_ACMPNE));
        assertEquals(IF_ICMPNE, ByteCodeUtil.getOppositeOpCode(IF_ICMPEQ));
        assertEquals(IF_ICMPEQ, ByteCodeUtil.getOppositeOpCode(IF_ICMPNE));
        assertEquals(IF_ICMPLT, ByteCodeUtil.getOppositeOpCode(IF_ICMPGE));
        assertEquals(IF_ICMPGE, ByteCodeUtil.getOppositeOpCode(IF_ICMPLT));
        assertEquals(IF_ICMPGT, ByteCodeUtil.getOppositeOpCode(IF_ICMPLE));
        assertEquals(IF_ICMPLE, ByteCodeUtil.getOppositeOpCode(IF_ICMPGT));
        assertEquals(IFNE, ByteCodeUtil.getOppositeOpCode(IFEQ));
        assertEquals(IFEQ, ByteCodeUtil.getOppositeOpCode(IFNE));
        assertEquals(IFLT, ByteCodeUtil.getOppositeOpCode(IFGE));
        assertEquals(IFGE, ByteCodeUtil.getOppositeOpCode(IFLT));
        assertEquals(IFGT, ByteCodeUtil.getOppositeOpCode(IFLE));
        assertEquals(IFLE, ByteCodeUtil.getOppositeOpCode(IFGT));
        assertThrows(IllegalArgumentException.class, () -> ByteCodeUtil.getOppositeOpCode(ALOAD));
    }

    @Test
    public void testOperandsOfAWideInstruction() {
        byte[] code = bytes(NOP, WIDE, ILOAD, 1, 2);
        Instruction instruction = ByteCodeUtil.readInstruction(code, 1);

        assertEquals(ILOAD, instruction.getOpcode());
        assertEquals(4, instruction.getLength());
        assertEquals(258, ByteCodeUtil.operandIndex(code, 1));
    }

    @Test
    public void testJumpTargets() {
        assertEquals(1, ByteCodeUtil.jumpTarget(bytes(NOP, NOP, NOP, NOP, GOTO, 0xFF, 0xFD), 4));
        // The padding of a switch depends on its offset: one byte at the offset 2
        byte[] code = bytes(NOP, NOP, LOOKUPSWITCH, 0, 0, 0, 0, 20, 0, 0, 0, 0);

        assertEquals(22, ByteCodeUtil.jumpTarget(code, 2));
        assertEquals(10, ByteCodeUtil.readInstruction(code, 2).getLength());
    }

    @Test
    public void testReadTruncatedInstruction() {
        byte[] code = bytes(SIPUSH, 1);

        assertThrows(UncheckedIOException.class, () -> ByteCodeUtil.readInstruction(code, 0));
    }

    private static byte[] bytes(int... values) {
        byte[] code = new byte[values.length];

        for (int i = 0; i < values.length; i++) {
            code[i] = (byte) values[i];
        }
        return code;
    }

    /** The depth counts the values of the decompiler: a long is one value, which a 'pop2' pops alone */
    @Test
    public void testEvalStackDepth() {
        assertEquals(1, depth(ICONST_0, ICONST_0, DUP2, POP2, POP2, ICONST_0));
        assertEquals(0, depth(LCONST_0, POP2));
        assertEquals(0, depth(ICONST_0, ICONST_0, POP2));
        // the operands of the instructions are skipped
        assertEquals(1, depth(ICONST_0, NEWARRAY, 10));
        assertEquals(0, depth(WIDE, ILOAD, 1, 0, WIDE, ISTORE, 1, 0, WIDE, IINC, 1, 0, 0, 1));
        // as many sizes are popped as the array has dimensions
        assertEquals(1, depth(ICONST_0, ICONST_0, MULTIANEWARRAY, 0, 1, 2));
        // the key of a switch is popped: the padding, the default offset and the cases are skipped
        assertEquals(0, depth(ICONST_0, TABLESWITCH, 0, 0, 0, 0, 0, 20, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 20));
        assertEquals(0, depth(ICONST_0, LOOKUPSWITCH, 0, 0, 0, 0, 0, 20, 0, 0, 0, 1, 0, 0, 0, 1, 0, 0, 0, 20));
    }

    @Test
    public void testGetOppositeOpCodeOfAnUnconditionalBranch() {
        assertThrows(IllegalArgumentException.class, () -> ByteCodeUtil.getOppositeOpCode(GOTO));
    }

    @Test
    public void testGetMinDepthOfAnArrayOfTwoDimensions() {
        // the two sizes are popped before the array is pushed
        Method method = method(bytes(MULTIANEWARRAY, 0, 1, 2));

        assertEquals(-2, ByteCodeUtil.getMinDepth(new BasicBlock(new ControlFlowGraph(method), 1, BasicBlock.TYPE_STATEMENTS, 0, 4, false)));
    }

    @Test
    public void testWriteWideRet() {
        StringBuilder sb = new StringBuilder();

        new ByteCodeWriter().writeByteCode("", sb, null, bytes(WIDE, RET, 1, 2), 0, 4);

        assertEquals("  0: wide ret #258\n", sb.toString());
    }

    @Test
    public void testControlFlowGraphOfAWideSubroutineCall() {
        // jsr_w 6; return; astore_0; ret 0
        ControlFlowGraph cfg = new ControlFlowGraphMaker().make(method(bytes(JSR_W, 0, 0, 0, 6, RETURN, ASTORE_0, RET, 0)));
        BasicBlock jsr = cfg.getStart().getNext();

        assertEquals(BasicBlock.TYPE_JSR, jsr.getType());
        assertEquals(6, jsr.getBranch().getFromOffset());
        assertEquals(5, jsr.getNext().getFromOffset());
    }

    private static Method method(byte[] code) {
        ConstantPool constants = new ConstantPool(new Constant[1]);
        Method method = new Method();

        method.setConstantPool(constants);
        method.setAttributes(new Attribute[] { new Code(0, 0, 1, 1, code, new CodeException[0], new Attribute[0], constants) });
        return method;
    }

    /** @return the depth of the stack after the instructions, none of which reads the constant pool */
    private static int depth(int... bytes) {
        byte[] code = new byte[bytes.length];

        for (int i = 0; i < bytes.length; i++) {
            code[i] = (byte) bytes[i];
        }

        return ByteCodeUtil.evalStackDepth(null, code, new BasicBlock(null, -1, BasicBlock.TYPE_STATEMENTS, 0, code.length, false));
    }
}
