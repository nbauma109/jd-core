package org.jd.core.v1.service.converter.classfiletojavasyntax.util.cfg;

import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.ByteCodeUtil;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.ControlFlowGraphReducer;

/**
 * Secondary control-flow graph reducer from original JD-Core, tried after both passes of
 * {@link MinDepthCFGReducer} in {@link ControlFlowGraphReducer#getPreferredReducers()}.
 *
 * <p>Relaxes several of {@link MinDepthCFGReducer}'s constraints: it compares net stack depths
 * directly instead of checking {@link ByteCodeUtil#getMinDepth(BasicBlock)}, disables nested
 * ternary-in-condition merging ({@link #needToUpdateCondition}), allows one-armed {@code if}
 * creation up to {@code maxOffset}, and unconditionally permits {@code if-else} creation when
 * arms terminate differently.</p>
 */
public class CmpDepthCFGReducer extends ControlFlowGraphReducer {

    @Override
    protected boolean needToUpdateConditionTernaryOperator(BasicBlock basicBlock, BasicBlock nextNext) {
        // Accept a ternary operator whenever the net stack effect of 'basicBlock' plus the
        // 1-slot ternary result is exactly balanced by 'nextNext'.
        return ByteCodeUtil.evalStackDepth(basicBlock) + 1 == -ByteCodeUtil.evalStackDepth(nextNext);
    }

    @Override
    protected boolean needToUpdateCondition(BasicBlock basicBlock, BasicBlock nextNext) {
        // Nested condition-ternary updates are disabled in this fallback reducer.
        return false;
    }

    @Override
    protected boolean needToCreateIf(BasicBlock branch, BasicBlock nextNext, int maxOffset) {
        // Relaxed from 'nextNext < branch' to 'nextNext < maxOffset' when 'nextNext' has a single predecessor.
        return nextNext.getFromOffset() < maxOffset && nextNext.getPredecessors().size() == 1;
    }

    @Override
    protected boolean needToCreateIfElse(BasicBlock branch, BasicBlock nextNext, BasicBlock branchNext) {
        // Allow 'if-else' creation without requiring 'nextNext > branch' or 'branchNext' in GROUP_END.
        return true;
    }

    @Override
    public boolean doPreReduce() {
        // Skip the pre-reduction pass; this reducer relies on direct reduction only.
        return false;
    }

    @Override
    public String getLabel() {
        return "Show Compare-Depth Control Flow Graph";
    }
}
