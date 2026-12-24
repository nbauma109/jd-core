/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.Const;
import org.apache.bcel.classfile.Code;
import org.apache.bcel.classfile.CodeException;
import org.apache.bcel.classfile.Method;
import org.jd.core.v1.model.classfile.ClassFile;
import org.jd.core.v1.model.javasyntax.AbstractJavaSyntaxVisitor;
import org.jd.core.v1.model.javasyntax.declaration.FieldDeclarator;
import org.jd.core.v1.model.javasyntax.declaration.MethodDeclaration;
import org.jd.core.v1.model.javasyntax.declaration.BodyDeclaration;
import org.jd.core.v1.model.javasyntax.expression.LambdaIdentifiersExpression;
import org.jd.core.v1.model.javasyntax.expression.BaseExpression;
import org.jd.core.v1.model.javasyntax.expression.BinaryOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.BooleanExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.FieldReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.IntegerConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.LocalVariableReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.MethodInvocationExpression;
import org.jd.core.v1.model.javasyntax.expression.NullExpression;
import org.jd.core.v1.model.javasyntax.expression.ObjectTypeReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.PostOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.StringConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.SwitchExpression;
import org.jd.core.v1.model.javasyntax.expression.TernaryOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.TypeReferenceDotClassExpression;
import org.jd.core.v1.model.javasyntax.statement.AssertStatement;
import org.jd.core.v1.model.javasyntax.statement.BaseStatement;
import org.jd.core.v1.model.javasyntax.statement.BreakStatement;
import org.jd.core.v1.model.javasyntax.statement.ContinueStatement;
import org.jd.core.v1.model.javasyntax.statement.ExpressionStatement;
import org.jd.core.v1.model.javasyntax.statement.IfElseStatement;
import org.jd.core.v1.model.javasyntax.statement.IfStatement;
import org.jd.core.v1.model.javasyntax.statement.LabelStatement;
import org.jd.core.v1.model.javasyntax.statement.ReturnExpressionStatement;
import org.jd.core.v1.model.javasyntax.statement.ReturnStatement;
import org.jd.core.v1.model.javasyntax.statement.Statement;
import org.jd.core.v1.model.javasyntax.statement.Statements;
import org.jd.core.v1.model.javasyntax.statement.SwitchStatement;
import org.jd.core.v1.model.javasyntax.statement.ThrowStatement;
import org.jd.core.v1.model.javasyntax.statement.TryStatement;
import org.jd.core.v1.model.javasyntax.statement.WhileStatement;
import org.jd.core.v1.model.javasyntax.statement.YieldExpressionStatement;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.PrimitiveType;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.ExceptionHandler;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.SwitchCase;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.ControlFlowGraph;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileBodyDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileConstructorOrMethodDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileFieldDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileInstanceOfPatternExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileLocalVariableReferenceExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileTypeSwitchExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.statement.ClassFileBreakContinueStatement;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.statement.ClassFileIfStatement;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.statement.ClassFileTryStatement;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable.AbstractLocalVariable;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.SearchLocalVariableReferenceVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.MergeTryWithResourcesStatementVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.FoldIncrementIntoConditionVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.RemoveBinaryOpReturnStatementsVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.RemoveFinallyStatementsVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.SearchFirstLineNumberVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.UpdateIntegerConstantTypeVisitor;
import org.jd.core.v1.util.DefaultList;
import org.jd.core.v1.util.DefaultStack;
import org.jd.core.v1.util.StringConstants;

import java.util.Arrays;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Map.Entry;
import java.util.Set;
import java.util.function.Predicate;
import static org.apache.bcel.Const.ACC_SYNTHETIC;
import static org.apache.bcel.Const.GOTO;
import static org.apache.bcel.Const.MAJOR_1_7;
import static org.apache.bcel.Const.MAJOR_1_8;
import static org.jd.core.v1.model.javasyntax.expression.Expression.UNKNOWN_LINE_NUMBER;
import static org.jd.core.v1.model.javasyntax.expression.NoExpression.NO_EXPRESSION;
import static org.jd.core.v1.model.javasyntax.type.ObjectType.TYPE_UNDEFINED_OBJECT;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.FLAG_BYTE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.FLAG_CHAR;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.FLAG_DOUBLE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.FLAG_FLOAT;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.FLAG_INT;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.FLAG_LONG;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.FLAG_SHORT;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.MAYBE_BOOLEAN_TYPE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.MAYBE_BYTE_TYPE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.MAYBE_CHAR_TYPE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.MAYBE_NEGATIVE_BOOLEAN_TYPE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.MAYBE_NEGATIVE_BYTE_TYPE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.MAYBE_NEGATIVE_SHORT_TYPE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.MAYBE_SHORT_TYPE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_BOOLEAN;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_BYTE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_CHAR;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_DOUBLE;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_FLOAT;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_INT;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_LONG;
import static org.jd.core.v1.model.javasyntax.type.PrimitiveType.TYPE_SHORT;
import static org.jd.core.v1.parser.util.ASTUtilities.toBaseStatement;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.GROUP_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.GROUP_SINGLE_SUCCESSOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.LOOP_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.LOOP_START;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITIONAL_BRANCH;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION_AND;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION_OR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_CONDITION_TERNARY_OPERATOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_GOTO;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_GOTO_IN_TERNARY_OPERATOR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_IF;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_IF_ELSE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_INFINITE_GOTO;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_JSR;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_JUMP;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP_CONTINUE;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP_END;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_LOOP_START;
import static org.jd.core.v1.service.converter.classfiletojavasyntax.model.cfg.BasicBlock.TYPE_RET;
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

public class StatementMaker {
    /** The length of 'invokevirtual': the range which javac protects for an accessor of a record pattern */
    private static final int INVOKEVIRTUAL_LENGTH = 3;

    /** The types of the constants which can still be a 'byte', a 'char', a 'short' or an 'int' ('MAYBE_INT_TYPE' is an 'int') */
    private static final PrimitiveType[] UNDECIDED_PRIMITIVE_TYPES = {
        MAYBE_BOOLEAN_TYPE, MAYBE_NEGATIVE_BOOLEAN_TYPE, MAYBE_BYTE_TYPE, MAYBE_NEGATIVE_BYTE_TYPE, MAYBE_CHAR_TYPE, MAYBE_SHORT_TYPE, MAYBE_NEGATIVE_SHORT_TYPE
    };

    protected static final SwitchCaseComparator SWITCH_CASE_COMPARATOR = new SwitchCaseComparator();
    protected static final NullExpression FINALLY_EXCEPTION_EXPRESSION = new NullExpression(new ObjectType(StringConstants.JAVA_LANG_EXCEPTION, "java.lang.Exception", "Exception"));
    protected static final MergeTryWithResourcesStatementVisitor MERGE_TRY_WITH_RESOURCES_STATEMENT_VISITOR = new MergeTryWithResourcesStatementVisitor();

    private final TypeMaker typeMaker;
    private final Map<String, BaseType> typeBounds;
    private final LocalVariableMaker localVariableMaker;
    /** The temporary of the selector of the last 'switch' on a string compiled by ECJ */
    private AbstractLocalVariable selectedStringTemporary;
    private Expression selectedStringAssignment;
    private final ByteCodeParser byteCodeParser;
    private final int majorVersion;
    private final String internalTypeName;
    private final ClassFileBodyDeclaration bodyDeclaration;
    private final DefaultStack<Expression> stack = new DefaultStack<>();
    private final Deque<Expression> enclosingInstances = new ArrayDeque<>();
    private final RemoveFinallyStatementsVisitor removeFinallyStatementsVisitor;
    private final RemoveBinaryOpReturnStatementsVisitor removeBinaryOpReturnStatementsVisitor;
    private final UpdateIntegerConstantTypeVisitor updateIntegerConstantTypeVisitor;
    private final SearchFirstLineNumberVisitor searchFirstLineNumberVisitor = new SearchFirstLineNumberVisitor();
    private final MemberVisitor memberVisitor = new MemberVisitor();
    private boolean removeFinallyStatementsFlag;
    private boolean mergeTryWithResourcesStatementFlag;
    /** Number of 'switch' statements between the innermost loop being built and the current basic block. */
    private int switchDepthInLoop;
    private int loopBreakTargetOffset = -1;
    private int loopStartOffset = -1;
    /**
     * The first statement rendered for each basic block offset, captured as it is produced (see
     * {@code makeStatements}) - used by {@link #resolveRemainingJumpsWithLabels} to find the label target for
     * a jump by its target offset, rather than by a line number several statements could share.
     */
    private final Map<Integer, List<Statement>> labeledMergeTargets = new HashMap<>();

    public StatementMaker(TypeMaker typeMaker, LocalVariableMaker localVariableMaker, ClassFileConstructorOrMethodDeclaration comd) {
        ClassFile classFile = comd.getClassFile();

        this.typeMaker = typeMaker;
        this.typeBounds = comd.getTypeBounds();
        this.localVariableMaker = localVariableMaker;
        this.majorVersion = classFile.getMajorVersion();
        this.internalTypeName = classFile.getInternalTypeName();
        this.bodyDeclaration = comd.getBodyDeclaration();
        this.byteCodeParser = new ByteCodeParser(typeMaker, localVariableMaker, classFile, this.bodyDeclaration, comd);
        this.removeFinallyStatementsVisitor = new RemoveFinallyStatementsVisitor();
        this.removeBinaryOpReturnStatementsVisitor = new RemoveBinaryOpReturnStatementsVisitor(localVariableMaker);
        this.updateIntegerConstantTypeVisitor = new UpdateIntegerConstantTypeVisitor(comd.getReturnedType());
    }

    public Statements make(ControlFlowGraph cfg, Statements statements) {
        labeledMergeTargets.clear();

        Statements jumps = new Statements();
        WatchDog watchdog = new WatchDog();

        localVariableMaker.pushFrame(statements);

        // Generate statements
        makeStatements(watchdog, cfg.getStart(), statements, jumps);

        // Remove 'finally' statements
        if (removeFinallyStatementsFlag) {
            removeFinallyStatementsVisitor.init();
            statements.accept(removeFinallyStatementsVisitor);
        }

        // Merge 'try-with-resources' statements
        if (mergeTryWithResourcesStatementFlag) {
            statements.accept(MERGE_TRY_WITH_RESOURCES_STATEMENT_VISITOR);
        }

        // Replace pattern "synthetic_local_var = ...; return synthetic_local_var;" with "return ...;"
        statements.accept(removeBinaryOpReturnStatementsVisitor);

        // Remove last 'return' statement
        if (!statements.isEmpty() && statements.getLast().isReturnStatement()) {
            statements.removeLast();
        }

        localVariableMaker.popFrame();

        // Update integer constant type to 'byte', 'char', 'short' or 'int'
        statements.accept(updateIntegerConstantTypeVisitor);

        // Change ++i; with i++;
        replacePreOperatorWithPostOperator(statements);

        boolean breakToReturn = breakToReturn(cfg, statements, jumps);

        if (!breakToReturn && !jumps.isEmpty()) {
            resolveRemainingJumpsWithLabels(statements, jumps);
        }

        return statements;
    }

    protected boolean breakToReturn(ControlFlowGraph cfg, Statements statements, Statements jumps) {
        boolean breakToReturn = false;
        if (jumps.size() == 1 && !((ClassFileBreakContinueStatement)jumps.get(0)).isLoopExitFromSwitch()) {
            ClassFileBreakContinueStatement jumpStatement = (ClassFileBreakContinueStatement)jumps.get(0);
            for (Statement stmt : statements) {
                if (stmt.isReturnExpressionStatement() && stmt.getLineNumber() == cfg.getLineNumber(jumpStatement.getTargetOffset())) {
                    int lineNumber = cfg.getLineNumber(jumpStatement.getOffset()) + 1;
                    jumpStatement.setStatement(new ReturnExpressionStatement(lineNumber, stmt.getExpression().copyTo(lineNumber)));
                    breakToReturn = true;
                }
            }
        }
        return breakToReturn;
    }

