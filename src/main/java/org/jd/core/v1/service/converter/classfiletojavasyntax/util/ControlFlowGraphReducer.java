/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.Method;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.ExceptionHandler;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.SwitchCase;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.ControlFlowGraph;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.Loop;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.cfg.CmpDepthCFGReducer;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.cfg.DuplicateMergeCFGReducer;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.cfg.MinDepthCFGReducer;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.cfg.SkippedMergeCFGReducer;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.UnaryOperator;

import static org.apache.bcel.Const.ALOAD;
import static org.apache.bcel.Const.ALOAD_0;
import static org.apache.bcel.Const.ALOAD_3;
import static org.apache.bcel.Const.ASTORE;
import static org.apache.bcel.Const.ASTORE_0;
import static org.apache.bcel.Const.ASTORE_3;
import static org.apache.bcel.Const.GOTO;
import static org.apache.bcel.Const.GOTO_W;
import static org.apache.bcel.Const.ICONST_0;
import static org.apache.bcel.Const.JSR;
import static org.apache.bcel.Const.JSR_W;
import static org.apache.bcel.Const.MONITOREXIT;
import static org.apache.bcel.Const.WIDE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.GROUP_CONDITION;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.GROUP_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.GROUP_SINGLE_SUCCESSOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.GROUP_SYNTHETIC;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.LOOP_CONTINUE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.LOOP_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.LOOP_START;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.SWITCH_BREAK;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITIONAL_BRANCH;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION_AND;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION_OR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION_TERNARY_OPERATOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_DELETED;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_GOTO;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_GOTO_IN_TERNARY_OPERATOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_IF;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_IF_ELSE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_JSR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP_CONTINUE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP_START;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_RETURN;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_RETURN_VALUE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_START;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_STATEMENTS;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_SWITCH;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_SWITCH_BREAK;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_SWITCH_DECLARATION;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_TERNARY_OPERATOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_THROW;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_TRY;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_TRY_DECLARATION;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_TRY_ECLIPSE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_TRY_JSR;

public abstract class ControlFlowGraphReducer {
    private ControlFlowGraph controlFlowGraph;

    public boolean reduce(Method method) {
        rebuildControlFlowGraph(method);
        afterPreReduce();
        BasicBlock start = controlFlowGraph.getStart();
        BitSet jsrTargets = new BitSet();
        BitSet visited = new BitSet(controlFlowGraph.getBasicBlocks().size());
        return reduce(visited, start, jsrTargets);
    }

    /**
     * Builds a brand-new {@link ControlFlowGraph} for this method from scratch, discarding any previous one.
     * Exposed (not just called from {@link #reduce(Method)}) so {@code DuplicateMergeCFGReducer} can rebuild
     * from a clean slate and retry when it finds, only after a full construction attempt, that some node is
     * still reachable from more than one place - which a single upfront pass cannot always predict, since
     * construction can itself create a new shared reference to code that had exactly one predecessor going in.
     */
    protected void rebuildControlFlowGraph(Method method) {
        reduceGotoLoop(method, false);
        if (controlFlowGraph.contains(BasicBlock.TYPE_JUMP)) {
            reduceGotoLoop(method, true);
        }
        if (doPreReduce()) {
            ControlFlowGraphPreReducer.reduce(controlFlowGraph);
        }
    }

    /**
     * A statement continuation M reached by several branches of an 'if ... else if ...' chain, whose other arms leave
     * the chain by a 'break' to the code T which follows M (the jump goes over M):
     *
     * <pre>if (a) { if (b) { x = 1; break; } } else if (c) { if (d) { x = 2; break; } } M: x = 3; T:</pre>
     *
     * M is then not an arm of any of the conditions: it is the continuation of the whole chain, which all its
     * predecessors reach by falling out of their 'if', while the arms which skip it are the exits. Turning those
     * exits into jump stubs (rendered as 'break label' to T) lets the usual construction build the chain with M as
     * its continuation, rather than nesting M in one arm and having to jump to it from the others.
     *
     * @return the offsets of such merges, which must not be split any further
     */
    protected static Set<Integer> turnJumpsOverMergesIntoStubs(ControlFlowGraph cfg) {
        return turnJumpsOverMergesIntoStubs(cfg, false, false);
    }

    /**
     * @param breakBeforeMerges true to also make a jump of the conditions which leave the block before statements which reach the merge, or which reach it
     *                          by a condition which skips some code: that is for the methods which are not reduced otherwise, since it changes the
     *                          construction of the ones which are
     * @param gotosOverMerges true to also make a jump of the blocks which jump forward over a merge to code which other blocks reach, for the methods
     *                        which are not reduced otherwise
     */
    protected static Set<Integer> turnJumpsOverMergesIntoStubs(ControlFlowGraph cfg, boolean breakBeforeMerges, boolean gotosOverMerges) {
        Set<Integer> structuredMerges = new HashSet<>();

        for (BasicBlock merge : new ArrayList<>(cfg.getBasicBlocks())) {
            BasicBlock tail = continuationOfSharedMerge(merge);

            if (tail != null && stubJumpsOver(cfg, merge, tail, breakBeforeMerges)) {
                structuredMerges.add(merge.getFromOffset());
            }
        }
        if (gotosOverMerges) {
            stubGotosOverMerges(cfg);
        }
        return structuredMerges;
    }

    /**
     * <pre>{ if (a) { x(); break; } if (b) { y(); } m(); } t();</pre>
     *
     * A statement block ends with a jump forward over a merge to code which other blocks reach (the end of the block which holds the merge): the jump is
     * a 'break' out of that block, not an arm of the conditions which the merge follows.
     */
    private static void stubGotosOverMerges(ControlFlowGraph cfg) {
        for (BasicBlock jumping : new ArrayList<>(cfg.getBasicBlocks())) {
            if (jumping.matchType(TYPE_STATEMENTS)) {
                if (jumpsOverAMerge(cfg, jumping, jumping.getNext())) {
                    jumping.setNext(cfg.newJumpBasicBlock(jumping, jumping.getNext()));
                }
            } else if (jumping.matchType(TYPE_CONDITIONAL_BRANCH)) {
                if (jumpsOverAMerge(cfg, jumping, jumping.getBranch())) {
                    jumping.setBranch(cfg.newJumpBasicBlock(jumping, jumping.getBranch()));
                }
                if (jumpsOverAMerge(cfg, jumping, jumping.getNext())) {
                    jumping.setNext(cfg.newJumpBasicBlock(jumping, jumping.getNext()));
                }
            }
        }
    }

    static boolean jumpsOverAMerge(ControlFlowGraph cfg, BasicBlock jumping, BasicBlock target) {
        return target.getIndex() >= 0 && !target.matchType(GROUP_END) && target.getPredecessors().size() > 1 && jumping.getToOffset() < target.getFromOffset()
            && skipsAMerge(cfg, jumping, target);
    }

    /** @return true if a statement merge which leads to the target lies between the jumping block and the target */
    private static boolean skipsAMerge(ControlFlowGraph cfg, BasicBlock jumping, BasicBlock target) {
        return cfg.getBasicBlocks().stream().anyMatch(merge -> merge.matchType(TYPE_STATEMENTS) && merge.getPredecessors().size() > 1
                && merge.getFromOffset() > jumping.getToOffset() && merge.getFromOffset() < target.getFromOffset() && reaches(merge, target, new HashSet<>()));
    }

    /**
     * A condition which goes over some code to a statement merge, which the end of that code also reaches:
     *
     * <pre>locked: { if (!fair) { if (lock.tryLock()) break locked; } start = now(); lock.lock(); } x = 1;</pre>
     *
     * The merge is not an arm of any condition (the code which is skipped does not end with a jump), so the construction
     * cannot nest it. The skipping edge becomes a jump stub, rendered as 'break label' out of a block around the skipped code.
     */
    protected static void turnConditionalSkipsIntoStubs(ControlFlowGraph cfg) {
        for (BasicBlock merge : new ArrayList<>(cfg.getBasicBlocks())) {
            if (!merge.matchType(TYPE_STATEMENTS) || merge.getPredecessors().size() < 2) {
                continue;
            }
            for (BasicBlock skipping : new ArrayList<>(merge.getPredecessors())) {
                if (isConditionalSkip(skipping, merge)) {
                    BasicBlock stub = cfg.newJumpBasicBlock(skipping, merge);

                    if (skipping.getNext() == merge) {
                        skipping.setNext(stub);
                    } else {
                        skipping.setBranch(stub);
                    }
                }
            }
        }
    }

    private static boolean isConditionalSkip(BasicBlock skipping, BasicBlock merge) {
        return skipping.matchType(TYPE_CONDITIONAL_BRANCH) && (skipping.getNext() == merge) != (skipping.getBranch() == merge)
                && skipsToMerge(skipping, skipping.getNext() == merge ? skipping.getBranch() : skipping.getNext(), merge);
    }

    /**
     * @return true if the code which follows the condition is itself a merge (the end of the block which holds the condition) which
     *         leads to the merge: the condition does not end its own block, it leaves the enclosing one
     */
    private static boolean skipsToMerge(BasicBlock condition, BasicBlock follower, BasicBlock merge) {
        return follower.getPredecessors().size() >= 2 && follower.getFromOffset() > condition.getFromOffset()
                && follower.getFromOffset() < merge.getFromOffset() && reaches(follower, merge, new HashSet<>());
    }

    private static boolean reaches(BasicBlock from, BasicBlock target, Set<BasicBlock> visited) {
        if (from == target) {
            return true;
        }
        if (from == null || from.getIndex() < 0 || !visited.add(from)) {
            return false;
        }
        return reaches(from.getNext(), target, visited) || reaches(from.getBranch(), target, visited);
    }

    /** @return the block which follows a statement merge reached by several blocks, or null */
    private static BasicBlock continuationOfSharedMerge(BasicBlock merge) {
        if (!merge.matchType(TYPE_STATEMENTS) || merge.getPredecessors().size() < 2) {
            return null;
        }

        BasicBlock tail = merge.getNext();

        return tail.getIndex() < 0 || tail.matchType(GROUP_END) || !tail.getPredecessors().contains(merge) ? null : tail;
    }

    /**
     * <pre>{ if (a) break; x(); } m(); T:</pre>
     *
     * @return true if the condition leaves for the continuation of the merge, while the statements it skips only reach the merge: the merge
     *         is also reached by those statements, so it follows them rather than being an arm of the condition
     */
    static boolean isConditionalBreakBeforeMerge(BasicBlock skipping, BasicBlock merge, BasicBlock tail) {
        // (the jump to the update of a loop is a 'continue': the construction of the loop is in charge of it)
        if (!skipping.matchType(TYPE_CONDITIONAL_BRANCH) || (skipping.getNext() == tail) == (skipping.getBranch() == tail)
         || tail.getNext().matchType(TYPE_LOOP_START|TYPE_LOOP_CONTINUE|TYPE_LOOP_END)) {
            return false;
        }

        BasicBlock skipped = skipping.getNext() == tail ? skipping.getBranch() : skipping.getNext();

        return skipped.getPredecessors().size() == 1 && reaches(skipped, merge, new HashSet<>())
            && merge.getPredecessors().stream().anyMatch(predecessor -> predecessor.matchType(TYPE_STATEMENTS) || isConditionalSkipOver(predecessor, skipping, merge));
    }

    /** @return true if the condition goes straight to the merge, over the code which holds the other condition: that code ends with it, so it leaves the same block */
    static boolean isConditionalSkipOver(BasicBlock condition, BasicBlock other, BasicBlock merge) {
        return condition.matchType(TYPE_CONDITIONAL_BRANCH) && (condition.getNext() == merge) != (condition.getBranch() == merge)
            && reaches(condition.getNext() == merge ? condition.getBranch() : condition.getNext(), other, new HashSet<>());
    }

