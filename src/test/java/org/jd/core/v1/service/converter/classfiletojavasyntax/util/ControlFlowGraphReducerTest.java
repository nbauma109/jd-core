/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109).
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.Attribute;
import org.apache.bcel.classfile.Code;
import org.apache.bcel.classfile.ConstantPool;
import org.apache.bcel.classfile.LineNumber;
import org.apache.bcel.classfile.LineNumberTable;
import org.apache.bcel.classfile.Method;
import org.apache.bcel.generic.ConstantPoolGen;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.ControlFlowGraph;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.cfg.MinDepthCFGReducer;
import org.junit.Test;

import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITIONAL_BRANCH;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION_OR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_STATEMENTS;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;

public class ControlFlowGraphReducerTest {

    @Test
    public void testWidenedDisjunctionLineGapRequiresConsecutiveBytecode() {
        for (boolean operandOnBranch : new boolean[] {false, true}) {
            assertEquals(TYPE_CONDITION_OR, aggregateDisjunction(operandOnBranch, 3));
            assertEquals(TYPE_CONDITION, aggregateDisjunction(operandOnBranch, 6));
        }
    }

    private static int aggregateDisjunction(boolean operandOnBranch, int operandOffset) {
        ControlFlowGraph cfg = new ControlFlowGraph(null);
        // Model the CFG after goto removal. A three-byte hole between the operands
        // represents an explicit goto, as emitted for separate if/continue statements.
        cfg.setOffsetToLineNumbers(new int[] {10, 10, 10, 15, 15, 15, 15, 15, 15, 16, 16});
        BasicBlock first = cfg.newBasicBlock(TYPE_CONDITIONAL_BRANCH, 0, 3);
        BasicBlock operand = cfg.newBasicBlock(TYPE_CONDITIONAL_BRANCH, operandOffset, 9);
        BasicBlock sharedTarget = cfg.newBasicBlock(TYPE_STATEMENTS, 9, 10);
        BasicBlock otherTarget = cfg.newBasicBlock(TYPE_STATEMENTS, 10, 11);
        first.setNext(operandOnBranch ? sharedTarget : operand);
        first.setBranch(operandOnBranch ? operand : sharedTarget);
        operand.setNext(sharedTarget);
        operand.setBranch(otherTarget);
        operand.getPredecessors().add(first);
        sharedTarget.getPredecessors().add(first);
        sharedTarget.getPredecessors().add(operand);
        otherTarget.getPredecessors().add(operand);

        ControlFlowGraphReducer reducer = new MinDepthCFGReducer(false);
        reducer.aggregateConditionalBranches(first);
        return first.getType();
    }

    @Test
    public void testSearchUpdateBlockSkipsUnknownLineNumberBlock() {
        ConstantPoolGen pool = new ConstantPoolGen();
        int name = pool.addUtf8("loop");
        int descriptor = pool.addUtf8("(I)V");
        int codeAttr = pool.addUtf8("Code");
        int lntAttr = pool.addUtf8("LineNumberTable");
        ConstantPool constants = pool.getFinalConstantPool();

        // 0:  iconst_0
        // 1:  istore_1
        // 2:  iload_1         [line 10]
        // 3:  iload_0
        // 4:  if_icmpge 30    (+26)
        // 7:  iload_0         [line 20]
        // 8:  ifeq 21         (+13)
        // 11: iload_1         [line 21]
        // 12: ifeq 24         (+12 -> continue to 24)
        // 15: iinc 1, 2       [line 22]
        // 18: goto 21         (+3)
        // 21: iinc 1, 3       [line 23]
        // 24: iinc 1, 1       [line 0 = UNKNOWN_LINE_NUMBER]
        // 27: goto 2          (-25 = 0xFF, 0xE7)
        // 30: return          [line 25]
        byte[] bytecode = {
                (byte) Const.ICONST_0,
                (byte) Const.ISTORE_1,
                (byte) Const.ILOAD_1,
                (byte) Const.ILOAD_0,
                (byte) Const.IF_ICMPGE, 0, 26,
                (byte) Const.ILOAD_0,
                (byte) Const.IFEQ, 0, 13,
                (byte) Const.ILOAD_1,
                (byte) Const.IFEQ, 0, 12,
                (byte) Const.IINC, 1, 2,
                (byte) Const.GOTO, 0, 3,
                (byte) Const.IINC, 1, 3,
                (byte) Const.IINC, 1, 1,
                (byte) Const.GOTO, (byte) 0xFF, (byte) 0xE7,
                (byte) Const.RETURN
        };

        LineNumber[] lineNumbers = {
                new LineNumber(0, 9),
                new LineNumber(2, 10),
                new LineNumber(7, 20),
                new LineNumber(11, 21),
                new LineNumber(15, 22),
                new LineNumber(21, 23),
                new LineNumber(24, 0),
                new LineNumber(30, 25)
        };
        LineNumberTable lnt = new LineNumberTable(lntAttr, 2 + 4 * lineNumbers.length, lineNumbers, constants);
        Code code = new Code(codeAttr, 12 + bytecode.length + 6 + lnt.getLength(), 2, 2, bytecode, null, new Attribute[] { lnt }, constants);
        Method method = new Method(Const.ACC_PUBLIC | Const.ACC_STATIC, name, descriptor, new Attribute[] { code }, constants);

        MinDepthCFGReducer reducer = new MinDepthCFGReducer(true);
        assertFalse(reducer.reduce(method));
    }
}