    /**
     * A recursive, next neighbour first, statements builder from basic blocks.
     *
     * @param basicBlock Current basic block
     * @param statements List to populate
     */
    protected void makeStatements(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps) {
        Statements subStatements;
        Statements elseStatements;
        Expression condition;
        Expression exp1;
        Expression exp2;

        int mergeOffset = basicBlock.getFromOffset();
        int sizeBeforeMergeTarget = statements.size();

        switch (basicBlock.getType()) {
            case TYPE_START:
                watchdog.check(basicBlock, basicBlock.getNext());
                makeStatements(watchdog, basicBlock.getNext(), statements, jumps);
                break;
            case TYPE_END:
                break;
            case TYPE_STATEMENTS:
                watchdog.check(basicBlock, basicBlock.getNext());
                // intended fall through
            case TYPE_THROW:
                if (!basicBlock.isByteCodeParsed()) {
                    parseByteCode(basicBlock, statements);
                    makeStatements(watchdog, basicBlock.getNext(), statements, jumps);
                    basicBlock.setByteCodeParsed(true);
                }
                break;
            case TYPE_RETURN:
                Method method = basicBlock.getControlFlowGraph().getMethod();
                if (method.isSynthetic() && method.getName().contains("lambda$")) {
                    parseByteCode(basicBlock, statements);
                } else {
                    statements.add(ReturnStatement.RETURN);
                }
                break;
            case TYPE_RETURN_VALUE, TYPE_GOTO_IN_TERNARY_OPERATOR, TYPE_RET:
                parseByteCode(basicBlock, statements);
                break;
            case TYPE_SWITCH:
                parseSwitch(watchdog, basicBlock, statements, jumps);
                break;
            case TYPE_SWITCH_BREAK:
                statements.add(BreakStatement.BREAK);
                break;
            case TYPE_LOOP_END:
                if (switchDepthInLoop > 0) {
                    // Inside a 'switch', a bare 'break' would exit the switch, not the loop this block
                    // terminates: emit a jump that the enclosing loop resolves into a labeled break.
                    ClassFileBreakContinueStatement loopExit = new ClassFileBreakContinueStatement(basicBlock.getFromOffset(), basicBlock.getToOffset());
                    loopExit.setLoopExitFromSwitch(true);
                    loopExit.setStatement(BreakStatement.BREAK);
                    statements.add(loopExit);
                    jumps.add(loopExit);
                } else {
                    statements.add(BreakStatement.BREAK);
                }
                break;
            case TYPE_TRY:
                parseTry(watchdog, basicBlock, statements, jumps, false, false);
                break;
            case TYPE_TRY_JSR:
                parseTry(watchdog, basicBlock, statements, jumps, true, false);
                break;
            case TYPE_TRY_ECLIPSE:
                parseTry(watchdog, basicBlock, statements, jumps, false, true);
                break;
            case TYPE_JSR:
                parseJSR(watchdog, basicBlock, statements, jumps);
                break;
            case TYPE_IF:
                parseIf(watchdog, basicBlock, statements, jumps);
                break;
            case TYPE_IF_ELSE:
                watchdog.check(basicBlock, basicBlock.getCondition());
                makeStatements(watchdog, basicBlock.getCondition(), statements, jumps);
                condition = stack.pop();
                DefaultStack<Expression> backup = new DefaultStack<>(stack);
                watchdog.check(basicBlock, basicBlock.getSub1());
                subStatements = makeSubStatements(watchdog, basicBlock.getSub1(), statements, jumps);
                if (!basicBlock.getSub2().matchType(TYPE_LOOP_END|TYPE_LOOP_CONTINUE|TYPE_LOOP_START) && stack.size() != backup.size()) {
                    stack.copy(backup);
                }
                watchdog.check(basicBlock, basicBlock.getSub2());
                elseStatements = makeSubStatements(watchdog, basicBlock.getSub2(), statements, jumps);
                statements.add(new IfElseStatement(condition, subStatements, elseStatements));
                watchdog.check(basicBlock, basicBlock.getNext());
                makeStatements(watchdog, basicBlock.getNext(), statements, jumps);
                break;
            case TYPE_CONDITION:
                if (basicBlock.getSub1() != END) {
                    stack.push(makeExpression(watchdog, basicBlock.getSub1(), statements, jumps));
                }
                if (basicBlock.getSub2() != END) {
                    stack.push(makeExpression(watchdog, basicBlock.getSub2(), statements, jumps));
                }
                parseByteCode(basicBlock, statements);
                break;
            case TYPE_CONDITION_OR:
                watchdog.check(basicBlock, basicBlock.getSub1());
                exp1 = makeExpression(watchdog, basicBlock.getSub1(), statements, jumps);
                watchdog.check(basicBlock, basicBlock.getSub2());
                exp2 = makeSecondOperand(watchdog, basicBlock.getSub2(), statements, jumps);
                stack.push(new BinaryOperatorExpression(basicBlock.getFirstLineNumber(), TYPE_BOOLEAN, exp1, "||", exp2, 14));
                break;
            case TYPE_CONDITION_AND:
                watchdog.check(basicBlock, basicBlock.getSub1());
                exp1 = makeExpression(watchdog, basicBlock.getSub1(), statements, jumps);
                watchdog.check(basicBlock, basicBlock.getSub2());
                exp2 = makeSecondOperand(watchdog, basicBlock.getSub2(), statements, jumps);
                stack.push(new BinaryOperatorExpression(basicBlock.getFirstLineNumber(), TYPE_BOOLEAN, exp1, "&&", exp2, 13));
                break;
            case TYPE_CONDITION_TERNARY_OPERATOR:
                watchdog.check(basicBlock, basicBlock.getCondition());
                makeStatements(watchdog, basicBlock.getCondition(), statements, jumps);
                condition = stack.pop();
                backup = new DefaultStack<>(stack);
                watchdog.check(basicBlock, basicBlock.getSub1());
                exp1 = makeTernaryOperand(watchdog, basicBlock.getSub1(), statements, jumps);
                if (stack.size() != backup.size()) {
                    stack.copy(backup);
                }
                watchdog.check(basicBlock, basicBlock.getSub2());
                exp2 = makeTernaryOperand(watchdog, basicBlock.getSub2(), statements, jumps);
                stack.push(parseTernaryOperator(basicBlock.getFirstLineNumber(), condition, exp1, exp2));
                parseByteCode(basicBlock, statements);
                break;
            case TYPE_TERNARY_OPERATOR:
                Set<WatchDog.Link> walkedBeforeTernary = watchdog.snapshot();
                watchdog.check(basicBlock, basicBlock.getCondition());
                makeStatements(watchdog, basicBlock.getCondition(), statements, jumps);
                condition = stack.pop();
                backup = new DefaultStack<>(stack);
                watchdog.check(basicBlock, basicBlock.getSub1());
                exp1 = makeTernaryOperand(watchdog, basicBlock.getSub1(), statements, jumps);
                if (stack.size() != backup.size()) {
                    stack.copy(backup);
                }
                watchdog.check(basicBlock, basicBlock.getSub2());
                exp2 = makeTernaryOperand(watchdog, basicBlock.getSub2(), statements, jumps);
                stack.push(parseTernaryOperator(basicBlock.getFirstLineNumber(), condition, exp1, exp2));
                watchdog.check(basicBlock, basicBlock.getNext());
                makeStatements(watchdog, basicBlock.getNext(), statements, jumps);
                // A ternary operator which is the shared tail of several branches (a boolean 'return a == b') is walked once per branch
                // (the links inside the arms and the tail too: they are reset to be parsed again, and walked again)
                watchdog.restore(walkedBeforeTernary);
                makeParsableAgain(basicBlock.getSub1(), basicBlock.getNext());
                makeParsableAgain(basicBlock.getSub2(), basicBlock.getNext());
                break;
            case TYPE_LOOP:
                parseLoop(watchdog, basicBlock, statements, jumps);
                break;
            case TYPE_LOOP_START, TYPE_LOOP_CONTINUE:
                statements.add(ContinueStatement.CONTINUE);
                break;
            case TYPE_JUMP:
                ClassFileBreakContinueStatement jump = new ClassFileBreakContinueStatement(basicBlock.getFromOffset(), basicBlock.getToOffset());
                jump.setLabeledExit(basicBlock.isLabeledExit());
                statements.add(jump);
                jumps.add(jump);
                break;
            case TYPE_INFINITE_GOTO:
                statements.add(new WhileStatement(BooleanExpression.TRUE, null));
                break;
            default:
                throw new IllegalStateException("Unexpected basic block: " + basicBlock.getTypeName() + ':' + basicBlock.getIndex());
        }

        if (statements.size() > sizeBeforeMergeTarget && basicBlock.getType() != TYPE_JUMP) {
            // (a jump stub takes the offset of the block which it leaves: it is never the code which a label ends before)
            // Record the first statement this specific basic block rendered (not any of its 'next' chain,
            // recursed into above) as the label target for this offset - identified by object identity, not
            // by line number, since several statements can share a line and a search "by line" could latch
            // onto the wrong one. See resolveRemainingJumpsWithLabels.
            labeledMergeTargets.computeIfAbsent(mergeOffset, k -> new ArrayList<>()).add(statements.get(sizeBeforeMergeTarget));
        }
    }

    protected Statements makeSubStatements(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps, BasicBlock updateBasicBlock) {
        Statements subStatements = makeSubStatements(watchdog, basicBlock, statements, jumps);

        if (updateBasicBlock != null) {
            subStatements.addAll(makeSubStatements(watchdog, updateBasicBlock, statements, jumps));
        }

        return subStatements;
    }

    protected Statements makeSubStatements(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps) {
        Statements subStatements = new Statements();

        if (!statements.isEmpty() && statements.getLast().isMonitorEnterStatement()) {
            subStatements.add(statements.removeLast());
        }

        localVariableMaker.pushFrame(subStatements);
        makeStatements(watchdog, basicBlock, subStatements, jumps);
        localVariableMaker.popFrame();
        replacePreOperatorWithPostOperator(subStatements);

        if (!subStatements.isEmpty() && subStatements.getFirst().isMonitorEnterStatement()) {
            statements.add(subStatements.removeFirst());
        }
        if (subStatements.isEmpty() && !stack.isEmpty()) {
            subStatements.add(new ReturnExpressionStatement(stack.pop()));
        }
        return subStatements;
    }

    /** The byte code of the blocks of a branch of a ternary operator is parsed again when the operator, a shared tail, is walked once more */
    private static void makeParsableAgain(BasicBlock branch, BasicBlock continuation) {
        Set<BasicBlock> visited = new HashSet<>();

        for (BasicBlock block = branch; block != null && block != continuation && block.matchType(TYPE_STATEMENTS) && visited.add(block); block = block.getNext()) {
            block.setByteCodeParsed(false);
        }
    }

    protected Expression makeExpression(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps) {
        int initialStatementCount = statements.size();

        makeStatements(watchdog, basicBlock, statements, jumps);

        if (stack.isEmpty()) {
            // Interesting... Kotlin pattern.
            // https://github.com/JetBrains/intellij-community/blob/master/platform/built-in-server/src/org/jetbrains/builtInWebServer/SingleConnectionNetService.kt
            // final override fun connectToProcess(...)
            return new StringConstantExpression("JD-Core does not support Kotlin");
        }
        Expression expression = stack.pop();
        if (statements.size() > initialStatementCount) {
            // Is a multi-assignment ?
            Expression boe = statements.getLast().getExpression();

            if (boe != NO_EXPRESSION) {
                if (boe.getRightExpression() == expression) {
                    // Pattern matched -> Multi-assignment
                    statements.removeLast();
                    expression = boe;
                } else if (expression.isNewArray()) {
                    expression = NewArrayMaker.make(statements, expression);
                }
            }
        }
        return expression;
    }

    /** The type of an integer constant which can be a boolean, a char, a byte, a short or an int */
    private static boolean isAmbiguousConstantType(Type type) {
        return type instanceof PrimitiveType primitiveType && Integer.bitCount(primitiveType.getFlags()) > 1;
    }

    /** A 'return' cannot leave a switch expression: the ones of its rules, which come from the values left on the stack, are 'yield' */
    private static void replaceReturnsWithYields(Statements statements) {
        statements.accept(new ReturnsToYields());
    }

    /** A 'return' of a rule of a switch expression is a 'yield', wherever it is in the rule: in a loop, in a branch of an 'if' or of a 'try' */
    private static final class ReturnsToYields extends AbstractJavaSyntaxVisitor {
        @Override
        public void visit(Statements statements) {
            for (int i = 0; i < statements.size(); i++) {
                if (statements.get(i) instanceof ReturnExpressionStatement returned) {
                    statements.set(i, new YieldExpressionStatement(returned.getLineNumber(), returned.getExpression()));
                }
            }
            super.visit(statements);
        }

        @Override
        public void visit(LambdaIdentifiersExpression expression) {
            // The returns of the body of a lambda are its own
        }

        @Override
        public void visit(BodyDeclaration declaration) {
            // The returns of the methods of an anonymous or a local class are their own
        }
    }

    /** @return 'c ? a : b' for the statements 'if (c) yield a; yield b;', which are removed; null for any other statements, which stay */
    private Expression takeTernaryResultOf(Statements statements) {
        if (statements.size() != 2 || !(statements.getFirst() instanceof IfStatement ifStatement) || !isSingleYield(ifStatement.getStatements())
                || !(statements.getLast() instanceof YieldExpressionStatement otherwise)) {
            return null;
        }

        Statement then = ifStatement.getStatements().getFirst();

        statements.clear();
        return newTernaryOperatorExpression(then.getLineNumber(), ifStatement.getCondition(), then.getExpression(), otherwise.getExpression());
    }