    /** @return true if a block which goes over the merge to its continuation was made a jump stub */
    private static boolean stubJumpsOver(ControlFlowGraph cfg, BasicBlock merge, BasicBlock tail, boolean breakBeforeMerges) {
        boolean stubbed = false;

        for (BasicBlock skipping : new ArrayList<>(tail.getPredecessors())) {
            // a condition with one edge to the merge and the other over it: the latter leaves a labeled block by a 'break'
            if (skipping.matchType(TYPE_CONDITIONAL_BRANCH) && merge.getPredecessors().contains(skipping)
                    && merge.getPredecessors().stream().anyMatch(predecessor -> predecessor.matchType(TYPE_STATEMENTS) || breakBeforeMerges && isConditionalSkipOver(predecessor, skipping, merge))) {
                skipping.replace(tail, cfg.newJumpBasicBlock(skipping, tail));
                stubbed = true;
            }
            if (breakBeforeMerges && isConditionalBreakBeforeMerge(skipping, merge, tail)) {
                skipping.replace(tail, cfg.newJumpBasicBlock(skipping, tail));
                stubbed = true;
            }
            if (skipping != merge && skipping.matchType(TYPE_STATEMENTS) && skipping.getNext() == tail
                    && skipping.getFromOffset() < merge.getFromOffset() && !merge.getPredecessors().contains(skipping)) {
                skipping.setNext(cfg.newJumpBasicBlock(skipping, tail));
                stubbed = true;
            }
        }
        return stubbed;
    }

    /**
     * @return true if the code which is also reached from outside a loop must not be part of it: only for the methods which cannot be reduced
     * otherwise
     */
    protected boolean pruneSharedLoopCode() {
        return false;
    }

    protected void afterPreReduce() {
        // No-op by default. Overridden by DuplicateMergeCFGReducer to pre-split merge points
        // shared by more than one predecessor, before any construction heuristic runs.
    }


    private boolean instanceOfPatterns;

    /** @param instanceOfPatterns whether the byte code of the method is the one of Java 16+, which binds the variable of 'x instanceof T v' */
    public void setInstanceOfPatterns(boolean instanceOfPatterns) {
        this.instanceOfPatterns = instanceOfPatterns;
    }

    private void reduceGotoLoop(Method method, boolean splitReturns) {
        controlFlowGraph = new ControlFlowGraphMaker(instanceOfPatterns).make(method);
        ControlFlowGraphGotoReducer.reduce(controlFlowGraph, splitReturns);
        ControlFlowGraphLoopReducer.reduce(controlFlowGraph, pruneSharedLoopCode());
    }


    public boolean reduce(BitSet visited, BasicBlock basicBlock, BitSet jsrTargets) {
        if (!basicBlock.matchType(GROUP_END) && !visited.get(basicBlock.getIndex())) {
            visited.set(basicBlock.getIndex());

            return switch (basicBlock.getType()) {
                case TYPE_START,
                     TYPE_STATEMENTS,
                     TYPE_IF,
                     TYPE_IF_ELSE,
                     TYPE_SWITCH,
                     TYPE_TRY,
                     TYPE_TRY_JSR,
                     TYPE_TRY_ECLIPSE,
                     TYPE_GOTO_IN_TERNARY_OPERATOR   -> reduce(visited, basicBlock.getNext(), jsrTargets);
                case TYPE_CONDITIONAL_BRANCH,
                     TYPE_CONDITION,
                     TYPE_CONDITION_OR,
                     TYPE_CONDITION_AND,
                     TYPE_CONDITION_TERNARY_OPERATOR -> reduceConditionalBranch(visited, basicBlock, jsrTargets);
                case TYPE_SWITCH_DECLARATION         -> reduceSwitchDeclaration(visited, basicBlock, jsrTargets);
                case TYPE_TRY_DECLARATION            -> reduceTryDeclaration(visited, basicBlock, jsrTargets);
                case TYPE_JSR                        -> reduceJsr(visited, basicBlock, jsrTargets);
                case TYPE_LOOP                       -> reduceLoop(visited, basicBlock, jsrTargets);
                default                              -> true;
            };
        }

        return true;
    }

    private boolean reduceConditionalBranch(BitSet visited, BasicBlock basicBlock, BitSet jsrTargets) {
        while (aggregateConditionalBranches(basicBlock)) {
            // continue until aggregation is complete
        }

        assert basicBlock.matchType(GROUP_CONDITION);

        boolean reduced = true;
        reduced &= reduce(visited, basicBlock.getNext(), jsrTargets);
        reduced &= reduce(visited, basicBlock.getBranch(), jsrTargets);
        try {
            return reduced && reduceConditionalBranch(basicBlock);
        } finally {
            mergeTernaryOperators(basicBlock, BasicBlock::getCondition, BasicBlock::setCondition);
        }
    }

    private static void mergeTernaryOperators(BasicBlock basicBlock, UnaryOperator<BasicBlock> getter, BiConsumer<BasicBlock, BasicBlock> setter) {
        if (basicBlock == null) {
            return;
        }
        BasicBlock linkedBlock = getter.apply(basicBlock);
        if (linkedBlock != null && linkedBlock.getSub1() != null && linkedBlock.getSub2() != null
         && linkedBlock.getType() == TYPE_CONDITION_TERNARY_OPERATOR
         && linkedBlock.getSub1().getType() == TYPE_CONDITION_TERNARY_OPERATOR
         && linkedBlock.getSub2().getIndex() == linkedBlock.getSub1().getSub2().getIndex()) {
            BasicBlock subCondition1 = linkedBlock.getCondition();
            BasicBlock subCondition2 = linkedBlock.getSub1().getCondition();
            ControlFlowGraph cfg = basicBlock.getControlFlowGraph();
            BasicBlock mergedCondition = cfg.newBasicBlock(TYPE_CONDITION_AND, subCondition1.getFromOffset(), subCondition2.getToOffset());
            mergedCondition.setSub1(subCondition1);
            mergedCondition.setSub2(subCondition2);
            BasicBlock mergedTernaryOp = cfg.newBasicBlock(TYPE_CONDITION_TERNARY_OPERATOR, linkedBlock.getFromOffset(), linkedBlock.getToOffset());
            setter.accept(basicBlock, mergedTernaryOp);
            mergedTernaryOp.setSub1(linkedBlock.getSub1().getSub1());
            mergedTernaryOp.setSub2(linkedBlock.getSub1().getSub2());
            mergedTernaryOp.setCondition(mergedCondition);
        }
        mergeTernaryOperators(linkedBlock, BasicBlock::getSub1, BasicBlock::setSub1);
        mergeTernaryOperators(linkedBlock, BasicBlock::getSub2, BasicBlock::setSub2);
    }

    protected boolean reduceConditionalBranch(BasicBlock basicBlock) {
        BasicBlock next = basicBlock.getNext();
        BasicBlock branch = basicBlock.getBranch();
        WatchDog watchdog = new WatchDog();

        if (next == branch) {
            // Empty 'if'
            createIf(basicBlock, END, END, branch);
            return true;
        }

        if (next.matchType(GROUP_END) && next.getPredecessors().size() <= 1 || isValueJumpBeforeAnExit(next, branch)) {
            // Create 'if'
            createIf(basicBlock, next, next, branch);
            return true;
        }

        if (next.matchType(GROUP_SINGLE_SUCCESSOR|TYPE_RETURN|TYPE_RETURN_VALUE|TYPE_THROW) && next.getPredecessors().size() == 1) {
            BasicBlock nextLast = next;
            BasicBlock nextNext = next.getNext();
            ControlFlowGraph cfg = next.getControlFlowGraph();
            int lineNumber = cfg.getLineNumber(basicBlock.getFromOffset());
            int maxOffset = branch.getFromOffset();

            if (maxOffset == 0 || next.getFromOffset() > branch.getFromOffset()) {
                maxOffset = Integer.MAX_VALUE;
            }

            while (nextLast != nextNext
                    && nextNext.matchType(GROUP_SINGLE_SUCCESSOR)
                    && nextNext.getPredecessors().size() == 1
                    && cfg.getLineNumber(nextNext.getFromOffset()) >= lineNumber
                    && nextNext.getFromOffset() < maxOffset) {
                watchdog.check(nextNext, nextNext.getNext());
                nextLast = nextNext;
                nextNext = nextNext.getNext();
            }

            if (nextNext == branch) {
                createIf(basicBlock, next, nextLast, branch);
                return true;
            }

            if (nextNext.matchType(GROUP_END) && nextNext.getFromOffset() < maxOffset) {
                BasicBlock branchNext = branch.getNext();
                if (nextNext.matchType(TYPE_SWITCH_BREAK) && branchNext.matchType(TYPE_SWITCH_BREAK) && next.matchType(TYPE_STATEMENTS) && branch.matchType(TYPE_STATEMENTS|TYPE_IF_ELSE)
                        // A block which another condition reaches too is not the 'else' of this one only: it follows the 'if'
                        && branch.getPredecessors().size() == 1) {
                    createIfElse(TYPE_IF_ELSE, basicBlock, next, nextLast, branch, branch, nextNext);
                } else {
                    createIf(basicBlock, next, nextNext, branch);
                }
                return true;
            }

            if (branch.matchType(GROUP_END)) {
                if (nextNext.getFromOffset() < maxOffset && nextNext.getPredecessors().size() == 1 && branch != LOOP_END) {
                    createIf(basicBlock, next, nextNext, branch);
                } else {
                    createIfElse(TYPE_IF_ELSE, basicBlock, next, nextLast, branch, branch, nextNext);
                }
                return true;
            }

            if (branch.matchType(GROUP_SINGLE_SUCCESSOR) && branch.getPredecessors().size() == 1) {
                BasicBlock branchLast = branch;
                BasicBlock branchNext = branch.getNext();

                watchdog.clear();

                while (branchLast != branchNext
                        && branchNext.matchType(GROUP_SINGLE_SUCCESSOR)
                        && branchNext.getPredecessors().size() == 1
                        && cfg.getLineNumber(branchNext.getFromOffset()) >= lineNumber) {
                    watchdog.check(branchNext, branchNext.getNext());
                    branchLast = branchNext;
                    branchNext = branchNext.getNext();
                }

                if (nextNext == branchNext) {
                    if (nextLast.matchType(TYPE_GOTO_IN_TERNARY_OPERATOR|TYPE_TERNARY_OPERATOR)) {
                        createIfElse(TYPE_TERNARY_OPERATOR, basicBlock, next, nextLast, branch, branchLast, nextNext);
                    } else {
                        createIfElse(TYPE_IF_ELSE, basicBlock, next, nextLast, branch, branchLast, nextNext);
                    }
                    return true;
                }
                if (needToCreateIf(branch, nextNext, maxOffset)) {
                    createIf(basicBlock, next, nextNext, branch);
                    return true;
                }
                if (needToCreateIfElse(branch, nextNext, branchNext)) {
                    createIfElse(TYPE_IF_ELSE, basicBlock, next, nextLast, branch, branchNext, nextNext);
                    return true;
                }
            }
        }

        if (branch.matchType(GROUP_SINGLE_SUCCESSOR|TYPE_RETURN|TYPE_RETURN_VALUE|TYPE_THROW) && branch.getPredecessors().size() == 1) {
            BasicBlock branchLast = branch;
            BasicBlock branchNext = branch.getNext();

            watchdog.clear();

            while (branchLast != branchNext && branchNext.matchType(GROUP_SINGLE_SUCCESSOR) && branchNext.getPredecessors().size() == 1) {
                watchdog.check(branchNext, branchNext.getNext());
                branchLast = branchNext;
                branchNext = branchNext.getNext();
            }

            if (branchNext == next) {
                basicBlock.inverseCondition();
                createIf(basicBlock, branch, branchLast, next);
                return true;
            }

            if (branchNext.matchType(GROUP_END) && branchNext.getPredecessors().size() <= 1) {
                // Create 'if'
                basicBlock.inverseCondition();
                createIf(basicBlock, branch, branchNext, next);
                return true;
            }
        }

        if (next.matchType(TYPE_RETURN|TYPE_RETURN_VALUE|TYPE_THROW)) {
            // Un-optimize byte code
            next = clone(basicBlock, next);
            // Create 'if'
            createIf(basicBlock, next, next, branch);
            return true;
        }

        if (next.matchType(GROUP_SINGLE_SUCCESSOR)) {
            BasicBlock nextLast = next;
            BasicBlock nextNext = next.getNext();

            watchdog.clear();

            while (nextLast != nextNext && nextNext.matchType(GROUP_SINGLE_SUCCESSOR) && nextNext.getPredecessors().size() == 1) {
                watchdog.check(nextNext, nextNext.getNext());
                nextLast = nextNext;
                nextNext = nextNext.getNext();
            }

            if (nextNext.matchType(TYPE_RETURN|TYPE_RETURN_VALUE|TYPE_THROW)) {
                if (next.getPredecessors().size() > 1) {
                    if (!isCopiableSequence(next, nextNext)) {
                        // The blocks of this code would be the body of several 'if': only one of them can print it
                        return reduceUnreducibleMerge(basicBlock, next, branch);
                    }
                    // Other blocks reach this code, which is written once only: the branch of this 'if' gets its own copy
                    next = copySequence(basicBlock, next, nextNext);
                    nextNext = next;
                    while (!nextNext.matchType(TYPE_RETURN|TYPE_RETURN_VALUE|TYPE_THROW)) {
                        nextNext = nextNext.getNext();
                    }
                }
                createIf(basicBlock, next, nextNext, branch);
                return true;
            }
        }

        return reduceUnreducibleMerge(basicBlock, next, branch);
    }

