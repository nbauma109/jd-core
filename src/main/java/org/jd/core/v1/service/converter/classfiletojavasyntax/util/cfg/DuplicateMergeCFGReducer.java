package org.jd.core.v1.service.converter.classfiletojavasyntax.util.cfg;

import org.apache.bcel.classfile.Method;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.ControlFlowGraph;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITIONAL_BRANCH;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_GOTO_IN_TERNARY_OPERATOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_RETURN;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_RETURN_VALUE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_STATEMENTS;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_SWITCH_DECLARATION;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_TERNARY_OPERATOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_THROW;

/**
 * Last-resort reducer, tried only after {@link MinDepthCFGReducer} and {@link CmpDepthCFGReducer} have both
 * failed the whole method. A labeled non-loop block with several {@code break label;} sites converging on
 * the same tail (e.g. joda-time's {@code DateTimeFormatterBuilder$TimeZoneOffset#parseInto}) leaves that
 * tail with more than one predecessor, which every construction heuristic in the base class requires
 * exactly one of, so those reducers report the method unreducible rather than risk a wrong guess.
 *
 * <p>For an unusually large conditional merge, ordinary statement merges are left alone on the first
 * construction attempt. If construction reaches a genuinely unreducible shared successor, the reducer records
 * that exact offset, rebuilds the graph, and detaches only that merge on the next attempt. Other methods retain
 * the established broad pre-split behavior. Statement/value continuations use a one-off jump stub, and
 * {@code StatementMaker} later renders the once-only continuation inside one synthetic label. Terminal shapes
 * ({@code TYPE_RETURN}, {@code TYPE_RETURN_VALUE}, {@code TYPE_THROW}) are duplicated because they have no
 * continuation to label.</p>
 *
 * <p>A single upfront pass cannot always predict every merge, though: construction can itself aggregate
 * several predecessors' worth of code into a single bigger construct, which can leave some other node
 * reachable from more than one place even though it had exactly one predecessor going in. So after a full,
 * apparently-successful construction, {@link #reduce(Method)} scans the result for any node still reachable
 * from more than one predecessor; if it finds one, it rebuilds the whole graph from scratch and retries,
 * remembering that offset so the next pre-pass also splits it. This repeats until either nothing is left
 * shared (success) or the same offset shows up shared twice in a row (no further progress possible, reported
 * unreducible exactly as before this reducer existed).</p>
 *
 * <p>The variant with {@code jumpToConditionalMerges} is tried last of all. It splits nothing up front: only the
 * merges which construction proved unreducible are detached, and a conditional merge (an 'if' which contains a
 * loop, say) is not copied into each predecessor but reached by a jump stub, so that its code is written once.
 * The first predecessor, in the order of the code, keeps the real link: it falls out of everything which
 * precedes the merge, while the other ones leave to it with a 'break' of a label.</p>
 *
 * <p>Because it only ever runs for methods the other two reducers already gave up on, none of this can regress
 * a method that was decompiling correctly.</p>
 */
public class DuplicateMergeCFGReducer extends CmpDepthCFGReducer {

    private static final int AUTOMATIC_SPLIT_TYPES = TYPE_RETURN | TYPE_RETURN_VALUE | TYPE_THROW | TYPE_TERNARY_OPERATOR;

    private final Set<Integer> forcedDuplicateOffsets = new HashSet<>();
    /** true to copy the statements which several blocks reach into each of them, instead of jumping to them: no 'break' or label is needed then */
    private final boolean duplicateStatementMerges;
    /** true to jump to a conditional merge which cannot be reduced, instead of copying it into each predecessor: its code (loops included) is then written once */
    private final boolean jumpToConditionalMerges;
    /** true to reach every merge of statements or conditions which several blocks reach by a jump, whatever the code around it: tried when nothing else gives a method without 'throw null' */
    private final boolean jumpToEveryMerge;
    private final Set<Integer> unreducibleOffsets = new HashSet<>();

    public DuplicateMergeCFGReducer() {
        this(false);
    }

    public DuplicateMergeCFGReducer(boolean duplicateStatementMerges) {
        this(duplicateStatementMerges, false);
    }

    public DuplicateMergeCFGReducer(boolean duplicateStatementMerges, boolean jumpToConditionalMerges) {
        this(duplicateStatementMerges, jumpToConditionalMerges, false);
    }

    public DuplicateMergeCFGReducer(boolean duplicateStatementMerges, boolean jumpToConditionalMerges, boolean jumpToEveryMerge) {
        this.duplicateStatementMerges = duplicateStatementMerges;
        this.jumpToConditionalMerges = jumpToConditionalMerges;
        this.jumpToEveryMerge = jumpToEveryMerge;
    }