    private static boolean isSingleYield(BaseStatement statements) {
        return statements.size() == 1 && statements.getFirst() instanceof YieldExpressionStatement;
    }

    private SwitchExpression buildSwitchExpression(
            int lineNumber,
            Expression selector,
            Type selectorType,
            List<BasicBlock.SwitchCase> switchCases,
            List<ParsedRuleGroup> parsedGroups,
            TypeSwitchContext typeSwitch) {

        Type resultType = null;
        List<SwitchExpression.Rule> rules = new ArrayList<>(parsedGroups.size());

        for (ParsedRuleGroup group : parsedGroups) {
            List<SwitchExpression.Label> labels = new ArrayList<>();

            if (group.defaultCase() && group.toIndexExclusive() - group.fromIndexInclusive() == 1 && group.patternVariable() == null) {
                labels.add(SwitchExpression.DEFAULT_LABEL);
            } else {
                PatternBinding binding = typeSwitch == null ? null : new PatternBinding(typeSwitch, group.patternVariable());

                for (int k = group.fromIndexInclusive(); k < group.toIndexExclusive(); k++) {
                    if (switchCases.get(k).isDefaultCase() && group.patternVariable() == null) {
                        labels.add(SwitchExpression.DEFAULT_LABEL);
                    } else {
                        labels.add(new SwitchExpression.ExpressionLabel(switchLabelExpression(binding, selectorType, switchCases.get(k))));
                    }
                }
            }

            // 'case null, default': the default comes last
            if (labels.remove(SwitchExpression.DEFAULT_LABEL)) {
                labels.add(SwitchExpression.DEFAULT_LABEL);
            }

            if (group.result() != null) {
                Type groupType = group.result().getType();

                // The constant 1 of a rule is a boolean for the compiler until the other rules say it is not: the result has the type of the first result which says it
                if (resultType == null || isAmbiguousConstantType(resultType) && !isAmbiguousConstantType(groupType)) {
                    resultType = groupType;
                }

                if (group.statements().isEmpty()) {
                    rules.add(new SwitchExpression.RuleExpression(labels, group.result()));
                } else {
                    group.statements().add(new YieldExpressionStatement(group.result()));
                    rules.add(new SwitchExpression.RuleStatement(labels, group.statements()));
                }
            } else {
                rules.add(new SwitchExpression.RuleStatement(labels, toBaseStatement(group.statements())));
            }
        }

        if (resultType == null) {
            resultType = ObjectType.TYPE_OBJECT;
        }

        return new SwitchExpression(lineNumber, selector, rules, resultType);
    }


    /**
     * The second operand of '&&' and '||' is evaluated only when the first one does not decide: an increment ('iinc') which its block starts
     * with is part of the operand, not a statement which precedes the whole test.
     */
    private Expression makeSecondOperand(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps) {
        int size = statements.size();
        Expression operand = makeExpression(watchdog, basicBlock, statements, jumps);
        boolean folded = true;

        while (folded && statements.size() > size) {
            Expression increment = statements.get(size).isExpressionStatement() ? statements.get(size).getExpression() : null;
            Expression foldedOperand = increment == null ? null : foldIncrement(increment, operand);

            folded = foldedOperand != null;
            if (folded) {
                operand = foldedOperand;
                statements.remove(size);
            }
        }
        return operand;
    }

    /** @return the operand where the first use of the variable of the increment 'i++' is '++i', null if the statement is no increment of a variable of the operand */
    private static Expression foldIncrement(Expression increment, Expression operand) {
        if ((!increment.isPostOperatorExpression() && !increment.isPreOperatorExpression())
                || (!"++".equals(increment.getOperator()) && !"--".equals(increment.getOperator()))
                || !(increment.getExpression() instanceof ClassFileLocalVariableReferenceExpression reference)) {
            return null;
        }

        return FoldIncrementIntoConditionVisitor.fold(operand, reference.getLocalVariable(), increment.getOperator());
    }

    protected void parseSwitch(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps) {
        BasicBlock join = basicBlock.getNext();

        switchDepthInLoop++;
        try {
            parseSwitchBody(watchdog, basicBlock, statements, jumps);
        } finally {
            switchDepthInLoop--;
        }

        makeStatements(watchdog, join, statements, jumps);
    }

    private void parseSwitchBody(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps) {
        parseByteCode(basicBlock, statements);

        List<BasicBlock.SwitchCase> switchCases = basicBlock.getSwitchCases();
        SwitchStatement switchStatement = (SwitchStatement) statements.getLast();
        boolean stringSwitch = isSwitchOnString(switchCases);

        AbstractLocalVariable selectorTemporary = null;
        Expression selectorAssignment = null;

        if (stringSwitch) {
            selectString(switchStatement);
            selectorTemporary = selectedStringTemporary;
            selectorAssignment = selectedStringAssignment;
        }

        Expression selector = switchStatement.getCondition();
        TypeSwitchContext typeSwitch = selector instanceof ClassFileTypeSwitchExpression typeSwitchExpression ? selectTypeSwitchOperand(typeSwitchExpression, statements, switchStatement) : null;
        if (typeSwitch != null) {
            selector = typeSwitch.operand();
        }
        Type selectorType = selector.getType();
        BasicBlock join = basicBlock.getNext();

        DefaultStack<Expression> entryStack = new DefaultStack<>(stack);

        switchCases.sort(SWITCH_CASE_COMPARATOR);

        if (ByteCodeUtil.isSwitchExpressionJoin(join)
                && tryMakeSwitchExpression(watchdog, switchCases, selector, entryStack, statements, jumps, typeSwitch)) {
            keepSelectorTemporaryOfSwitchExpression(selectorTemporary, selectorAssignment);
            removeTypeSwitchSynthetics(typeSwitch);
            // The join block is processed by parseSwitch, outside the switch-depth scope
            return;
        }

        makeSwitchBlocks(watchdog, switchCases, switchStatement, selectorType, entryStack, jumps, typeSwitch);
        keepSelectorTemporaryIfReferenced(switchStatement, selectorTemporary, selectorAssignment);
        removeTypeSwitchSynthetics(typeSwitch);
        if (typeSwitch != null) {
            addEmptyDefaultToTypeSwitch(switchStatement);
        }

        int size = statements.size();

        if (!stringSwitch && size > 3 && selector.isLocalVariableReferenceExpression() && statements.get(size - 2).isSwitchStatement()) {
            SwitchStatementMaker.makeSwitchString(localVariableMaker, statements, switchStatement);
        } else if (selector.isArrayExpression()) {
            SwitchStatementMaker.makeSwitchEnum(bodyDeclaration, switchStatement, typeMaker);
        }
        // The join block is processed by parseSwitch, outside the switch-depth scope
    }

    private static boolean isSwitchOnString(List<BasicBlock.SwitchCase> switchCases) {
        return switchCases.stream().anyMatch(switchCase -> switchCase.getStringValue() != null);
    }

    /**
     * The 'switch' on the hash code of a string, compiled by ECJ, is a 'switch' on this string: 'switch ((str = s).hashCode())' -&gt; 'switch
     * (s)'.
     */
    private void selectString(SwitchStatement switchStatement) {
        Expression selector = switchStatement.getCondition();

        selectedStringTemporary = null;
        selectedStringAssignment = null;
        if (selector.isMethodInvocationExpression() && "hashCode".equals(selector.getName())) {
            Expression string = selector.getExpression();

            if (string.isBinaryOperatorExpression() && "=".equals(string.getOperator()) && string.getLeftExpression().isLocalVariableReferenceExpression()) {
                selectedStringTemporary = ((ClassFileLocalVariableReferenceExpression) string.getLeftExpression()).getLocalVariable();
                selectedStringAssignment = string;
                string = string.getRightExpression();
            }

            switchStatement.setCondition(string);
        }
    }

    /**
     * The temporary of the selector is removed if the bodies of the 'switch' do not use it, else the 'switch' selects its assignment
     * ('switch (tmp = s)'), which evaluates the string once.
     */
    private void keepSelectorTemporaryIfReferenced(SwitchStatement switchStatement, AbstractLocalVariable temporary, Expression assignment) {
        if (temporary == null) {
            return;
        }

        SearchLocalVariableReferenceVisitor search = new SearchLocalVariableReferenceVisitor();

        search.init(temporary);
        switchStatement.accept(search);

        if (search.containsReference()) {
            switchStatement.setCondition(assignment);
        } else {
            localVariableMaker.removeLocalVariable(temporary);
        }
    }

    private void keepSelectorTemporaryOfSwitchExpression(AbstractLocalVariable temporary, Expression assignment) {
        if (temporary == null) {
            return;
        }

        SwitchExpression switchExpression = (SwitchExpression) stack.pop();
        SearchLocalVariableReferenceVisitor search = new SearchLocalVariableReferenceVisitor();

        search.init(temporary);
        switchExpression.accept(search);

        if (search.containsReference()) {
            switchExpression = new SwitchExpression(switchExpression.getLineNumber(), assignment, switchExpression.getRules(), switchExpression.getType());
        } else {
            localVariableMaker.removeLocalVariable(temporary);
        }
        stack.push(switchExpression);
    }

    /** The variable of the pattern of a case ('case Integer i'): null if the case binds none */
    private record PatternBinding(TypeSwitchContext typeSwitch, AbstractLocalVariable variable) {}

    /** The 'switch' with patterns being built: the call which selects the case, its operand and the temporary which holds the operand */
    private record TypeSwitchContext(ClassFileTypeSwitchExpression expression, Expression operand, AbstractLocalVariable temporary, List<AbstractLocalVariable> synthetics) {}

    /**
     * A switch with patterns is compiled to a switch on the result of typeSwitch(tmp, index), after the statements which copy the operand to a
     * temporary, check it is not null and reset the index: the switch is on the operand, without these statements.
     */
    private TypeSwitchContext selectTypeSwitchOperand(ClassFileTypeSwitchExpression typeSwitch, Statements statements, SwitchStatement switchStatement) {
        Expression operand = typeSwitch.getSelector();
        AbstractLocalVariable temporary = null;
        List<AbstractLocalVariable> synthetics = new ArrayList<>();
        int index = statements.size() - 1;

        // 'int index = 0;'
        if (typeSwitch.getRestartIndex() instanceof ClassFileLocalVariableReferenceExpression restart && index > 0
                && isAssignmentTo(statements.get(index - 1), restart.getLocalVariable())) {
            statements.remove(--index);
            synthetics.add(restart.getLocalVariable());
        }

        // 'Object tmp = o;'
        if (operand instanceof ClassFileLocalVariableReferenceExpression reference && index > 0 && isAssignmentTo(statements.get(index - 1), reference.getLocalVariable())) {
            temporary = reference.getLocalVariable();
            operand = statements.get(index - 1).getExpression().getRightExpression();
            statements.remove(--index);
            synthetics.add(temporary);

            // 'Objects.requireNonNull(o);'
            if (index > 0 && isRequireNonNull(statements.get(index - 1), operand)) {
                statements.remove(--index);
            }
        }

        switchStatement.setCondition(operand);
        return new TypeSwitchContext(typeSwitch, operand, temporary, synthetics);
    }

    /**
     * A 'switch' statement with patterns has to cover all the values: the 'default' which only leaves the 'switch' is no case for the byte code, but
     * it is for the source.
     */
    private static void addEmptyDefaultToTypeSwitch(SwitchStatement switchStatement) {
        boolean hasDefault = switchStatement.getBlocks().stream().anyMatch(block ->
                block instanceof SwitchStatement.LabelBlock labelBlock && (labelBlock.getLabel() == SwitchStatement.DEFAULT_LABEL || isUnconditional(labelBlock.getLabel()))
                || block instanceof SwitchStatement.MultiLabelsBlock multiLabelsBlock && multiLabelsBlock.getLabels().contains(SwitchStatement.DEFAULT_LABEL));

        if (!hasDefault) {
            Statements statements = new Statements();

            statements.add(BreakStatement.BREAK);
            switchStatement.getBlocks().add(new SwitchStatement.LabelBlock(SwitchStatement.DEFAULT_LABEL, statements));
        }
    }

    /** An unconditional pattern matches every value: a default beside it is rejected by the compiler */
    private static boolean isUnconditional(SwitchStatement.Label label) {
        return label instanceof SwitchStatement.ExpressionLabel expressionLabel
                && expressionLabel.getExpression() instanceof ClassFileInstanceOfPatternExpression pattern && pattern.isUnconditional();
    }

    /** The cases have been built: nothing refers to the temporary which held the operand, nor to the restart index */
    private void removeTypeSwitchSynthetics(TypeSwitchContext typeSwitch) {
        if (typeSwitch != null) {
            typeSwitch.synthetics().forEach(localVariableMaker::removeLocalVariable);
        }
    }

