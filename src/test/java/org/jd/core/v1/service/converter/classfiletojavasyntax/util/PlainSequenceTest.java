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

/** The sequences of blocks which a branch of a condition can have its own copy of */
public class PlainSequenceTest {

    private final ControlFlowGraph cfg = new ControlFlowGraph(null);

    @Test
    public void testPlainSequence() {
        BasicBlock statements = cfg.newBasicBlock(BasicBlock.TYPE_STATEMENTS, 0, 1);
        BasicBlock last = cfg.newBasicBlock(BasicBlock.TYPE_RETURN, 2, 3);
        statements.setNext(last);
        assertTrue(ControlFlowGraphReducer.isPlainSequence(statements, last));

        // the blocks nested in an 'if' would be shared by the copy
        BasicBlock condition = cfg.newBasicBlock(BasicBlock.TYPE_IF, 1, 2);
        statements.setNext(condition);
        condition.setNext(last);
        assertFalse(ControlFlowGraphReducer.isPlainSequence(statements, last));
    }
}