    @Override
    public boolean reduce(Method method) {
        Set<Integer> forcedOffsets = new HashSet<>();

        while (true) {
            rebuildControlFlowGraph(method);

            ControlFlowGraph cfg = getControlFlowGraph();
            boolean deferStatementMerges = !duplicateStatementMerges && (jumpToConditionalMerges || hasLargeConditionalMerge(cfg));
            addEveryMerge(cfg, forcedOffsets);
            splitMultiPredecessorMerges(cfg, forcedOffsets, deferStatementMerges);

            BasicBlock start = cfg.getStart();
            BitSet jsrTargets = new BitSet();
            BitSet visited = new BitSet(cfg.getBasicBlocks().size());

            unreducibleOffsets.clear();
            if (!reduce(visited, start, jsrTargets)) {
                if (deferStatementMerges && forcedOffsets.addAll(unreducibleOffsets)) {
                    continue;
                }
                return false;
            }

            BasicBlock shared = findResidualSharedNode(cfg);

            if (shared == null) {
                return true;
            }
            if (!forcedOffsets.add(shared.getFromOffset())) {
                return false;
            }
        }

    }

    /**
     * Splits value/terminal merges plus the exact offsets identified by a failed or residual construction.
     * For a large conditional tail, ordinary statement merges are deferred until construction proves one is
     * unreducible; other methods keep the prior statement pre-splitting behavior.
     */
    private static boolean hasLargeConditionalMerge(ControlFlowGraph cfg) {
        return cfg.getBasicBlocks().stream()
                .anyMatch(basicBlock -> basicBlock.matchType(TYPE_CONDITIONAL_BRANCH)
                        && basicBlock.getPredecessors().size() > 10);
    }

    private void splitMultiPredecessorMerges(
            ControlFlowGraph cfg, Set<Integer> forcedOffsets, boolean deferStatementMerges) {
        int[] depths = null;

        for (BasicBlock target : new ArrayList<>(cfg.getBasicBlocks())) {
            boolean matchesNaturally = !jumpToConditionalMerges && (target.matchType(AUTOMATIC_SPLIT_TYPES)
                    || (!deferStatementMerges && target.matchType(TYPE_STATEMENTS)));
            boolean forced = forcedOffsets.contains(target.getFromOffset());

            if ((!matchesNaturally && !forced) || target.getPredecessors().size() <= 1
                    || target.getPredecessors().stream().anyMatch(p -> p.getType() == TYPE_GOTO_IN_TERNARY_OPERATOR)) {
                continue;
            }

            boolean duplicateEveryPredecessor = forcedDuplicateOffsets.contains(target.getFromOffset());

            boolean jumpToTarget = jumpToConditionalMerges && target.matchType(TYPE_CONDITIONAL_BRANCH)
                    && org.jd.core.v1.service.converter.classfiletojavasyntax.util.ByteCodeUtil.evalStackDepth(target) == 0;

            if (forced && !jumpToTarget && target.matchType(TYPE_CONDITIONAL_BRANCH)) {
                while (aggregateConditionalBranches(target)) {
                    // Normalize the branch before cloning its value flow.
                }
                if (!reduceConditionalBranch(target)) {
                    continue;
                }
            }

            List<BasicBlock> predecessors = new ArrayList<>(target.getPredecessors());
            if (jumpToConditionalMerges) {
                if (depths == null) {
                    depths = nestingDepths(cfg);
                }
                int[] nesting = depths;
                // the predecessor which is the least nested keeps its link to the merge: it leaves the code which precedes the merge as a whole, while the other ones leave to it with a 'break' of a label
                predecessors.sort(Comparator.comparingInt((BasicBlock predecessor) -> nesting[predecessor.getIndex()]).thenComparingInt(BasicBlock::getFromOffset));
            }
            int startIndex = duplicateEveryPredecessor ? 0 : 1;

            for (int i = startIndex; i < predecessors.size(); i++) {
                BasicBlock predecessor = predecessors.get(i);
                predecessor.replace(target, detachOneEdge(predecessor, target, duplicateEveryPredecessor, jumpToTarget));
            }
        }
    }

