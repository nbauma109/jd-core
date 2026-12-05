/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.ControlFlowGraph;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** The jumps which take a value to the code which consumes the one of a switch expression */
public class ValueJumpTest {

    private final ControlFlowGraph cfg = new ControlFlowGraph(null);

    @Test
    public void testValueLeftForTheJump() {
        BasicBlock statements = cfg.newBasicBlock(BasicBlock.TYPE_STATEMENTS, 0, 1);
        BasicBlock jump = cfg.newBasicBlock(BasicBlock.TYPE_GOTO_IN_TERNARY_OPERATOR, 1, 2);
        statements.setNext(jump);
        assertTrue(StatementMaker.isLeftForTheJump(1, statements));
        assertFalse(StatementMaker.isLeftForTheJump(0, statements));

        // a value which a sequence leaves without such a jump is not the result of a rule
        statements.setNext(cfg.newBasicBlock(BasicBlock.TYPE_RETURN, 2, 3));
        assertFalse(StatementMaker.isLeftForTheJump(1, statements));
    }

    @Test
    public void testValueJumpBeforeAnExit() {
        BasicBlock condition = cfg.newBasicBlock(BasicBlock.TYPE_CONDITIONAL_BRANCH, 0, 1);
        BasicBlock jump = cfg.newBasicBlock(BasicBlock.TYPE_GOTO_IN_TERNARY_OPERATOR, 1, 2);
        jump.getPredecessors().add(condition);
        assertTrue(ControlFlowGraphReducer.isValueJumpBeforeAnExit(jump, BasicBlock.LOOP_CONTINUE));
        assertFalse(ControlFlowGraphReducer.isValueJumpBeforeAnExit(jump, BasicBlock.END));
        assertFalse(ControlFlowGraphReducer.isValueJumpBeforeAnExit(condition, BasicBlock.LOOP_CONTINUE));

        // a jump which several blocks share is not the branch of this condition alone
        jump.getPredecessors().add(cfg.newBasicBlock(BasicBlock.TYPE_STATEMENTS, 2, 3));
        assertFalse(ControlFlowGraphReducer.isValueJumpBeforeAnExit(jump, BasicBlock.LOOP_CONTINUE));
    }
}
