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
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.LOOP_START;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITIONAL_BRANCH;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_IF;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_STATEMENTS;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/**
 * A condition 'S' leaves a block for the code 'T' which follows the shared code 'M', while the statements 'X' it skips reach 'M':
 * <pre>S: if (a) goto T; X: ...; M: ...; T: ...</pre>
 */
public class BreakBeforeMergeTest {

    private final ControlFlowGraph cfg = new ControlFlowGraph(new Method(Const.ACC_STATIC, 0, 0, null, null));
    private int offset;

    private BasicBlock block(int type) {
        BasicBlock block = cfg.newBasicBlock(type, offset, offset + 1);

        offset++;
        block.setNext(END);
        return block;
    }

    private static void next(BasicBlock from, BasicBlock to) {
        from.setNext(to);
        to.getPredecessors().add(from);
    }

    private static void branch(BasicBlock from, BasicBlock to) {
        from.setBranch(to);
        to.getPredecessors().add(from);
    }

    private BasicBlock condition(BasicBlock next, BasicBlock branch) {
        BasicBlock condition = block(TYPE_CONDITIONAL_BRANCH);

        next(condition, next);
        branch(condition, branch);
        return condition;
    }

    /** S leaves for T, X (the code it skips) reaches M, and M is also reached by statements, then T follows */
    private final BasicBlock skipping = block(TYPE_CONDITIONAL_BRANCH);
    private final BasicBlock skipped = block(TYPE_STATEMENTS);
    private final BasicBlock merge = block(TYPE_STATEMENTS);
    private final BasicBlock tail = block(TYPE_STATEMENTS);

    private void wire(boolean leavesByNext) {
        if (leavesByNext) {
            next(skipping, tail);
            branch(skipping, skipped);
        } else {
            next(skipping, skipped);
            branch(skipping, tail);
        }
        next(skipped, merge);
        next(merge, tail);
    }

    @Test
    public void testLeavingByTheNextEdge() {
        wire(true);
        assertTrue(ControlFlowGraphReducer.isConditionalBreakBeforeMerge(skipping, merge, tail));
    }

    @Test
    public void testLeavingByTheBranchEdge() {
        wire(false);
        assertTrue(ControlFlowGraphReducer.isConditionalBreakBeforeMerge(skipping, merge, tail));
    }

    @Test
    public void testNotAConditionalBranch() {
        wire(true);
        skipping.setType(TYPE_IF);
        assertFalse(ControlFlowGraphReducer.isConditionalBreakBeforeMerge(skipping, merge, tail));
    }

    @Test
    public void testBothEdgesLeave() {
        wire(true);
        skipping.setBranch(tail);
        assertFalse(ControlFlowGraphReducer.isConditionalBreakBeforeMerge(skipping, merge, tail));
    }

    @Test
    public void testNoEdgeLeaves() {
        wire(true);
        skipping.setNext(skipped);
        assertFalse(ControlFlowGraphReducer.isConditionalBreakBeforeMerge(skipping, merge, tail));
    }

    @Test
    public void testTailFollowedByALoop() {
        wire(true);
        tail.setNext(LOOP_START);
        assertFalse(ControlFlowGraphReducer.isConditionalBreakBeforeMerge(skipping, merge, tail));
    }

    @Test
    public void testSkippedCodeAlsoReachedByAnotherBlock() {
        wire(true);
        skipped.getPredecessors().add(tail);
        assertFalse(ControlFlowGraphReducer.isConditionalBreakBeforeMerge(skipping, merge, tail));
    }

    @Test
    public void testSkippedCodeNotReachingTheMerge() {
        wire(true);
        skipped.setNext(END);
        assertFalse(ControlFlowGraphReducer.isConditionalBreakBeforeMerge(skipping, merge, tail));
    }

    @Test
    public void testMergeReachedByNoStatementsAndNoSkip() {
        wire(true);
        skipped.setType(TYPE_IF);
        assertFalse(ControlFlowGraphReducer.isConditionalBreakBeforeMerge(skipping, merge, tail));
    }

    /** M is reached by conditions only: K goes straight to M, over the code which holds S */
    @Test
    public void testMergeReachedByAConditionWhichSkipsTheCode() {
        BasicBlock first = block(TYPE_CONDITIONAL_BRANCH);

        wire(true);
        skipped.setType(TYPE_CONDITIONAL_BRANCH);
        branch(skipped, merge);
        next(first, skipping);
        branch(first, merge);
        assertTrue(ControlFlowGraphReducer.isConditionalSkipOver(first, skipping, merge));
        assertTrue(ControlFlowGraphReducer.isConditionalBreakBeforeMerge(skipping, merge, tail));
    }

    @Test
    public void testConditionWithBothEdgesToTheMergeSkipsNothing() {
        BasicBlock both = condition(merge, merge);

        wire(true);
        assertFalse(ControlFlowGraphReducer.isConditionalSkipOver(both, skipping, merge));
    }

    @Test
    public void testConditionWhichDoesNotReachTheOtherOne() {
        BasicBlock elsewhere = condition(merge, tail);

        wire(true);
        assertFalse(ControlFlowGraphReducer.isConditionalSkipOver(elsewhere, skipping, merge));
    }

    @Test
    public void testBlockWhichIsNoCondition() {
        wire(true);
        assertFalse(ControlFlowGraphReducer.isConditionalSkipOver(skipped, skipping, merge));
    }

    /** J jumps over the merge M to T, which M also reaches */
    @Test
    public void testJumpOverAMerge() {
        wire(true);
        merge.getPredecessors().add(skipping);
        assertTrue(ControlFlowGraphReducer.jumpsOverAMerge(cfg, skipping, tail));
    }

    @Test
    public void testNoJumpWithoutAMergeBetween() {
        wire(true);
        merge.getPredecessors().add(skipping);
        merge.setNext(END);
        assertFalse(ControlFlowGraphReducer.jumpsOverAMerge(cfg, skipping, tail));
    }

    @Test
    public void testNoJumpToACodeWhichOnlyOneBlockReaches() {
        wire(true);
        merge.getPredecessors().add(skipping);
        tail.getPredecessors().clear();
        assertFalse(ControlFlowGraphReducer.jumpsOverAMerge(cfg, skipping, tail));
    }

    @Test
    public void testNoJumpToTheEnd() {
        wire(true);
        merge.getPredecessors().add(skipping);
        assertFalse(ControlFlowGraphReducer.jumpsOverAMerge(cfg, skipping, END));
    }

    @Test
    public void testNoJumpBackwards() {
        wire(true);
        merge.getPredecessors().add(skipping);
        assertFalse(ControlFlowGraphReducer.jumpsOverAMerge(cfg, tail, skipping));
    }

    @Test
    public void testNoJumpOverABlockWhichIsNoMerge() {
        wire(true);
        merge.getPredecessors().add(skipping);
        merge.setType(TYPE_IF);
        merge.getPredecessors().add(skipping);
        assertFalse(ControlFlowGraphReducer.jumpsOverAMerge(cfg, skipping, tail));
    }

    /** A condition whose branch edge goes over the merge leaves by a jump */
    @Test
    public void testStubbingTheBranchEdgeOverAMerge() {
        wire(false);
        merge.getPredecessors().add(skipping);
        ControlFlowGraphReducer.stubGotosOverMerges(cfg);
        assertTrue(skipping.getBranch().matchType(BasicBlock.TYPE_JUMP));
        assertFalse(skipping.getNext().matchType(BasicBlock.TYPE_JUMP));
    }
}
