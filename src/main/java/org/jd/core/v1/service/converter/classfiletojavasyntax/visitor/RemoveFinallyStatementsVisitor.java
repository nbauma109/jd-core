/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.visitor;

import org.jd.core.v1.model.javasyntax.expression.BooleanExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileLocalVariableReferenceExpression;
import org.jd.core.v1.model.javasyntax.statement.AssertStatement;
import org.jd.core.v1.model.javasyntax.statement.BaseStatement;
import org.jd.core.v1.model.javasyntax.statement.BreakStatement;
import org.jd.core.v1.model.javasyntax.statement.CommentStatement;
import org.jd.core.v1.model.javasyntax.statement.ContinueStatement;
import org.jd.core.v1.model.javasyntax.statement.DoWhileStatement;
import org.jd.core.v1.model.javasyntax.statement.ExpressionStatement;
import org.jd.core.v1.model.javasyntax.statement.ForEachStatement;
import org.jd.core.v1.model.javasyntax.statement.ForStatement;
import org.jd.core.v1.model.javasyntax.statement.IfElseStatement;
import org.jd.core.v1.model.javasyntax.statement.IfStatement;
import org.jd.core.v1.model.javasyntax.statement.LabelStatement;
import org.jd.core.v1.model.javasyntax.statement.LambdaExpressionStatement;
import org.jd.core.v1.model.javasyntax.statement.LocalVariableDeclarationStatement;
import org.jd.core.v1.model.javasyntax.statement.NoStatement;
import org.jd.core.v1.model.javasyntax.statement.ReturnExpressionStatement;
import org.jd.core.v1.model.javasyntax.statement.ReturnStatement;
import org.jd.core.v1.model.javasyntax.statement.Statement;
import org.jd.core.v1.model.javasyntax.statement.StatementVisitor;
import org.jd.core.v1.model.javasyntax.statement.Statements;
import org.jd.core.v1.model.javasyntax.statement.SwitchStatement;
import org.jd.core.v1.model.javasyntax.statement.SwitchStatement.PatternLabel;
import org.jd.core.v1.model.javasyntax.statement.SynchronizedStatement;
import org.jd.core.v1.model.javasyntax.statement.ThrowStatement;
import org.jd.core.v1.model.javasyntax.statement.TryStatement;
import org.jd.core.v1.model.javasyntax.statement.TypeDeclarationStatement;
import org.jd.core.v1.model.javasyntax.statement.WhileStatement;
import org.jd.core.v1.model.javasyntax.statement.YieldExpressionStatement;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.statement.ClassFileTryStatement;
import org.jd.core.v1.util.DefaultList;

import java.util.List;

public class RemoveFinallyStatementsVisitor implements StatementVisitor {
    private final DeclaredSyntheticLocalVariableVisitor declaredSyntheticLocalVariableVisitor = new DeclaredSyntheticLocalVariableVisitor();
    private int statementCountInFinally;
    private int statementCountToRemove;
    private boolean lastFinallyStatementIsATryStatement;

    public void init() {
        this.statementCountInFinally = 0;
        this.statementCountToRemove = 0;
        this.lastFinallyStatementIsATryStatement = false;
    }