    /**
     * 'if (c) yield a;' in a loop, before a 'continue' or a 'break' of it: the code which consumes the value of the switch is not a part of the 'if', even when
     * this jump is the only one which reaches it yet.
     */
    static boolean isValueJumpBeforeAnExit(BasicBlock next, BasicBlock branch) {
        return next.getType() == TYPE_GOTO_IN_TERNARY_OPERATOR && next.getPredecessors().size() == 1
                && branch.matchType(TYPE_LOOP_START|TYPE_LOOP_CONTINUE|TYPE_LOOP_END);
    }

    /**
     * Last-resort hook: called only once every heuristic above has failed to construct an if/if-else for
     * this basicBlock. The default implementation preserves the exact prior behavior (report unreducible);
     * a dedicated reducer subclass, tried only after every other reducer has already failed the whole
     * method, overrides this to attempt a repair here without risking any method that already reduces fine.
     */
    protected boolean reduceUnreducibleMerge(BasicBlock basicBlock, BasicBlock next, BasicBlock branch) {
        return false;
    }

    /**
     * Gives 'predecessor' its own copy of 'target' instead of sharing it, detaching only that one edge.
     * 'target' keeps its remaining predecessors unchanged, so this never affects any other path through it.
     * Any condition/sub1/sub2 children the clone has are also given fresh copies, matching the existing
     * {@code newBasicBlock(original)} pattern used for condition nodes elsewhere in this file.
     *
     * <p>'next' and 'branch' are never shared either: each non-terminal continuation is routed through a
     * one-off jump stub, which {@code StatementMaker} resolves against a label around the real, once-only
     * rendering of that continuation.</p>
     */
    protected static BasicBlock duplicateForSinglePredecessor(BasicBlock predecessor, BasicBlock target) {
        BasicBlock clone = target.getControlFlowGraph().newBasicBlock(target);

        target.getPredecessors().remove(predecessor);
        clone.getPredecessors().add(predecessor);

        return clone;
    }

    private static void createIf(BasicBlock basicBlock, BasicBlock sub, BasicBlock last, BasicBlock next) {
        BasicBlock condition = basicBlock.getControlFlowGraph().newBasicBlock(basicBlock);

        condition.endCondition();

        int toOffset = last.getToOffset();

        if (toOffset == 0) {
            toOffset = basicBlock.getToOffset();
        }

        // Split sequence
        if ((last.getNext() != LOOP_END && last.getNext() != SWITCH_BREAK) || next == SWITCH_BREAK) {
            last.setNext(END);
        }
        next.getPredecessors().remove(last);
        // Create 'if'
        basicBlock.setType(TYPE_IF);
        basicBlock.setToOffset(toOffset);
        basicBlock.setCondition(condition);
        basicBlock.setSub1(sub);
        basicBlock.setSub2(null);
        basicBlock.setNext(next);
    }

    private static void createIfElse(int type, BasicBlock basicBlock, BasicBlock sub1, BasicBlock last1, BasicBlock sub2, BasicBlock last2, BasicBlock next) {
        BasicBlock condition = basicBlock.getControlFlowGraph().newBasicBlock(basicBlock);

        condition.endCondition();

        int toOffset = last2.getToOffset();

        if (toOffset == 0) {
            toOffset = last1.getToOffset();

            if (toOffset == 0) {
                toOffset = basicBlock.getToOffset();
            }
        }

        Loop loop = basicBlock.getEnclosingLoop();
        if (!basicBlock.isLoopExitCondition(loop)) {
            // Split sequences
            if (last1.getNext() != SWITCH_BREAK || next == SWITCH_BREAK) {
                last1.setNext(END);
            }
            next.getPredecessors().remove(last1);
            if (last2.getNext() != SWITCH_BREAK || next == SWITCH_BREAK) {
                last2.setNext(END);
            }
            next.getPredecessors().remove(last2);
        }
        // Create 'if-else'
        basicBlock.setType(type);
        basicBlock.setToOffset(toOffset);
        basicBlock.setCondition(condition);
        basicBlock.setSub1(sub1);
        basicBlock.setSub2(sub2);
        BasicBlock tryBlock = next.getSinglePredecessor(TYPE_TRY_DECLARATION);
        if (tryBlock != null) {
            tryBlock.getPredecessors().add(basicBlock);
            basicBlock.setNext(tryBlock);
        } else if (next != SWITCH_BREAK && (next.isOutsideLoop(loop) || basicBlock.isLoopExitCondition(loop))) {
            basicBlock.setNext(END);
        } else {
            next.getPredecessors().add(basicBlock);
            basicBlock.setNext(next);
        }
    }

    public abstract String getLabel();
    public abstract boolean doPreReduce();
    protected abstract boolean needToUpdateConditionTernaryOperator(BasicBlock basicBlock, BasicBlock nextNext);
    protected abstract boolean needToUpdateCondition(BasicBlock basicBlock, BasicBlock nextNext);
    protected abstract boolean needToCreateIf(BasicBlock branch, BasicBlock nextNext, int maxOffset);
    protected abstract boolean needToCreateIfElse(BasicBlock branch, BasicBlock nextNext, BasicBlock branchNext);

    protected boolean aggregateConditionalBranches(BasicBlock basicBlock) {
        boolean change = false;

        BasicBlock next = basicBlock.getNext();
        BasicBlock branch = basicBlock.getBranch();

        if (next.getType() == TYPE_GOTO_IN_TERNARY_OPERATOR && next.getPredecessors().size() == 1) {
            BasicBlock nextNext = next.getNext();

            if (nextNext.matchType(TYPE_CONDITIONAL_BRANCH|TYPE_CONDITION)) {
                if (branch.matchType(TYPE_STATEMENTS|TYPE_GOTO_IN_TERNARY_OPERATOR) && nextNext == branch.getNext() && branch.getPredecessors().size() == 1 && nextNext.getPredecessors().size() == 2) {
                    if (needToUpdateConditionTernaryOperator(basicBlock, nextNext)) {
                        updateConditionTernaryOperator(basicBlock, nextNext);
                        return true;
                    }

                    if (needToUpdateCondition(basicBlock, nextNext)) {
                        updateCondition(basicBlock, nextNext, nextNext.getNext().getNext());
                        return true;
                    }
                }
                if (nextNext.getNext() == branch && checkJdk118TernaryOperatorPattern(next, nextNext, 153) || nextNext.getBranch() == branch && checkJdk118TernaryOperatorPattern(next, nextNext, 154)) { // IFNE
                    convertConditionalBranchToGotoInTernaryOperator(basicBlock, next, nextNext);
                    return true;
                }
                if (nextNext.getPredecessors().size() == 1) {
                    convertGotoInTernaryOperatorToCondition(next, nextNext);
                    return true;
                }
            }
        }

        if (next.matchType(TYPE_CONDITIONAL_BRANCH|GROUP_CONDITION)) {
            // Test line numbers (allow a single comment or blank line inside a multi-line disjunction,
            // where 'next.getNext() == branch' distinguishes it from nested conditionals)
            int lineNumber1 = basicBlock.getLastLineNumber();
            int lineNumber2 = next.getFirstLineNumber();

            if (lineNumber2 - lineNumber1 <= 1 || (lineNumber2 - lineNumber1 <= 2 && next.getPredecessors().size() == 1 && next.getNext() == branch)) {
                change = aggregateConditionalBranches(next);

                if (next.matchType(TYPE_CONDITIONAL_BRANCH|GROUP_CONDITION) && next.getPredecessors().size() == 1) {
                    // Aggregate conditional branches
                    if (next.getNext() == branch) {
                        updateConditionalBranches(basicBlock, createLeftCondition(basicBlock), TYPE_CONDITION_OR, next);
                        return true;
                    }
                    if (next.getBranch() == branch && checkNoIINC(basicBlock, next)) {
                        updateConditionalBranches(basicBlock, createLeftInverseCondition(basicBlock), TYPE_CONDITION_AND, next);
                        return true;
                    }
                    // (a conditional jump to its own successor, as the Eclipse compiler leaves for a ternary operator whose result is
                    // unused, has no two arms: it is no ternary operator)
                    if (next != branch && branch.matchType(TYPE_CONDITIONAL_BRANCH|GROUP_CONDITION)) {
                        change = aggregateConditionalBranches(branch);

                        if (branch.matchType(TYPE_CONDITIONAL_BRANCH|GROUP_CONDITION)) {
                            if (next.getNext() == branch.getNext() && next.getBranch() == branch.getBranch()) {
                                updateConditionTernaryOperator2(basicBlock);
                                return true;
                            }
                            if (next.getBranch() == branch.getNext() && next.getNext() == branch.getBranch()) {
                                updateConditionTernaryOperator2(basicBlock);
                                branch.inverseCondition();
                                return true;
                            }
                        }
                    }
                }
            }
        }

        if (branch.matchType(TYPE_CONDITIONAL_BRANCH|GROUP_CONDITION)) {
            // Test line numbers (allow a single comment/blank line inside a multi-line '||' condition)
            int lineNumber1 = basicBlock.getLastLineNumber();
            int lineNumber2 = branch.getFirstLineNumber();

            if (lineNumber2 - lineNumber1 <= 1 || (lineNumber2 - lineNumber1 <= 2 && branch.getPredecessors().size() == 1 && branch.getNext() == next)) {
                change = aggregateConditionalBranches(branch);

                if (branch.matchType(TYPE_CONDITIONAL_BRANCH|GROUP_CONDITION) && branch.getPredecessors().size() == 1) {
                    // Aggregate conditional branches
                    if (branch.getBranch() == next) {
                        updateConditionalBranches(basicBlock, createLeftCondition(basicBlock), TYPE_CONDITION_AND, branch);
                        return true;
                    }
                    if (branch.getNext() == next) {
                        updateConditionalBranches(basicBlock, createLeftInverseCondition(basicBlock), TYPE_CONDITION_OR, branch);
                        return true;
                    }
                }
            }
        }

        if (basicBlock.getType() == TYPE_CONDITIONAL_BRANCH) {
            basicBlock.setType(TYPE_CONDITION);
            return true;
        }

        return change;
    }


