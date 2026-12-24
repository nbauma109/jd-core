/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression;

import org.jd.core.v1.model.javasyntax.declaration.BodyDeclaration;
import org.jd.core.v1.model.javasyntax.expression.BaseExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.NewExpression;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;

public class ClassFileNewExpression extends NewExpression {
    private BaseType parameterTypes;
    private boolean bound;
    private Boolean varArgsOverride;

    public ClassFileNewExpression(int lineNumber, ObjectType type, boolean varArgs, boolean diamondPossible) {
        super(lineNumber, type, null, varArgs,diamondPossible);
        this.bound = false;
    }

    public ClassFileNewExpression(int lineNumber, ObjectType type, BodyDeclaration bodyDeclaration, boolean bound, boolean varArgs, boolean diamondPossible) {
        super(lineNumber, type, null, bodyDeclaration, varArgs, diamondPossible);
        this.bound = bound;
    }

    @Override
    public boolean isVarArgs() {
        return varArgsOverride != null ? varArgsOverride : super.isVarArgs();
    }

    public void setVarArgsOverride(Boolean varArgsOverride) {
        this.varArgsOverride = varArgsOverride;
    }

    public BaseType getParameterTypes() {
        return parameterTypes;
    }

    public void setParameterTypes(BaseType parameterTypes) {
        this.parameterTypes = parameterTypes;
    }

    public boolean isBound() {
        return bound;
    }

    public void setBound(boolean bound) {
        this.bound = bound;
    }

    public void set(String descriptor, BaseType parameterTypes, BaseExpression parameters) {
        this.descriptor = descriptor;
        this.parameterTypes = parameterTypes;
        this.parameters = parameters;
    }

    /** The copy has to be a {@link ClassFileNewExpression}: the visitors of the conversion cast the new expressions to it */
    @Override
    public Expression copyTo(int lineNumber) {
        ClassFileNewExpression copy = new ClassFileNewExpression(lineNumber, type, getBodyDeclaration(), bound, isVarArgs(), isDiamondPossible());

        copy.set(descriptor, parameterTypes, parameters);
        copy.setQualifier(getQualifier());
        return copy;
    }

    @Override
    public String toString() {
        return "ClassFileNewExpression{new " + type + "}";
    }
}