    @Override
    public void visit(Statements statements) {
        DefaultList<Statement> stmts = statements;

        removeFinallyCopiesWhichFollow(stmts);

        int size = statements.size();

        if (size > 0) {
            int i = size;
            int oldStatementCountToRemove = statementCountToRemove;

            // Check last statement
            Statement lastStatement = stmts.getLast();

            if (lastStatement.isReturnExpressionStatement() || lastStatement.isReturnStatement()) {
                statementCountToRemove = statementCountInFinally;
                i--;
            } else if (lastStatement.isThrowStatement()) {
                statementCountToRemove = 0;
                i--;
            } else if (lastStatement.isContinueStatement() || lastStatement.isBreakStatement()) {
                i--;
            } else if (lastStatement instanceof SynchronizedStatement synchronizedStatement && endsAbruptly(synchronizedStatement.getStatements())) {
                // When a synchronized block of the try returns, the copy of the finally statements is not after the block but in it,
                // before its return. A block which completes normally is itself the copy of a finally block.
                statementCountToRemove = 0;
                i--;
                synchronizedStatement.getStatements().accept(this);
            } else {
                WhileStatement whileStatement = getInfiniteWhileStatement(lastStatement);

                if (whileStatement != null) {
                    // Infinite loop => Do not remove any statement
                    statementCountToRemove = 0;
                    i--;
                    whileStatement.getStatements().accept(this);
                }
            }

            // Remove 'finally' statements
            if (statementCountToRemove > 0) {
                if (!lastFinallyStatementIsATryStatement && i > 0 && stmts.get(i-1).isTryStatement()) {
                    stmts.get(i-1).accept(this);
                    statementCountToRemove = 0;
                    i--;
                } else {
                    declaredSyntheticLocalVariableVisitor.init();

                    // Remove 'finally' statements
                    if (i > statementCountToRemove) {
                        List<Statement> list = statements.subList(i - statementCountToRemove, i);

                        for (Statement statement : list) {
                            statement.accept(declaredSyntheticLocalVariableVisitor);
                        }

                        lastStatement.accept(declaredSyntheticLocalVariableVisitor);
                        list.clear();
                        i -= statementCountToRemove;
                        statementCountToRemove = 0;
                    } else {
                        List<Statement> list = statements;

                        for (Statement statement : list) {
                            statement.accept(declaredSyntheticLocalVariableVisitor);
                        }

                        list.clear();
                        if (i < size) {
                            list.add(lastStatement);
                        }
                        statementCountToRemove -= i;
                        i = 0;
                    }
                }
            }

            // Recursive visit
            while (i-- > 0) {
                stmts.get(i).accept(this);
            }

            statementCountToRemove = oldStatementCountToRemove;
        }
    }

    /** Removes the copy of the 'finally' statements which follows a 'try' statement whose normal completion runs it there */
    private static void removeFinallyCopiesWhichFollow(DefaultList<Statement> statements) {
        for (int i = 0; i < statements.size(); i++) {
            if (statements.get(i) instanceof ClassFileTryStatement tryStatement && tryStatement.isFinallyCopyFollows() && tryStatement.getFinallyStatements() != null) {
                int end = i + 1 + tryStatement.getFinallyStatements().size();

                if (end <= statements.size()) {
                    // The normal-path copy owns the locals visible after the try.
                    // The exceptional copy can use different slots for the same source variables.
                    if (tryStatement.getFinallyStatements() instanceof Statements finallyStatements
                            && hasDifferentAssignmentLocal(finallyStatements, statements.subList(i + 1, end))) {
                        finallyStatements.clear();
                        finallyStatements.addAll(statements.subList(i + 1, end));
                    }
                    statements.subList(i + 1, end).clear();
                }
            }
        }
    }

    private static boolean hasDifferentAssignmentLocal(Statements handler, List<Statement> normal) {
        for (int i = 0; i < handler.size(); i++) {
            Expression a = handler.get(i).getExpression();
            Expression b = normal.get(i).getExpression();
            if (a != null && b != null && "=".equals(a.getOperator()) && "=".equals(b.getOperator())
                    && a.getLeftExpression() instanceof ClassFileLocalVariableReferenceExpression left
                    && b.getLeftExpression() instanceof ClassFileLocalVariableReferenceExpression right
                    && left.getLocalVariable() != right.getLocalVariable()) {
                return true;
            }
        }
        return false;
    }

    private static boolean endsAbruptly(BaseStatement statement) {
        if (statement.size() == 0) {
            return false;
        }
        Statement last = statement.getLast();

        return last.isReturnExpressionStatement() || last.isReturnStatement() || last.isThrowStatement() || last.isContinueStatement() || last.isBreakStatement();
    }

    private static WhileStatement getInfiniteWhileStatement(BaseStatement statement) {
        if (statement.isLabelStatement()) {
            statement = ((LabelStatement)statement).statement();
        }

        if (statement == null || !statement.isWhileStatement() || !statement.getCondition().isBooleanExpression()) {
            return null;
        }

        BooleanExpression booleanExpression = (BooleanExpression)statement.getCondition();

        if (booleanExpression.isFalse()) {
            return null;
        }

        return (WhileStatement)statement;
    }

    @Override
    public void visit(IfElseStatement statement) {
        statement.getStatements().accept(this);
        statement.getElseStatements().accept(this);
    }

    @Override
    public void visit(SwitchStatement statement) {
        for (SwitchStatement.Block block : statement.getBlocks()) {
            block.getStatements().accept(this);
        }
    }