    private boolean checkNoIINC(BasicBlock basicBlock, BasicBlock next) {
        if (doPreReduce()) {
            return true;
        }
        return basicBlock.getToOpcode() != Const.IINC || next.getFromOpcode() != Const.IINC;
    }

    private static BasicBlock createLeftCondition(BasicBlock basicBlock) {
        if (basicBlock.getType() == TYPE_CONDITIONAL_BRANCH) {
            return basicBlock.getControlFlowGraph().newBasicBlock(TYPE_CONDITION, basicBlock.getFromOffset(), basicBlock.getToOffset(), false);
        }
        BasicBlock left = basicBlock.getControlFlowGraph().newBasicBlock(basicBlock);
        left.inverseCondition();
        return left;
    }

    private static BasicBlock createLeftInverseCondition(BasicBlock basicBlock) {
        if (basicBlock.getType() == TYPE_CONDITIONAL_BRANCH) {
            return basicBlock.getControlFlowGraph().newBasicBlock(TYPE_CONDITION, basicBlock.getFromOffset(), basicBlock.getToOffset());
        }
        return basicBlock.getControlFlowGraph().newBasicBlock(basicBlock);
    }

    private static void updateConditionalBranches(BasicBlock basicBlock, BasicBlock leftBasicBlock, int operator, BasicBlock subBasicBlock) {
        basicBlock.setType(operator);
        basicBlock.setToOffset(subBasicBlock.getToOffset());
        basicBlock.setNext(subBasicBlock.getNext());
        basicBlock.setBranch(subBasicBlock.getBranch());
        basicBlock.setCondition(END);
        basicBlock.setSub1(leftBasicBlock);
        basicBlock.setSub2(subBasicBlock);

        subBasicBlock.getNext().replace(subBasicBlock, basicBlock);
        subBasicBlock.getBranch().replace(subBasicBlock, basicBlock);
    }

    private static void updateConditionTernaryOperator(BasicBlock basicBlock, BasicBlock nextNext) {
        int fromOffset =  nextNext.getFromOffset();
        int toOffset = nextNext.getToOffset();
        BasicBlock next = nextNext.getNext();
        BasicBlock branch = nextNext.getBranch();

        if (basicBlock.getType() == TYPE_CONDITIONAL_BRANCH) {
            basicBlock.setType(TYPE_CONDITION);
        }
        if (nextNext.getType() == TYPE_CONDITION && !nextNext.mustInverseCondition()) {
            basicBlock.inverseCondition();
        }

        BasicBlock condition = nextNext;

        condition.setType(basicBlock.getType());
        condition.setFromOffset(basicBlock.getFromOffset());
        condition.setToOffset(basicBlock.getToOffset());
        condition.endCondition();
        condition.setCondition(basicBlock.getCondition());
        condition.setSub1(basicBlock.getSub1());
        condition.setSub2(basicBlock.getSub2());
        condition.getPredecessors().clear();

        basicBlock.setType(TYPE_CONDITION_TERNARY_OPERATOR);
        basicBlock.setFromOffset(fromOffset);
        basicBlock.setToOffset(toOffset);
        basicBlock.setCondition(condition);
        basicBlock.setSub1(basicBlock.getNext());
        basicBlock.setSub2(basicBlock.getBranch());
        basicBlock.setNext(next);
        basicBlock.setBranch(branch);
        basicBlock.getSub1().setNext(END);
        basicBlock.getSub2().setNext(END);

        next.replace(nextNext, basicBlock);
        branch.replace(nextNext, basicBlock);

        basicBlock.getSub1().getPredecessors().clear();
        basicBlock.getSub2().getPredecessors().clear();
    }

    private static void updateCondition(BasicBlock basicBlock, BasicBlock nextNext, BasicBlock nextNextNextNext) {
        int fromOffset =  nextNextNextNext.getFromOffset();
        int toOffset = nextNextNextNext.getToOffset();
        BasicBlock next = nextNextNextNext.getNext();
        BasicBlock branch = nextNextNextNext.getBranch();

        BasicBlock condition = basicBlock.getControlFlowGraph().newBasicBlock(basicBlock);
        condition.setType(TYPE_CONDITION);

        basicBlock.getNext().setNext(END);
        basicBlock.getNext().getPredecessors().clear();
        basicBlock.getBranch().setNext(END);
        basicBlock.getBranch().getPredecessors().clear();

        nextNextNextNext.setType(TYPE_CONDITION_TERNARY_OPERATOR);
        nextNextNextNext.setFromOffset(condition.getToOffset());
        nextNextNextNext.setToOffset(condition.getToOffset());
        nextNextNextNext.setCondition(condition);
        nextNextNextNext.setSub1(basicBlock.getNext());
        nextNextNextNext.setSub2(basicBlock.getBranch());
        nextNextNextNext.endCondition();
        condition.endCondition();

        condition = nextNext.getControlFlowGraph().newBasicBlock(nextNext);
        condition.setType(TYPE_CONDITION);

        nextNext.getNext().setNext(END);
        nextNext.getNext().getPredecessors().clear();
        nextNext.getBranch().setNext(END);
        nextNext.getBranch().getPredecessors().clear();

        nextNext.setType(TYPE_CONDITION_TERNARY_OPERATOR);
        nextNext.setFromOffset(condition.getToOffset());
        nextNext.setToOffset(condition.getToOffset());
        nextNext.setCondition(condition);
        nextNext.setSub1(nextNext.getNext());
        nextNext.setSub2(nextNext.getBranch());
        nextNext.endCondition();
        condition.endCondition();

        basicBlock.setType(TYPE_CONDITION);
        basicBlock.setFromOffset(fromOffset);
        basicBlock.setToOffset(toOffset);
        basicBlock.setSub1(nextNextNextNext);
        basicBlock.setSub2(nextNext);
        basicBlock.setNext(next);
        basicBlock.setBranch(branch);

        next.replace(nextNextNextNext, basicBlock);
        branch.replace(nextNextNextNext, basicBlock);
    }

    private static void updateConditionTernaryOperator2(BasicBlock basicBlock) {
        BasicBlock next = basicBlock.getNext();
        BasicBlock branch = basicBlock.getBranch();

        // 'basicBlock' may already be a compound condition ('a && b'): keep its structure instead of flattening it
        BasicBlock condition = createLeftInverseCondition(basicBlock);

        condition.endCondition();

        basicBlock.setType(TYPE_CONDITION_TERNARY_OPERATOR);
        basicBlock.setToOffset(basicBlock.getFromOffset());
        basicBlock.setCondition(condition);
        basicBlock.setSub1(next);
        basicBlock.setSub2(branch);
        basicBlock.setNext(next.getNext());
        basicBlock.setBranch(next.getBranch());

        next.getNext().replace(next, basicBlock);
        next.getBranch().replace(next, basicBlock);
        branch.getNext().replace(branch, basicBlock);
        branch.getBranch().replace(branch, basicBlock);

        next.getPredecessors().clear();
        branch.getPredecessors().clear();
    }

    private static void convertGotoInTernaryOperatorToCondition(BasicBlock basicBlock, BasicBlock next) {
        basicBlock.setType(TYPE_CONDITION);
        basicBlock.setNext(next.getNext());
        basicBlock.setBranch(next.getBranch());

        next.getNext().replace(next, basicBlock);
        next.getBranch().replace(next, basicBlock);

        next.setType(TYPE_DELETED);
    }

    private static void convertConditionalBranchToGotoInTernaryOperator(BasicBlock basicBlock, BasicBlock next, BasicBlock nextNext) {
        basicBlock.setType(TYPE_GOTO_IN_TERNARY_OPERATOR);
        basicBlock.setNext(nextNext);
        basicBlock.getBranch().getPredecessors().remove(basicBlock);
        basicBlock.setBranch(END);
        basicBlock.setInverseCondition(false);

        nextNext.replace(next, basicBlock);

        next.setType(TYPE_DELETED);
    }

    private static boolean checkJdk118TernaryOperatorPattern(BasicBlock next, BasicBlock nextNext, int ifByteCode) {
        if (nextNext.getToOffset() - nextNext.getFromOffset() == 3) {
            byte[] code = next.getControlFlowGraph().getMethod().getCode().getCode();
            int nextFromOffset = next.getFromOffset();
            int nextNextFromOffset = nextNext.getFromOffset();
            return code[nextFromOffset] == ICONST_0 &&
                    ((code[nextFromOffset + 1] & 255) == GOTO || (code[nextFromOffset + 1] & 255) == GOTO_W) &&
                    (code[nextNextFromOffset] & 255) == ifByteCode && // IFEQ or IFNE
                    nextNextFromOffset + 3 == nextNext.getToOffset();
        }

        return false;
    }

    /**
     * 'lbl: { switch (t) { case 1: a(); break lbl; case 2: break; default: break lbl; } b(); } c();': the last case, which has no code of its own, jumps to the
     * end of the labeled block, and the code which follows the switch ('b()') lies before it. That code is where the switch ends, as the case which is
     * left by a 'break' says: the farthest jump is not the end of the switch, it leaves a labeled block.
     *
     * @return the code which follows the switch, null if the farthest jump is the end of the switch
     */
    private static BasicBlock joinBeforeTheJumpOfTheLastCase(BasicBlock switchBlock, Set<BasicBlock> ends, BasicBlock lastSwitchCaseBasicBlock, BasicBlock end) {
        if (end != lastSwitchCaseBasicBlock) {
            return null;
        }
        return ends.stream()
                .filter(candidate -> candidate.getFromOffset() < end.getFromOffset() && reachedInTheSwitchOnly(switchBlock, candidate)
                        && isReachable(candidate, end) && !isReachable(lastSwitchCaseBasicBlock, candidate))
                .min(Comparator.comparingInt(BasicBlock::getFromOffset))
                .orElse(null);
    }

    /** @return true if only the switch and the code which follows its first case reach the block: no test before the switch jumps to it */
    private static boolean reachedInTheSwitchOnly(BasicBlock switchBlock, BasicBlock block) {
        return block.getPredecessors().stream().allMatch(predecessor -> predecessor == switchBlock || switchBlock.getFromOffset() < predecessor.getFromOffset() && predecessor.getFromOffset() < block.getFromOffset());
    }