    private static boolean isAssignmentTo(Statement statement, AbstractLocalVariable localVariable) {
        Expression expression = statement.getExpression();

        return expression != null && expression.isBinaryOperatorExpression() && "=".equals(expression.getOperator())
                && expression.getLeftExpression() instanceof ClassFileLocalVariableReferenceExpression left && left.getLocalVariable() == localVariable;
    }

    /** The null check of the operand of the switch: 'dup' copies the operand, so the argument is the very expression which is copied to the temporary */
    private static boolean isRequireNonNull(Statement statement, Expression operand) {
        Expression expression = statement.getExpression();

        return expression != null && expression.isMethodInvocationExpression() && "requireNonNull".equals(expression.getName())
                && "java/util/Objects".equals(expression.getInternalTypeName())
                && expression.getParameters() != null && expression.getParameters().size() == 1 && expression.getParameters().getFirst() == operand;
    }

    /** 'case Integer i': the variable is bound by the first statement of the case, 'Integer i = (Integer) tmp;' */
    private static AbstractLocalVariable extractPatternBinding(TypeSwitchContext typeSwitch, Statements caseStatements) {
        if (typeSwitch == null || typeSwitch.temporary() == null || caseStatements.isEmpty()) {
            return null;
        }

        Expression expression = caseStatements.getFirst().getExpression();

        if (expression != null && expression.isBinaryOperatorExpression() && "=".equals(expression.getOperator())
                && expression.getLeftExpression() instanceof ClassFileLocalVariableReferenceExpression left) {
            Expression value = expression.getRightExpression();

            if (value.isCastExpression()) {
                value = value.getExpression();
            }
            if (value instanceof ClassFileLocalVariableReferenceExpression source && source.getLocalVariable() == typeSwitch.temporary()) {
                caseStatements.remove(0);
                left.getLocalVariable().setDeclared(true);
                return left.getLocalVariable();
            }
        }
        return null;
    }

    /** The type of the pattern: the one of its variable, with its type arguments, when the variable has the class of the label ('case ArrayList<String> list') */
    private static Type patternType(ObjectType labelType, AbstractLocalVariable patternVariable) {
        return patternVariable != null && patternVariable.getType() instanceof ObjectType variableType && variableType.getDimension() == 0
                && variableType.getInternalName().equals(labelType.getInternalName()) ? variableType : labelType;
    }

    /** The label of the case which is selected by an index of the labels of a 'switch' with patterns: a pattern (named later), 'null', a string or an integer */
    private static Expression switchLabelExpression(PatternBinding binding, Type selectorType, BasicBlock.SwitchCase switchCase) {
        if (binding == null || switchCase.getStringValue() != null) {
            return makeLabelExpression(selectorType, switchCase);
        }

        TypeSwitchContext typeSwitch = binding.typeSwitch();
        AbstractLocalVariable patternVariable = binding.variable();

        if (patternVariable != null && switchCase.isDefaultCase()) {
            // 'case String s' on a string selector is the default of the byte code
            return new ClassFileInstanceOfPatternExpression(UNKNOWN_LINE_NUMBER, typeSwitch.operand(), patternVariable.getType(), patternVariable, true);
        }

        int value = switchCase.getValue();
        List<Object> labels = typeSwitch.expression().getLabels();
        Object label = value >= 0 && value < labels.size() ? labels.get(value) : null;

        if (value == -1) {
            return new NullExpression(UNKNOWN_LINE_NUMBER, ObjectType.TYPE_UNDEFINED_OBJECT);
        }
        if (label instanceof ObjectType type) {
            return new ClassFileInstanceOfPatternExpression(UNKNOWN_LINE_NUMBER, typeSwitch.operand(), patternType(type, patternVariable), patternVariable);
        }
        if (label instanceof Type arrayType && arrayType.getDimension() > 0) {
            // 'case int[] xs'
            return new ClassFileInstanceOfPatternExpression(UNKNOWN_LINE_NUMBER, typeSwitch.operand(), arrayType, patternVariable);
        }
        if (label instanceof ClassFileTypeSwitchExpression.EnumLabel enumLabel) {
            ObjectType enumType = enumLabel.type();

            return new FieldReferenceExpression(UNKNOWN_LINE_NUMBER, enumType, new ObjectTypeReferenceExpression(UNKNOWN_LINE_NUMBER, enumType), enumType.getInternalName(),
                    enumLabel.name(), enumType.getDescriptor());
        }
        if (label instanceof String string) {
            return new StringConstantExpression(UNKNOWN_LINE_NUMBER, string);
        }
        if (label instanceof Integer integer) {
            return new IntegerConstantExpression(TYPE_INT, integer);
        }
        return makeLabelExpression(selectorType, switchCase);
    }

    private static Expression makeLabelExpression(Type selectorType, BasicBlock.SwitchCase switchCase) {
        if (switchCase.getStringValue() != null) {
            return new StringConstantExpression(UNKNOWN_LINE_NUMBER, switchCase.getStringValue());
        }
        return new IntegerConstantExpression(selectorType, switchCase.getValue());
    }

    private boolean tryMakeSwitchExpression(WatchDog watchdog, List<BasicBlock.SwitchCase> switchCases, Expression selector,
            DefaultStack<Expression> entryStack, Statements statements, Statements jumps, TypeSwitchContext typeSwitch) {
        Type selectorType = selector.getType();
        List<ParsedRuleGroup> parsedGroups = new ArrayList<>();

        for (int i = 0, len = switchCases.size(); i < len; i++) {
            BasicBlock.SwitchCase first = switchCases.get(i);
            BasicBlock target = first.getBasicBlock();
            int j = i + 1;

            while (j < len && target == switchCases.get(j).getBasicBlock()) {
                j++;
            }

            Statements subStatements = new Statements();

            stack.copy(entryStack);
            makeStatements(watchdog, target, subStatements, jumps);
            replacePreOperatorWithPostOperator(subStatements);
            // The value of a branch of a ternary operator which the rule ends with is left on the stack: it is not returned, it is the result of the rule
            replaceReturnsWithYields(subStatements);
            AbstractLocalVariable patternVariable = extractPatternBinding(typeSwitch, subStatements);

            Expression ruleResult = null;

            // The operands which precede the switch, such as the stream of a print, stay on the stack
            if (stack.size() == entryStack.size() + 1) {
                ruleResult = popSwitchRuleResult(subStatements);
            } else if (stack.size() != entryStack.size()) {
                parsedGroups.add(new ParsedRuleGroup(first.isDefaultCase(), i, j, subStatements, null, patternVariable));
                return false;
            }

            if (ruleResult == null) {
                // (nothing is left on the stack: the rule may be a ternary operator, whose branches are 'yield' statements)
                ruleResult = takeTernaryResultOf(subStatements);
            }

            parsedGroups.add(new ParsedRuleGroup(first.isDefaultCase(), i, j, subStatements, ruleResult, patternVariable));

            i = j - 1;
        }

        SwitchExpression switchExpression =
                buildSwitchExpression(selector.getLineNumber(), selector, selectorType, switchCases, parsedGroups, typeSwitch);

        statements.remove(statements.size() - 1);

        stack.copy(entryStack);
        stack.push(SwitchStatementMaker.makeSwitchEnum(bodyDeclaration, switchExpression, typeMaker));
        return true;
    }

    private Expression popSwitchRuleResult(Statements subStatements) {
        Expression ruleResult = stack.pop();
        if (!subStatements.isEmpty() && isBreak(subStatements.getLast())) {
            subStatements.removeLast();
        }
        return ruleResult.isNewArray() ? NewArrayMaker.make(subStatements, ruleResult) : ruleResult;
    }

    private void makeSwitchBlocks(WatchDog watchdog, List<BasicBlock.SwitchCase> switchCases, SwitchStatement switchStatement,
            Type selectorType, DefaultStack<Expression> entryStack, Statements jumps, TypeSwitchContext typeSwitch) {
        List<SwitchStatement.Block> blocks = switchStatement.getBlocks();
        Set<WatchDog.Link> walkedBeforeSwitch = watchdog.snapshot();

        for (int i = 0, len = switchCases.size(); i < len; i++) {
            BasicBlock.SwitchCase sc = switchCases.get(i);
            BasicBlock bb = sc.getBasicBlock();
            int j = i + 1;

            while (j < len && bb == switchCases.get(j).getBasicBlock()) {
                j++;
            }

            Statements subStatements = new Statements();

            stack.copy(entryStack);
            watchdog.restore(walkedBeforeSwitch);
            makeStatements(watchdog, bb, subStatements, jumps);
            replacePreOperatorWithPostOperator(subStatements);
            AbstractLocalVariable patternVariable = extractPatternBinding(typeSwitch, subStatements);

            blocks.add(makeSwitchBlock(sc, subStatements, switchCases, selectorType, i, j, typeSwitch == null ? null : new PatternBinding(typeSwitch, patternVariable)));

            i = j - 1;
        }
    }

    private static SwitchStatement.Block makeSwitchBlock(BasicBlock.SwitchCase sc, Statements subStatements,
            List<BasicBlock.SwitchCase> switchCases, Type selectorType, int i, int j, PatternBinding binding) {
        if (sc.isDefaultCase() && j == i + 1 && (binding == null || binding.variable() == null)) {
            return new SwitchStatement.LabelBlock(SwitchStatement.DEFAULT_LABEL, subStatements);
        }
        if (j == i + 1) {
            SwitchStatement.Label label =
                    new SwitchStatement.ExpressionLabel(switchLabelExpression(binding, selectorType, sc));
            return new SwitchStatement.LabelBlock(label, subStatements);
        }

        DefaultList<SwitchStatement.Label> labels = new DefaultList<>(j - i);

        for (int k = i; k < j; k++) {
            labels.add(switchCases.get(k).isDefaultCase() && (binding == null || binding.variable() == null) ? SwitchStatement.DEFAULT_LABEL
                    : new SwitchStatement.ExpressionLabel(switchLabelExpression(binding, selectorType, switchCases.get(k))));
        }

        // 'case null, default': the default comes last
        if (labels.remove(SwitchStatement.DEFAULT_LABEL)) {
            labels.add(SwitchStatement.DEFAULT_LABEL);
        }

        return new SwitchStatement.MultiLabelsBlock(labels, subStatements);
    }

    /**
     * @return true if a protected range of the handlers of a 'try' which has a 'finally' block leads to a 'goto' which jumps over the 'finally' handler: the copy of
     * the 'finally' statements which the normal completion of the 'try' block runs is not at the end of the block, as 'javac' puts it, but after the handler, as the
     * Eclipse compiler puts it
     */
    private static boolean isFinallyCopiedAfterTheHandler(BasicBlock tryBlock) {
        Code code = tryBlock.getControlFlowGraph().getMethod().getCode();
        Map<Integer, String> handlers = new HashMap<>();

        tryBlock.getExceptionHandlers().forEach(handler -> handlers.put(handler.getBasicBlock().getFromOffset(), handler.getInternalThrowableName()));

        return handlers.entrySet().stream().filter(handler -> handler.getValue() == null)
                .anyMatch(handler -> Arrays.stream(code.getExceptionTable()).anyMatch(entry -> exitsNormallyOverTheFinallyHandler(entry, handler.getKey(), handlers, code, tryBlock)));
    }

    /**
     * @return true if the range of the exception table ends with the jump of the normal exit over the handler 'finally' (the cheap tests
     *         come first: the table is scanned again only for a range whose handler is not one of the try)
     */
    private static boolean exitsNormallyOverTheFinallyHandler(CodeException entry, int handlerOffset, Map<Integer, String> handlers, Code code, BasicBlock tryBlock) {
        // the 'goto' (3 bytes) ends the range which the handler follows, or follows the range
        int jump = entry.getEndPC() == handlerOffset ? handlerOffset - 3 : entry.getEndPC();

        if (!jumpsOver(code.getCode(), jump, handlerOffset)) {
            return false;
        }
        if (handlers.containsKey(entry.getHandlerPC())) {
            return true;
        }
        // The normal exit can be the goto of a nested protected range, while the enclosing range also covers the nested catch handlers.
        return jump + (short) ((code.getCode()[jump + 1] & 255) << 8 | code.getCode()[jump + 2] & 255) == tryBlock.getNext().getFromOffset()
                && Arrays.stream(code.getExceptionTable()).anyMatch(outer -> outer.getHandlerPC() == handlerOffset
                        && outer.getStartPC() <= entry.getStartPC() && entry.getEndPC() <= outer.getEndPC());
    }

    private static boolean jumpsOver(byte[] code, int jump, int offset) {
        return jump >= 0 && jump + 2 < code.length && (code[jump] & 255) == GOTO && jump + (short) ((code[jump + 1] & 255) << 8 | code[jump + 2] & 255) > offset;
    }

