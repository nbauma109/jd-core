/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.util.cfg;

import org.jd.core.v1.service.converter.classfiletojavasyntax.util.ControlFlowGraphReducer;

/**
 * Tried after {@link MinDepthCFGReducer} and {@link CmpDepthCFGReducer} have failed the method, and before the
 * last-resort {@link DuplicateMergeCFGReducer}: some code which follows an 'if ... else if ...' chain is reached from
 * several arms of the chain, while the other arms leave it by a 'break' which goes over that code. Such a continuation
 * is not an arm of any condition: once the arms which go over it are made explicit jumps (see
 * {@link ControlFlowGraphReducer#turnJumpsOverMergesIntoStubs}), the usual construction builds the chain with the
 * continuation as its successor, and the jumps are rendered as 'break' to a label.
 *
 * <p>The same goes for loops: the code which is also reached from outside a loop is not a member of it (see
 * {@link ControlFlowGraphReducer#pruneSharedLoopCode}).</p>
 *
 * <p>The variants with {@code breakBeforeMerges} are tried after these: they also make a jump of the conditions which leave the
 * block before the statements which reach the continuation, or which reach it by a condition which skips some code.</p>
 *
 * <p>The last variants, with {@code gotosOverMerges}, also make a jump of the blocks which jump forward over a merge to code which other
 * blocks reach: the jump is a 'break' out of the block which ends there.</p>
 *
 * <p>This is not done for every method, as a continuation reached by several conditions is usually just the arm of a
 * boolean expression ({@code a && b && c}) which the usual construction aggregates.</p>
 */
public class SkippedMergeCFGReducer extends MinDepthCFGReducer {

    /** true to make jumps of more conditions: only tried once the other reducers have failed the method */
    private final boolean breakBeforeMerges;

    public SkippedMergeCFGReducer(boolean preReduce) {
        this(preReduce, false);
    }

    /** false to leave the conditions which go over a merge alone: only the jumps over the continuation are made, for the methods which are not reduced otherwise */
    private final boolean conditionalSkips;

    public SkippedMergeCFGReducer(boolean preReduce, boolean breakBeforeMerges) {
        this(preReduce, breakBeforeMerges, true);
    }

    /** true to make jumps of the blocks which jump forward over a merge: only tried once the other reducers have failed the method */
    private final boolean gotosOverMerges;

    public SkippedMergeCFGReducer(boolean preReduce, boolean breakBeforeMerges, boolean conditionalSkips) {
        this(preReduce, breakBeforeMerges, conditionalSkips, false);
    }

    public SkippedMergeCFGReducer(boolean preReduce, boolean breakBeforeMerges, boolean conditionalSkips, boolean gotosOverMerges) {
        super(preReduce);
        this.breakBeforeMerges = breakBeforeMerges;
        this.conditionalSkips = conditionalSkips;
        this.gotosOverMerges = gotosOverMerges;
    }

    @Override
    protected boolean pruneSharedLoopCode() {
        return true;
    }

    @Override
    protected void afterPreReduce() {
        turnJumpsOverMergesIntoStubs(getControlFlowGraph(), breakBeforeMerges, gotosOverMerges);
        if (conditionalSkips) {
            turnConditionalSkipsIntoStubs(getControlFlowGraph());
        }
    }

    @Override
    public String getLabel() {
        return "Show Control Flow Graph with explicit jumps over shared continuations";
    }
}