    @Override
    public void visit(TryStatement statement) {
        boolean oldLastFinallyStatementIsTryStatement = lastFinallyStatementIsATryStatement;
        ClassFileTryStatement ts = (ClassFileTryStatement)statement;
        Statements tryStatements = (Statements)ts.getTryStatements();
        Statements finallyStatements = (Statements)ts.getFinallyStatements();

        if (finallyStatements != null) {
            // The statements of a 'finally' are not the end of a block which the 'finally' of an enclosing 'try' is copied at
            int enclosingStatementCountToRemove = statementCountToRemove;

            statementCountToRemove = 0;
            switch (finallyStatements.size()) {
                case 0:
                    break;
                case 1:
                    finallyStatements.getFirst().accept(this);
                    break;
                default:
                    for (Statement stmt : finallyStatements) {
                        stmt.accept(this);
                    }
                    break;
            }
            statementCountToRemove = enclosingStatementCountToRemove;

            if (statementCountInFinally == 0 && !finallyStatements.isEmpty()) {
                lastFinallyStatementIsATryStatement = finallyStatements.getLast().isTryStatement();
            }
        }

        if (ts.isJsr() || finallyStatements == null || finallyStatements.isEmpty()) {
            tryStatements.accept(this);
            safeAcceptListStatement(statement.getCatchClauses());
        } else {
            List<TryStatement.CatchClause> catchClauses = statement.getCatchClauses();
            int oldStatementCountInFinally = statementCountInFinally;
            int oldStatementCountToRemove = statementCountToRemove;
            int finallyStatementsSize = finallyStatements.size();

            statementCountInFinally += finallyStatementsSize;
            if (!ts.isFinallyCopyFollows()) {
                statementCountToRemove += finallyStatementsSize;
            }

            tryStatements.accept(this);

            // the 'catch' blocks end with their own copy, even when the one of the 'try' block follows the statement
            statementCountToRemove = oldStatementCountToRemove + finallyStatementsSize;

            if (catchClauses != null) {
                for (TryStatement.CatchClause cc : catchClauses) {
                    cc.getStatements().accept(this);
                }
            }

            statementCountInFinally = oldStatementCountInFinally;
            statementCountToRemove = oldStatementCountToRemove;

            if (statement.getResources() != null) {
                ts.setFinallyStatements(null);
            }
        }

        lastFinallyStatementIsATryStatement = oldLastFinallyStatementIsTryStatement;
    }

    @Override
    public void visit(DoWhileStatement statement) { safeAccept(statement.getStatements()); }
    @Override
    public void visit(ForEachStatement statement) { safeAccept(statement.getStatements()); }
    @Override
    public void visit(ForStatement statement) { safeAccept(statement.getStatements()); }
    @Override
    public void visit(IfStatement statement) { safeAccept(statement.getStatements()); }
    @Override
    public void visit(SynchronizedStatement statement) { safeAccept(statement.getStatements()); }
    @Override
    public void visit(TryStatement.CatchClause statement) { safeAccept(statement.getStatements()); }
    @Override
    public void visit(WhileStatement statement) { safeAccept(statement.getStatements()); }

    @Override
    public void visit(SwitchStatement.LabelBlock statement) { statement.getStatements().accept(this); }
    @Override
    public void visit(SwitchStatement.MultiLabelsBlock statement) { statement.getStatements().accept(this); }

    @Override
    public void visit(AssertStatement statement) {}
    @Override
    public void visit(BreakStatement statement) {}
    @Override
    public void visit(CommentStatement statement) {}
    @Override
    public void visit(ContinueStatement statement) {}
    @Override
    public void visit(ExpressionStatement statement) {}
    @Override
    public void visit(LabelStatement statement) {}
    @Override
    public void visit(LambdaExpressionStatement statement) {}
    @Override
    public void visit(LocalVariableDeclarationStatement statement) {}
    @Override
    public void visit(NoStatement statement) {}
    @Override
    public void visit(PatternLabel patternLabel) {}
    @Override
    public void visit(ReturnExpressionStatement statement) {}
    @Override
    public void visit(ReturnStatement statement) {}
    @Override
    public void visit(SwitchStatement.DefaultLabel statement) {}
    @Override
    public void visit(SwitchStatement.ExpressionLabel statement) {}
    @Override
    public void visit(ThrowStatement statement) {}
    @Override
    public void visit(TryStatement.Resource statement) {}
    @Override
    public void visit(TypeDeclarationStatement statement) {}
    @Override
    public void visit(YieldExpressionStatement statement) {}

    protected void safeAccept(BaseStatement list) {
        if (list != null) {
            list.accept(this);
        }
    }

    protected void safeAcceptListStatement(List<? extends Statement> list) {
        if (list != null) {
            for (Statement statement : list) {
                statement.accept(this);
            }
        }
    }

}