    private static boolean skipsIntermediateCase(BasicBlock switchBlock, BasicBlock target) {
        for (BasicBlock predecessor : target.getPredecessors()) {
            if (predecessor != switchBlock && predecessor.getFromOffset() > switchBlock.getFromOffset()) {
                for (SwitchCase other : switchBlock.getSwitchCases()) {
                    if (predecessor.getToOffset() <= other.getOffset() && other.getOffset() < target.getFromOffset()) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    private boolean reduceSwitchDeclaration(BitSet visited, BasicBlock basicBlock, BitSet jsrTargets) {
        SwitchCase defaultSC = null;
        int maxOffset = -1;

        for (SwitchCase switchCase : basicBlock.getSwitchCases()) {
            if (maxOffset < switchCase.getOffset()) {
                maxOffset = switchCase.getOffset();
            }

            if (switchCase.isDefaultCase()) {
                defaultSC = switchCase;
            }
        }

        BasicBlock lastSwitchCaseBasicBlock = null;
        BitSet v = new BitSet();
        Set<BasicBlock> ends = new HashSet<>();

        for (SwitchCase switchCase : basicBlock.getSwitchCases()) {
            BasicBlock bb = switchCase.getBasicBlock();

            if (switchCase.getOffset() == maxOffset) {
                lastSwitchCaseBasicBlock = bb;
            } else {
                visit(v, bb, maxOffset, ends);
            }
        }

        BasicBlock end = END;

        for (BasicBlock bb : ends) {
            if (end == END || end.getFromOffset() < bb.getFromOffset()) {
                end = bb;
            }
        }

        BasicBlock farthestEnd = end;

        end = preferTheJoinBeforeTheContinueOfALoop(basicBlock, ends, lastSwitchCaseBasicBlock, end);

        BasicBlock joinedBefore = joinedBeforeTheSwitch(basicBlock, lastSwitchCaseBasicBlock);

        // An earlier case can jump across another case to the default target.
        // That target is the shared continuation inside the enclosing if.
        boolean skipsCase = defaultSC != null && defaultSC.getBasicBlock() == end && end == lastSwitchCaseBasicBlock
                && skipsIntermediateCase(basicBlock, end);
        if (joinedBefore != null && !skipsCase) {
            end = joinedBefore;
        }

        BasicBlock joinBeforeTheJump = end == farthestEnd ? joinBeforeTheJumpOfTheLastCase(basicBlock, ends, lastSwitchCaseBasicBlock, end) : null;

        if (joinBeforeTheJump != null) {
            end = joinBeforeTheJump;
        }

        // (the last case, which another one falls into, is a case: it is no continue of a loop)
        BasicBlock continueTarget = farthestEnd == end || (farthestEnd == lastSwitchCaseBasicBlock && joinBeforeTheJump == null) ? null : farthestEnd;

        if (end == END) {
            end = lastSwitchCaseBasicBlock;
        } else {
            visit(v, lastSwitchCaseBasicBlock, end.getFromOffset(), ends);
        }

        if (continueTarget != null) {
            jumpToTheContinueOfTheLoop(basicBlock, continueTarget, v, !goesBackBefore(continueTarget, basicBlock.getFromOffset()));
        }

        Set<BasicBlock> endPredecessors = end == null ? new HashSet<>() : end.getPredecessors();
        Iterator<BasicBlock> endPredecessorIterator = endPredecessors.iterator();

        BasicBlock endPredecessor;
        while (endPredecessorIterator.hasNext()) {
            endPredecessor = endPredecessorIterator.next();

            if (v.get(endPredecessor.getIndex())) {
                endPredecessor.replace(end, SWITCH_BREAK);
                endPredecessorIterator.remove();
            }
        }

        if (defaultSC != null && defaultSC.getBasicBlock() == end) {
            Iterator<SwitchCase> iterator = basicBlock.getSwitchCases().iterator();
            while (iterator.hasNext()) {
                if (iterator.next().getBasicBlock() == end) {
                    iterator.remove();
                }
            }
        } else {
            for (SwitchCase switchCase : basicBlock.getSwitchCases()) {
                if (switchCase.getBasicBlock() == end) {
                    switchCase.setBasicBlock(SWITCH_BREAK);
                }
            }
        }

        boolean reduced = true;

        for (SwitchCase switchCase : basicBlock.getSwitchCases()) {
            reduced &= reduce(visited, switchCase.getBasicBlock(), jsrTargets);
        }

        Set<BasicBlock> predecessors;
        for (SwitchCase switchCase : basicBlock.getSwitchCases()) {
            BasicBlock bb = switchCase.getBasicBlock();

            if (bb == end && end != SWITCH_BREAK) {
                throw new IllegalStateException("bb == end");
            }

            predecessors = bb.getPredecessors();

            if (predecessors.size() > 1) {
                Iterator<BasicBlock> predecessorIterator = predecessors.iterator();

                BasicBlock predecessor;
                while (predecessorIterator.hasNext()) {
                    predecessor = predecessorIterator.next();

                    if (predecessor != basicBlock) {
                        predecessor.replace(bb, END);
                        predecessorIterator.remove();
                    }
                }
            }
        }

        // Change type
        basicBlock.setType(TYPE_SWITCH);
        basicBlock.setNext(end);
        endPredecessors.add(basicBlock);

        reduced &= reduce(visited, basicBlock.getNext(), jsrTargets);
        return reduced;
    }

    protected boolean reduceTryDeclaration(BitSet visited, BasicBlock basicBlock, BitSet jsrTargets) {
        boolean reduced = true;
        BasicBlock finallyBB = null;

        for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
            if (exceptionHandler.getInternalThrowableName() == null) {
                reduced = reduce(visited, exceptionHandler.getBasicBlock(), jsrTargets);
                finallyBB = exceptionHandler.getBasicBlock();
                break;
            }
        }

        BasicBlock jsrTarget = searchJsrTarget(basicBlock, jsrTargets);

        reduced &= reduce(visited, basicBlock.getNext(), jsrTargets);

        BasicBlock tryBB = basicBlock.getNext();

        if (tryBB.matchType(GROUP_SYNTHETIC)) {
            return false;
        }

        int maxOffset = basicBlock.getFromOffset();
        boolean tryWithResourcesFlag = true;
        BasicBlock tryWithResourcesBB = null;

        for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
            if (exceptionHandler.getInternalThrowableName() != null) {
                reduced &= reduce(visited, exceptionHandler.getBasicBlock(), jsrTargets);
            }

            BasicBlock bb = exceptionHandler.getBasicBlock();

            if (bb.matchType(GROUP_SYNTHETIC)) {
                return false;
            }

            if (maxOffset < bb.getFromOffset()) {
                maxOffset = bb.getFromOffset();
            }

            if (tryWithResourcesFlag) {
                Set<BasicBlock> predecessors = bb.getPredecessors();

                if (predecessors.size() == 1) {
                    tryWithResourcesFlag = false;
                } else if (predecessors.size() == 2) {
                    if (tryWithResourcesBB == null) {
                        for (BasicBlock predecessor : predecessors) {
                            if (predecessor != basicBlock) {
                                assert predecessor.getType() == TYPE_TRY_DECLARATION;
                                tryWithResourcesBB = predecessor;
                                break;
                            }
                        }
                    } else if (!predecessors.contains(tryWithResourcesBB)) {
                        tryWithResourcesFlag = false;
                    }
                }
            }
        }

        if (tryWithResourcesFlag) {
            // One of 'try-with-resources' patterns
            for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
                exceptionHandler.getBasicBlock().getPredecessors().remove(basicBlock);
            }
            for (BasicBlock predecessor : basicBlock.getPredecessors()) {
                predecessor.replace(basicBlock, tryBB);
                tryBB.replace(basicBlock, predecessor);
            }
            basicBlock.setType(TYPE_DELETED);
        } else if (reduced) {
            BasicBlock end = searchEndBlock(basicBlock, maxOffset);

            updateBlock(tryBB, end, maxOffset);

            if (finallyBB != null && basicBlock.getExceptionHandlers().size() == 1
                    && tryBB.getType() == TYPE_TRY
                    && tryBB.getNext() == END
                    && basicBlock.getFromOffset() == tryBB.getFromOffset()
                    && !containsFinally(tryBB)
                    && !isMonitorExitHandler(finallyBB)) {
                // Merge inner try (but not into a 'synchronized' block, whose own handler only releases the monitor)
                basicBlock.getExceptionHandlers().addAll(0, tryBB.getExceptionHandlers());

                for (ExceptionHandler exceptionHandler : tryBB.getExceptionHandlers()) {
                    Set<BasicBlock> predecessors = exceptionHandler.getBasicBlock().getPredecessors();
                    predecessors.clear();
                    predecessors.add(basicBlock);
                }

                tryBB.setType(TYPE_DELETED);
                tryBB = tryBB.getSub1();
                Set<BasicBlock> predecessors = tryBB.getPredecessors();
                predecessors.clear();
                predecessors.add(basicBlock);
            }

            // Update blocks
            int toOffset = maxOffset;

            BasicBlock bb;
            for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
                bb = exceptionHandler.getBasicBlock();

                if (bb == end) {
                    exceptionHandler.setBasicBlock(END);
                } else {
                    int offset = bb.getFromOffset() == maxOffset ? end.getFromOffset() : maxOffset;

                    if (offset == 0) {
                        offset = Integer.MAX_VALUE;
                    }

                    BasicBlock last = updateBlock(bb, end, offset);

                    if (toOffset < last.getToOffset()) {
                        toOffset = last.getToOffset();
                    }
                }
            }

            basicBlock.setSub1(tryBB);
            basicBlock.setNext(end);
            end.getPredecessors().add(basicBlock);

            if (jsrTarget == null) {
                // Change type
                if (finallyBB != null && checkEclipseFinallyPattern(basicBlock, finallyBB, maxOffset)) {
                    basicBlock.setType(TYPE_TRY_ECLIPSE);
                } else {
                    basicBlock.setType(TYPE_TRY);
                }
            } else {
                // Change type
                basicBlock.setType(TYPE_TRY_JSR);
                // Merge 1.1 to 1.4 sub try block
                removeJsrAndMergeSubTry(basicBlock);
            }

            basicBlock.setToOffset(toOffset);
        }

        return reduced;
    }

    /** @return true if the handler is the one of a 'synchronized' block: 'astore e; aload monitor; monitorexit; aload e; athrow' */
    private static boolean isMonitorExitHandler(BasicBlock handler) {
        byte[] code = handler.getControlFlowGraph().getMethod().getCode().getCode();
        int offset = handler.getFromOffset();

        offset = skipLocalVariableInstruction(code, offset, ASTORE, ASTORE_0, ASTORE_3);
        offset = offset < 0 ? offset : skipLocalVariableInstruction(code, offset, ALOAD, ALOAD_0, ALOAD_3);

        return offset >= 0 && offset < code.length && (code[offset] & 255) == MONITOREXIT;
    }

    /** @return the offset of the instruction which follows the load or store found at the offset, or -1 */
    static int skipLocalVariableInstruction(byte[] code, int offset, int opcode, int firstShortcut, int lastShortcut) {
        if (offset >= code.length) {
            return -1;
        }

        int actual = code[offset] & 255;

        if (actual == opcode) {
            return offset + 2;
        }
        if (actual == WIDE && offset + 1 < code.length && (code[offset + 1] & 255) == opcode) {
            // the variable index takes two bytes
            return offset + 4;
        }
        return actual >= firstShortcut && actual <= lastShortcut ? offset + 1 : -1;
    }

    private static boolean containsFinally(BasicBlock basicBlock) {
        for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
            if (exceptionHandler.getInternalThrowableName() == null) {
                return true;
            }
        }