    /**
     * Finds a node still reachable from more than one predecessor after a fully successful construction -
     * a sign that some merge only became shared as a side effect of aggregating other code, rather than
     * being visible in the graph up front. Excludes the small set of immutable sentinel instances (loop/switch
     * exit markers, the bare 'return' singleton) that always report zero predecessors by design and are not
     * real merge points.
     */
    private static BasicBlock findResidualSharedNode(ControlFlowGraph cfg) {
        for (BasicBlock basicBlock : cfg.getBasicBlocks()) {
            if (basicBlock.getPredecessors().size() > 1) {
                return basicBlock;
            }
        }
        return null;
    }

    private BasicBlock detachOneEdge(BasicBlock predecessor, BasicBlock target, boolean forceDuplicate, boolean jumpToTarget) {
        if (!forceDuplicate && target.matchType(TYPE_STATEMENTS | TYPE_TERNARY_OPERATOR)
                && (!target.matchType(TYPE_STATEMENTS)
                        || !duplicateStatementMerges && org.jd.core.v1.service.converter.classfiletojavasyntax.util.ByteCodeUtil.evalStackDepth(target) == 0)) {
            return predecessor.getControlFlowGraph().newJumpBasicBlock(predecessor, target);
        }
        if (jumpToTarget) {
            return predecessor.getControlFlowGraph().newJumpBasicBlock(predecessor, target);
        }
        return duplicateForSinglePredecessor(predecessor, target);
    }

    private void addEveryMerge(ControlFlowGraph cfg, Set<Integer> forcedOffsets) {
        if (!jumpToEveryMerge || !forcedOffsets.isEmpty()) {
            return;
        }
        for (BasicBlock basicBlock : cfg.getBasicBlocks()) {
            if (basicBlock.getPredecessors().size() > 1 && basicBlock.matchType(TYPE_CONDITIONAL_BRANCH | TYPE_STATEMENTS)) {
                forcedOffsets.add(basicBlock.getFromOffset());
            }
        }
    }

    /** @return for each block (by its index) the number of conditions which it depends on: the conditional blocks and the switches which dominate it */
    private static int[] nestingDepths(ControlFlowGraph cfg) {
        List<BasicBlock> blocks = cfg.getBasicBlocks();
        BitSet[] dominators = computeDominators(cfg);
        BitSet conditions = new BitSet(dominators.length);

        for (BasicBlock block : blocks) {
            if (block.matchType(TYPE_CONDITIONAL_BRANCH | TYPE_SWITCH_DECLARATION)) {
                conditions.set(block.getIndex());
            }
        }

        int[] depths = new int[dominators.length];

        for (BasicBlock block : blocks) {
            BitSet dominating = (BitSet) dominators[block.getIndex()].clone();

            dominating.and(conditions);
            dominating.clear(block.getIndex());
            depths[block.getIndex()] = dominating.cardinality();
        }
        return depths;
    }

    /** @return for each block (by its index) the blocks which dominate it, itself included */
    private static BitSet[] computeDominators(ControlFlowGraph cfg) {
        List<BasicBlock> blocks = cfg.getBasicBlocks();
        int size = blocks.stream().mapToInt(BasicBlock::getIndex).max().orElse(-1) + 1;
        BitSet[] dominators = new BitSet[size];
        BitSet all = new BitSet(size);
        BasicBlock start = cfg.getStart();

        all.set(0, size);
        for (BasicBlock block : blocks) {
            dominators[block.getIndex()] = (BitSet) all.clone();
        }
        dominators[start.getIndex()] = new BitSet();
        dominators[start.getIndex()].set(start.getIndex());

        boolean changed = true;

        while (changed) {
            changed = false;
            for (BasicBlock block : blocks) {
                if (block != start && !block.getPredecessors().isEmpty()) {
                    BitSet updated = (BitSet) all.clone();

                    block.getPredecessors().forEach(predecessor -> updated.and(dominators[predecessor.getIndex()]));
                    updated.set(block.getIndex());
                    if (!updated.equals(dominators[block.getIndex()])) {
                        dominators[block.getIndex()] = updated;
                        changed = true;
                    }
                }
            }
        }
        return dominators;
    }

    @Override
    protected boolean reduceUnreducibleMerge(BasicBlock basicBlock, BasicBlock next, BasicBlock branch) {
        if (next.getPredecessors().size() > 1) {
            unreducibleOffsets.add(next.getFromOffset());
        }
        if (branch.getPredecessors().size() > 1) {
            unreducibleOffsets.add(branch.getFromOffset());
        }
        return false;
    }

    @Override
    public String getLabel() {
        return duplicateStatementMerges ? "Show Control Flow Graph with duplicated statements of the merge points"
                : "Show Control Flow Graph with duplicated unreducible merge points";
    }
}