    protected void parseTry(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps, boolean jsr, boolean eclipse) {
        Statements tryStatements;
        DefaultList<TryStatement.CatchClause> catchClauses = new DefaultList<>();
        Statements finallyStatements = null;
        boolean ecjTryWithResources = false;

        tryStatements = makeSubStatements(watchdog, basicBlock.getSub1(), statements, jumps);
        if (basicBlock.getNext().getType() == TYPE_LOOP_CONTINUE) {
            tryStatements.add(ContinueStatement.CONTINUE);
            basicBlock.setNext(END);
        }
        for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
            if (exceptionHandler.getInternalThrowableName() == null) {
                // 'finally' handler
                stack.push(FINALLY_EXCEPTION_EXPRESSION);

                Statements handlerStatements = makeSubStatements(watchdog, exceptionHandler.getBasicBlock(), statements, jumps);

                if (containsAddSuppressed(handlerStatements) && (majorVersion > MAJOR_1_8 || eclipse)) {
                    addThrowableCatchClause(exceptionHandler, handlerStatements, catchClauses);
                    ecjTryWithResources = true;
                    continue;
                }

                finallyStatements = handlerStatements;

                if (!finallyStatements.getFirst().isMonitorEnterStatement()) {
                    removeFinallyStatementsFlag |= !jsr;

                    Expression leftExpression = finallyStatements.getFirst().getExpression().getLeftExpression();

                    if (leftExpression.isLocalVariableReferenceExpression()) {
                        Statement statement = finallyStatements.getLast();

                        if (statement.isThrowStatement()) {
                            // Remove synthetic local variable
                            Expression expression = statement.getExpression();

                            if (expression.isLocalVariableReferenceExpression()) {
                                ClassFileLocalVariableReferenceExpression vre1 = (ClassFileLocalVariableReferenceExpression) expression;
                                ClassFileLocalVariableReferenceExpression vre2 = (ClassFileLocalVariableReferenceExpression) leftExpression;

                                if (vre1.getLocalVariable() == vre2.getLocalVariable()) {
                                    localVariableMaker.removeLocalVariable(vre2.getLocalVariable());
                                    // Remove first statement (storage of finally localVariable)
                                    finallyStatements.removeFirst();
                                }
                            }
                        }
                    }

                    // Remove last statement (throw finally localVariable)
                    finallyStatements.removeLast();
                }
            } else {
                stack.push(new NullExpression(typeMaker.makeFromInternalTypeName(exceptionHandler.getInternalThrowableName())));

                Statements catchStatements = new Statements();
                localVariableMaker.pushFrame(catchStatements);

                BasicBlock bb = exceptionHandler.getBasicBlock();
                int lineNumber = bb.getControlFlowGraph().getLineNumber(bb.getFromOffset());
                int index = ByteCodeParser.getExceptionLocalVariableIndex(bb);
                ObjectType ot = typeMaker.makeFromInternalTypeName(exceptionHandler.getInternalThrowableName());
                int offset = bb.getFromOffset();
                byte[] code = bb.getControlFlowGraph().getMethod().getCode().getCode();

                offset += ByteCodeParser.lengthOfExceptionStore(code, offset);

                AbstractLocalVariable exception = localVariableMaker.getExceptionLocalVariable(index, offset, ot);

                if (bb != null && bb.getNext().getPredecessors().size() > 1) {
                    bb.getNext().getPredecessors().remove(bb);
                    bb.setNext(END);
                }

                makeStatements(watchdog, bb, catchStatements, jumps);
                localVariableMaker.popFrame();
                removeExceptionReference(catchStatements);
                replaceSyntheticCatchReferences(catchStatements, exception);

                if (lineNumber != UNKNOWN_LINE_NUMBER) {
                    searchFirstLineNumberVisitor.init();
                    searchFirstLineNumberVisitor.visit(catchStatements);
                    if (searchFirstLineNumberVisitor.getLineNumber() == lineNumber) {
                        lineNumber = UNKNOWN_LINE_NUMBER;
                    }
                }

                replacePreOperatorWithPostOperator(catchStatements);

                ClassFileTryStatement.CatchClause cc = new ClassFileTryStatement.CatchClause(lineNumber, ot, exception, catchStatements);

                if (exceptionHandler.getOtherInternalThrowableNames() != null) {
                    for (String name : exceptionHandler.getOtherInternalThrowableNames()) {
                        cc.addType(typeMaker.makeFromInternalTypeName(name));
                    }
                }

                catchClauses.add(cc);
            }
        }
        if (!ecjTryWithResources && majorVersion > MAJOR_1_8) {
            for (TryStatement.CatchClause catchClause : catchClauses) {
                if (ObjectType.TYPE_THROWABLE.equals(catchClause.getType())
                        && containsAddSuppressed(catchClause.getStatements())) {
                    ecjTryWithResources = true;
                    break;
                }
            }
        }

        // 'try', 'try-with-resources' or 'synchronized' ?
        Statement statement = null;

        if (!Utils.isEmpty(finallyStatements) && finallyStatements.getFirst().isMonitorExitStatement()) {
            statement = SynchronizedStatementMaker.make(localVariableMaker, statements, withItsCatchClauses(tryStatements, catchClauses, jsr));
        } else {
            boolean allowResourceExpression = majorVersion > MAJOR_1_8;
            boolean allowEcjPattern = ecjTryWithResources || eclipse;
            if (majorVersion > MAJOR_1_8) {
                statement = TryWithResourcesStatementMaker.make(
                        localVariableMaker,
                        statements,
                        tryStatements,
                        catchClauses,
                        finallyStatements,
                        allowEcjPattern,
                        allowResourceExpression);
            } else if (majorVersion >= MAJOR_1_7) {
                statement = TryWithResourcesStatementMaker.makeLegacy(localVariableMaker, statements, tryStatements, catchClauses, finallyStatements);
                if (statement == null) {
                    statement = TryWithResourcesStatementMaker.make(
                            localVariableMaker,
                            statements,
                            tryStatements,
                            catchClauses,
                            finallyStatements,
                            allowEcjPattern,
                            allowResourceExpression);
                }
            }
            if (statement == null) {
                ClassFileTryStatement tryStatement = new ClassFileTryStatement(tryStatements, catchClauses, finallyStatements, jsr);

                tryStatement.setProtectsAccessorsOnly(protectsAccessorsOnly(basicBlock));
                tryStatement.setFinallyCopyFollows(isFinallyCopiedAfterTheHandler(basicBlock));
                statement = tryStatement;
            } else {
                mergeTryWithResourcesStatementFlag = true;
            }
        }

