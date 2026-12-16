/*
 * Copyright (c) 2008-2019 Emmanuel Dupuy.
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.ExceptionHandler;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.SwitchCase;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.ControlFlowGraph;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.Loop;
import org.jd.core.v1.util.DefaultList;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.apache.bcel.Const.MONITORENTER;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.GROUP_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.GROUP_SINGLE_SUCCESSOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.LOOP_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.LOOP_START;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITIONAL_BRANCH;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_GOTO;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_GOTO_IN_TERNARY_OPERATOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_INFINITE_GOTO;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_JUMP;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP_CONTINUE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP_START;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_RET;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_RETURN;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_RETURN_VALUE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_STATEMENTS;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_SWITCH_BREAK;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_SWITCH_DECLARATION;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_THROW;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_TRY_DECLARATION;

public final class ControlFlowGraphLoopReducer {
    /*
     * Limit for optional end-extension of a natural loop.
     * Larger tails are more likely to be unrelated post-loop code and can merge adjacent loops.
     */
    private static final int MAX_END_EXTENSION_BLOCKS = 3;
    /** The length of the byte code of the update of a loop ('i += 2', 'pos++'): a longer block is code of the loop */
    private static final int MAX_UPDATE_LENGTH = 8;

    private ControlFlowGraphLoopReducer() {
    }

    public static BitSet[] buildDominatorIndexes(ControlFlowGraph cfg) {
        List<BasicBlock> list = cfg.getBasicBlocks();
        int length = list.size();
        BitSet[] arrayOfDominatorIndexes = new BitSet[length];

        BitSet initial = new BitSet(length);
        initial.set(0);
        arrayOfDominatorIndexes[0] = initial;

        for (int i=0; i<length; i++) {
            initial = new BitSet(length);
            initial.flip(0, length);
            arrayOfDominatorIndexes[i] = initial;
        }

        initial = arrayOfDominatorIndexes[0];
        initial.clear();
        initial.set(0);

        boolean change;

        int index;
        BitSet dominatorIndexes;
        do {
            change = false;

            for (BasicBlock basicBlock : list) {
                index = basicBlock.getIndex();

                dominatorIndexes = arrayOfDominatorIndexes[index];

                initial = (BitSet)dominatorIndexes.clone();

                for (BasicBlock predecessorBB : basicBlock.getPredecessors()) {
                    dominatorIndexes.and(arrayOfDominatorIndexes[predecessorBB.getIndex()]);
                }

                dominatorIndexes.set(index);
                change |= ! initial.equals(dominatorIndexes);
            }
        } while (change);

        return arrayOfDominatorIndexes;
    }

    public static List<Loop> identifyNaturalLoops(ControlFlowGraph cfg, BitSet[] arrayOfDominatorIndexes) {
        List<BasicBlock> list = cfg.getBasicBlocks();
        int length = list.size();
        BitSet[] arrayOfMemberIndexes = new BitSet[length];
        // The blocks which reach each back edge, by the header: a header with several of them may be the one of a loop and of an inner loop
        List<BackEdge>[] backEdges = new List[length];

        BasicBlock current;
        BitSet dominatorIndexes;
        // Identify loop members
        for (int i=0; i<length; i++) {
            current = list.get(i);
            dominatorIndexes = arrayOfDominatorIndexes[i];

            switch (current.getType()) {
                case TYPE_CONDITIONAL_BRANCH:
                    int index = current.getBranch().getIndex();

                    if (index >= 0 && dominatorIndexes.get(index)) {
                        // 'branch' is a dominator -> Back edge found
                        arrayOfMemberIndexes[index] = searchLoopMemberIndexes(length, arrayOfMemberIndexes[index], current, current.getBranch());
                        addBackEdge(backEdges, index, length, current, current.getBranch());
                    }
                    // intended fall through
                case TYPE_STATEMENTS, TYPE_GOTO:
                    index = current.getNext().getIndex();

                    if (index >= 0 && dominatorIndexes.get(index)) {
                        // 'next' is a dominator -> Back edge found
                        arrayOfMemberIndexes[index] = searchLoopMemberIndexes(length, arrayOfMemberIndexes[index], current, current.getNext());
                        addBackEdge(backEdges, index, length, current, current.getNext());
                    }
                    break;
                case TYPE_SWITCH_DECLARATION:
                    for (SwitchCase switchCase : current.getSwitchCases()) {
                        index = switchCase.getBasicBlock().getIndex();

                        if (index >= 0 && dominatorIndexes.get(index)) {
                            // 'switchCase' is a dominator -> Back edge found
                            arrayOfMemberIndexes[index] = searchLoopMemberIndexes(length, arrayOfMemberIndexes[index], current, switchCase.getBasicBlock());
                            addBackEdge(backEdges, index, length, current, switchCase.getBasicBlock());
                        }
                    }
                    break;
            }
        }

        // Loops & 'try' statements
        for (int i=0; i<length; i++) {
            if (arrayOfMemberIndexes[i] != null) {
                BitSet memberIndexes = arrayOfMemberIndexes[i];
                int maxOffset = -1;

                for (int j=0; j<length; j++) {
                    if (memberIndexes.get(j)) {
                        int offset = list.get(j).getFromOffset();
                        if (maxOffset < offset) {
                            maxOffset = offset;
                        }
                    }
                }

                BasicBlock start = list.get(i);
                BitSet startDominatorIndexes = arrayOfDominatorIndexes[i];

                if (start.getType() == TYPE_TRY_DECLARATION && maxOffset != start.getFromOffset() && maxOffset < start.getExceptionHandlers().getFirst().getBasicBlock().getFromOffset()) {
                    // 'try' statement outside the loop
                    BasicBlock newStart = start.getNext();
                    Set<BasicBlock> newStartPredecessors = newStart.getPredecessors();

                    // Loop in 'try' statement
                    Iterator<BasicBlock> iterator = start.getPredecessors().iterator();

                    BasicBlock predecessor;
                    while (iterator.hasNext()) {
                        predecessor = iterator.next();

                        if (!startDominatorIndexes.get(predecessor.getIndex())) {
                            iterator.remove();
                            predecessor.replace(start, newStart);
                            newStartPredecessors.add(predecessor);
                        }
                    }

                    memberIndexes.clear(start.getIndex());
                    arrayOfMemberIndexes[newStart.getIndex()] = memberIndexes;
                    arrayOfMemberIndexes[i] = null;
                }
            }
        }

        // Build loops
        DefaultList<Loop> loops = new DefaultList<>();

        for (int i=0; i<length; i++) {
            if (arrayOfMemberIndexes[i] != null) {
                BitSet memberIndexes = arrayOfMemberIndexes[i];

                // Unoptimize loop
                BasicBlock start = list.get(i);
                BitSet startDominatorIndexes = arrayOfDominatorIndexes[i];

                BitSet searchZoneIndexes = new BitSet(length);
                searchZoneIndexes.or(startDominatorIndexes);
                searchZoneIndexes.flip(0, length);
                searchZoneIndexes.set(start.getIndex());

                if (start.getType() == TYPE_CONDITIONAL_BRANCH) {
                    if (start.getNext() != start &&
                        start.getBranch() != start &&
                        memberIndexes.get(start.getNext().getIndex()) &&
                        memberIndexes.get(start.getBranch().getIndex()))
                    {
                        // 'next' & 'branch' blocks are inside the loop -> Split loop ?
                        BitSet nextIndexes = new BitSet(length);
                        BitSet branchIndexes = new BitSet(length);

                        recursiveForwardSearchLoopMemberIndexes(nextIndexes, memberIndexes, start.getNext(), start);
                        recursiveForwardSearchLoopMemberIndexes(branchIndexes, memberIndexes, start.getBranch(), start);

                        BitSet commonMemberIndexes = (BitSet)nextIndexes.clone();
                        commonMemberIndexes.and(branchIndexes);

                        BitSet onlyLoopHeaderIndex = new BitSet(length);
                        onlyLoopHeaderIndex.set(i);

                        if (commonMemberIndexes.equals(onlyLoopHeaderIndex)) {
                            // Only 'start' is the common basic block -> Split loop
                            loops.add(makeLoop(list, start, searchZoneIndexes, memberIndexes));

                            branchIndexes.flip(0, length);
                            searchZoneIndexes.and(branchIndexes);
                            searchZoneIndexes.set(start.getIndex());

                            loops.add(makeLoop(list, start, searchZoneIndexes, nextIndexes));
                        } else {
                            loops.add(makeLoop(list, start, searchZoneIndexes, memberIndexes));
                        }
                    } else {
                        loops.add(makeLoop(list, start, searchZoneIndexes, memberIndexes));
                    }
                } else {
                    loops.add(makeLoop(list, start, searchZoneIndexes, memberIndexes, endNearerThanTheExitOfAnEnclosingLoop(list, start, memberIndexes, arrayOfMemberIndexes)));
                }

                // (the loop which has a condition is left by it: its 'continue' goes to the condition, and an inner loop has no header of its own)
                BitSet innerMemberIndexes = isLoopCondition(start, memberIndexes) ? null : innerLoopLeftByBreakOfNestedLoop(list, backEdges[i], memberIndexes, arrayOfMemberIndexes);

                if (innerMemberIndexes != null) {
                    BasicBlock innerEnd = uniqueExitToTheRestOfTheLoop(list, innerMemberIndexes, memberIndexes);
                    Loop innerLoop = makeLoop(list, start, searchZoneIndexes, innerMemberIndexes);

                    // The end which is searched is the one of the loop when the inner loop is left by a 'break' of both
                    if (innerEnd != null && (innerLoop.getEnd().getIndex() < 0 || !memberIndexes.get(innerLoop.getEnd().getIndex()))) {
                        innerLoop.setEnd(innerEnd);
                    }
                    Loop outerLoop = loops.getLast();
                    if (!innerLoop.getMembers().equals(outerLoop.getMembers()) || innerLoop.getEnd() != outerLoop.getEnd()) {
                        loops.add(innerLoop);
                    }
                }
            }
        }

        loops.sort(Comparator.comparing(Loop::getMemberCount));

        return loops;
    }

    /** The start of the loop is a condition which leaves the loop */
    private static boolean isLoopCondition(BasicBlock start, BitSet memberIndexes) {
        return start.getType() == TYPE_CONDITIONAL_BRANCH && (!memberIndexes.get(start.getNext().getIndex()) || !memberIndexes.get(start.getBranch().getIndex()));
    }

    /**
     * 'main: while (...) { tight: while (true) { ... if (...) break tight; ... if (...) break main; } ...code of main... }': the farthest exit of the loop
     * is the one of the enclosing loop (a 'break main'), not the end of this one, which is the code which follows it.
     *
     * @return the nearest exit of the loop, when its farthest exit is the exit of an enclosing loop, or null
     */
    private static BasicBlock endNearerThanTheExitOfAnEnclosingLoop(List<BasicBlock> list, BasicBlock start, BitSet loopIndexes, BitSet[] arrayOfMemberIndexes) {
        Set<BasicBlock> exits = new HashSet<>();

        for (int index = loopIndexes.nextSetBit(0); index >= 0; index = loopIndexes.nextSetBit(index + 1)) {
            for (BasicBlock successor : successorsOf(list.get(index))) {
                if (successor != null && successor.getIndex() >= 0 && !loopIndexes.get(successor.getIndex()) && !successor.matchType(GROUP_END) && successor.getFromOffset() > start.getFromOffset()) {
                    exits.add(successor);
                }
            }
        }
        if (exits.size() < 2) {
            return null;
        }
        BasicBlock farthest = Collections.max(exits, Comparator.comparingInt(BasicBlock::getFromOffset));

        if (!isExitOfAnEnclosingLoop(list, start, farthest, loopIndexes, arrayOfMemberIndexes)) {
            return null;
        }
        exits.remove(farthest);
        return Collections.min(exits, Comparator.comparingInt(BasicBlock::getFromOffset));
    }

    private static boolean isExitOfAnEnclosingLoop(List<BasicBlock> list, BasicBlock start, BasicBlock exit, BitSet loopIndexes, BitSet[] arrayOfMemberIndexes) {
        for (BitSet enclosing : arrayOfMemberIndexes) {
            if (enclosing != null && enclosing != loopIndexes && enclosing.get(start.getIndex()) && !enclosing.get(exit.getIndex())) {
                for (int index = enclosing.nextSetBit(0); index >= 0; index = enclosing.nextSetBit(index + 1)) {
                    if (successorsOf(list.get(index)).contains(exit)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** A back edge to the header of a loop, and the blocks which reach it without leaving the loop */
    private record BackEdge(BasicBlock source, BitSet memberIndexes) {
    }

    private static void addBackEdge(List<BackEdge>[] backEdges, int index, int length, BasicBlock source, BasicBlock header) {
        BitSet visited = new BitSet(length);

        recursiveBackwardSearchLoopMemberIndexes(visited, source, header);
        if (backEdges[index] == null) {
            backEdges[index] = new ArrayList<>();
        }
        backEdges[index].add(new BackEdge(source, visited));
    }

    /**
     * 'main: while (true) { ascii: while (true) { ... while (...) { if (...) break ascii; } } ... }': the loops have the same header. The inner one has
     * its own back edge: its blocks reach that one and not the others, and a 'break' of a loop nested in it goes to the blocks which follow it.
     *
     * @return the members of the inner loop, or null when the back edges are all of one loop (a 'continue' goes to the header too)
     */
    private static BitSet innerLoopLeftByBreakOfNestedLoop(List<BasicBlock> list, List<BackEdge> edges, BitSet loopIndexes, BitSet[] arrayOfMemberIndexes) {
        if (edges == null || edges.size() < 2) {
            return null;
        }
        for (BackEdge edge : edges) {
            BitSet inner = edge.memberIndexes();

            if (inner.cardinality() < loopIndexes.cardinality() && edges.stream().noneMatch(other -> other != edge && inner.get(other.source().getIndex()))
                    && isLeftByBreakOfNestedLoop(list, inner, loopIndexes, arrayOfMemberIndexes)) {
                return (BitSet) inner.clone();
            }
        }
        return null;
    }

    private static boolean isLeftByBreakOfNestedLoop(List<BasicBlock> list, BitSet inner, BitSet loopIndexes, BitSet[] arrayOfMemberIndexes) {
        for (BitSet nested : arrayOfMemberIndexes) {
            if (nested == null || nested == loopIndexes || nested.equals(inner)) {
                continue;
            }
            BitSet notInInner = (BitSet) nested.clone();

            notInInner.andNot(inner);
            if (notInInner.isEmpty() && leavesTheInnerLoop(list, nested, inner, loopIndexes)) {
                return true;
            }
        }
        return false;
    }

    /** The only block of the loop which the inner loop goes to when it is left (its other exits leave the loop too), or null */
    private static BasicBlock uniqueExitToTheRestOfTheLoop(List<BasicBlock> list, BitSet inner, BitSet loopIndexes) {
        BasicBlock exit = null;

        for (int index = inner.nextSetBit(0); index >= 0; index = inner.nextSetBit(index + 1)) {
            for (BasicBlock successor : successorsOf(list.get(index))) {
                if (successor != null && successor.getIndex() >= 0 && loopIndexes.get(successor.getIndex()) && !inner.get(successor.getIndex())) {
                    if (exit != null && exit != successor) {
                        return null;
                    }
                    exit = successor;
                }
            }
        }
        return exit;
    }

    private static List<BasicBlock> successorsOf(BasicBlock block) {
        List<BasicBlock> successors = new ArrayList<>();

        successors.add(block.getNext());
        successors.add(block.getBranch());
        for (SwitchCase switchCase : block.getSwitchCases()) {
            successors.add(switchCase.getBasicBlock());
        }
        return successors;
    }

    /** A block of the nested loop goes to a block of the loop which the inner loop does not have: it leaves both of them */
    private static boolean leavesTheInnerLoop(List<BasicBlock> list, BitSet nested, BitSet inner, BitSet loopIndexes) {
        for (int index = nested.nextSetBit(0); index >= 0; index = nested.nextSetBit(index + 1)) {
            for (BasicBlock successor : successorsOf(list.get(index))) {
                if (successor != null && successor.getIndex() >= 0 && loopIndexes.get(successor.getIndex()) && !inner.get(successor.getIndex())) {
                    return true;
                }
            }
        }
        return false;
    }

    private static BitSet searchLoopMemberIndexes(int length, BitSet memberIndexes, BasicBlock current, BasicBlock start) {
        BitSet visited = new BitSet(length);

        recursiveBackwardSearchLoopMemberIndexes(visited, current, start);

        if (memberIndexes == null) {
            return visited;
        }
        memberIndexes.or(visited);
        return memberIndexes;
    }

    private static void recursiveBackwardSearchLoopMemberIndexes(BitSet visited, BasicBlock current, BasicBlock start) {
        if (!visited.get(current.getIndex())) {
            visited.set(current.getIndex());

            if (current != start) {
                for (BasicBlock predecessor : current.getPredecessors()) {
                    recursiveBackwardSearchLoopMemberIndexes(visited, predecessor, start);
                }
            }
        }
    }

    /**
     * The code which is also reached from outside the loop (e.g. the tail which follows a 'break', or a 'return' shared with
     * the code which follows the loop) is not part of it, nor is what only follows that code.
     */
    private static void pruneSharedCode(Loop loop) {
        Set<BasicBlock> members = loop.getMembers();
        BasicBlock start = loop.getStart();

        Set<BasicBlock> removed = new HashSet<>();

        while (members.removeIf(member -> member != start && !members.containsAll(member.getPredecessors()) && removed.add(member))) {
            // Until nothing is left to remove
        }

        // The loop now stops where the code it shares begins, not after it
        Set<BasicBlock> frontier = removed.stream()
            .filter(block -> block.getPredecessors().stream().anyMatch(members::contains))
            .collect(Collectors.toSet());

        if (frontier.size() == 1) {
            loop.setEnd(frontier.iterator().next());
        }
    }

    private static Loop makeLoop(List<BasicBlock> list, BasicBlock start, BitSet searchZoneIndexes, BitSet memberIndexes) {
        return makeLoop(list, start, searchZoneIndexes, memberIndexes, null);
    }

    /** @param endOverride the end of the loop, when it is not the exit which is the farthest */
    private static Loop makeLoop(List<BasicBlock> list, BasicBlock start, BitSet searchZoneIndexes, BitSet memberIndexes, BasicBlock endOverride) {
        int length = list.size();
        int maxOffset = -1;

        for (int i=0; i<length; i++) {
            if (memberIndexes.get(i)) {
                int offset = checkMaxOffset(list.get(i));
                if (maxOffset < offset) {
                    maxOffset = offset;
                }
            }
        }

        // Extend members
        memberIndexes.clear();
        recursiveForwardSearchLoopMemberIndexes(memberIndexes, searchZoneIndexes, start, maxOffset);

        Set<BasicBlock> members = new HashSet<>(memberIndexes.cardinality());

        for (int i=0; i<length; i++) {
            if (memberIndexes.get(i)) {
                members.add(list.get(i));
            }
        }

        // Search 'end' block
        BasicBlock end = END;

        if (start.getType() == TYPE_CONDITIONAL_BRANCH) {
            // First, check natural 'end' blocks
            int index = start.getBranch().getIndex();
            if (!memberIndexes.get(index)) {
                end = start.getBranch();
            } else {
                index = start.getNext().getIndex();
                if (!memberIndexes.get(index)) {
                    end = start.getNext();
                }
            }
        }

        if (end == END) {
            // Not found, check all member blocks
            end = endOverride != null ? endOverride : searchEndBasicBlock(memberIndexes, maxOffset, members);

            if (end != END) {
                end = preferTheExitToTheEnclosingLoop(start, members, end);
            }

            // The update of an enclosing loop is not a tail of this one: when the inner loop is infinite and ends with a break, the update
            // of the outer 'for' is on the line of its header, which comes before the line of the break.
            if (!end.matchType(TYPE_END|TYPE_RETURN|TYPE_RETURN_VALUE|TYPE_LOOP_START|TYPE_LOOP_CONTINUE|TYPE_LOOP_END) &&
                end.getPredecessors().size() == 1 && !isUpdateOfEnclosingLoop(start, end) &&
                end.getPredecessors().iterator().next().getLastLineNumber() + 1 >= end.getFirstLineNumber())
            {
                Set<BasicBlock> set = new HashSet<>();
                /*
                 * 'set' is the candidate tail reachable from 'end' that still respects the loop search zone.
                 * If accepted, we fold this tail into the loop and recompute the loop end from that tail.
                 * If rejected, we keep the original members/end, preventing unrelated post-loop code from being absorbed.
                 *
                 * Why MAX_END_EXTENSION_BLOCKS == 3:
                 * This preserves short compiler-generated tails while avoiding broad merges observed on adjacent loops.
                 */
                if (recursiveForwardSearchLastLoopMemberIndexes(members, searchZoneIndexes, set, end, null, true) &&
                    set.size() <= MAX_END_EXTENSION_BLOCKS &&
                    allPredecessorsAccountedFor(members, set))
                {
                    members.addAll(set);

                    for (BasicBlock member : set) {
                        if (member.getIndex() >= 0) {
                            memberIndexes.set(member.getIndex());
                        }
                    }

                    end = searchEndBasicBlock(memberIndexes, maxOffset, set);
                }
            }
        }

        // Extend last member
        if (end != END) {
            Set<BasicBlock> m = new HashSet<>(members);
            Set<BasicBlock> set = new HashSet<>();
            // The code which follows the loop is not a tail of the loop, even if a 'break' of the loop jumps over its end to it
            Set<BasicBlock> afterTheLoop = reachableFrom(end, members);

            for (BasicBlock member : m) {
                if (member.getType() == TYPE_CONDITIONAL_BRANCH && member != start) {
                    set.clear();
                    if (recursiveForwardSearchLastLoopMemberIndexes(members, searchZoneIndexes, set, member.getNext(), end, true) && Collections.disjoint(set, afterTheLoop) && allPredecessorsAccountedFor(members, set)) {
                        members.addAll(set);
                    }
                    set.clear();
                    if (recursiveForwardSearchLastLoopMemberIndexes(members, searchZoneIndexes, set, member.getBranch(), end, true) && Collections.disjoint(set, afterTheLoop) && allPredecessorsAccountedFor(members, set)) {
                        members.addAll(set);
                    }
                } else if (member.getType() == TYPE_SWITCH_DECLARATION) {
                    for (SwitchCase switchCase : member.getSwitchCases()) {
                        set.clear();
                        if (recursiveForwardSearchLastLoopMemberIndexes(members, searchZoneIndexes, set, switchCase.getBasicBlock(), end, true) && Collections.disjoint(set, afterTheLoop) && allPredecessorsAccountedFor(members, set)) {
                            members.addAll(set);
                        }
                    }
                }
            }
        }

        return new Loop(start, members, end);
    }


    /** The blocks which can be reached from the block, the block included, without going through the blocks to avoid (the loop which is back reached by an enclosing loop) */
    private static Set<BasicBlock> reachableFrom(BasicBlock start, Set<BasicBlock> toAvoid) {
        Set<BasicBlock> reached = new HashSet<>();
        Deque<BasicBlock> todo = new ArrayDeque<>();

        todo.push(start);
        while (!todo.isEmpty()) {
            BasicBlock current = todo.pop();

            if (current != null && !toAvoid.contains(current) && !current.matchType(TYPE_END|TYPE_LOOP_START|TYPE_LOOP_CONTINUE|TYPE_LOOP_END|TYPE_SWITCH_BREAK) && reached.add(current)) {
                todo.push(current.getNext());
                todo.push(current.getBranch());
                current.getSwitchCases().forEach(switchCase -> todo.push(switchCase.getBasicBlock()));
                current.getExceptionHandlers().forEach(handler -> todo.push(handler.getBasicBlock()));
            }
        }
        return reached;
    }

    /**
     * A loop without condition ('while (true)') which is left by a 'break' to the code which follows it in an enclosing loop, and by a
     * 'break' of this enclosing loop (to a block shared by several exits): the farthest exit is not the 'end' of this loop, it is the
     * 'break' of the enclosing loop. The 'end' is the code which goes on with the enclosing loop.
     */
    private static BasicBlock preferTheExitToTheEnclosingLoop(BasicBlock start, Set<BasicBlock> members, BasicBlock end) {
        if (end.getPredecessors().size() < 2) {
            return end;
        }

        int startOffset = start.getFromOffset();

        for (BasicBlock member : members) {
            if (member.getType() == TYPE_CONDITIONAL_BRANCH) {
                BasicBlock exit = searchExitToTheEnclosingLoop(members, end, member.getNext(), startOffset);

                if (exit == null) {
                    exit = searchExitToTheEnclosingLoop(members, end, member.getBranch(), startOffset);
                }
                if (exit != null) {
                    return exit;
                }
            }
        }

        return end;
    }

    private static BasicBlock searchExitToTheEnclosingLoop(Set<BasicBlock> members, BasicBlock end, BasicBlock exit, int startOffset) {
        if (exit == end || members.contains(exit) || exit.getPredecessors().size() != 1 || !exit.matchType(GROUP_SINGLE_SUCCESSOR)) {
            return null;
        }

        BasicBlock current = exit;

        for (int i = 0; i < MAX_END_EXTENSION_BLOCKS && current.matchType(GROUP_SINGLE_SUCCESSOR); i++) {
            BasicBlock next = current.getNext();

            if (next.getFromOffset() < startOffset
             || next.getType() == TYPE_CONDITIONAL_BRANCH && next.getBranch().getFromOffset() < startOffset) {
                return exit;
            }
            if (next.getPredecessors().size() != 1) {
                return null;
            }
            current = next;
        }

        return null;
    }

    /**
     * 'while (off &lt; max) { ... if (c &gt;= 0x80) break; ... } continue outer;': the condition goes on with the enclosing loop, and the 'break' goes to code
     * which follows in this one (it cannot be written after the loop, where both would go): the loop is left by the 'break', and the condition is
     * a 'continue' of the enclosing loop.
     */
    private static BasicBlock preferTheExitWhichTheCodeFollows(Loop loop, List<Loop> loops, BasicBlock end) {
        BasicBlock start = loop.getStart();
        Set<BasicBlock> members = loop.getMembers();

        if (end != null && end != END && isUpdateOfEnclosingLoop(start, end)) {
            BasicBlock exit = searchOtherExit(members, end);

            // (the code which follows is a part of the enclosing loop: the 'break' of this loop is not one of the enclosing loop)
            if (exit != null && !exit.matchType(GROUP_END) && exit.getFromOffset() > start.getFromOffset() && exit.getPredecessors().size() > 1 && (!isUpdateOfEnclosingLoop(start, exit) || isCodeBeforeTheConditionOfADoWhile(exit, end))
                    && loops.stream().anyMatch(other -> other != loop && other.getMembers().contains(start) && other.getMembers().contains(exit))) {
                return exit;
            }
        }
        return end;
    }

    private static BasicBlock searchEndBasicBlock(BitSet memberIndexes, int maxOffset, Set<BasicBlock> members) {
        BasicBlock end = END;

        for (BasicBlock member : members) {
            switch (member.getType()) {
                case TYPE_CONDITIONAL_BRANCH:
                    BasicBlock bb = member.getBranch();
                    if (!memberIndexes.get(bb.getIndex()) && maxOffset < bb.getFromOffset()) {
                        end = bb;
                        maxOffset = bb.getFromOffset();
                        break;
                    }
                    // intended fall through
                case TYPE_STATEMENTS, TYPE_GOTO:
                    bb = member.getNext();
                    if (!memberIndexes.get(bb.getIndex()) && maxOffset < bb.getFromOffset()) {
                        end = bb;
                        maxOffset = bb.getFromOffset();
                    }
                    break;
                case TYPE_SWITCH_DECLARATION:
                    for (SwitchCase switchCase : member.getSwitchCases()) {
                        bb = switchCase.getBasicBlock();
                        if (!memberIndexes.get(bb.getIndex()) && maxOffset < bb.getFromOffset()) {
                            end = bb;
                            maxOffset = bb.getFromOffset();
                        }
                    }
                    break;
                case TYPE_TRY_DECLARATION:
                    bb = member.getNext();
                    if (!memberIndexes.get(bb.getIndex()) && maxOffset < bb.getFromOffset()) {
                        end = bb;
                        maxOffset = bb.getFromOffset();
                    }
                    for (ExceptionHandler exceptionHandler : member.getExceptionHandlers()) {
                        bb = exceptionHandler.getBasicBlock();
                        if (!memberIndexes.get(bb.getIndex()) && maxOffset < bb.getFromOffset()) {
                            end = bb;
                            maxOffset = bb.getFromOffset();
                        }
                    }
                    break;
            }
        }

        return end;
    }

    private static int checkMaxOffset(BasicBlock basicBlock) {
        int maxOffset = basicBlock.getFromOffset();
        int offset;

        if (basicBlock.getType() == TYPE_TRY_DECLARATION) {
            for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
                if (exceptionHandler.getInternalThrowableName() == null) {
                    // Search throw block
                    offset = checkThrowBlockOffset(exceptionHandler.getBasicBlock());
                } else {
                    offset = checkSynchronizedBlockOffset(exceptionHandler.getBasicBlock());
                }
                if (maxOffset < offset) {
                    maxOffset = offset;
                }
            }
        } else if (basicBlock.getType() == TYPE_SWITCH_DECLARATION) {
            BasicBlock previousBB = findPrevBB(basicBlock);
            if (previousBB != null) {
                offset = checkSynchronizedBlockOffset(previousBB);
                if (maxOffset < offset) {
                    maxOffset = offset;
                }
            }
        }

        return maxOffset;
    }

    private static BasicBlock findPrevBB(BasicBlock basicBlock) {
        BasicBlock lastBB = null;
        BasicBlock previousBB = null;

        BasicBlock bb;
        for (SwitchCase switchCase : basicBlock.getSwitchCases()) {
            bb = switchCase.getBasicBlock();
            if (lastBB == null || lastBB.getFromOffset() < bb.getFromOffset()) {
                previousBB = lastBB;
                lastBB = bb;
            }
        }
        return previousBB;
    }

    private static int checkSynchronizedBlockOffset(BasicBlock basicBlock) {
        if (basicBlock.getNext().getType() == TYPE_TRY_DECLARATION && ByteCodeUtil.getLastOpcode(basicBlock) == MONITORENTER) {
            return checkThrowBlockOffset(basicBlock.getNext().getExceptionHandlers().getFirst().getBasicBlock());
        }

        return basicBlock.getFromOffset();
    }

    private static int checkThrowBlockOffset(BasicBlock basicBlock) {
        int offset = basicBlock.getFromOffset();
        BitSet watchdog = new BitSet();

        while (!basicBlock.matchType(GROUP_END) && !watchdog.get(basicBlock.getIndex())) {
            watchdog.set(basicBlock.getIndex());
            basicBlock = basicBlock.getNext();
        }

        if (basicBlock.getType() == TYPE_THROW) {
            return basicBlock.getFromOffset();
        }

        return offset;
    }

    private static void recursiveForwardSearchLoopMemberIndexes(BitSet visited, BitSet searchZoneIndexes, BasicBlock current, BasicBlock target) {
        if (!current.matchType(GROUP_END) && !visited.get(current.getIndex()) && searchZoneIndexes.get(current.getIndex())) {
            visited.set(current.getIndex());

            if (current != target) {
                recursiveForwardSearchLoopMemberIndexes(visited, searchZoneIndexes, current.getNext(), target);
                recursiveForwardSearchLoopMemberIndexes(visited, searchZoneIndexes, current.getBranch(), target);

                for (SwitchCase switchCase : current.getSwitchCases()) {
                    recursiveForwardSearchLoopMemberIndexes(visited, searchZoneIndexes, switchCase.getBasicBlock(), target);
                }

                for (ExceptionHandler exceptionHandler : current.getExceptionHandlers()) {
                    recursiveForwardSearchLoopMemberIndexes(visited, searchZoneIndexes, exceptionHandler.getBasicBlock(), target);
                }

                if (current.getType() == TYPE_GOTO_IN_TERNARY_OPERATOR) {
                    visited.set(current.getNext().getIndex());
                }
            }
        }
    }

    private static void recursiveForwardSearchLoopMemberIndexes(BitSet visited, BitSet searchZoneIndexes, BasicBlock current, int maxOffset) {
        if (!current.matchType(TYPE_END|TYPE_LOOP_START|TYPE_LOOP_CONTINUE|TYPE_LOOP_END|TYPE_SWITCH_BREAK) &&
            !visited.get(current.getIndex()) &&
            searchZoneIndexes.get(current.getIndex()) &&
            current.getFromOffset() <= maxOffset)
        {
            visited.set(current.getIndex());

            recursiveForwardSearchLoopMemberIndexes(visited, searchZoneIndexes, current.getNext(), maxOffset);
            recursiveForwardSearchLoopMemberIndexes(visited, searchZoneIndexes, current.getBranch(), maxOffset);

            for (SwitchCase switchCase : current.getSwitchCases()) {
                recursiveForwardSearchLoopMemberIndexes(visited, searchZoneIndexes, switchCase.getBasicBlock(), maxOffset);
            }

            for (ExceptionHandler exceptionHandler : current.getExceptionHandlers()) {
                recursiveForwardSearchLoopMemberIndexes(visited, searchZoneIndexes, exceptionHandler.getBasicBlock(), maxOffset);
            }

            if (current.getType() == TYPE_GOTO_IN_TERNARY_OPERATOR) {
                visited.set(current.getNext().getIndex());
            }
        }
    }

    /** @param allPaths every path from the block has to end in the tail: the code which goes back to the loop with one of them is not a tail */
    private static boolean recursiveForwardSearchLastLoopMemberIndexes(Set<BasicBlock> members, BitSet searchZoneIndexes, Set<BasicBlock> set, BasicBlock current, BasicBlock end, boolean allPaths) {
        if (current == end || members.contains(current) || set.contains(current)) {
            return true;
        }
        if (current.matchType(GROUP_SINGLE_SUCCESSOR)) {
            if (!inSearchZone(current.getNext(), searchZoneIndexes) || !predecessorsInSearchZone(current, searchZoneIndexes)) {
                searchZoneIndexes.clear(current.getIndex());
                return true;
            }
            set.add(current);
            return recursiveForwardSearchLastLoopMemberIndexes(members, searchZoneIndexes, set, current.getNext(), end, allPaths);
        }
        if (current.getType() == TYPE_CONDITIONAL_BRANCH) {
            if (!inSearchZone(current.getNext(), searchZoneIndexes) || !inSearchZone(current.getBranch(), searchZoneIndexes) || !predecessorsInSearchZone(current, searchZoneIndexes)) {
                searchZoneIndexes.clear(current.getIndex());
                return true;
            }
            set.add(current);
            boolean nextResult = recursiveForwardSearchLastLoopMemberIndexes(members, searchZoneIndexes, set, current.getNext(), end, allPaths);
            boolean branchResult = recursiveForwardSearchLastLoopMemberIndexes(members, searchZoneIndexes, set, current.getBranch(), end, allPaths);

            return allPaths ? nextResult && branchResult : nextResult || branchResult;
        }
        if (current.matchType(GROUP_END)) {
            if (!predecessorsInSearchZone(current, searchZoneIndexes)) {
                if (current.getIndex() >= 0) {
                    searchZoneIndexes.clear(current.getIndex());
                }
            } else {
                set.add(current);
            }
            return true;
        }

        return false;
    }

    /**
     * 'set' is only a genuine "short compiler-generated tail" exclusive to this loop if every block in it has
     * all of its predecessors accounted for by 'members' (already established) or 'set' itself (discovered by
     * this same search). A block with a predecessor outside both is a merge point shared with code outside
     * this loop instead (e.g. the common continuation after an if/else-if chain that this loop is just one
     * branch of); folding 'set' in would wrongly claim that block - and everything reachable from it - as
     * exclusive to this loop.
     *
     * <p>Checked once against the fully-discovered 'set', not inline during the forward search: a DFS that
     * reaches a join via one sibling branch before another has fully explored the join's other incoming
     * branch would otherwise see that branch's blocks as "not yet known" even though they belong to the very
     * same candidate tail - a false rejection driven purely by traversal order.</p>
     */
    private static boolean allPredecessorsAccountedFor(Set<BasicBlock> members, Set<BasicBlock> set) {
        for (BasicBlock basicBlock : set) {
            for (BasicBlock predecessor : basicBlock.getPredecessors()) {
                if (!members.contains(predecessor) && !set.contains(predecessor)) {
                    return false;
                }
            }
        }

        return true;
    }

    private static boolean predecessorsInSearchZone(BasicBlock basicBlock, BitSet searchZoneIndexes) {
        Set<BasicBlock> predecessors = basicBlock.getPredecessors();

        for (BasicBlock predecessor : predecessors) {
            if (!inSearchZone(predecessor, searchZoneIndexes)) {
                return false;
            }
        }

        return true;
    }

    private static boolean inSearchZone(BasicBlock basicBlock, BitSet searchZoneIndexes) {
        return basicBlock.matchType(TYPE_END|TYPE_RETURN|TYPE_RET|TYPE_LOOP_END|TYPE_LOOP_START|TYPE_INFINITE_GOTO|TYPE_JUMP) || searchZoneIndexes.get(basicBlock.getIndex());
    }

    /** The block is written after the body of the loop, not in it ('continue outer' in the body of the loop is not this) */
    private static boolean isAfterTheMembers(Set<BasicBlock> members, BasicBlock basicBlock) {
        return members.stream().allMatch(member -> member.getToOffset() <= basicBlock.getFromOffset());
    }

    /**
     * The blocks go on with a block before the start of the loop: they continue an enclosing loop ('spread++' then the next iteration of
     * the outer loop), they are not part of this one.
     */
    private static boolean goesBackBefore(Set<BasicBlock> blocks, BasicBlock start) {
        int startOffset = start.getFromOffset();

        for (BasicBlock block : blocks) {
            if (block.matchType(GROUP_SINGLE_SUCCESSOR) && block.getNext().getFromOffset() < startOffset
                || block.getType() == TYPE_CONDITIONAL_BRANCH && (block.getNext().getFromOffset() < startOffset || block.getBranch().getFromOffset() < startOffset)) {
                return true;
            }
        }
        return false;
    }

    /**
     * @return true if 'basicBlock' goes back to a loop which encloses the loop starting at 'start': either directly (the
     *         condition of the enclosing loop is at its start, e.g. javac) or through the condition of the enclosing loop which
     *         follows it (e.g. ECJ), or if it is the condition of an enclosing 'do ... while'
     */
    private static boolean isUpdateOfEnclosingLoop(BasicBlock start, BasicBlock basicBlock) {
        int startOffset = start.getFromOffset();

        if (basicBlock.getType() == TYPE_CONDITIONAL_BRANCH) {
            // The condition of an enclosing 'do ... while'
            return basicBlock.getBranch().getFromOffset() < startOffset || basicBlock.getNext().getFromOffset() < startOffset;
        }
        if (!basicBlock.matchType(GROUP_SINGLE_SUCCESSOR)) {
            return false;
        }

        BasicBlock next = basicBlock.getNext();

        return next.getFromOffset() < startOffset
            || next.getType() == TYPE_CONDITIONAL_BRANCH && next.getBranch().getFromOffset() < startOffset;
    }

    /** The code of an enclosing 'do ... while' which comes before its condition, which a 'continue' of the enclosing loop skips: it is not the update of a 'for' */
    private static boolean isCodeBeforeTheConditionOfADoWhile(BasicBlock exit, BasicBlock condition) {
        return condition.getType() == TYPE_CONDITIONAL_BRANCH && exit.getType() == TYPE_STATEMENTS && exit.getNext() == condition;
    }

    /** @return a successor of the members, other than 'end', which is not a member, or null */
    private static BasicBlock searchOtherExit(Set<BasicBlock> members, BasicBlock end) {
        for (BasicBlock member : members) {
            BasicBlock exit = null;

            if (member.matchType(GROUP_SINGLE_SUCCESSOR)) {
                exit = otherExit(members, end, member.getNext());
            } else if (member.getType() == TYPE_CONDITIONAL_BRANCH) {
                exit = otherExit(members, end, member.getNext());
                if (exit == null) {
                    exit = otherExit(members, end, member.getBranch());
                }
            } else if (member.getType() == TYPE_SWITCH_DECLARATION) {
                exit = otherExitOfASwitch(members, end, member);
            }
            if (exit != null) {
                return exit;
            }
        }

        return null;
    }

    private static BasicBlock otherExitOfASwitch(Set<BasicBlock> members, BasicBlock end, BasicBlock switchBlock) {
        for (SwitchCase switchCase : switchBlock.getSwitchCases()) {
            BasicBlock exit = otherExit(members, end, switchCase.getBasicBlock());

            if (exit != null) {
                return exit;
            }
        }
        return null;
    }

    private static BasicBlock otherExit(Set<BasicBlock> members, BasicBlock end, BasicBlock successor) {
        return successor != end && !members.contains(successor) ? successor : null;
    }

    /**
     * The loop is left by a 'return' (the code which follows the outer loop) and by the update of the outer loop, which is written after the
     * loop but before that 'return': the loop ends where the outer loop goes on, and the 'return' stays in the loop.
     */
    private static boolean isReturnKeptBeforeTheUpdateOfTheOuterLoop(BasicBlock start, Set<BasicBlock> members, BasicBlock end, BasicBlock newEnd) {
        return newEnd.matchType(GROUP_SINGLE_SUCCESSOR) && newEnd.getNext().getFromOffset() < start.getFromOffset()
            && end.matchType(TYPE_RETURN|TYPE_RETURN_VALUE|TYPE_THROW) && !goesBackBefore(Set.of(end), start) && isAfterTheMembers(members, newEnd);
    }

    private static BasicBlock recheckEndBlock(Loop loop, BasicBlock start, Set<BasicBlock> members, BasicBlock end) {
        if (!members.containsAll(end.getPredecessors())) {
            return end;
        }

        // Search new 'end' block
        BasicBlock newEnd = searchOtherExit(members, end);

        if (newEnd == null) {
            return end;
        }

        if (end.getFromOffset() >= newEnd.getFromOffset()) {
            if (isReturnKeptBeforeTheUpdateOfTheOuterLoop(start, members, end, newEnd)) {
                members.add(end);
                loop.setExitKept(end);
                return newEnd;
            }
            return end;
        }

        // The other exit goes back to an enclosing loop (the update of the enclosing loop, i.e. 'continue outer'): the 'end'
        // block follows the loop, it is not part of it. A 'return' or a 'throw' is kept in the loop when the update is copied by
        // several jumps (it is inlined before each 'continue'), unless the loop goes back to the condition of a 'do ... while'.
        if (isUpdateOfEnclosingLoop(start, newEnd)
         && (newEnd.getType() == TYPE_CONDITIONAL_BRANCH || !end.matchType(TYPE_RETURN|TYPE_RETURN_VALUE|TYPE_THROW) || newEnd.getPredecessors().size() < 2)) {
            return end;
        }

        // Replace 'end' block
        if (!end.matchType(TYPE_RETURN|TYPE_RETURN_VALUE|TYPE_THROW) && (!end.matchType(GROUP_SINGLE_SUCCESSOR) || end.getNext() != newEnd)) {
            return end;
        }
        members.add(end);
        return newEnd;
    }

    /** The 'end' of the loops which contain this one: 'break READ_LOOP' of a loop which is nested in an infinite one jumps to its 'end' */
    private static Set<BasicBlock> endsOfEnclosingLoops(Loop loop, List<Loop> loops) {
        Set<BasicBlock> ends = new HashSet<>();

        for (Loop other : loops) {
            if (other != loop && other.getEnd() != null && other.getEnd() != END && other.getMembers().contains(loop.getStart()) && !other.getMembers().contains(other.getEnd())) {
                ends.add(other.getEnd());
            }
        }
        return ends;
    }

    /** The start of the loops which contain this one: a 'continue' of such a loop goes to it */
    private static Set<BasicBlock> startsOfEnclosingLoops(Loop loop, List<Loop> loops) {
        Set<BasicBlock> starts = new HashSet<>();

        for (Loop other : loops) {
            if (other != loop && other.getStart() != loop.getStart() && other.getMembers().contains(loop.getStart())) {
                starts.add(other.getStart());
            }
        }
        return starts;
    }

    private static void jumpToEndOfEnclosingLoop(BasicBlock block, Set<BasicBlock> members, BasicBlock end, Set<BasicBlock> endsOfEnclosingLoops, Set<BasicBlock> startsOfEnclosingLoops) {
        BasicBlock current = block;

        for (int i = 0; i < MAX_END_EXTENSION_BLOCKS && current != null && !members.contains(current) && current.getPredecessors().size() == 1 && current.matchType(GROUP_SINGLE_SUCCESSOR); i++) {
            BasicBlock next = current.getNext();

            if (next == end) {
                // (the loop goes on with the same code when it is left: a 'break' is enough)
                return;
            }
            // (a block which is only the update of an enclosing 'for' is the header of the loop, not a statement before a 'continue')
            if (endsOfEnclosingLoops.contains(next) || startsOfEnclosingLoops.contains(next) && current.getToOffset() - current.getFromOffset() > MAX_UPDATE_LENGTH) {
                current.setNext(next.getControlFlowGraph().newJumpBasicBlock(current, next));
                return;
            }
            current = next;
        }
    }

    /**
     * The jump of a member to the code which follows the loop. The update of an enclosing loop which no code falls into (the body of the enclosing
     * loop never goes on to it: it is only reached by 'continue') is not written once and jumped to: each 'continue' is preceded by a copy of it,
     * as when the body is written, or the 'continue' of this loop would skip it.
     */
    private static BasicBlock jumpTo(BasicBlock start, BasicBlock member, BasicBlock target) {
        if (!isUpdateReachedByJumpsOnly(start, target)) {
            return target.getControlFlowGraph().newJumpBasicBlock(member, target);
        }

        BasicBlock update = target.getControlFlowGraph().newBasicBlock(target);

        target.getPredecessors().remove(member);
        update.getPredecessors().add(member);
        update.setNext(target.getControlFlowGraph().newJumpBasicBlock(update, target.getNext()));
        return update;
    }

    /** @return true if a block from before the body of the loop reaches the block which goes back to it: the loop is entered by its condition ('for', 'while') */
    private static boolean isEnteredBeforeItsBody(BasicBlock condition) {
        int bodyStart = condition.getFromOffset();

        if (condition.getType() == TYPE_CONDITIONAL_BRANCH) {
            bodyStart = Math.min(bodyStart, Math.min(condition.getNext().getFromOffset(), condition.getBranch().getFromOffset()));
        }
        for (BasicBlock predecessor : condition.getPredecessors()) {
            if (predecessor.getFromOffset() < bodyStart) {
                return true;
            }
        }
        return false;
    }

    private static boolean isUpdateReachedByJumpsOnly(BasicBlock start, BasicBlock target) {
        if (target.getType() != TYPE_STATEMENTS || target.getToOffset() - target.getFromOffset() > MAX_UPDATE_LENGTH || !isUpdateOfEnclosingLoop(start, target)) {
            return false;
        }
        if (!isEnteredBeforeItsBody(target.getNext())) {
            // (the code before the condition of a 'do ... while' goes on to a condition which only the loop reaches: it is not an update)
            return false;
        }
        for (BasicBlock predecessor : target.getPredecessors()) {
            // (the code of the loop which goes on to it, or an exit of a nested loop, leaves no 'continue' to copy it before)
            if (predecessor.getType() != TYPE_CONDITIONAL_BRANCH || predecessor.getToOffset() == target.getFromOffset()) {
                return false;
            }
        }
        return true;
    }

    private static BasicBlock reduceLoop(Loop loop, List<Loop> loops) {
        BasicBlock start = loop.getStart();
        Set<BasicBlock> members = loop.getMembers();
        BasicBlock end = loop.getEnd();
        int toOffset = start.getToOffset();

        // Recheck 'end' block
        end = recheckEndBlock(loop, start, members, end);
        end = preferTheExitWhichTheCodeFollows(loop, loops, end);
        BasicBlock consumer = removeTheConsumerOfTheValueOfASwitch(members, end);

        // The code which follows an enclosing loop is reached by a 'break' of that loop, even when it is reached from this loop only
        Set<BasicBlock> endsOfEnclosingLoops = endsOfEnclosingLoops(loop, loops);

        // Build new basic block for loop
        BasicBlock loopBB = start.getControlFlowGraph().newBasicBlock(TYPE_LOOP, start.getFromOffset(), start.getToOffset());

        // Update predecessors
        Iterator<BasicBlock> startPredecessorIterator = start.getPredecessors().iterator();

        BasicBlock predecessor;
        while (startPredecessorIterator.hasNext()) {
            predecessor = startPredecessorIterator.next();

            if (!members.contains(predecessor)) {
                predecessor.replace(start, loopBB);
                loopBB.getPredecessors().add(predecessor);
                startPredecessorIterator.remove();
            }
        }

        loopBB.setSub1(start);

        // Set LOOP_START, LOOP_END and TYPE_JUMP
        for (BasicBlock member : members) {
            if (member.matchType(GROUP_SINGLE_SUCCESSOR)) {
                BasicBlock bb = member.getNext();

                if (bb == start) {
                    member.setNext(LOOP_START);
                } else if (bb == end) {
                    member.setNext(LOOP_END);
                } else if (bb != consumer && !members.contains(bb) && (bb.getPredecessors().size() > 1 || endsOfEnclosingLoops.contains(bb))) {
                    member.setNext(jumpTo(start, member, bb));
                }
            } else if (member.getType() == TYPE_CONDITIONAL_BRANCH) {
                BasicBlock bb = member.getNext();

                if (bb == start) {
                    member.setNext(LOOP_START);
                } else if (bb == end) {
                    member.setNext(LOOP_END);
                } else if (!members.contains(bb) && (bb.getPredecessors().size() > 1 || endsOfEnclosingLoops.contains(bb))) {
                    member.setNext(jumpTo(start, member, bb));
                }

                bb = member.getBranch();

                if (bb == start) {
                    member.setBranch(LOOP_START);
                } else if (bb == end) {
                    member.setBranch(LOOP_END);
                } else if (!members.contains(bb) && (bb.getPredecessors().size() > 1 || endsOfEnclosingLoops.contains(bb))) {
                    member.setBranch(jumpTo(start, member, bb));
                }
            } else if (member.getType() == TYPE_SWITCH_DECLARATION) {
                BasicBlock bb;
                for (SwitchCase switchCase : member.getSwitchCases()) {
                    bb = switchCase.getBasicBlock();

                    if (bb == start) {
                        switchCase.setBasicBlock(LOOP_START);
                    } else if (bb == end) {
                        switchCase.setBasicBlock(LOOP_END);
                    } else if (!members.contains(bb) && (bb.getPredecessors().size() > 1 || endsOfEnclosingLoops.contains(bb))) {
                        switchCase.setBasicBlock(jumpTo(start, member, bb));
                    }
                }
            }
            if (toOffset < member.getToOffset() && !endsOfEnclosingLoops.contains(member)) {
                toOffset = member.getToOffset();
            }
        }

        // The code which only this loop reaches is written in it, and goes on to the end or to the start of an enclosing loop: its exit is a break or a continue of that loop
        Set<BasicBlock> startsOfEnclosingLoops = startsOfEnclosingLoops(loop, loops);

        for (BasicBlock member : members) {
            jumpToEndOfEnclosingLoop(member.getNext(), members, end, endsOfEnclosingLoops, startsOfEnclosingLoops);
            jumpToEndOfEnclosingLoop(member.getBranch(), members, end, endsOfEnclosingLoops, startsOfEnclosingLoops);
        }

        if (end != null) {
            loopBB.setNext(end);
            end.replace(members, loopBB);
        }

        start.getPredecessors().clear();

        loopBB.setToOffset(toOffset);

        return loopBB;
    }

    /**
     * 'yield' in a loop of a rule of a switch expression, and another one after the loop: both jumps go with their value to the code which consumes the
     * value of the switch, which is not a part of the loop, even when the Eclipse compiler writes the first one before the condition of the loop.
     *
     * @return that code, which is removed from the members; null if the loop is not followed by such a jump to one of them
     */
    private static BasicBlock removeTheConsumerOfTheValueOfASwitch(Set<BasicBlock> members, BasicBlock end) {
        if (end.getType() != TYPE_GOTO_IN_TERNARY_OPERATOR) {
            return null;
        }
        BasicBlock consumer = end.getNext();

        return members.remove(consumer) ? consumer : null;
    }

    public static void reduce(ControlFlowGraph cfg) {
        reduce(cfg, false);
    }

    /**
     * @param pruneSharedCode the code which is also reached from outside a loop is not a member of the loop: this is a fallback, as it is not
     * right for every loop
     */
    public static void reduce(ControlFlowGraph cfg, boolean pruneSharedCode) {
        BitSet[] arrayOfDominatorIndexes = buildDominatorIndexes(cfg);
        List<Loop> loops = identifyNaturalLoops(cfg, arrayOfDominatorIndexes);

        if (pruneSharedCode) {
            loops.forEach(ControlFlowGraphLoopReducer::pruneSharedCode);
        }

        Loop loop;
        BasicBlock startBB;
        BasicBlock loopBB;
        Loop otherLoop;
        for (int i=0, loopsLength=loops.size(); i<loopsLength; i++) {
            loop = loops.get(i);
            startBB = loop.getStart();
            loopBB = reduceLoop(loop, loops);

            // Update other loops
            for (int j=loopsLength-1; j>i; j--) {
                otherLoop = loops.get(j);

                if (otherLoop.getStart() == startBB) {
                    otherLoop.setStart(loopBB);
                }

                if (otherLoop.getMembers().contains(startBB)) {
                    otherLoop.getMembers().removeAll(loop.getMembers());
                    otherLoop.getMembers().add(loopBB);
                }

                if (otherLoop.getEnd() == startBB) {
                    otherLoop.setEnd(loopBB);
                } else if (loop.getExitKept() != null && loop.getExitKept() == otherLoop.getEnd()
                        || otherLoop.getEnd() != null && loop.getMembers().contains(otherLoop.getEnd()) && loop.getMembers().containsAll(otherLoop.getEnd().getPredecessors())) {
                    // The block which the outer loop ends with was kept in this loop: nothing follows the outer loop
                    otherLoop.setEnd(END);
                }
            }
        }

        loops.forEach(Loop::updateEnclosingLoop);
    }
}
