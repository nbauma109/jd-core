/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.visitor;

import org.jd.core.v1.model.javasyntax.AbstractJavaSyntaxVisitor;
import org.jd.core.v1.model.javasyntax.expression.ConstructorReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.DoubleConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.EnumConstantReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.FloatConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.IntegerConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.LambdaIdentifiersExpression;
import org.jd.core.v1.model.javasyntax.expression.LocalVariableReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.LongConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.NullExpression;
import org.jd.core.v1.model.javasyntax.expression.ObjectTypeReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.SuperExpression;
import org.jd.core.v1.model.javasyntax.expression.ThisExpression;
import org.jd.core.v1.model.javasyntax.expression.TypeReferenceDotClassExpression;
import org.jd.core.v1.model.javasyntax.statement.BreakStatement;
import org.jd.core.v1.model.javasyntax.statement.ContinueStatement;
import org.jd.core.v1.model.javasyntax.type.InnerObjectType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.TypeArguments;
import org.jd.core.v1.model.javasyntax.type.TypeParameterWithTypeBounds;
import org.jd.core.v1.model.javasyntax.type.Types;
import org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardSuperTypeArgument;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileLocalVariableReferenceExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable.AbstractLocalVariable;

import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class RenameLocalVariablesVisitor extends AbstractJavaSyntaxVisitor {
    private Map<String, String> nameMapping;
    private int lambdaDepth;
    private final Deque<List<String>> lambdaParameterNames = new ArrayDeque<>();
    // A variable is renamed once: the new name of one can be the old name of another ('b' to 'a', 'c' to 'b')
    private final Set<AbstractLocalVariable> renamedVariables = Collections.newSetFromMap(new IdentityHashMap<>());

    public void init(Map<String, String> nameMapping, boolean visitingLambda) {
        this.nameMapping = nameMapping;
        this.lambdaDepth = visitingLambda ? 1 : 0;
        this.lambdaParameterNames.clear();
        this.renamedVariables.clear();
    }

    @Override
    public void visit(LambdaIdentifiersExpression expression) {
        lambdaDepth++;
        List<String> parameterNames = expression.getParameterNames();

        if (parameterNames != null) {
            for (int i = 0; i < parameterNames.size(); i++) {
                String oldName = parameterNames.get(i);
                String newName = nameMapping.get(oldName);
                if (newName != null) {
                    parameterNames.set(i, newName);
                }
            }
            lambdaParameterNames.push(parameterNames);
        }

        super.visit(expression);

        if (parameterNames != null) {
            lambdaParameterNames.pop();
        }
        lambdaDepth--;
    }

    @Override
    public void visit(LocalVariableReferenceExpression expression) {
        if (lambdaDepth > 0) {
            ClassFileLocalVariableReferenceExpression lvre = (ClassFileLocalVariableReferenceExpression) expression;
            String oldName = lvre.getName();

            if (isLambdaParameter(oldName)) {
                return;
            }

            String newName = nameMapping.get(oldName);

            if (newName != null && renamedVariables.add(lvre.getLocalVariable())) {
                lvre.getLocalVariable().setName(newName);
            }
        }
    }

    private boolean isLambdaParameter(String name) {
        for (List<String> parameterNameList : lambdaParameterNames) {
            if (parameterNameList.contains(name)) {
                return true;
            }
        }
        return false;
    }

    @Override
    public void visit(FloatConstantExpression expression) {}
    @Override
    public void visit(IntegerConstantExpression expression) {}
    @Override
    public void visit(ConstructorReferenceExpression expression) {}
    @Override
    public void visit(DoubleConstantExpression expression) {}
    @Override
    public void visit(EnumConstantReferenceExpression expression) {}
    @Override
    public void visit(LongConstantExpression expression) {}
    @Override
    public void visit(BreakStatement statement) {}
    @Override
    public void visit(ContinueStatement statement) {}
    @Override
    public void visit(NullExpression expression) {}
    @Override
    public void visit(ObjectTypeReferenceExpression expression) {}
    @Override
    public void visit(SuperExpression expression) {}
    @Override
    public void visit(ThisExpression expression) {}
    @Override
    public void visit(TypeReferenceDotClassExpression expression) {}
    @Override
    public void visit(TypeArguments type) {}
    @Override
    public void visit(WildcardExtendsTypeArgument type) {}
    @Override
    public void visit(ObjectType type) {}
    @Override
    public void visit(InnerObjectType type) {}
    @Override
    public void visit(WildcardSuperTypeArgument type) {}
    @Override
    public void visit(Types types) {}
    @Override
    public void visit(TypeParameterWithTypeBounds type) {}
}