        statements.add(statement);
        makeStatements(watchdog, basicBlock.getNext(), statements, jumps);

    }

    /**
     * The Eclipse compiler protects with the handler of the monitor the body of a 'synchronized' block which has 'catch' clauses: one 'try' statement has
     * them and the handler of the monitor. The body of the block is the 'try' of these clauses.
     */
    private static Statements withItsCatchClauses(Statements tryStatements, DefaultList<TryStatement.CatchClause> catchClauses, boolean jsr) {
        if (catchClauses.isEmpty()) {
            return tryStatements;
        }

        Statements body = new Statements();

        body.add(new ClassFileTryStatement(tryStatements, catchClauses, null, jsr));
        return body;
    }

    /**
     * javac protects each invocation of an accessor of a record pattern by its own entry of the exception table, which is exactly the 'invokevirtual' instruction. A
     * hand-written 'try' which looks the same covers more.
     */
    private static boolean protectsAccessorsOnly(BasicBlock tryBlock) {
        Code code = tryBlock.getControlFlowGraph().getMethod().getCode();
        CodeException[] table = code.getExceptionTable();
        boolean found = false;

        if (table == null) {
            return false;
        }
        for (ExceptionHandler exceptionHandler : tryBlock.getExceptionHandlers()) {
            int handlerOffset = exceptionHandler.getBasicBlock().getFromOffset();

            for (CodeException entry : table) {
                if (entry.getHandlerPC() == handlerOffset) {
                    if (entry.getEndPC() - entry.getStartPC() != INVOKEVIRTUAL_LENGTH || (code.getCode()[entry.getStartPC()] & 255) != Const.INVOKEVIRTUAL) {
                        return false;
                    }
                    found = true;
                }
            }
        }
        return found;
    }

    protected void removeExceptionReference(Statements catchStatements) {
        if (!catchStatements.isEmpty() && catchStatements.getFirst().isExpressionStatement()) {
            Expression exp = catchStatements.getFirst().getExpression();

            if (exp.isBinaryOperatorExpression()) {
                if (exp.getLeftExpression().isLocalVariableReferenceExpression() && exp.getRightExpression().isNullExpression()) {
                    catchStatements.removeFirst();
                }
            } else if (exp.isNullExpression()) {
                catchStatements.removeFirst();
            }
        }
    }

    protected void parseJSR(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps) {
        int statementCount = statements.size();

        parseByteCode(basicBlock, statements);
        makeStatements(watchdog, basicBlock.getBranch(), statements, jumps);
        makeStatements(watchdog, basicBlock.getNext(), statements, jumps);

        // Remove synthetic local variable
        ExpressionStatement es = (ExpressionStatement)statements.get(statementCount);
        BinaryOperatorExpression boe = (BinaryOperatorExpression)es.getExpression();
        ClassFileLocalVariableReferenceExpression vre = (ClassFileLocalVariableReferenceExpression)boe.getLeftExpression();

        localVariableMaker.removeLocalVariable(vre.getLocalVariable());
        // Remove first statement (storage of JSR return offset)
        statements.remove(statementCount);
    }

    private static void replaceSyntheticCatchReferences(
            BaseStatement catchStatements,
            AbstractLocalVariable exceptionLocalVariable) {
        if (catchStatements == null || exceptionLocalVariable == null || exceptionLocalVariable.getIndex() < 0) {
            return;
        }
        catchStatements.accept(new AbstractJavaSyntaxVisitor() {
            @Override
            public void visit(LocalVariableReferenceExpression expression) {
                if (expression instanceof ClassFileLocalVariableReferenceExpression ref) {
                    AbstractLocalVariable localVariable = ref.getLocalVariable();
                    if (localVariable != null
                            && localVariable.getIndex() == exceptionLocalVariable.getIndex()
                            && localVariable.getName() != null
                            && localVariable.getName().startsWith("SYNTHETIC_LOCAL_VARIABLE_")) {
                        ref.setLocalVariable(exceptionLocalVariable);
                        exceptionLocalVariable.addReference(ref);
                    }
                }
                super.visit(expression);
            }
        });
    }

    private boolean isRecord(String internalName) {
        TypeMaker.TypeTypes typeTypes = typeMaker.makeTypeTypes(internalName);

        return typeTypes != null && typeTypes.getSuperType() != null && "java/lang/Record".equals(typeTypes.getSuperType().getInternalName());
    }

    protected void parseIf(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps) {
        BasicBlock condition = basicBlock.getCondition();

        if (condition.getType() == TYPE_CONDITION_AND) {
            condition = condition.getSub1();
        }

        if (ByteCodeParser.isAssertCondition(internalTypeName, condition)) {
            Expression cond;

            if (condition == basicBlock.getCondition()) {
                cond = new BooleanExpression(condition.getFirstLineNumber(), false);
            } else {
                condition = basicBlock.getCondition().getSub2();
                condition.inverseCondition();
                makeStatements(watchdog, condition, statements, jumps);
                cond = stack.pop();
            }

            Statements subStatements = makeSubStatements(watchdog, basicBlock.getSub1(), statements, jumps);
            Expression message = null;

            if (subStatements.getFirst().isThrowStatement()) {
                Expression e = subStatements.getFirst().getExpression();
                if (e.isNewExpression()) {
                    BaseExpression parameters = e.getParameters();
                    if (Utils.isSingleton(parameters)) {
                        message = parameters.getFirst();
                    }
                }
            }

            statements.add(new AssertStatement(cond, message));
            makeStatements(watchdog, basicBlock.getNext(), statements, jumps);
        } else {
            makeStatements(watchdog, basicBlock.getCondition(), statements, jumps);
            Expression cond = stack.pop();
            int depth = stack.size();
            Statements subStatements = makeSubStatements(watchdog, basicBlock.getSub1(), statements, jumps);
            // The branch of an 'if' without 'else' which leaves a value jumps with it to the end of the switch: the value is yielded by the branch
            if (isLeftForTheJump(stack.size() - depth, basicBlock.getSub1())) {
                subStatements.add(new ReturnExpressionStatement(stack.pop()));
            }
            boolean thenExitsLoop = !subStatements.isEmpty()
                    && basicBlock.getSub1().getNext() == END
                    && basicBlock.getNext().getType() == TYPE_LOOP_START
                    && hasLoopExitJumpAtEnd(basicBlock.getSub1())
                    && !isTerminalStatement(subStatements.getLast());
            statements.add(thenExitsLoop
                    ? new ClassFileIfStatement(cond, subStatements)
                    : new IfStatement(cond, subStatements));
            int index = statements.size();
            makeStatements(watchdog, basicBlock.getNext(), statements, jumps);

            if (RecordPatternInstanceOfRewriter.rewrite(cond, subStatements, statements, index, this::isRecord)) {
                return;
            }

            if (stack.size() == 1 && basicBlock.getNext().matchType(TYPE_GOTO_IN_TERNARY_OPERATOR) && !statements.isEmpty() && statements.getLast() instanceof IfStatement) {
                IfStatement ifStatement = (IfStatement) statements.getLast();
                BaseStatement thenStatements = ifStatement.getStatements();
                if (thenStatements.size() == 1) {
                    Statement thenStatement = thenStatements.getFirst();
                    if ((thenStatement instanceof ReturnExpressionStatement returnExp) && returnExp.getExpression().getType().equals(stack.peek().getType())) {
                        Expression exp = stack.pop();
                        statements.add(new ReturnExpressionStatement(exp.getLineNumber(), exp));
                    }
                }
            }

            if (subStatements.size() == 1 &&
                    index+1 == statements.size() &&
                    subStatements.getFirst().isReturnExpressionStatement() &&
                    statements.get(index).isReturnExpressionStatement()) {
                Statement cfres1 = subStatements.getFirst();

                if (cond.getLineNumber() >= cfres1.getLineNumber()) {
                    Statement cfres2 = statements.get(index);

                    if (cfres1.getLineNumber() == cfres2.getLineNumber()) {
                        statements.subList(index-1, statements.size()).clear();
                        statements.add(new ReturnExpressionStatement(newTernaryOperatorExpression(
                            cfres1.getLineNumber(), cond, cfres1.getExpression(), cfres2.getExpression())));
                    }
                }
            }
        }
    }

    /** @return true if the sequence of blocks has pushed one value, and ends with a jump which takes it to the code which consumes it */
    static boolean isLeftForTheJump(int pushedValues, BasicBlock first) {
        if (pushedValues != 1) {
            return false;
        }

        BasicBlock block = first;

        while (block.getType() != TYPE_GOTO_IN_TERNARY_OPERATOR && block.matchType(GROUP_SINGLE_SUCCESSOR)) {
            block = block.getNext();
        }
        return block.getType() == TYPE_GOTO_IN_TERNARY_OPERATOR;
    }

    private static boolean isTerminalStatement(Statement statement) {
        if (statement instanceof ClassFileBreakContinueStatement classFileStatement) {
            return classFileStatement.getStatement() == null
                    || isTerminalStatement(classFileStatement.getStatement());
        }
        return statement instanceof BreakStatement
                || statement instanceof ContinueStatement
                || statement instanceof ReturnStatement
                || statement instanceof ReturnExpressionStatement
                || statement instanceof ThrowStatement;
    }

    private boolean hasLoopExitJumpAtEnd(BasicBlock basicBlock) {
        if (basicBlock.getControlFlowGraph() == null) {
            return false;
        }
        byte[] code = basicBlock.getControlFlowGraph().getMethod().getCode().getCode();
        // The branch-ending goto is either split into its own block, sitting at the
        // branch's exclusive end offset, or retained as the branch's own last instruction.
        return isLoopExitGoto(code, basicBlock.getToOffset())
                || isLoopExitGoto(code, ByteCodeUtil.getLastInstructionOffset(basicBlock));
    }

    private boolean isLoopExitGoto(byte[] code, int offset) {
        int target = forwardGotoTarget(code, offset);
        if (target < 0) {
            return false;
        }
        if (loopBreakTargetOffset > 0 && target == loopBreakTargetOffset) {
            return true;
        }
        // A forward jump onto this loop's own backedge is an if/else join, not an exit.
        // A break out of a loop nested at the end of an outer loop body lands on the
        // outer loop's backedge instead.
        return !isBackedgeOfCurrentLoop(code, target);
    }

    private boolean isBackedgeOfCurrentLoop(byte[] code, int offset) {
        if (loopStartOffset < 0 || offset < 0 || offset + 2 >= code.length || (code[offset] & 0xFF) != GOTO) {
            return false;
        }
        int delta = (short) (((code[offset + 1] & 0xFF) << 8) | (code[offset + 2] & 0xFF));
        return delta < 0 && offset + delta == loopStartOffset;
    }

    private static int forwardGotoTarget(byte[] code, int offset) {
        if (offset < 0 || offset + 2 >= code.length || (code[offset] & 0xFF) != GOTO) {
            return -1;
        }
        int delta = (short) (((code[offset + 1] & 0xFF) << 8) | (code[offset + 2] & 0xFF));
        return delta > 0 ? offset + delta : -1;
    }

    protected void parseLoop(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps) {
        // Loop-exit tracking is relative to the innermost loop: a 'switch' enclosing this loop must not
        // make this loop's own exits look like they need labeled breaks.
        int enclosingSwitchDepth = switchDepthInLoop;
        int enclosingLoopBreakTarget = loopBreakTargetOffset;
        int enclosingLoopStart = loopStartOffset;
        switchDepthInLoop = 0;
        loopBreakTargetOffset = basicBlock.getNext().getFromOffset();
        loopStartOffset = basicBlock.getFromOffset();
        try {
            parseLoopBody(watchdog, basicBlock, statements, jumps);
        } finally {
            switchDepthInLoop = enclosingSwitchDepth;
            loopBreakTargetOffset = enclosingLoopBreakTarget;
            loopStartOffset = enclosingLoopStart;
        }

        makeStatements(watchdog, basicBlock.getNext(), statements, jumps);
    }

    private void parseLoopBody(WatchDog watchdog, BasicBlock basicBlock, Statements statements, Statements jumps) {
        BasicBlock sub1 = basicBlock.getSub1();
        BasicBlock updateBasicBlock = null;

        if (sub1.getType() == TYPE_IF && sub1.getCondition() == END) {
            updateBasicBlock = sub1.getNext();
            sub1 = sub1.getSub1();
        }

        if ((sub1.getType() == TYPE_IF || (sub1.getType() == TYPE_IF_ELSE && sub1.getSub2() == LOOP_END))
                && parseConditionalLoop(watchdog, basicBlock, sub1, updateBasicBlock, statements, jumps)) {
            return;
        }

        BasicBlock next = sub1.getNext();
        BasicBlock last = sub1;

        while (next.matchType(GROUP_SINGLE_SUCCESSOR) && next.getPredecessors().size() == 1) {
            last = next;
            next = next.getNext();
        }

        if (next == LOOP_START && last.getType() == TYPE_IF && last.getSub1() == LOOP_END && countStartLoop(sub1) == 1) {
            parseDoWhileLoop(watchdog, basicBlock, sub1, last, updateBasicBlock, statements, jumps);
        } else {
            // Infinite loop
            Statements subStatements = makeSubStatements(watchdog, sub1, statements, jumps, updateBasicBlock);
            Statements[] body = {subStatements};
            Expression condition = extractConditionOfTheHeader(statements, body);

            if (condition == null) {
                statements.add(LoopStatementMaker.makeLoop(localVariableMaker, basicBlock, statements, subStatements, jumps));
            } else {
                statements.add(LoopStatementMaker.makeLoop(
                    majorVersion, typeBounds, localVariableMaker, basicBlock, statements, condition, body[0], jumps));
            }
        }
    }

    /**
     * The condition of a loop which contains a ternary operator is not recognized from the jumps: the loop is an infinite one which starts
     * with 'if (!condition) break;' (ECJ) or which is 'if (condition) { ...; continue; } break;' (javac). It is the condition of a 'for' or of
     * a 'while' if it is on the line of the initialization or of the update.
     *
     * @return the condition, after the removal of its test from 'subStatements', or null
     */
    private static Expression extractConditionOfTheHeader(Statements statements, Statements[] body) {
        Statements subStatements = body[0];

        if (subStatements.isEmpty() || !subStatements.getFirst().isIfStatement() || subStatements.getFirst().isIfElseStatement()) {
            return null;
        }

        IfStatement ifStatement = (IfStatement)subStatements.getFirst();
        Expression test = ifStatement.getCondition();
        int lineNumber = test.getLineNumber();

        if (lineNumber <= 0) {
            return null;
        }

        BaseStatement thenBody = ifStatement.getStatements();

        if (isBreak(thenBody) && subStatements.size() > 1) {
            // The body starts with the test which leaves the loop: it is the negation of the condition
            if (!isOnTheLineOf(lineNumber, statements, subStatements.getLast())) {
                return null;
            }
            subStatements.removeFirst();
            return BooleanReturnRewriter.negate(test);
        }

        if (subStatements.size() == 2 && isBreak(subStatements.getLast())
         && thenBody instanceof Statements thenStatements && thenStatements.size() > 1 && thenStatements.getLast() == ContinueStatement.CONTINUE) {
            // The body is the test of the condition, which continues the loop with its statements, then the exit
            if (!isOnTheLineOf(lineNumber, statements, thenStatements.get(thenStatements.size() - 2))) {
                return null;
            }
            // The local variables of the body are declared in its list of statements
            thenStatements.removeLast();
            body[0] = thenStatements;
            return test;
        }

        return null;
    }

    private static boolean isBreak(BaseStatement statement) {
        if (statement instanceof Statements list && list.size() == 1) {
            statement = list.getFirst();
        }
        return statement instanceof BreakStatement breakStatement && breakStatement.getLabel() == null;
    }

    /** @return true if the update or the initialization is on the line of the condition */
    private static boolean isOnTheLineOf(int lineNumber, Statements statements, Statement update) {
        return lineNumberOf(update) == lineNumber || !statements.isEmpty() && lineNumberOf(statements.getLast()) == lineNumber;
    }

    private static int lineNumberOf(Statement statement) {
        return statement.isExpressionStatement() ? statement.getExpression().getLineNumber() : Expression.UNKNOWN_LINE_NUMBER;
    }

    /** Handles loops whose body starts with the loop condition; returns false when the shape doesn't match. */
    private boolean parseConditionalLoop(WatchDog watchdog, BasicBlock basicBlock, BasicBlock ifBB, BasicBlock updateBasicBlock,
            Statements statements, Statements jumps) {
        if (ifBB.getNext() == LOOP_END || ifBB.getSub2() == LOOP_END) {
            // 'while' or 'for' loop
            makeStatements(watchdog, ifBB.getCondition(), statements, jumps);
            statements.add(LoopStatementMaker.makeLoop(
                majorVersion, typeBounds, localVariableMaker, basicBlock, statements, stack.pop(),
                makeSubStatements(watchdog, ifBB.getSub1(), statements, jumps, updateBasicBlock), jumps));
            return true;
        }

        if (ifBB.getSub1() != LOOP_END) {
            return false;
        }

        if (ifBB.getNext() == LOOP_START) {
            // 'do-while' pattern
            ifBB.getCondition().inverseCondition();

            Statements subStatements = new Statements();

            makeStatements(watchdog, ifBB.getCondition(), subStatements, jumps);
            replacePreOperatorWithPostOperator(subStatements);
            statements.add(LoopStatementMaker.makeDoWhileLoop(basicBlock, stack.pop(), subStatements, jumps));
        } else {
            // 'while' or 'for' loop
            ifBB.getCondition().inverseCondition();
            makeStatements(watchdog, ifBB.getCondition(), statements, jumps);
            statements.add(LoopStatementMaker.makeLoop(
                majorVersion, typeBounds, localVariableMaker, basicBlock, statements, stack.pop(),
                makeSubStatements(watchdog, ifBB.getNext(), statements, jumps, updateBasicBlock), jumps));
        }

        return true;
    }

    private void parseDoWhileLoop(WatchDog watchdog, BasicBlock basicBlock, BasicBlock sub1, BasicBlock last,
            BasicBlock updateBasicBlock, Statements statements, Statements jumps) {
        Statements subStatements;

        last.getCondition().inverseCondition();
        last.setType(TYPE_END);

        if (sub1.getType() == TYPE_LOOP && sub1.getNext() == last && countStartLoop(sub1.getSub1()) == 0) {
            changeEndLoopToStartLoop(new BitSet(), sub1.getSub1());
            subStatements = makeSubStatements(watchdog, sub1.getSub1(), statements, jumps, updateBasicBlock);

            if (subStatements.getLast() != ContinueStatement.CONTINUE) {
                throw new IllegalStateException("StatementMaker.parseLoop(...) : unexpected basic block for create a do-while loop");
            }

            subStatements.removeLast();
        } else {
            createDoWhileContinue(last);
            subStatements = makeSubStatements(watchdog, sub1, statements, jumps, updateBasicBlock);
        }

        makeStatements(watchdog, last.getCondition(), subStatements, jumps);
        statements.add(LoopStatementMaker.makeDoWhileLoop(basicBlock, stack.pop(), subStatements, jumps));
    }

    protected int countStartLoop(BasicBlock bb) {
        int count = 0;

        while (bb.matchType(GROUP_SINGLE_SUCCESSOR)) {
            switch (bb.getType()) {
                case TYPE_SWITCH:
                    for (SwitchCase switchCase : bb.getSwitchCases()) {
                        count += countStartLoop(switchCase.getBasicBlock());
                    }
                    break;
                case TYPE_TRY, TYPE_TRY_JSR, TYPE_TRY_ECLIPSE:
                    count += countStartLoop(bb.getSub1());

                    for (ExceptionHandler exceptionHandler : bb.getExceptionHandlers()) {
                        count += countStartLoop(exceptionHandler.getBasicBlock());
                    }
                    break;
                case TYPE_IF_ELSE, TYPE_TERNARY_OPERATOR:
                    count += countStartLoop(bb.getSub2());
                    // intended fall through
                case TYPE_IF:
                    count += countStartLoop(bb.getSub1());
                    break;
            }

            bb = bb.getNext();
        }

        if (bb.getType() == TYPE_LOOP_START) {
            count++;
        }

        return count;
    }

    protected void createDoWhileContinue(BasicBlock last) {
        boolean change;

        do {
            change = false;

            for (BasicBlock predecessor : last.getPredecessors()) {
                if (predecessor.getType() == TYPE_IF) {
                    BasicBlock l = predecessor.getSub1();

                    if (l.matchType(GROUP_SINGLE_SUCCESSOR)) {
                        BasicBlock n = l.getNext();

                        while (n.matchType(GROUP_SINGLE_SUCCESSOR)) {
                            l = n;
                            n = n.getNext();
                        }

                        if (n == END) {
                            // Transform 'if' to 'if-continue'
                            predecessor.getCondition().inverseCondition();
                            predecessor.setNext(predecessor.getSub1());
                            last.getPredecessors().remove(predecessor);
                            last.getPredecessors().add(l);
                            l.setNext(last);
                            predecessor.setSub1(LOOP_START);
                            change = true;
                        }
                    }
                }
            }
        } while (change);
    }

    protected static void changeEndLoopToStartLoop(BitSet visited, BasicBlock basicBlock) {
        if (!basicBlock.matchType(GROUP_END| TYPE_LOOP_END) && !visited.get(basicBlock.getIndex())) {
            visited.set(basicBlock.getIndex());

            switch (basicBlock.getType()) {
                case TYPE_CONDITIONAL_BRANCH, TYPE_JSR, TYPE_CONDITION:
                    if (basicBlock.getBranch() == LOOP_END) {
                        basicBlock.setBranch(LOOP_START);
                    } else {
                        changeEndLoopToStartLoop(visited, basicBlock.getBranch());
                    }
                    // intended fall through
                case TYPE_START, TYPE_STATEMENTS, TYPE_GOTO, TYPE_GOTO_IN_TERNARY_OPERATOR, TYPE_LOOP:
                    if (basicBlock.getNext() == LOOP_END) {
                        basicBlock.setNext(LOOP_START);
                    } else {
                        changeEndLoopToStartLoop(visited, basicBlock.getNext());
                    }
                    break;
                case TYPE_TRY_DECLARATION, TYPE_TRY, TYPE_TRY_JSR, TYPE_TRY_ECLIPSE:
                    for (ExceptionHandler exceptionHandler : basicBlock.getExceptionHandlers()) {
                        if (exceptionHandler.getBasicBlock() == LOOP_END) {
                            exceptionHandler.setBasicBlock(LOOP_START);
                        } else {
                            changeEndLoopToStartLoop(visited, exceptionHandler.getBasicBlock());
                        }
                    }
                    break;
                case TYPE_IF_ELSE, TYPE_TERNARY_OPERATOR:
                    if (basicBlock.getSub2() == LOOP_END) {
                        basicBlock.setSub2(LOOP_START);
                    } else {
                        changeEndLoopToStartLoop(visited, basicBlock.getSub2());
                    }
                    // intended fall through
                case TYPE_IF:
                    if (basicBlock.getSub1() == LOOP_END) {
                        basicBlock.setSub1(LOOP_START);
                    } else {
                        changeEndLoopToStartLoop(visited, basicBlock.getSub1());
                    }
                    if (basicBlock.getNext() == LOOP_END) {
                        basicBlock.setNext(LOOP_START);
                    } else {
                        changeEndLoopToStartLoop(visited, basicBlock.getNext());
                    }
                    break;
                case TYPE_SWITCH, TYPE_SWITCH_DECLARATION:
                    for (SwitchCase switchCase : basicBlock.getSwitchCases()) {
                        if (switchCase.getBasicBlock() == LOOP_END) {
                            switchCase.setBasicBlock(LOOP_START);
                        } else {
                            changeEndLoopToStartLoop(visited, switchCase.getBasicBlock());
                        }
                    }
                    break;
            }
        }
    }

    /** A store followed by a load of the same local in a ternary arm is an assignment
     * expression in that arm, not an unconditional statement before the test. */
    private Expression makeTernaryOperand(WatchDog watchdog, BasicBlock block, Statements statements, Statements jumps) {
        int size = statements.size();
        Expression operand = makeExpression(watchdog, block, statements, jumps);
        if (statements.size() == size + 1 && operand instanceof ClassFileLocalVariableReferenceExpression reference
                && isAssignmentTo(statements.getLast(), reference.getLocalVariable())) {
            Expression assignment = statements.getLast().getExpression();
            statements.removeLast();
            return assignment;
        }
        return operand;
    }

    protected Expression parseTernaryOperator(int lineNumber, Expression condition, Expression exp1, Expression exp2) {
        if (ObjectType.TYPE_CLASS.equals(exp1.getType()) && ObjectType.TYPE_CLASS.equals(exp2.getType()) && condition.isBinaryOperatorExpression() && condition.getLeftExpression().isFieldReferenceExpression() && condition.getRightExpression().isNullExpression()) {
            FieldReferenceExpression freCond = (FieldReferenceExpression) condition.getLeftExpression();

            if (freCond.getInternalTypeName().equals(internalTypeName)) {
                String fieldName = freCond.getName();

                if (fieldName.startsWith(StringConstants.CLASS_DOLLAR)) {
                    if ("==".equals(condition.getOperator()) && exp1.isBinaryOperatorExpression() && checkFieldReference(fieldName, exp2)) {
                        if (exp1.getRightExpression().isMethodInvocationExpression() && checkFieldReference(fieldName, exp1.getLeftExpression())) {
                            MethodInvocationExpression mie = (MethodInvocationExpression) exp1.getRightExpression();

                            if (mie.getParameters().isStringConstantExpression() && StringConstants.CLASS_DOLLAR.equals(mie.getName()) && mie.getInternalTypeName().equals(internalTypeName)) {
                                // JDK 1.4.2 '.class' found ==> Convert '(class$java$lang$String == null) ? (class$java$lang$String = TestDotClass.class$("java.lang.String") : class$java$lang$String)' to 'String.class'
                                return createObjectTypeReferenceDotClassExpression(lineNumber, fieldName, mie);
                            }
                        }
                    } else if ("!=".equals(condition.getOperator()) && exp2.isBinaryOperatorExpression() && checkFieldReference(fieldName, exp1) && exp2.getRightExpression().isMethodInvocationExpression() && checkFieldReference(fieldName, exp2.getLeftExpression())) {
                        MethodInvocationExpression mie = (MethodInvocationExpression) exp2.getRightExpression();

                        if (mie.getParameters().isStringConstantExpression() && StringConstants.CLASS_DOLLAR.equals(mie.getName()) && mie.getInternalTypeName().equals(internalTypeName)) {
                            // JDK 1.1.8 '.class' found ==> Convert '(class$java$lang$String != null) ? class$java$lang$String : (class$java$lang$String = TestDotClass.class$("java.lang.String"))' to 'String.class'
                            return createObjectTypeReferenceDotClassExpression(lineNumber, fieldName, mie);
                        }
                    }
                }
            }
        }

        return newTernaryOperatorExpression(lineNumber, condition, exp1, exp2);
    }

    protected TernaryOperatorExpression newTernaryOperatorExpression(int lineNumber, Expression condition, Expression expressionTrue, Expression expressionFalse) {
        Type expressionTrueType = expressionTrue.getType();
        Type expressionFalseType = expressionFalse.getType();
        Type type;

        if (expressionTrue.isNullExpression()) {
            type = expressionFalseType;
        } else if (expressionFalse.isNullExpression() || expressionTrueType.equals(expressionFalseType)) {
            type = expressionTrueType;
        } else if (expressionTrueType.isPrimitiveType() && expressionFalseType.isPrimitiveType()) {
            int flags = ((PrimitiveType)expressionTrueType).getFlags() | ((PrimitiveType)expressionFalseType).getFlags();

            if ((flags & FLAG_DOUBLE) != 0) {
                type = TYPE_DOUBLE;
            } else if ((flags & FLAG_FLOAT) != 0) {
                type = TYPE_FLOAT;
            } else if ((flags & FLAG_LONG) != 0) {
                type = TYPE_LONG;
            } else {
                flags = ((PrimitiveType)expressionTrueType).getFlags() & ((PrimitiveType)expressionFalseType).getFlags();
                PrimitiveType undecidedType = undecidedPrimitiveType(flags);

                if (undecidedType != null) {
                    // Both are constants like 'cond ? 32 : 0': the type is not known yet and a 'char' variable can still receive the value
                    type = undecidedType;
                } else if ((flags & FLAG_INT) != 0) {
                    type = TYPE_INT;
                } else if ((flags & FLAG_SHORT) != 0) {
                    type = TYPE_SHORT;
                } else if ((flags & FLAG_CHAR) != 0) {
                    type = TYPE_CHAR;
                } else if ((flags & FLAG_BYTE) != 0) {
                    type = TYPE_BYTE;
                } else {
                    type = MAYBE_BOOLEAN_TYPE;
                }
            }
        } else if (expressionTrueType.isObjectType() && expressionFalseType.isObjectType()) {
            if (typeMaker.isAssignable(typeBounds, (ObjectType)expressionTrueType, (ObjectType)expressionFalseType)) {
                type = getTernaryOperatorExpressionType((ObjectType)expressionTrueType, (ObjectType)expressionFalseType);
            } else if (typeMaker.isAssignable(typeBounds, (ObjectType)expressionFalseType, (ObjectType)expressionTrueType)) {
                type = getTernaryOperatorExpressionType((ObjectType)expressionFalseType, (ObjectType)expressionTrueType);
            } else {
                type = TYPE_UNDEFINED_OBJECT;
            }
        } else {
            type = TYPE_UNDEFINED_OBJECT;
        }

        return new TernaryOperatorExpression(lineNumber, type, condition, expressionTrue, expressionFalse);
    }

    private static PrimitiveType undecidedPrimitiveType(int flags) {
        for (PrimitiveType candidate : UNDECIDED_PRIMITIVE_TYPES) {
            if (candidate.getFlags() == flags) {
                return candidate;
            }
        }
        return null;
    }

    protected Type getTernaryOperatorExpressionType(ObjectType ot1, ObjectType ot2) {
        if (ot1.getTypeArguments() != null) {
            if (ot2.getTypeArguments() == null) {
                return ot1.createType(null);
            }
            if (!ot1.isTypeArgumentAssignableFrom(typeMaker, Collections.emptyMap(), typeBounds, ot2)) {
                if (ot2.isTypeArgumentAssignableFrom(typeMaker, Collections.emptyMap(), typeBounds, ot1)) {
                    return ot1.createType(ot2.getTypeArguments());
                }
                return ot1.createType(null);
            }
        }
        return ot1;
    }

    protected boolean checkFieldReference(String fieldName, Expression expression) {
        if (expression.isFieldReferenceExpression()) {
            FieldReferenceExpression fre = (FieldReferenceExpression) expression;
            return fre.getName().equals(fieldName) && fre.getInternalTypeName().equals(internalTypeName);
        }

        return false;
    }

    protected Expression createObjectTypeReferenceDotClassExpression(int lineNumber, String fieldName, MethodInvocationExpression mie) {
        // Add SYNTHETIC flags to field
        memberVisitor.init(fieldName);

        for (ClassFileFieldDeclaration field : bodyDeclaration.getFieldDeclarations()) {
            field.getFieldDeclarators().accept(memberVisitor);
            if (memberVisitor.found()) {
                field.setFlags(field.getFlags() | ACC_SYNTHETIC);
                break;
            }
        }

        // Add SYNTHETIC flags to method named 'class$'
        memberVisitor.init(StringConstants.CLASS_DOLLAR);

        for (ClassFileConstructorOrMethodDeclaration member : bodyDeclaration.getMethodDeclarations()) {
            member.accept(memberVisitor);
            if (memberVisitor.found()) {
                member.setFlags(member.getFlags() | ACC_SYNTHETIC);
                break;
            }
        }

        String typeName = mie.getParameters().getStringValue();
        ObjectType ot = typeMaker.makeFromInternalTypeName(typeName.replace('.', '/'));

        return new TypeReferenceDotClassExpression(lineNumber, ot);
    }

    protected void parseByteCode(BasicBlock basicBlock, Statements statements) {
        byteCodeParser.parse(basicBlock, statements, stack, enclosingInstances);
    }

    protected void replacePreOperatorWithPostOperator(Statements statements) {

        for (Statement statement : statements) {
            if (statement.getExpression().isPreOperatorExpression()) {
                Expression poe = statement.getExpression();
                String operator = poe.getOperator();

                if (("++".equals(operator) || "--".equals(operator)) && statement.isExpressionStatement()) {
                    ExpressionStatement es = (ExpressionStatement) statement;
                    // Replace pre-operator statement with post-operator statement
                    es.setExpression(new PostOperatorExpression(poe.getLineNumber(), poe.getExpression(), operator));
                }
            }
        }
    }

    /**
     * Resolves jumps left by {@code DuplicateMergeCFGReducer}'s statement-level merge splitting (a labeled
     * block whose several 'break label;' sites converge on the same tail, none of which is a loop): unlike a
     * loop exit, there is no enclosing construct whose {@code makeLabels}-style logic already claims these, so
     * this does the equivalent for a plain merge point - group the still-unresolved jumps by target offset
     * (not line: several statements can share a line, so matching by line risks latching onto the wrong one -
     * the offset identifies the exact basic block, and {@link #labeledMergeTargets} was captured against that
     * same offset while rendering, see {@code makeStatements}) and wrap the smallest enclosing scope that
     * contains every one of them (see {@link #wrapCommonScopeWithLabel}) in a synthetic {@link LabelStatement},
     * then turn each jump into a {@code break} to that label.
     */
    protected void resolveRemainingJumpsWithLabels(Statements statements, Statements jumps) {
        Map<Integer, List<ClassFileBreakContinueStatement>> jumpsByTargetOffset = new LinkedHashMap<>();

        for (Statement jump : jumps) {
            ClassFileBreakContinueStatement statement = (ClassFileBreakContinueStatement) jump;

            if (statement.isLoopExitFromSwitch()) {
                continue;
            }

            jumpsByTargetOffset.computeIfAbsent(statement.getTargetOffset(), k -> new ArrayList<>()).add(statement);
        }

        List<Entry<Integer, List<ClassFileBreakContinueStatement>>> targets = new ArrayList<>(jumpsByTargetOffset.entrySet());

        // Establish inner merge points before their enclosing, later continuation. Rendering order can put
        // the outer jump in the map first, but wrapping it first buries the inner targets inside a synthetic
        // label and prevents their own minimal scopes from being found.
        targets.sort(Entry.comparingByKey());

        for (Entry<Integer, List<ClassFileBreakContinueStatement>> entry : targets) {
            if (!resolveOneOffset(statements, jumps, entry)) {
                unresolvedJumps = true;
                useThrowFallback(entry.getValue());
            }
        }
    }

    /** true once a jump could not be written as a 'break' and was replaced by 'throw null' */
    private boolean unresolvedJumps;

    public boolean hasUnresolvedJumps() {
        return unresolvedJumps;
    }

    private static void useThrowFallback(List<ClassFileBreakContinueStatement> jumps) {
        for (ClassFileBreakContinueStatement jump : jumps) {
            jump.setStatement(new ThrowStatement(new NullExpression(ObjectType.TYPE_THROWABLE)));
        }
    }

    private boolean resolveOneOffset(Statements statements, Statements jumps, Entry<Integer, List<ClassFileBreakContinueStatement>> entry) {
        List<Statement> targets = labeledMergeTargets.get(entry.getKey());

        if (targets == null) {
            return false;
        }

        String label = "labelMerge" + entry.getKey();

        // (the code of the target may have been copied: the label goes before the copy which follows the jumps)
        for (Statement target : targets) {
            if (wrapCommonScopeWithLabel(statements, entry.getValue(), target, label)) {
                for (ClassFileBreakContinueStatement statement : entry.getValue()) {
                    statement.setStatement(new BreakStatement(label));
                }
                jumps.removeAll(entry.getValue());
                return true;
            }
        }
        if (targets.get(0).isReturnStatement()) {
            // no label can wrap the code between the jumps and a 'return': the jumps are 'return' themselves
            for (ClassFileBreakContinueStatement statement : entry.getValue()) {
                statement.setStatement(ReturnStatement.RETURN);
            }
            jumps.removeAll(entry.getValue());
            return true;
        }
        return false;
    }

    /** One step of a path from the statement tree's root down to a specific element: which list it lives in, and at which index. */
    private record PathStep(Statements list, int index) {}

    /**
     * A break site nested three levels deep inside one branch and another nested inside a completely
     * different, sibling branch can both target the same merge point: 'break label;' can only transfer
     * control to just past a statement the break is lexically nested inside, so the label has to wrap
     * whatever the *smallest* scope is that encloses every break site heading to this target - not just
     * "whatever precedes the target in its own immediate list", which only happens to work when every break
     * site is nested inside that same list.
     *
     * <p>Finds that scope by walking from the root down to the target statement (matched by object identity -
     * it is exactly the statement captured in {@link #labeledMergeTargets} while rendering) and to each break
     * site (also matched by object identity - the jump statements already sit exactly where they were
     * rendered), recording the full path (container list + index) to each. The deepest list that lies on all
     * of those paths is the scope to wrap: replace the elements from the earliest break site up to {@code targetIndex}
     * (where {@code targetIndex} is the target in that list) with a single
     * {@link LabelStatement} wrapping them, leaving the target and anything after it unwrapped, continuing
     * immediately after the label's closing brace exactly as forward control flow requires.</p>
     */
    private static boolean wrapCommonScopeWithLabel(Statements root, List<ClassFileBreakContinueStatement> breakSites, Statement target, String label) {
        List<PathStep> targetPath = findPath(root, s -> s == target, new ArrayList<>());

        if (Utils.isEmptyCollection(targetPath)) {
            return false;
        }

        List<List<PathStep>> breakPaths = new ArrayList<>();

        for (ClassFileBreakContinueStatement breakSite : breakSites) {
            List<PathStep> breakPath = findPath(root, s -> s == breakSite, new ArrayList<>());

            if (breakPath == null) {
                return false;
            }
            breakPaths.add(breakPath);
        }

        for (int depth = targetPath.size() - 1; depth >= 0; depth--) {
            Statements candidateList = targetPath.get(depth).list();
            int targetIndex = targetPath.get(depth).index();

            if (targetIndex == 0) {
                continue;
            }

            boolean allPrecedeTarget = true;

            for (List<PathStep> breakPath : breakPaths) {
                if (depth >= breakPath.size() || breakPath.get(depth).list() != candidateList || breakPath.get(depth).index() >= targetIndex) {
                    allPrecedeTarget = false;
                    break;
                }
            }

            if (allPrecedeTarget) {
                int firstBreakIndex = targetIndex;
                for (List<PathStep> breakPath : breakPaths) {
                    firstBreakIndex = Math.min(firstBreakIndex, breakPath.get(depth).index());
                }
                List<Statement> prefix = new ArrayList<>(candidateList.subList(firstBreakIndex, targetIndex));
                candidateList.subList(firstBreakIndex, targetIndex).clear();
                BaseStatement labelBody = prefix.size() == 1 ? prefix.get(0) : new Statements(prefix);
                candidateList.add(firstBreakIndex, new LabelStatement(label, labelBody));
                return true;
            }
        }

        return false;
    }

    private static List<PathStep> findPath(BaseStatement container, Predicate<Statement> matcher, List<PathStep> pathSoFar) {
        if (container instanceof Statements list) {
            for (int i = 0; i < list.size(); i++) {
                Statement element = list.get(i);
                List<PathStep> path = new ArrayList<>(pathSoFar);
                path.add(new PathStep(list, i));

                if (matcher.test(element)) {
                    return path;
                }

                List<PathStep> deeper = findPathInChildren(element, matcher, path);

                if (deeper != null) {
                    return deeper;
                }
            }
        }
        return null;
    }

    private static List<PathStep> findPathInChildren(Statement statement, Predicate<Statement> matcher, List<PathStep> path) {
        if (statement instanceof LabelStatement labelStatement) {
            BaseStatement body = labelStatement.statement();
            List<PathStep> found;

            if (body instanceof Statement bodyStatement) {
                found = matcher.test(bodyStatement) ? new ArrayList<>(path)
                        : findPathInChildren(bodyStatement, matcher, path);
            } else {
                found = findPath(body, matcher, path);
            }

            if (found != null) {
                return found;
            }
        }

        if (statement instanceof SwitchStatement switchStatement) {
            for (SwitchStatement.Block block : switchStatement.getBlocks()) {
                List<PathStep> found = findPath(block.getStatements(), matcher, path);

                if (found != null) {
                    return found;
                }
            }
        }

        List<PathStep> found = findPath(statement.getStatements(), matcher, path);

        if (found != null) {
            return found;
        }
        found = findPath(statement.getElseStatements(), matcher, path);
        if (found != null) {
            return found;
        }
        found = findPath(statement.getTryStatements(), matcher, path);
        if (found != null) {
            return found;
        }
        return findPath(statement.getFinallyStatements(), matcher, path);
    }

    protected static class SwitchCaseComparator implements java.io.Serializable, Comparator<SwitchCase> {
        /**
         * Comparators should be Serializable: A non-serializable Comparator can prevent an otherwise-Serializable ordered collection from being serializable.
         */
        private static final long serialVersionUID = 1L;

        @Override
        public int compare(SwitchCase sc1, SwitchCase sc2) {
            int diff = sc1.getOffset() - sc2.getOffset();

            if (diff != 0) {
                return diff;
            }

            return sc1.getValue() - sc2.getValue();
        }
    }

    protected static class MemberVisitor extends AbstractJavaSyntaxVisitor {
        private String name;
        private boolean found;

        public void init(String name) {
            this.name = name;
            this.found = false;
        }

        public boolean found() {
            return found;
        }

        @Override
        public void visit(FieldDeclarator declaration) {
            found |= declaration.getName().equals(name);
        }

        @Override
        public void visit(MethodDeclaration declaration) {
            found |= declaration.getName().equals(name);
        }
    }

    private static final class LocalVariableIndexVisitor extends AbstractJavaSyntaxVisitor {
        private final int index;
        private AbstractLocalVariable localVariable;

        private LocalVariableIndexVisitor(int index) {
            this.index = index;
        }

        public AbstractLocalVariable getLocalVariable() {
            return localVariable;
        }

        @Override
        public void visit(LocalVariableReferenceExpression expression) {
            if (localVariable != null) {
                return;
            }
            ClassFileLocalVariableReferenceExpression ref = (ClassFileLocalVariableReferenceExpression) expression;
            if (ref.getLocalVariable().getIndex() == index) {
                localVariable = ref.getLocalVariable();
            } else {
                super.visit(expression);
            }
        }
    }

    private static boolean containsAddSuppressed(BaseStatement statements) {
        if (Utils.isEmpty(statements)) {
            return false;
        }
        AddSuppressedVisitor visitor = new AddSuppressedVisitor();
        statements.accept(visitor);
        return visitor.found();
    }

    private void addThrowableCatchClause(
            ExceptionHandler exceptionHandler,
            Statements handlerStatements,
            DefaultList<TryStatement.CatchClause> catchClauses) {
        BasicBlock bb = exceptionHandler.getBasicBlock();
        int lineNumber = bb.getControlFlowGraph().getLineNumber(bb.getFromOffset());
        int index = ByteCodeParser.getExceptionLocalVariableIndex(bb);
        ObjectType ot = ObjectType.TYPE_THROWABLE;
        int offset = bb.getFromOffset();
        byte[] code = bb.getControlFlowGraph().getMethod().getCode().getCode();

        offset += ByteCodeParser.lengthOfExceptionStore(code, offset);

        if (bb != null && bb.getNext().getPredecessors().size() > 1) {
            bb.getNext().getPredecessors().remove(bb);
            bb.setNext(END);
        }
        AbstractLocalVariable exception = null;
        if (index >= 0 && handlerStatements != null) {
            LocalVariableIndexVisitor visitor = new LocalVariableIndexVisitor(index);
            handlerStatements.accept(visitor);
            exception = visitor.getLocalVariable();
            if (exception != null) {
                exception.setDeclared(true);
            }
        }
        if (exception == null) {
            exception = localVariableMaker.getExceptionLocalVariable(index, offset, ot);
        }

        removeExceptionReference(handlerStatements);

        if (lineNumber != UNKNOWN_LINE_NUMBER) {
            searchFirstLineNumberVisitor.init();
            searchFirstLineNumberVisitor.visit(handlerStatements);
            if (searchFirstLineNumberVisitor.getLineNumber() == lineNumber) {
                lineNumber = UNKNOWN_LINE_NUMBER;
            }
        }

        ClassFileTryStatement.CatchClause cc = new ClassFileTryStatement.CatchClause(lineNumber, ot, exception, handlerStatements);
        catchClauses.add(cc);
    }
}
