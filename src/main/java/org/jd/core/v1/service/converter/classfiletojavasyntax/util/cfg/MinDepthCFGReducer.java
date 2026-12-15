package org.jd.core.v1.service.converter.classfiletojavasyntax.util.cfg;

import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.ByteCodeUtil;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.ControlFlowGraphReducer;

import java.util.BitSet;

import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.GROUP_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITIONAL_BRANCH;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_GOTO_IN_TERNARY_OPERATOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_STATEMENTS;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_TRY;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_TRY_DECLARATION;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_TRY_ECLIPSE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_TRY_JSR;

/**
 * Primary control-flow graph reducer from original JD-Core, tried first in
 * {@link ControlFlowGraphReducer#getPreferredReducers()} (first with {@code preReduce = false},
 * then with {@code preReduce = true}).
 *
 * <p>Uses {@link ByteCodeUtil#getMinDepth(BasicBlock)} and bytecode offset ordering to keep
 * conditional and ternary reductions conservative and faithful to typical {@code javac}/ECJ
 * stack-balanced patterns. When it cannot reduce a method (or leaves unresolved jumps),
 * {@link CmpDepthCFGReducer} and the fallback reducers are tried next.</p>
 */
public class MinDepthCFGReducer extends ControlFlowGraphReducer {

    private final boolean preReduce;

    /**
     * @param preReduce {@code true} to run the pre-reduction pass ({@link #doPreReduce()})
     *                  before full CFG reduction; {@code false} to skip it
     */
    public MinDepthCFGReducer(boolean preReduce) {
        this.preReduce = preReduce;
    }

    @Override
    protected boolean needToUpdateConditionTernaryOperator(BasicBlock basicBlock, BasicBlock nextNext) {
        // The block which follows the ternary operator uses its value, and also the values which the block with the condition pushed before it
        // (the receiver 'this' of 'foo(a ? b : c, d)').
        // Either the merge block has a minimum stack depth of -1 (consumes one value beyond what it produces),
        // or the condition block leaves values on the stack that the merge block exactly consumes (+1 for the ternary result).
        return ByteCodeUtil.getMinDepth(nextNext) == -1
                || ByteCodeUtil.evalStackDepth(basicBlock) > 0 && ByteCodeUtil.evalStackDepth(basicBlock) + 1 == -ByteCodeUtil.evalStackDepth(nextNext);
    }

    @Override
    protected boolean needToUpdateCondition(BasicBlock basicBlock, BasicBlock nextNext) {
        // Matches nested ternary-in-condition shapes where 'nextNext' is itself a conditional branch
        // whose true/false arms converge on a single subsequent condition block with min-depth -2
        // (e.g. '(a ? b : c) && d' or chained boolean-valued ternaries).
        BasicBlock nextNextNext = nextNext.getNext();
        BasicBlock nextNextBranch = nextNext.getBranch();
        return nextNextNext.getType() == TYPE_GOTO_IN_TERNARY_OPERATOR
                && nextNextNext.getPredecessors().size() == 1
                && nextNextNext.getNext().matchType(TYPE_CONDITIONAL_BRANCH | TYPE_CONDITION)
                && nextNextBranch.matchType(TYPE_STATEMENTS | TYPE_GOTO_IN_TERNARY_OPERATOR)
                && nextNextNext.getNext() == nextNextBranch.getNext()
                && nextNextBranch.getPredecessors().size() == 1
                && nextNextNext.getNext().getPredecessors().size() == 2
                && ByteCodeUtil.getMinDepth(nextNextNext.getNext()) == -2;
    }

    @Override
    protected boolean needToCreateIf(BasicBlock branch, BasicBlock nextNext, int maxOffset) {
        // Only create a one-armed 'if' when the fall-through tail ('nextNext') precedes 'branch'
        // in bytecode order and has no other predecessors.
        return nextNext.getFromOffset() < branch.getFromOffset() && nextNext.getPredecessors().size() == 1;
    }

    @Override
    protected boolean needToCreateIfElse(BasicBlock branch, BasicBlock nextNext, BasicBlock branchNext) {
        // Create an 'if-else' only when 'nextNext' follows 'branch' and 'branchNext' already terminates
        // (GROUP_END), avoiding premature merges on open-ended else arms.
        return nextNext.getFromOffset() > branch.getFromOffset() && branchNext.matchType(GROUP_END);
    }

    @Override
    protected boolean reduceTryDeclaration(BitSet visited, BasicBlock basicBlock, BitSet jsrTargets) {
        // Guard against reducing a try-declaration that immediately wraps a loop whose body starts
        // with another try block, preserving nested try/loop structure.
        BasicBlock next = basicBlock.getNext();
        if (next != null && next.matchType(TYPE_LOOP)) {
            BasicBlock sub1 = next.getSub1();
            if (sub1 != null && sub1.matchType(TYPE_TRY|TYPE_TRY_JSR|TYPE_TRY_ECLIPSE|TYPE_TRY_DECLARATION)) {
                return false;
            }
        }
        return super.reduceTryDeclaration(visited, basicBlock, jsrTargets);
    }

    @Override
    public boolean doPreReduce() {
        return preReduce;
    }

    @Override
    public String getLabel() {
        return "Show Minimum-Depth Control Flow Graph";
    }
}