        return false;
    }

    private static boolean checkEclipseFinallyPattern(BasicBlock basicBlock, BasicBlock finallyBB, int maxOffset) {
        int nextOpcode = ByteCodeUtil.searchNextOpcode(basicBlock, maxOffset);

        if (nextOpcode == 0   ||
            nextOpcode == GOTO ||
            nextOpcode == GOTO_W) {
            return true;
        }

        BasicBlock next = basicBlock.getNext();

        if (!next.matchType(GROUP_END) && finallyBB.getFromOffset() < next.getFromOffset()) {
            ControlFlowGraph cfg = finallyBB.getControlFlowGraph();
            int toLineNumber = cfg.getLineNumber(finallyBB.getToOffset()-1);
            int fromLineNumber = cfg.getLineNumber(next.getFromOffset());

            if (fromLineNumber < toLineNumber) {
                return true;
            }
        }

        return false;
    }

    private static BasicBlock searchJsrTarget(BasicBlock basicBlock, BitSet jsrTargets) {
        for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
            if (exceptionHandler.getInternalThrowableName() == null) {
                BasicBlock bb = exceptionHandler.getBasicBlock();

                if (bb.getType() == TYPE_STATEMENTS) {
                    bb = bb.getNext();

                    if (bb.getType() == TYPE_JSR && bb.getNext().getType() == TYPE_THROW) {
                        // Java 1.1 to 1.4 finally pattern found
                        BasicBlock jsrTarget = bb.getBranch();
                        jsrTargets.set(jsrTarget.getIndex());
                        return jsrTarget;
                    }
                }
            }
        }

        return null;
    }

    private static BasicBlock searchEndBlock(BasicBlock basicBlock, int maxOffset) {
        BasicBlock end = null;
        BasicBlock last = splitSequence(basicBlock.getNext(), maxOffset);

        if (!last.matchType(GROUP_END)) {
            BasicBlock next = last.getNext();

            if (next.getFromOffset() >= maxOffset || !next.matchType(TYPE_END|TYPE_RETURN|TYPE_SWITCH_BREAK|TYPE_LOOP_START|TYPE_LOOP_CONTINUE|TYPE_LOOP_END) && next.getToOffset() < basicBlock.getFromOffset()) {
                return next;
            }

            end = next;
        }

        BasicBlock bb;
        for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
            bb = exceptionHandler.getBasicBlock();

            if (bb.getFromOffset() < maxOffset) {
                last = splitSequence(bb, maxOffset);

                if (!last.matchType(GROUP_END)) {
                    BasicBlock next = last.getNext();

                    if (next.getFromOffset() >= maxOffset || !next.matchType(TYPE_END | TYPE_RETURN | TYPE_SWITCH_BREAK | TYPE_LOOP_START | TYPE_LOOP_CONTINUE | TYPE_LOOP_END) && next.getToOffset() < basicBlock.getFromOffset()) {
                        return next;
                    }

                    if (end == null) {
                        end = next;
                    } else if (end != next) {
                        end = END;
                    }
                }
            } else {
                // Last handler block
                ControlFlowGraph cfg = bb.getControlFlowGraph();
                int lineNumber = cfg.getLineNumber(bb.getFromOffset());
                WatchDog watchdog = new WatchDog();
                BasicBlock next = bb.getNext();

                last = bb;

                while (last != next
                        && last.matchType(GROUP_SINGLE_SUCCESSOR)
                        && next.getPredecessors().size() == 1
                        && cfg.getLineNumber(next.getFromOffset()) >= lineNumber) {
                    watchdog.check(next, next.getNext());
                    last = next;
                    next = next.getNext();
                }

                if (!last.matchType(GROUP_END)) {
                    if (last != next && (next.getPredecessors().size() > 1 || !next.matchType(GROUP_END))) {
                        return next;
                    }

                    if (end != next && exceptionHandler.getInternalThrowableName() != null) {
                        end = END;
                    }
                }
            }
        }

        if (end != null && end.matchType(TYPE_SWITCH_BREAK|TYPE_LOOP_START|TYPE_LOOP_CONTINUE|TYPE_LOOP_END)) {
            return end;
        }

        return END;
    }

    private static BasicBlock splitSequence(BasicBlock basicBlock, int maxOffset) {
        BasicBlock next = basicBlock.getNext();
        WatchDog watchdog = new WatchDog();

        while (next.getFromOffset() < maxOffset && next.matchType(GROUP_SINGLE_SUCCESSOR)) {
            watchdog.check(next, next.getNext());
            basicBlock = next;
            next = next.getNext();
        }

        if (basicBlock.getToOffset() > maxOffset && basicBlock.getType() == TYPE_TRY) {
            // Split last try block
            List<ExceptionHandler> exceptionHandlers = basicBlock.getExceptionHandlers();
            BasicBlock bb = exceptionHandlers.get(exceptionHandlers.size() - 1).getBasicBlock();
            BasicBlock last = splitSequence(bb, maxOffset);

            next = last.getNext();
            last.setNext(END);

            basicBlock.setToOffset(last.getToOffset());
            basicBlock.setNext(next);

            next.getPredecessors().remove(last);
            next.getPredecessors().add(basicBlock);
        }

        return basicBlock;
    }

    /** The block goes to a block which other blocks go to too, beyond the area of the 'try': the update of the loop which the 'try' is in, a 'continue', not the block which follows it */
    private static boolean isJumpToAnotherBlockOfALoop(BasicBlock basicBlock, BasicBlock next) {
        return next.getPredecessors().size() > 1 && next.getPredecessors().stream().anyMatch(predecessor -> predecessor != basicBlock && predecessor.getFromOffset() < basicBlock.getFromOffset());
    }

    private static BasicBlock updateBlock(BasicBlock basicBlock, BasicBlock end, int maxOffset) {
        WatchDog watchdog = new WatchDog();

        BasicBlock next;
        while (basicBlock.matchType(GROUP_SINGLE_SUCCESSOR)) {
            watchdog.check(basicBlock, basicBlock.getNext());
            next = basicBlock.getNext();

            if (next == end || next.getFromOffset() > maxOffset) {
                if (next != end && isJumpToAnotherBlockOfALoop(basicBlock, next)) {
                    // The update of the loop which the 'try' is in: this is a 'continue', not the end of the 'catch'
                    basicBlock.setNext(next.getControlFlowGraph().newJumpBasicBlock(basicBlock, next));
                } else {
                    next.getPredecessors().remove(basicBlock);
                    basicBlock.setNext(END);
                }
                break;
            }

            basicBlock = next;
        }

        return basicBlock;
    }

    private static void removeJsrAndMergeSubTry(BasicBlock basicBlock) {
        if (basicBlock.getExceptionHandlers().size() == 1) {
            BasicBlock subTry = basicBlock.getSub1();

            if (subTry.matchType(TYPE_TRY|TYPE_TRY_JSR|TYPE_TRY_ECLIPSE)) {
                for (ExceptionHandler exceptionHandler : subTry.getExceptionHandlers()) {
                    if (exceptionHandler.getInternalThrowableName() == null) {
                        return;
                    }
                }

                BasicBlock bb;
                // Append 'catch' handlers
                for (ExceptionHandler exceptionHandler : subTry.getExceptionHandlers()) {
                    bb = exceptionHandler.getBasicBlock();
                    basicBlock.addExceptionHandler(exceptionHandler.getInternalThrowableName(), bb);
                    bb.replace(subTry, basicBlock);
                }

                // Move 'try' clause to parent 'try' block
                basicBlock.setSub1(subTry.getSub1());
                subTry.getSub1().replace(subTry, basicBlock);
            }
        }
    }

    private boolean reduceJsr(BitSet visited, BasicBlock basicBlock, BitSet jsrTargets) {
        BasicBlock branch = basicBlock.getBranch();
        boolean reduced = true;
        reduced &= reduce(visited, basicBlock.getNext(), jsrTargets);
        reduced &= reduce(visited, branch, jsrTargets);

        if (branch.getIndex() >= 0 && jsrTargets.get(branch.getIndex())) {
            // Reduce JSR
            int delta = basicBlock.getToOffset() - basicBlock.getFromOffset();

            if (delta > 3) {
                int opcode = ByteCodeUtil.getLastOpcode(basicBlock);

                if (opcode == JSR) {
                    basicBlock.setType(TYPE_STATEMENTS);
                    basicBlock.setToOffset(basicBlock.getToOffset() - 3);
                    branch.getPredecessors().remove(basicBlock);
                    return true;
                }
                if (delta > JSR_W) {
                    basicBlock.setType(TYPE_STATEMENTS);
                    basicBlock.setToOffset(basicBlock.getToOffset() - 5);
                    branch.getPredecessors().remove(basicBlock);
                    return true;
                }
            }

            // Delete JSR
            basicBlock.setType(TYPE_DELETED);
            branch.getPredecessors().remove(basicBlock);
            Set<BasicBlock> nextPredecessors = basicBlock.getNext().getPredecessors();
            nextPredecessors.remove(basicBlock);

            for (BasicBlock predecessor : basicBlock.getPredecessors()) {
                predecessor.replace(basicBlock, basicBlock.getNext());
                nextPredecessors.add(predecessor);
            }

            return true;
        }

        if (basicBlock.getBranch().getPredecessors().size() > 1) {
            // Aggregate JSR
            BasicBlock next = basicBlock.getNext();
            Iterator<BasicBlock> iterator = basicBlock.getBranch().getPredecessors().iterator();

            BasicBlock predecessor;
            while (iterator.hasNext()) {
                predecessor = iterator.next();

                if (predecessor != basicBlock && predecessor.getType() == TYPE_JSR && predecessor.getNext() == next) {
                    for (BasicBlock predecessorPredecessor : predecessor.getPredecessors()) {
                        predecessorPredecessor.replace(predecessor, basicBlock);
                        basicBlock.getPredecessors().add(predecessorPredecessor);
                    }
                    next.getPredecessors().remove(predecessor);
                    iterator.remove();
                    reduced = true;
                }
            }
        }

        return reduced;
    }

    private boolean reduceLoop(BitSet visited, BasicBlock basicBlock, BitSet jsrTargets) {
        Object clone = visited.clone();
        boolean reduced = reduce(visited, basicBlock.getSub1(), jsrTargets);

        if (!reduced) {
            BitSet visitedMembers = new BitSet();
            BasicBlock updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visitedMembers, basicBlock.getSub1());

            visited = (BitSet)((BitSet)clone).clone();
            reduced = reduce(visited, basicBlock.getSub1(), jsrTargets);

            if (updateBasicBlock != null) {
                removeLastContinueLoop(basicBlock.getSub1().getSub1());

                BasicBlock ifBasicBlock = basicBlock.getControlFlowGraph().newBasicBlock(TYPE_IF, basicBlock.getSub1().getFromOffset(), basicBlock.getToOffset());

                ifBasicBlock.setCondition(END);
                ifBasicBlock.setSub1(basicBlock.getSub1());
                ifBasicBlock.setNext(updateBasicBlock);
                updateBasicBlock.getPredecessors().add(ifBasicBlock);
                basicBlock.setSub1(ifBasicBlock);
            }

            if (!reduced) {
                visitedMembers.clear();

                BasicBlock conditionalBranch = getLastConditionalBranch(visitedMembers, basicBlock.getSub1());

                if (conditionalBranch != null && conditionalBranch.getNext() == LOOP_START) {
                    visitedMembers.clear();
                    visitedMembers.set(conditionalBranch.getIndex());
                    changeEndLoopToJump(visitedMembers, basicBlock.getNext(), basicBlock.getSub1());

                    BasicBlock newLoopBB = basicBlock.getControlFlowGraph().newBasicBlock(basicBlock);
                    Set<BasicBlock> predecessors = conditionalBranch.getPredecessors();

                    for (BasicBlock predecessor : predecessors) {
                        predecessor.replace(conditionalBranch, LOOP_END);
                    }

                    newLoopBB.setNext(conditionalBranch);
                    predecessors.clear();
                    predecessors.add(newLoopBB);
                    basicBlock.setSub1(newLoopBB);

                    visitedMembers.clear();
                    reduced = reduce(visitedMembers, newLoopBB, jsrTargets);
                }
            }
        }
        reduced &= reduce(visited, basicBlock.getNext(), jsrTargets);
        return reduced;
    }

    private static void removeLastContinueLoop(BasicBlock basicBlock) {
        BitSet visited = new BitSet();
        BasicBlock next = basicBlock.getNext();

        if (next == null) {
            return;
        }

        while (!next.matchType(GROUP_END) && !visited.get(next.getIndex())) {
            visited.set(next.getIndex());
            basicBlock = next;
            next = basicBlock.getNext();
        }

        if (next == LOOP_CONTINUE) {
            basicBlock.setNext(END);
        }
    }

    private static BasicBlock getLastConditionalBranch(BitSet visited, BasicBlock basicBlock) {
        if (!basicBlock.matchType(GROUP_END) && !visited.get(basicBlock.getIndex())) {
            visited.set(basicBlock.getIndex());

            int basicBlockType = basicBlock.getType();
            if (basicBlockType == TYPE_START
             || basicBlockType == TYPE_STATEMENTS
             || basicBlockType == TYPE_SWITCH_DECLARATION
             || basicBlockType == TYPE_TRY_DECLARATION
             || basicBlockType == TYPE_JSR
             || basicBlockType == TYPE_LOOP
             || basicBlockType == TYPE_IF_ELSE
             || basicBlockType == TYPE_SWITCH
             || basicBlockType == TYPE_TRY
             || basicBlockType == TYPE_TRY_JSR
             || basicBlockType == TYPE_TRY_ECLIPSE) {
                return getLastConditionalBranch(visited, basicBlock.getNext());
            }
            if (basicBlockType == TYPE_IF
             || basicBlockType == TYPE_CONDITIONAL_BRANCH
             || basicBlockType == TYPE_CONDITION
             || basicBlockType == TYPE_CONDITION_OR
             || basicBlockType == TYPE_CONDITION_AND) {
                BasicBlock bb = getLastConditionalBranch(visited, basicBlock.getBranch());

                if (bb != null) {
                    return bb;
                }

                bb = getLastConditionalBranch(visited, basicBlock.getNext());

                if (bb != null) {
                    return bb;
                }

                return basicBlock;
            }
        }

        return null;
    }

    /**
     * 'if (c) { switch (x) { case 1: continue; default: v = 1; } } rest': a test which comes before the switch jumps to the code which follows the last case, which
     * is the end of the switch, or the last case itself if it is empty
     *
     * @return the end of the switch, null if the code which follows the switch is reached by the switch only
     */
    private static BasicBlock joinedBeforeTheSwitch(BasicBlock switchBlock, BasicBlock lastSwitchCaseBasicBlock) {
        if (isJoinedBeforeTheSwitch(switchBlock, lastSwitchCaseBasicBlock)) {
            return lastSwitchCaseBasicBlock;
        }

        BasicBlock next = lastSwitchCaseBasicBlock.getNext();

        return next != null && isJoinedBeforeTheSwitch(switchBlock, next) ? next : null;
    }

    private static boolean isJoinedBeforeTheSwitch(BasicBlock switchBlock, BasicBlock block) {
        return block.getPredecessors().stream().filter(predecessor -> predecessor.matchType(GROUP_CONDITION) && predecessor.getNext() == switchBlock).map(BasicBlock::getBranch).anyMatch(block::equals);
    }

    /**
     * 'switch (t) { case 1: continue; case 2: v = 1; break; default: v = 2; } use(v);' in a loop: the cases leave the switch for the update of the
     * loop ('continue') or for the code which follows the switch, which goes on with the update: the end of the switch is that code, not the update.
     */
    private static BasicBlock preferTheJoinBeforeTheContinueOfALoop(BasicBlock switchBlock, Set<BasicBlock> ends, BasicBlock lastSwitchCaseBasicBlock, BasicBlock end) {
        if (end == END || end == lastSwitchCaseBasicBlock) {
            return end;
        }

        boolean continuesTheLoop = goesBackBefore(end, switchBlock.getFromOffset());

        if (continuesTheLoop && isBrokenOutTo(switchBlock, lastSwitchCaseBasicBlock) && isReachable(lastSwitchCaseBasicBlock, end)
                && !isLeftBeyond(ends, lastSwitchCaseBasicBlock, end)) {
            return lastSwitchCaseBasicBlock;
        }

        for (BasicBlock candidate : ends) {
            if (candidate != end && candidate != lastSwitchCaseBasicBlock && candidate != SWITCH_BREAK && candidate.getFromOffset() < end.getFromOffset() && isReachable(candidate, end)) {
                BasicBlock join = continuesTheLoop || isReachable(lastSwitchCaseBasicBlock, candidate) ? candidate : null;

                if (join != null) {
                    return join;
                }
            }
        }

        return end;
    }

    /**
     * @return true if the block of 'default' is the code which follows a 'switch' without 'default', as the jump of another case to it says (the 'goto'
     *         is not in the block of the case): a case falls into the next one, it never jumps to it
     */
    private static boolean isBrokenOutTo(BasicBlock switchBlock, BasicBlock block) {
        return switchBlock.getSwitchCases().stream().anyMatch(switchCase -> switchCase.isDefaultCase() && switchCase.getBasicBlock() == block)
                && block.getPredecessors().stream().anyMatch(predecessor -> predecessor != switchBlock && predecessor.getToOffset() < block.getFromOffset());
    }

    /**
     * @return true if a case leaves the switch for a block which follows the one of 'default', other than the update of the loop: that 'default' is a
     *         case, which the other one skips
     */
    private static boolean isLeftBeyond(Set<BasicBlock> ends, BasicBlock defaultBlock, BasicBlock update) {
        return ends.stream().anyMatch(candidate -> candidate != update && candidate.getFromOffset() > defaultBlock.getFromOffset());
    }

    /** The cases which go to the update of the loop, which follows the end of the switch, 'continue' the loop */
    private static void jumpToTheContinueOfTheLoop(BasicBlock switchBlock, BasicBlock target, BitSet cases, boolean labeledExit) {
        for (SwitchCase switchCase : switchBlock.getSwitchCases()) {
            if (switchCase.getBasicBlock() == target) {
                switchCase.setBasicBlock(newExit(switchBlock, target, labeledExit));
            }
        }

        for (BasicBlock predecessor : new ArrayList<>(target.getPredecessors())) {
            if (predecessor.getIndex() >= 0 && cases.get(predecessor.getIndex())) {
                predecessor.replace(target, newExit(predecessor, target, labeledExit));
            }
        }
    }

    private static BasicBlock newExit(BasicBlock from, BasicBlock target, boolean labeledExit) {
        BasicBlock exit = target.getControlFlowGraph().newJumpBasicBlock(from, target);

        exit.setLabeledExit(labeledExit);
        return exit;
    }

    private static boolean isReachable(BasicBlock from, BasicBlock target) {
        Set<BasicBlock> reached = new HashSet<>();

        visit(new BitSet(), from, target.getFromOffset(), reached);
        return reached.contains(target);
    }

    private static boolean goesBackBefore(BasicBlock basicBlock, int offset) {
        return switch (basicBlock.getType()) {
            case TYPE_CONDITIONAL_BRANCH -> basicBlock.getBranch().getFromOffset() < offset || basicBlock.getNext().getFromOffset() < offset;
            case TYPE_STATEMENTS, TYPE_GOTO -> basicBlock.getNext().getFromOffset() < offset;
            default -> false;
        };
    }

    private static void visit(BitSet visited, BasicBlock basicBlock, int maxOffset, Set<BasicBlock> ends) {
        if ((basicBlock == SWITCH_BREAK) || (basicBlock.getFromOffset() >= maxOffset)) {
            // Either the case exits an enclosing switch that was reduced first and already rewrote this
            // edge to the SWITCH_BREAK marker, or it jumps past the offset range covered by the current
            // switch's own cases. In both situations control has already left this switch, so recording
            // the block as an end prevents an inner switch with no other join from hoisting its last case
            // as the join, which would wrongly funnel these exits into that case's code.
            ends.add(basicBlock);
        } else if (basicBlock.getIndex() >= 0 && !visited.get(basicBlock.getIndex())) {
            visited.set(basicBlock.getIndex());

            switch (basicBlock.getType()) {
                case TYPE_CONDITIONAL_BRANCH, TYPE_JSR, TYPE_CONDITION:
                    visit(visited, basicBlock.getBranch(), maxOffset, ends);
                    // intended fall through
                case TYPE_START, TYPE_STATEMENTS, TYPE_GOTO, TYPE_GOTO_IN_TERNARY_OPERATOR, TYPE_LOOP:
                    visit(visited, basicBlock.getNext(), maxOffset, ends);
                    break;
                case TYPE_TRY, TYPE_TRY_JSR, TYPE_TRY_ECLIPSE:
                    visit(visited, basicBlock.getSub1(), maxOffset, ends);
                    // intended fall through
                case TYPE_TRY_DECLARATION:
                    for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
                        visit(visited, exceptionHandler.getBasicBlock(), maxOffset, ends);
                    }
                    visit(visited, basicBlock.getNext(), maxOffset, ends);
                    break;
                case TYPE_IF_ELSE, TYPE_TERNARY_OPERATOR:
                    visit(visited, basicBlock.getSub2(), maxOffset, ends);
                    // intended fall through
                case TYPE_IF:
                    visit(visited, basicBlock.getSub1(), maxOffset, ends);
                    visit(visited, basicBlock.getNext(), maxOffset, ends);
                    break;
                case TYPE_CONDITION_OR, TYPE_CONDITION_AND:
                    visit(visited, basicBlock.getSub1(), maxOffset, ends);
                    visit(visited, basicBlock.getSub2(), maxOffset, ends);
                    break;
                case TYPE_SWITCH:
                    visit(visited, basicBlock.getNext(), maxOffset, ends);
                    // intended fall through
                case TYPE_SWITCH_DECLARATION:
                    for (SwitchCase switchCase : basicBlock.getSwitchCases()) {
                        visit(visited, switchCase.getBasicBlock(), maxOffset, ends);
                    }
                    break;
            }
        }
    }

    private BasicBlock searchUpdateBlockAndCreateContinueLoop(BitSet visited, BasicBlock basicBlock) {
        BasicBlock updateBasicBlock = null;

        if (!basicBlock.matchType(GROUP_END) && !visited.get(basicBlock.getIndex())) {
            visited.set(basicBlock.getIndex());

            switch (basicBlock.getType()) {
                case TYPE_CONDITIONAL_BRANCH, TYPE_JSR, TYPE_CONDITION, TYPE_CONDITION_TERNARY_OPERATOR:
                    updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, basicBlock.getBranch());
                    // intended fall through
                case TYPE_START, TYPE_STATEMENTS, TYPE_GOTO, TYPE_GOTO_IN_TERNARY_OPERATOR, TYPE_LOOP:
                    if (updateBasicBlock == null) {
                        updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, basicBlock.getNext());
                    }
                    break;
                case TYPE_TRY, TYPE_TRY_JSR, TYPE_TRY_ECLIPSE:
                    updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, basicBlock.getSub1());
                    // intended fall through
                case TYPE_TRY_DECLARATION:
                    for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
                        if (updateBasicBlock == null) {
                            updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, exceptionHandler.getBasicBlock());
                        }
                    }
                    if (updateBasicBlock == null) {
                        updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, basicBlock.getNext());
                    }
                    break;
                case TYPE_IF_ELSE, TYPE_TERNARY_OPERATOR:
                    updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, basicBlock.getSub2());
                    // intended fall through
                case TYPE_IF:
                    if (updateBasicBlock == null) {
                        updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, basicBlock.getSub1());
                    }
                    if (updateBasicBlock == null) {
                        updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, basicBlock.getNext());
                    }
                    break;
                case TYPE_CONDITION_OR, TYPE_CONDITION_AND:
                    updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, basicBlock.getSub1());
                    if (updateBasicBlock == null) {
                        updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, basicBlock.getSub2());
                    }
                    break;
                case TYPE_SWITCH:
                    updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, basicBlock.getNext());
                    // intended fall through
                case TYPE_SWITCH_DECLARATION:
                    for (SwitchCase switchCase : basicBlock.getSwitchCases()) {
                        if (updateBasicBlock == null) {
                            updateBasicBlock = searchUpdateBlockAndCreateContinueLoop(visited, basicBlock, switchCase.getBasicBlock());
                        }
                    }
                    break;
            }
        }

        return updateBasicBlock;
    }

    private BasicBlock searchUpdateBlockAndCreateContinueLoop(BitSet visited, BasicBlock basicBlock, BasicBlock subBasicBlock) {
        if (subBasicBlock != null) {
            if (basicBlock.getFromOffset() < subBasicBlock.getFromOffset()) {
                if (basicBlock.getFirstLineNumber() == Expression.UNKNOWN_LINE_NUMBER) {
                    if (subBasicBlock.matchType(GROUP_SINGLE_SUCCESSOR) && subBasicBlock.getNext().getType() == TYPE_LOOP_START) {
                        int stackDepth = ByteCodeUtil.evalStackDepth(subBasicBlock);

                        Set<BasicBlock> predecessors;
                        while (stackDepth != 0) {
                            predecessors = subBasicBlock.getPredecessors();
                            if (predecessors.size() != 1) {
                                break;
                            }
                            subBasicBlock = predecessors.iterator().next();
                            stackDepth += ByteCodeUtil.evalStackDepth(subBasicBlock);
                        }

                        removePredecessors(subBasicBlock);
                        return subBasicBlock;
                    }
                } else if (subBasicBlock.getFirstLineNumber() != Expression.UNKNOWN_LINE_NUMBER
                        && basicBlock.getFirstLineNumber() > subBasicBlock.getFirstLineNumber()
                        && basicBlock.getType() != TYPE_GOTO_IN_TERNARY_OPERATOR
                        && ByteCodeUtil.evalStackDepth(subBasicBlock) >= 0) {
                    removePredecessors(subBasicBlock);
                    return subBasicBlock;
                }
            }

            return searchUpdateBlockAndCreateContinueLoop(visited, subBasicBlock);
        }

        return null;
    }

    private static void removePredecessors(BasicBlock basicBlock) {
        Set<BasicBlock> predecessors = basicBlock.getPredecessors();
        Iterator<BasicBlock> iterator = predecessors.iterator();

        while (iterator.hasNext()) {
            iterator.next().replace(basicBlock, LOOP_CONTINUE);
        }

        predecessors.clear();
    }

    private static void changeEndLoopToJump(BitSet visited, BasicBlock target, BasicBlock bb) {
        if (!bb.matchType(GROUP_END) && !visited.get(bb.getIndex())) {
            visited.set(bb.getIndex());

            switch (bb.getType()) {
                case TYPE_CONDITIONAL_BRANCH, TYPE_JSR, TYPE_CONDITION:
                    if (bb.getBranch() == LOOP_END) {
                        bb.setBranch(bb.getControlFlowGraph().newJumpBasicBlock(bb, target));
                    } else {
                        changeEndLoopToJump(visited, target, bb.getBranch());
                    }
                    // intended fall through
                case TYPE_START, TYPE_STATEMENTS, TYPE_GOTO, TYPE_GOTO_IN_TERNARY_OPERATOR, TYPE_LOOP:
                    if (bb.getNext() == LOOP_END) {
                        bb.setNext(bb.getControlFlowGraph().newJumpBasicBlock(bb, target));
                    } else {
                        changeEndLoopToJump(visited, target, bb.getNext());
                    }
                    break;
                case TYPE_TRY, TYPE_TRY_JSR, TYPE_TRY_ECLIPSE:
                    if (bb.getSub1() == LOOP_END) {
                        bb.setSub1(bb.getControlFlowGraph().newJumpBasicBlock(bb, target));
                    } else {
                        changeEndLoopToJump(visited, target, bb.getSub1());
                    }
                    // intended fall through
               case TYPE_TRY_DECLARATION:
                    for (ExceptionHandler exceptionHandler : bb.getExceptionHandlers()) {
                        if (exceptionHandler.getBasicBlock() == LOOP_END) {
                            exceptionHandler.setBasicBlock(bb.getControlFlowGraph().newJumpBasicBlock(bb, target));
                        } else {
                            changeEndLoopToJump(visited, target, exceptionHandler.getBasicBlock());
                        }
                    }
                    break;
                case TYPE_IF_ELSE, TYPE_TERNARY_OPERATOR:
                    if (bb.getSub2() == LOOP_END) {
                        bb.setSub2(bb.getControlFlowGraph().newJumpBasicBlock(bb, target));
                    } else {
                        changeEndLoopToJump(visited, target, bb.getSub2());
                    }
                    // intended fall through
                case TYPE_IF:
                    if (bb.getSub1() == LOOP_END) {
                        bb.setSub1(bb.getControlFlowGraph().newJumpBasicBlock(bb, target));
                    } else {
                        changeEndLoopToJump(visited, target, bb.getSub1());
                    }
                    if (bb.getNext() == LOOP_END) {
                        bb.setNext(bb.getControlFlowGraph().newJumpBasicBlock(bb, target));
                    } else {
                        changeEndLoopToJump(visited, target, bb.getNext());
                    }
                    break;
                case TYPE_CONDITION_OR, TYPE_CONDITION_AND:
                    if (bb.getSub1() == LOOP_END) {
                        bb.setSub1(bb.getControlFlowGraph().newJumpBasicBlock(bb, target));
                    } else {
                        changeEndLoopToJump(visited, target, bb.getSub1());
                    }
                    if (bb.getSub2() == LOOP_END) {
                        bb.setSub2(bb.getControlFlowGraph().newJumpBasicBlock(bb, target));
                    } else {
                        changeEndLoopToJump(visited, target, bb.getSub2());
                    }
                    break;
                case TYPE_SWITCH:
                    if (bb.getNext() == LOOP_END) {
                        bb.setNext(bb.getControlFlowGraph().newJumpBasicBlock(bb, target));
                    } else {
                        changeEndLoopToJump(visited, target, bb.getNext());
                    }
                    // intended fall through
                case TYPE_SWITCH_DECLARATION:
                    for (SwitchCase switchCase : bb.getSwitchCases()) {
                        if (switchCase.getBasicBlock() == LOOP_END) {
                            switchCase.setBasicBlock(bb.getControlFlowGraph().newJumpBasicBlock(bb, target));
                        } else {
                            changeEndLoopToJump(visited, target, switchCase.getBasicBlock());
                        }
                    }
                    break;
            }
        }
    }

    /** @return true if the blocks which precede 'last' in the sequence hold statements only: the copy of such a block is complete */
    static boolean isPlainSequence(BasicBlock first, BasicBlock last) {
        BasicBlock block = first;

        while (block != last && block.getType() == TYPE_STATEMENTS) {
            block = block.getNext();
        }
        return block == last;
    }

    /** @return true if every block of the sequence, and of the 'if' it holds, is of a type which {@link #copyBlock} copies */
    static boolean isCopiableSequence(BasicBlock first, BasicBlock last) {
        BasicBlock block = first;

        while (block != last) {
            if (!isCopiable(block)) {
                return false;
            }
            block = block.getNext();
        }
        return isCopiable(last);
    }

    private static boolean isCopiable(BasicBlock block) {
        if (block == null || block.getIndex() < 0) {
            return block != null;
        }
        if (block.matchType(TYPE_STATEMENTS | TYPE_RETURN | TYPE_RETURN_VALUE | TYPE_THROW)) {
            return true;
        }
        if (block.matchType(TYPE_IF | TYPE_IF_ELSE)) {
            return isCopiableCondition(block.getCondition()) && isCopiableNested(block.getSub1()) && (block.getSub2() == null || isCopiableNested(block.getSub2()));
        }
        return false;
    }

    private static boolean isCopiableNested(BasicBlock first) {
        for (BasicBlock block = first; block != null && block.getIndex() >= 0; block = block.getNext()) {
            if (!isCopiable(block)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isCopiableCondition(BasicBlock condition) {
        if (condition == null || condition.getIndex() < 0) {
            return true;
        }
        if (!condition.matchType(TYPE_CONDITIONAL_BRANCH | TYPE_CONDITION | TYPE_CONDITION_AND | TYPE_CONDITION_OR | TYPE_CONDITION_TERNARY_OPERATOR)) {
            return false;
        }
        return isCopiableCondition(condition.getCondition()) && isCopiableCondition(condition.getSub1()) && isCopiableCondition(condition.getSub2());
    }

    /** @return a copy of the block, and of the blocks which it holds (the condition and the bodies of an 'if'): they are printed once each */
    private static BasicBlock copyBlock(BasicBlock block) {
        BasicBlock copy = block.getControlFlowGraph().newBasicBlock(block);

        if (block.matchType(TYPE_IF | TYPE_IF_ELSE)) {
            copy.setCondition(copyCondition(block.getCondition()));
            copy.setSub1(copyNested(block.getSub1()));
            if (block.getSub2() != null) {
                copy.setSub2(copyNested(block.getSub2()));
            }
        }
        return copy;
    }

    private static BasicBlock copyNested(BasicBlock first) {
        if (first == null || first.getIndex() < 0) {
            // (the end marker of an 'if' without body: it belongs to no graph and is shared)
            return first;
        }

        BasicBlock copy = copyBlock(first);
        BasicBlock previous = copy;

        for (BasicBlock block = first.getNext(); block != null && block.getIndex() >= 0; block = block.getNext()) {
            BasicBlock successor = copyBlock(block);

            successor.getPredecessors().add(previous);
            previous.setNext(successor);
            previous = successor;
        }
        return copy;
    }

    private static BasicBlock copyCondition(BasicBlock condition) {
        if (condition == null || condition.getIndex() < 0) {
            return condition;
        }

        BasicBlock copy = condition.getControlFlowGraph().newBasicBlock(condition);

        copy.setCondition(copyCondition(condition.getCondition()));
        copy.setSub1(copyCondition(condition.getSub1()));
        copy.setSub2(copyCondition(condition.getSub2()));
        return copy;
    }

    /** @return the first block of a copy of the sequence 'first' to 'last', which replaces 'first' as the successor of 'predecessor' */
    private static BasicBlock copySequence(BasicBlock predecessor, BasicBlock first, BasicBlock last) {
        BasicBlock copy = copyBlock(first);

        first.getPredecessors().remove(predecessor);
        copy.getPredecessors().add(predecessor);
        predecessor.setNext(copy);

        BasicBlock previous = copy;

        for (BasicBlock block = first; block != last; block = block.getNext()) {
            BasicBlock successor = copyBlock(block.getNext());
            successor.getPredecessors().add(previous);
            previous.setNext(successor);
            previous = successor;
        }
        return copy;
    }

    private static BasicBlock clone(BasicBlock bb, BasicBlock next) {
        BasicBlock clone = next.getControlFlowGraph().newBasicBlock(next.getType(), next.getFromOffset(), next.getToOffset());
        clone.setNext(END);
        clone.getPredecessors().add(bb);
        next.getPredecessors().remove(bb);
        bb.setNext(clone);
        return clone;
    }

    public ControlFlowGraph getControlFlowGraph() {
        return controlFlowGraph;
    }

    /**
     * A list of preferred implementations of reducers, ordered from the most preferred to the least preferred.
     * In case of failure, the next one in the list of preferred implementations is used.
     * @return
     */
    public static List<ControlFlowGraphReducer> getPreferredReducers() {
        List<ControlFlowGraphReducer> preferredReducers = new ArrayList<>();
        preferredReducers.add(new MinDepthCFGReducer(false));
        preferredReducers.add(new MinDepthCFGReducer(true));
        preferredReducers.add(new CmpDepthCFGReducer());
        preferredReducers.add(new SkippedMergeCFGReducer(false));
        preferredReducers.add(new SkippedMergeCFGReducer(true));
        preferredReducers.add(new SkippedMergeCFGReducer(false, true));
        preferredReducers.add(new SkippedMergeCFGReducer(true, true));
        preferredReducers.add(new SkippedMergeCFGReducer(false, false, false));
        preferredReducers.add(new SkippedMergeCFGReducer(true, false, false));
        preferredReducers.add(new SkippedMergeCFGReducer(false, false, true, true));
        preferredReducers.add(new SkippedMergeCFGReducer(true, false, true, true));
        preferredReducers.add(new DuplicateMergeCFGReducer());
        preferredReducers.add(new DuplicateMergeCFGReducer(true));
        return preferredReducers;
    }
}
