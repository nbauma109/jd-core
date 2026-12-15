/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.Method;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.ControlFlowGraph;
import org.junit.Test;

import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION_AND;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_IF;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_IF_ELSE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_RETURN;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_STATEMENTS;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The code which several jumps share is copied for each of them only when every block of it can be copied. */
public class CopiableSequenceTest {

    private final ControlFlowGraph cfg = new ControlFlowGraph(new Method(Const.ACC_STATIC, 0, 0, null, null));
    private int offset;

    private BasicBlock block(int type) {
        BasicBlock block = cfg.newBasicBlock(type, offset, offset + 1);

        offset++;
        block.setNext(END);
        return block;
    }

    private BasicBlock chain(BasicBlock... blocks) {
        for (int i = 0; i + 1 < blocks.length; i++) {
            blocks[i].setNext(blocks[i + 1]);
        }
        return blocks[0];
    }

    private BasicBlock branch(int type, BasicBlock condition, BasicBlock sub1, BasicBlock sub2) {
        BasicBlock block = block(type);

        block.setCondition(condition);
        block.setSub1(sub1);
        block.setSub2(sub2);
        return block;
    }

    @Test
    public void testStatementsAndReturn() {
        BasicBlock first = block(TYPE_STATEMENTS);
        BasicBlock last = block(TYPE_RETURN);

        chain(first, last);
        assertTrue(ControlFlowGraphReducer.isCopiableSequence(first, last));
    }

    @Test
    public void testBlockOfAnotherTypeIsNotCopiable() {
        BasicBlock first = block(TYPE_LOOP);
        BasicBlock last = block(TYPE_RETURN);

        chain(first, last);
        assertFalse(ControlFlowGraphReducer.isCopiableSequence(first, last));
        assertFalse(ControlFlowGraphReducer.isCopiableSequence(last, first));
    }

    @Test
    public void testSequenceEndingWithTheEndBlock() {
        BasicBlock first = block(TYPE_STATEMENTS);

        assertTrue(ControlFlowGraphReducer.isCopiableSequence(first, END));
    }

    @Test
    public void testIfWithCopiableBodiesAndCondition() {
        BasicBlock condition = branch(TYPE_CONDITION_AND, null, block(TYPE_CONDITION), block(TYPE_CONDITION));
        BasicBlock ifElse = branch(TYPE_IF_ELSE, condition, chain(block(TYPE_STATEMENTS), block(TYPE_STATEMENTS)), block(TYPE_RETURN));
        BasicBlock onlyIf = branch(TYPE_IF, block(TYPE_CONDITION), block(TYPE_RETURN), null);

        assertTrue(ControlFlowGraphReducer.isCopiableSequence(ifElse, ifElse));
        assertTrue(ControlFlowGraphReducer.isCopiableSequence(onlyIf, onlyIf));
    }

    @Test
    public void testIfWithoutCondition() {
        BasicBlock withoutCondition = branch(TYPE_IF, null, block(TYPE_RETURN), null);
        BasicBlock withEnd = branch(TYPE_IF, END, block(TYPE_RETURN), null);

        assertTrue(ControlFlowGraphReducer.isCopiableSequence(withoutCondition, withoutCondition));
        assertTrue(ControlFlowGraphReducer.isCopiableSequence(withEnd, withEnd));
    }

    @Test
    public void testIfWithABodyOfAnotherType() {
        BasicBlock inFirstBody = branch(TYPE_IF, block(TYPE_CONDITION), chain(block(TYPE_STATEMENTS), block(TYPE_LOOP)), null);
        BasicBlock inSecondBody = branch(TYPE_IF_ELSE, block(TYPE_CONDITION), block(TYPE_RETURN), block(TYPE_LOOP));

        assertFalse(ControlFlowGraphReducer.isCopiableSequence(inFirstBody, inFirstBody));
        assertFalse(ControlFlowGraphReducer.isCopiableSequence(inSecondBody, inSecondBody));
    }

    @Test
    public void testIfWithAConditionOfAnotherType() {
        BasicBlock notACondition = branch(TYPE_IF, block(TYPE_STATEMENTS), block(TYPE_RETURN), null);
        BasicBlock nested = branch(TYPE_IF, branch(TYPE_CONDITION_AND, null, block(TYPE_CONDITION), block(TYPE_STATEMENTS)), block(TYPE_RETURN), null);

        assertFalse(ControlFlowGraphReducer.isCopiableSequence(notACondition, notACondition));
        assertFalse(ControlFlowGraphReducer.isCopiableSequence(nested, nested));
    }
}
