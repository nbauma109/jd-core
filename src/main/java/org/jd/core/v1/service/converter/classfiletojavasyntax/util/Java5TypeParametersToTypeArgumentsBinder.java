/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.apache.bcel.Const;
import org.jd.core.v1.model.javasyntax.expression.AbstractNopExpressionVisitor;
import org.jd.core.v1.model.javasyntax.expression.ArrayExpression;
import org.jd.core.v1.model.javasyntax.expression.BaseExpression;
import org.jd.core.v1.model.javasyntax.expression.BinaryOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.BooleanExpression;
import org.jd.core.v1.model.javasyntax.expression.CastExpression;
import org.jd.core.v1.model.javasyntax.expression.ConstructorInvocationExpression;
import org.jd.core.v1.model.javasyntax.expression.ConstructorReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.DoubleConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.EnumConstantReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.ExpressionVisitor;
import org.jd.core.v1.model.javasyntax.expression.Expressions;
import org.jd.core.v1.model.javasyntax.expression.FieldReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.FloatConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.InstanceOfExpression;
import org.jd.core.v1.model.javasyntax.expression.IntegerConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.LambdaIdentifiersExpression;
import org.jd.core.v1.model.javasyntax.expression.LengthExpression;
import org.jd.core.v1.model.javasyntax.expression.LocalVariableReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.LongConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.MethodInvocationExpression;
import org.jd.core.v1.model.javasyntax.expression.MethodReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.NewArray;
import org.jd.core.v1.model.javasyntax.expression.NewExpression;
import org.jd.core.v1.model.javasyntax.expression.NewInitializedArray;
import org.jd.core.v1.model.javasyntax.expression.NoExpression;
import org.jd.core.v1.model.javasyntax.expression.NullExpression;
import org.jd.core.v1.model.javasyntax.expression.ObjectTypeReferenceExpression;
import org.jd.core.v1.model.javasyntax.expression.ParenthesesExpression;
import org.jd.core.v1.model.javasyntax.expression.PostOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.PreOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.QualifiedSuperExpression;
import org.jd.core.v1.model.javasyntax.expression.StringConstantExpression;
import org.jd.core.v1.model.javasyntax.expression.SuperConstructorInvocationExpression;
import org.jd.core.v1.model.javasyntax.expression.SuperExpression;
import org.jd.core.v1.model.javasyntax.expression.SwitchExpression;
import org.jd.core.v1.model.javasyntax.expression.SwitchExpression.PatternLabel;
import org.jd.core.v1.model.javasyntax.expression.TernaryOperatorExpression;
import org.jd.core.v1.model.javasyntax.expression.ThisExpression;
import org.jd.core.v1.model.javasyntax.expression.TypeReferenceDotClassExpression;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.BaseTypeArgument;
import org.jd.core.v1.model.javasyntax.type.BaseTypeParameter;
import org.jd.core.v1.model.javasyntax.type.GenericType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.PrimitiveType;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.model.javasyntax.type.TypeArgument;
import org.jd.core.v1.model.javasyntax.type.TypeArguments;
import org.jd.core.v1.model.javasyntax.type.TypeParameter;
import org.jd.core.v1.model.javasyntax.type.TypeParameterWithTypeBounds;
import org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardSuperTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardTypeArgument;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.declaration.ClassFileConstructorOrMethodDeclaration;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileConstructorInvocationExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileLocalVariableReferenceExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileMethodInvocationExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileNewExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileSuperConstructorInvocationExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable.AbstractLocalVariable;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.localvariable.ObjectLocalVariable;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker.TypeTypes;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.AutoboxingVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.BaseTypeToTypeArgumentVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.BindTypeParametersToNonWildcardTypeArgumentsVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.BindTypesToTypesVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.GetTypeArgumentVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.PopulateBindingsWithTypeArgumentVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.PopulateBindingsWithTypeParameterVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.SearchInTypeArgumentVisitor;
import org.jd.core.v1.service.converter.classfiletojavasyntax.visitor.TypeArgumentToTypeVisitor;
import org.jd.core.v1.util.StringConstants;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.StreamSupport;

import static org.apache.bcel.Const.ACC_STATIC;
import static org.apache.bcel.Const.ACC_SYNTHETIC;
import static org.jd.core.v1.model.javasyntax.type.ObjectType.TYPE_OBJECT;
import static org.jd.core.v1.model.javasyntax.type.ObjectType.TYPE_STRING;
import static org.jd.core.v1.model.javasyntax.type.ObjectType.TYPE_UNDEFINED_OBJECT;

public final class Java5TypeParametersToTypeArgumentsBinder extends AbstractTypeParametersToTypeArgumentsBinder implements ExpressionVisitor {
    private final RemoveNonWildcardTypeArgumentsVisitor removeNonWildcardTypeArgumentsVisitor = new RemoveNonWildcardTypeArgumentsVisitor();

    private final PopulateBindingsWithTypeParameterVisitor populateBindingsWithTypeParameterVisitor = new PopulateBindingsWithTypeParameterVisitor();
    private final BindTypesToTypesVisitor bindTypesToTypesVisitor = new BindTypesToTypesVisitor();
    private final SearchInTypeArgumentVisitor searchInTypeArgumentVisitor = new SearchInTypeArgumentVisitor();
    private final TypeArgumentToTypeVisitor typeArgumentToTypeVisitor = new TypeArgumentToTypeVisitor();
    private final BaseTypeToTypeArgumentVisitor baseTypeToTypeArgumentVisitor = new BaseTypeToTypeArgumentVisitor();
    private final GetTypeArgumentVisitor getTypeArgumentVisitor = new GetTypeArgumentVisitor();
    private final BindTypeParametersToNonWildcardTypeArgumentsVisitor bindTypeParametersToNonWildcardTypeArgumentsVisitor = new BindTypeParametersToNonWildcardTypeArgumentsVisitor();

    private final TypeMaker typeMaker;
    private final String internalTypeName;
    private final boolean staticMethod;
    /** true for the method of a lambda, among others: the types of its parameters are erased, though the source does not declare them raw */
    private final boolean syntheticMethod;
    private final PopulateBindingsWithTypeArgumentVisitor populateBindingsWithTypeArgumentVisitor;
    private final Map<String, TypeArgument> contextualBindings;
    private final Map<String, BaseType> contextualTypeBounds;

    /** The calls whose returned type a raw receiver erased */
    private final Set<MethodInvocationExpression> erasedReturns = Collections.newSetFromMap(new IdentityHashMap<>());
    private final Set<MethodInvocationExpression> chainBoundFirst = Collections.newSetFromMap(new IdentityHashMap<>());
    private boolean parametersFirst;
    private final boolean omitNonWildcardTypeArguments;

    public Java5TypeParametersToTypeArgumentsBinder(TypeMaker typeMaker, String internalTypeName, ClassFileConstructorOrMethodDeclaration comd) {
        this.typeMaker = typeMaker;
        this.internalTypeName = internalTypeName;
        this.staticMethod = (comd.getFlags() & ACC_STATIC) != 0;
        this.syntheticMethod = (comd.getFlags() & ACC_SYNTHETIC) != 0;
        this.populateBindingsWithTypeArgumentVisitor = new PopulateBindingsWithTypeArgumentVisitor(typeMaker);
        this.contextualBindings = comd.getBindings();
        this.contextualTypeBounds = comd.getTypeBounds();
        this.omitNonWildcardTypeArguments = comd.getClassFile().getMajorVersion() > Const.MAJOR_1_7;
    }

    @Override
    public ClassFileConstructorInvocationExpression newConstructorInvocationExpression(
            int lineNumber, ObjectType objectType, String descriptor,
            TypeMaker.MethodTypes methodTypes, BaseExpression parameters) {
        Map<String, TypeArgument> bindings = new HashMap<>();
        BaseType parameterTypes = clone(methodTypes.getParameterTypes());
        BaseTypeParameter methodTypeParameters = methodTypes.getTypeParameters();
        BaseType exceptionTypes = methodTypes.getExceptionTypes();

        Map<String, BaseType> typeBounds = new HashMap<>();
        populateBindings(bindings, null, exceptionTypes, null, null, methodTypeParameters, TYPE_OBJECT, null, null, null, typeBounds);

        parameterTypes = bind(bindings, parameterTypes);
        bindParameters(parameterTypes, parameters);

        return new ClassFileConstructorInvocationExpression(lineNumber, objectType, descriptor, parameterTypes, methodTypes.getTypeParameters(), parameters, methodTypes.isVarArgs());
    }

    @Override
    public ClassFileSuperConstructorInvocationExpression newSuperConstructorInvocationExpression(
            int lineNumber, ObjectType objectType, String descriptor,
            TypeMaker.MethodTypes methodTypes, BaseExpression parameters) {
        BaseType parameterTypes = clone(methodTypes.getParameterTypes());
        Map<String, TypeArgument> bindings = contextualBindings;
        TypeMaker.TypeTypes typeTypes = typeMaker.makeTypeTypes(internalTypeName);

        if (typeTypes != null && typeTypes.getSuperType() != null && typeTypes.getSuperType().getTypeArguments() != null) {
            TypeMaker.TypeTypes superTypeTypes = typeMaker.makeTypeTypes(objectType.getInternalName());

            if (superTypeTypes != null) {
                bindings = new HashMap<>();
                BaseTypeParameter typeParameters = superTypeTypes.getTypeParameters();
                BaseTypeArgument typeArguments = typeTypes.getSuperType().getTypeArguments();
                BaseTypeParameter methodTypeParameters = methodTypes.getTypeParameters();
                BaseType exceptionTypes = methodTypes.getExceptionTypes();

                Map<String, BaseType> typeBounds = new HashMap<>();
                populateBindings(bindings, null, exceptionTypes, typeParameters, typeArguments, methodTypeParameters, TYPE_OBJECT, null, null, null, typeBounds);
            }
        }

        parameterTypes = bind(bindings, parameterTypes);
        bindParameters(parameterTypes, parameters);

        return new ClassFileSuperConstructorInvocationExpression(lineNumber, objectType, descriptor, parameterTypes, methodTypes.getTypeParameters(), parameters, methodTypes.isVarArgs());
    }

    @Override
    public ClassFileMethodInvocationExpression newMethodInvocationExpression(
            int lineNumber, Expression expression, ObjectType objectType, String name, String descriptor,
            TypeMaker.MethodTypes methodTypes, BaseExpression parameters) {
        return new ClassFileMethodInvocationExpression(
            lineNumber, methodTypes.getReturnedType(), expression,
            objectType.getInternalName(), name, descriptor, parameters, methodTypes);
    }

    /** 'this.inverse.delegate' where 'inverse' is an AbstractBiMap&lt;V, K&gt;: the type variables of the field are those of the other instance */
    private static boolean isParameterizedInstanceOfThisClass(Expression receiver, ObjectType receiverType) {
        return !receiver.isThisExpression() && receiverType.getTypeArguments() != null;
    }

    @Override
    public FieldReferenceExpression newFieldReferenceExpression(
            int lineNumber, Type type, Expression expression, ObjectType objectType, String name, String descriptor) {
        Type expressionType = expression.getType();

        if (name.startsWith("this$") && type instanceof ObjectType outerType && outerType.getTypeArguments() == null && outerType.getDimension() == 0) {
            // this$0 is erased: the outer instance is an Outer<R, C, V>
            TypeMaker.TypeTypes outerTypes = typeMaker.makeTypeTypes(outerType.getInternalName());

            if (outerTypes != null && outerTypes.getTypeParameters() != null) {
                TypeArguments ownArguments = new TypeArguments();

                outerTypes.getTypeParameters().forEach(typeParameter -> ownArguments.add(new GenericType(typeParameter.getIdentifier())));
                type = outerType.createType(ownArguments.size() == 1 ? ownArguments.getFirst() : ownArguments);
            }
        }

        if (expressionType.isObjectType()) {
            ObjectType expressionObjectType = (ObjectType) expressionType;

            if ((staticMethod || !expressionObjectType.getInternalName().equals(internalTypeName) || isParameterizedInstanceOfThisClass(expression, expressionObjectType)) && type.isObjectType()) {
                ObjectType ot = (ObjectType) type;

                if (ot.getTypeArguments() != null) {
                    TypeMaker.TypeTypes typeTypes = typeMaker.makeTypeTypes(expressionObjectType.getInternalName());

                    if (typeTypes == null) {
                        type = (Type)bind(contextualBindings, type);
                    } else {
                        Map<String, TypeArgument> bindings = new HashMap<>();
                        BaseTypeParameter typeParameters = typeTypes.getTypeParameters();
                        BaseTypeArgument typeArguments = expressionObjectType.getTypeArguments();
                        Map<String, BaseType> typeBounds = new HashMap<>();
                        boolean partialBinding = populateBindings(bindings, expression, null, typeParameters, typeArguments, null, TYPE_OBJECT, null, null, null, typeBounds);

                        if (!partialBinding) {
                            type = (Type) bind(bindings, type);
                        }
                    }
                }
            }
        }

        return new FieldReferenceExpression(lineNumber, type, expression, objectType.getInternalName(), name, descriptor);
    }

    @Override
    public void bindParameterTypesWithArgumentTypes(Type type, Expression expression, boolean parametersFirst) {
        this.type = type;
        this.parametersFirst = parametersFirst;
        expression.accept(this);
        expression.accept(removeNonWildcardTypeArgumentsVisitor);
    }

    @Override
    public void bindOperandTypeWithOtherOperandType(Type type, Expression expression) {
        this.type = type;
        this.parametersFirst = false;
        expression.accept(this);
    }

    private Type checkTypeArguments(Type type, AbstractLocalVariable localVariable) {
        if (type.isObjectType()) {
            ObjectType objectType = (ObjectType)type;

            if (objectType.getTypeArguments() != null) {
                Type localVariableType = localVariable.getType();

                if (localVariableType.isObjectType()) {
                    ObjectType localVariableObjectType = (ObjectType)localVariableType;
                    TypeMaker.TypeTypes typeTypes = typeMaker.makeTypeTypes(localVariableObjectType.getInternalName());

                    if (typeTypes != null && typeTypes.getTypeParameters() == null) {
                        type = ((ObjectType)type).createType(null);
                    }
                }
            }
        }

        return type;
    }

    /**
     * The expected type of an argument: the type of the parameter, unless it is a type variable of the callee ('immutableEntry(K, V)'), which
     * means nothing here.
     */
    private Type expectedTypeInScope(Type parameterType) {
        if (parameterType instanceof GenericType variable && variable.getDimension() == 0 && !contextualBindings.containsKey(variable.getName())
                && !contextualTypeBounds.containsKey(variable.getName())) {
            return TYPE_OBJECT;
        }
        return parameterType;
    }

    private void bindParameters(BaseType parameterTypes, BaseExpression parameters) {
        if (parameterTypes != null) {
            if (parameterTypes.isList() && parameters.isList()) {
                Iterator<Type> parameterTypesIterator = parameterTypes.iterator();
                Iterator<Expression> parametersIterator = parameters.iterator();

                Expression parameter;
                while (parametersIterator.hasNext() && parameterTypesIterator.hasNext()) {
                    parameter = parametersIterator.next();
                    this.type = expectedTypeInScope(parameterTypesIterator.next());
                    parameter.accept(this);
                    parameter.accept(removeNonWildcardTypeArgumentsVisitor);
                }
            } else {
                Expression parameter = parameters.getFirst();
                this.type = expectedTypeInScope(parameterTypes.getFirst());
                parameter.accept(this);
                parameter.accept(removeNonWildcardTypeArgumentsVisitor);
            }
        }
    }

    /**
     * The type arguments of the receiver seen as the class which declares the method ('Swap&lt;String, Value&gt;' is a 'Pair&lt;Value, Object&gt;' for a
     * 'Pair' method): the type variables of the declaring class are not the ones of the receiver, whatever they are named.
     */
    private BaseTypeArgument typeArgumentsOfTheDeclaringClass(ObjectType receiverType, String declaringInternalName) {
        if (receiverType.getTypeArguments() == null || receiverType.getInternalName().equals(declaringInternalName)) {
            return receiverType.getTypeArguments();
        }
        ObjectType declaring = typeMaker.searchSuperParameterizedType(typeMaker.makeFromInternalTypeName(declaringInternalName), receiverType);

        return declaring != null && declaring.getTypeArguments() != null ? declaring.getTypeArguments() : receiverType.getTypeArguments();
    }

    private void populateBindingsFromReturnType(Map<String, TypeArgument> bindings, Type returnType, Type returnExpressionType, Map<String, BaseType> typeBounds) {
        if (!TYPE_OBJECT.equals(returnType) && returnExpressionType != null) {
            populateBindingsWithTypeArgumentVisitor.init(contextualTypeBounds, bindings, typeBounds, returnType);
            returnExpressionType.accept(populateBindingsWithTypeArgumentVisitor);
        }
    }

    /**
     * 'Gen&lt;?&gt; gen = (Gen&lt;?&gt;) create(implClass)' for 'create(Class&lt;T&gt;)' and a 'Class&lt;?&gt;': T is the capture of the argument, whatever the result is
     * assigned to; the cast of the result is the source's.
     */
    private static void unbindMethodTypeVariablesCapturedByArguments(Map<String, TypeArgument> bindings, BaseTypeParameter methodTypeParameters, Type returnType, BaseType parameterTypes, BaseExpression parameters) {
        // 'T create(Class<T>)': the result is an Object for the compiler, which casts it ('Gen<?> g = (Gen<?>) create(c)'); 'Adapter<T> of(Class<T>)' is not
        if (methodTypeParameters == null || parameterTypes == null || parameters == null || !(returnType instanceof GenericType returnedVariable)) {
            return;
        }
        Set<String> captured = typeVariablesCapturedByArguments(parameterTypes, parameters);

        for (TypeParameter typeParameter : methodTypeParameters) {
            // a type variable of the caller ('T t = (T) create(...)') is no cast of the result: the source casts the argument ('(Class<T>) clazz')
            if (captured.contains(typeParameter.getIdentifier()) && typeParameter.getIdentifier().equals(returnedVariable.getName()) && bindings.get(typeParameter.getIdentifier()) instanceof ObjectType) {
                bindings.put(typeParameter.getIdentifier(), null);
            }
        }
    }

    /**
     * 'Ordering&lt;E&gt; o = Ordering.natural()' (natural: &lt;C extends Comparable&gt;) where E is not a Comparable: what the variable is
     * declared with is not what javac infers, C is a Comparable and a cast makes the result an Ordering&lt;E&gt;.
     */
    private void bindMethodTypeVariablesOutsideTheirBoundsToTheirBounds(Map<String, TypeArgument> bindings, BaseTypeParameter methodTypeParameters) {
        if (methodTypeParameters == null) {
            return;
        }
        for (TypeParameter typeParameter : methodTypeParameters) {
            if (typeParameter instanceof TypeParameterWithTypeBounds withBounds && withBounds.getTypeBounds().getFirst() instanceof ObjectType firstBound
                    && !TYPE_OBJECT.equals(firstBound) && boundType(bindings.get(typeParameter.getIdentifier())) instanceof Type bound
                    && !withinBounds(bound, withBounds.getTypeBounds())) {
                bindings.put(typeParameter.getIdentifier(), firstBound.createType(null));
            }
        }
    }

    /** Type arguments are invariant: a 'Range&lt;K&gt;' is no 'Range&lt;Comparable&gt;', even if K extends Comparable. */
    private static boolean isTypeVariableWhereBoundExpected(BaseTypeArgument expected, BaseTypeArgument actual) {
        if (!expected.isTypeArgumentList() || !actual.isTypeArgumentList() || expected.getTypeArgumentList().size() != actual.getTypeArgumentList().size()) {
            return expected instanceof ObjectType && actual instanceof GenericType;
        }
        Iterator<TypeArgument> actualIterator = actual.getTypeArgumentList().iterator();

        for (TypeArgument expectedArgument : expected.getTypeArgumentList()) {
            if (expectedArgument instanceof ObjectType && actualIterator.next() instanceof GenericType) {
                return true;
            }
        }
        return false;
    }

    private static TypeArgument boundType(TypeArgument typeArgument) {
        if (typeArgument instanceof WildcardSuperTypeArgument wildcardSuper) {
            return wildcardSuper.type();
        }
        if (typeArgument instanceof WildcardExtendsTypeArgument wildcardExtends) {
            return wildcardExtends.type();
        }
        return typeArgument;
    }

    private boolean withinBounds(Type type, BaseType bounds) {
        for (Type bound : bounds) {
            if (!(bound instanceof ObjectType objectBound) || TYPE_OBJECT.equals(objectBound)) {
                continue;
            }
            if (type.getDimension() > 0) {
                // an array is only an Object, a Cloneable and a Serializable
                if (!isArraySupertype(objectBound)) {
                    return false;
                }
            } else if (type instanceof GenericType variable) {
                if (!variableHasBound(variable, objectBound)) {
                    return false;
                }
            } else if (type instanceof ObjectType objectType && !typeMaker.isRawTypeAssignable(objectBound, objectType)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isArraySupertype(ObjectType bound) {
        String name = bound.getInternalName();
        return "java/lang/Cloneable".equals(name) || "java/io/Serializable".equals(name);
    }

    private boolean variableHasBound(GenericType variable, ObjectType required) {
        BaseType variableBounds = contextualTypeBounds.get(variable.getName());

        if (variableBounds == null) {
            return false;
        }
        for (Type declared : variableBounds) {
            if (declared instanceof ObjectType declaredObjectType && typeMaker.isRawTypeAssignable(required, declaredObjectType)) {
                return true;
            }
        }
        return false;
    }

    private boolean populateBindings(
            Map<String, TypeArgument> bindings, Expression expression, BaseType mieExceptionTypes,
            BaseTypeParameter typeParameters, BaseTypeArgument typeArguments, BaseTypeParameter methodTypeParameters,
            Type returnType, Type returnExpressionType, BaseType parameterTypes, BaseExpression parameters, Map<String, BaseType> typeBounds) {
        boolean statik = expression != null && expression.isObjectTypeReferenceExpression();

        if (!statik) {
            bindings.putAll(contextualBindings);

            if (typeParameters != null) {
                populateBindingsWithTypeParameterVisitor.init(bindings, typeBounds);
                typeParameters.accept(populateBindingsWithTypeParameterVisitor);

                if (typeArguments != null) {
                    if (typeParameters.isList() && typeArguments.isTypeArgumentList()) {
                        Iterator<TypeParameter> iteratorTypeParameter = typeParameters.iterator();
                        Iterator<TypeArgument> iteratorTypeArgument = typeArguments.getTypeArgumentList().iterator();

                        while (iteratorTypeParameter.hasNext()) {
                            bindings.put(iteratorTypeParameter.next().getIdentifier(), iteratorTypeArgument.next());
                        }
                    } else {
                        bindings.put(typeParameters.getFirst().getIdentifier(), typeArguments.getTypeArgumentFirst());
                    }
                }
            }
        }

        if (methodTypeParameters != null) {
            populateBindingsWithTypeParameterVisitor.init(bindings, typeBounds);
            methodTypeParameters.accept(populateBindingsWithTypeParameterVisitor);
        }

        populateBindingsFromReturnType(bindings, returnType, returnExpressionType, typeBounds);
        unbindMethodTypeVariablesCapturedByArguments(bindings, methodTypeParameters, returnExpressionType, parameterTypes, parameters);
        bindMethodTypeVariablesOutsideTheirBoundsToTheirBounds(bindings, methodTypeParameters);

        if (parameterTypes != null) {
            if (parameterTypes.isList() && parameters.isList()) {
                Iterator<Type> parameterTypesIterator = parameterTypes.iterator();
                Iterator<Expression> parametersIterator = parameters.iterator();

                while (parametersIterator.hasNext()) {
                    populateBindingsWithTypeArgument(bindings, typeBounds, parameterTypesIterator.next(), parametersIterator.next());
                }
            } else {
                populateBindingsWithTypeArgument(bindings, typeBounds, parameterTypes.getFirst(), parameters.getFirst());
            }
        }

        if (Utils.isSingleton(exceptionTypes) && Utils.isSingleton(mieExceptionTypes)) {
            Type exceptionType = exceptionTypes.getFirst();
            Type mieExceptionType = mieExceptionTypes.getFirst();
            if (satisfiesExceptionBound(mieExceptionType, exceptionType, typeBounds)) {
                populateBindingsWithTypeArgumentVisitor.init(contextualTypeBounds, bindings, typeBounds, exceptionType);
                mieExceptionType.accept(populateBindingsWithTypeArgumentVisitor);
            }
        }

        boolean bindingsContainsNull = bindings.containsValue(null);

        if (bindingsContainsNull) {
            if (eraseTypeArguments(expression, typeParameters, typeArguments)) {
                for (Map.Entry<String, TypeArgument> entry : bindings.entrySet()) {
                    entry.setValue(null);
                }
            } else {
                for (Map.Entry<String, TypeArgument> entry : bindings.entrySet()) {
                    if (entry.getValue() == null) {
                        BaseType baseType = typeBounds.get(entry.getKey());

                        if (baseType == null) {
                            entry.setValue(WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT);
                        } else {
                            bindTypesToTypesVisitor.setBindings(bindings);
                            bindTypesToTypesVisitor.init();
                            baseType.accept(bindTypesToTypesVisitor);
                            baseType = bindTypesToTypesVisitor.getType();

                            baseTypeToTypeArgumentVisitor.init();
                            baseType.accept(baseTypeToTypeArgumentVisitor);
                            entry.setValue(baseTypeToTypeArgumentVisitor.getTypeArgument());
                        }
                    }
                }
            }
        }

        return bindingsContainsNull;
    }

    private TypeArgument searchTypeFromParameters(GenericType genericType, BaseType parameterTypes, BaseExpression parameters) {
        if (parameterTypes != null) {
            if (parameterTypes.isList() && parameters.isList()) {
                Iterator<Type> parameterTypesIterator = parameterTypes.iterator();
                Iterator<Expression> parametersIterator = parameters.iterator();

                Expression parameter;
                while (parametersIterator.hasNext() && parameterTypesIterator.hasNext()) {
                    parameter = parametersIterator.next();
                    Type parameterType = parameterTypesIterator.next();
                    Set<String> parametersInType = parameterType.findTypeParametersInType();
                    if (parametersInType.contains(genericType.getName()) && parameter.getType() instanceof ObjectType) {
                        TypeArgument typeFound = searchTypeFromParameter(genericType, parameter.getType(), parameterType, parametersInType);
                        if (typeFound != null) {
                            return typeFound;
                        }
                    }
                }
            } else {
                Expression parameter = parameters.getFirst();
                Type parameterType = parameterTypes.getFirst();
                Set<String> parametersInType = parameterType.findTypeParametersInType();
                if (parametersInType.contains(genericType.getName()) && parameter.getType() instanceof ObjectType) {
                    TypeArgument typeFound = searchTypeFromParameter(genericType, parameter.getType(), parameterType, parametersInType);
                    if (typeFound != null) {
                        return typeFound;
                    }
                }
            }
        }
        return null;
    }

    private TypeArgument searchTypeFromParameter(GenericType genericType, Type parameterTypeWithArguments, Type parameterTypeWithParameters, Set<String> parametersInType) {
        if (!TYPE_OBJECT.equals(parameterTypeWithArguments) && parameterTypeWithParameters != null) {
            TypeTypes parameterTypeTypes = typeMaker.makeTypeTypes(parameterTypeWithArguments.getInternalName());
            if (parameterTypeTypes != null) {
                if (parameterTypeWithArguments.getInternalName().equals(parameterTypeWithParameters.getInternalName())) {
                    Map<String, TypeArgument> bindings = new HashMap<>();
                    for (String typeParameter : parametersInType) {
                        bindings.put(typeParameter, null);
                    }
                    PopulateBindingsWithTypeArgumentVisitor bindingVisitor = new PopulateBindingsWithTypeArgumentVisitor(typeMaker);
                    bindingVisitor.init(contextualTypeBounds, bindings, new HashMap<>(), parameterTypeWithArguments);
                    parameterTypeWithParameters.accept(bindingVisitor);
                    TypeArgument boundType = bindings.get(genericType.getName());
                    if (boundType != null) {
                        return boundType;
                    }
                }
                ObjectType parameterSuperType = parameterTypeTypes.getSuperType();
                if (parameterSuperType != null) {
                    TypeArgument typeFound = searchTypeFromParameter(genericType, parameterSuperType, parameterTypeWithParameters, parametersInType);
                    if (typeFound != null) {
                        return typeFound;
                    }
                }
                BaseType parameterInterfaces = parameterTypeTypes.getInterfaces();
                if (parameterInterfaces != null) {
                    for (Type parameterInterface : parameterInterfaces) {
                        TypeArgument typeFound = searchTypeFromParameter(genericType, parameterInterface, parameterTypeWithParameters, parametersInType);
                        if (typeFound != null) {
                            return typeFound;
                        }
                    }
                }
            }
        }
        return null;
    }

    private static boolean eraseTypeArguments(Expression expression, BaseTypeParameter typeParameters, BaseTypeArgument typeArguments) {
        if (typeParameters != null && typeArguments == null && expression != null) {
            if (expression.isCastExpression()) {
                expression = expression.getExpression();
            }
            if (expression.isFieldReferenceExpression() || expression.isMethodInvocationExpression() || expression.isLocalVariableReferenceExpression()) {
                return true;
            }
        }

        return false;
    }

    private void populateBindingsWithTypeArgument(Map<String, TypeArgument> bindings, Map<String, BaseType> typeBounds, Type type, Expression expression) {
        if (type.isGenericType() && expression.isThisExpression()) {
            // TODO FIXME find the real rule to apply
            return;
        }
        Type t = getExpressionType(expression);

        populateBindingsWithTypeArgument(bindings, typeBounds, type, t);
    }

    private void populateBindingsWithTypeArgument(Map<String, TypeArgument> bindings, Map<String, BaseType> typeBounds, Type typeWithParameters, Type typeWithArguments) {
        if (typeWithArguments != null && typeWithArguments != TYPE_UNDEFINED_OBJECT && !ObjectType.TYPE_OBJECT.equals(typeWithArguments)) {
            populateBindingsWithTypeArgumentVisitor.init(contextualTypeBounds, bindings, typeBounds, typeWithArguments);
            typeWithParameters.accept(populateBindingsWithTypeArgumentVisitor);
        }
    }

    /**
     * Unlike a parameter, which a '? super X' accepts an X for, a value returned through a '? super X' binding is only known
     * to be an Object (e.g. 'T t = (T)constructor.newInstance()' for a 'Constructor<? super T>').
     */
    private Type bindReturnedType(Map<String, TypeArgument> bindings, Type returnedType, BaseType unboundParameterTypes, BaseExpression parameters) {
        if (returnedType instanceof GenericType genericType && bindings.get(genericType.getName()) instanceof WildcardSuperTypeArgument) {
            return TYPE_OBJECT.createType(genericType.getDimension());
        }
        if (returnedType instanceof ObjectType objectType && objectType.getTypeArguments() != null) {
            // The type variables which got bound through a wildcard parameterized argument stay unknown ('?') in the returned type
            ObjectType withWildcards = withCapturedTypeVariablesAsWildcards(objectType, typeVariablesCapturedByArguments(unboundParameterTypes, parameters));

            if (withWildcards != null) {
                // the other type arguments are bound as usual
                return (Type) bind(bindings, withWildcards);
            }
        }
        return (Type) bind(bindings, returnedType);
    }

    private static ObjectType withCapturedNestedTypeVariablesAsWildcards(ObjectType objectType, Set<String> captured) {
        return withCapturedTypeVariablesAsWildcards(objectType, captured, false);
    }

    /** @return the object type with the captured type variables replaced by '?', or null if it has none of them as type arguments */
    private static ObjectType withCapturedTypeVariablesAsWildcards(ObjectType objectType, Set<String> captured) {
        return withCapturedTypeVariablesAsWildcards(objectType, captured, true);
    }

    private static ObjectType withCapturedTypeVariablesAsWildcards(ObjectType objectType, Set<String> captured, boolean replaceTopLevel) {
        if (captured.isEmpty() || objectType.getTypeArguments() == null) {
            return null;
        }

        BaseTypeArgument typeArguments = objectType.getTypeArguments();
        List<TypeArgument> arguments = toList(typeArguments);
        List<TypeArgument> replaced = arguments.stream()
                .map(argument -> withoutCapturedTypeVariables(argument, captured, replaceTopLevel))
                .toList();

        if (replaced.equals(arguments)) {
            return null;
        }
        if (!typeArguments.isTypeArgumentList()) {
            return objectType.createType(replaced.get(0));
        }

        TypeArguments newTypeArguments = new TypeArguments(replaced.size());

        newTypeArguments.addAll(replaced);
        return objectType.createType(newTypeArguments);
    }

    /** A captured type variable becomes '?', at any depth of the type arguments (Box&lt;List&lt;T&gt;&gt; becomes Box&lt;List&lt;?&gt;&gt;) */
    private static TypeArgument withoutCapturedTypeVariables(TypeArgument argument, Set<String> captured) {
        return withoutCapturedTypeVariables(argument, captured, true);
    }

    private static TypeArgument withoutCapturedTypeVariables(TypeArgument argument, Set<String> captured, boolean replaceTopLevel) {
        if (replaceTopLevel && isCaptured(argument, captured)) {
            return WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT;
        }

        ObjectType nested = argument instanceof ObjectType objectType ? withCapturedTypeVariablesAsWildcards(objectType, captured) : null;

        return nested != null ? nested : argument;
    }

    private static boolean isCaptured(TypeArgument typeArgument, Set<String> captured) {
        // (an array of a captured variable, Box<T[]>, cannot be written with a wildcard either: it is a Box<?>)
        return typeArgument instanceof GenericType genericType && captured.contains(genericType.getName());
    }

    /** The type variables of the parameter types which face a wildcard in the type of the corresponding argument (capture conversion) */
    private static Set<String> typeVariablesCapturedByArguments(BaseType parameterTypes, BaseExpression parameters) {
        Set<String> captured = new HashSet<>();

        if (parameterTypes != null && parameters != null && parameterTypes.size() == parameters.size()) {
            Iterator<Type> parameterTypeIterator = parameterTypes.iterator();
            Iterator<Expression> parameterIterator = parameters.iterator();

            Set<String> fixed = new HashSet<>();

            while (parameterTypeIterator.hasNext() && parameterIterator.hasNext()) {
                Type parameterType = parameterTypeIterator.next();
                Expression parameter = parameterIterator.next();

                addTypeVariablesFacingWildcards(parameterType, parameter, captured);
                // A type variable which is the type of a parameter (T value) is fixed by its argument, unless null says nothing
                if (parameterType instanceof GenericType genericType && genericType.getDimension() == 0 && !parameter.isNullExpression()) {
                    fixed.add(genericType.getName());
                }
            }
            captured.removeAll(fixed);
        }
        return captured;
    }

    private static void addTypeVariablesFacingWildcards(Type parameterType, Expression parameter, Set<String> captured) {
        // A class literal is typed Class<?> here, but it really is a Class<Foo>
        if (parameter instanceof TypeReferenceDotClassExpression) {
            return;
        }
        addTypeVariablesFacingWildcards(parameterType, parameter.getType(), captured);
    }

    /** The type variables of the parameter type which face a wildcard of the argument type, at any depth of the type arguments */
    private static void addTypeVariablesFacingWildcards(Type parameterType, Type argumentType, Set<String> captured) {
        if (!(parameterType instanceof ObjectType parameterObjectType) || !(argumentType instanceof ObjectType argumentObjectType)
                || parameterObjectType.getDimension() != 0 || argumentObjectType.getDimension() != 0
                || parameterObjectType.getTypeArguments() == null || argumentObjectType.getTypeArguments() == null) {
            return;
        }

        List<TypeArgument> parameterArguments = toList(parameterObjectType.getTypeArguments());
        List<TypeArgument> argumentArguments = toList(argumentObjectType.getTypeArguments());

        for (int i = 0; i < Math.min(parameterArguments.size(), argumentArguments.size()); i++) {
            TypeArgument parameterArgument = parameterArguments.get(i);
            TypeArgument argumentArgument = argumentArguments.get(i);

            if (parameterArgument instanceof GenericType genericType && genericType.getDimension() == 0 && isWildcard(argumentArgument)) {
                captured.add(genericType.getName());
            } else {
                addTypeVariablesFacingWildcards(withoutWildcard(parameterArgument), withoutWildcard(argumentArgument), captured);
            }
        }
    }

    private static Type withoutWildcard(TypeArgument typeArgument) {
        if (typeArgument instanceof WildcardExtendsTypeArgument extendsArgument) {
            return extendsArgument.type();
        }
        if (typeArgument instanceof WildcardSuperTypeArgument superArgument) {
            return superArgument.type();
        }
        return typeArgument instanceof Type type ? type : null;
    }

    private static List<TypeArgument> toList(BaseTypeArgument typeArguments) {
        return typeArguments.isTypeArgumentList() ? typeArguments.getTypeArgumentList() : Collections.singletonList((TypeArgument) typeArguments);
    }

    private static boolean isWildcard(TypeArgument typeArgument) {
        return typeArgument instanceof WildcardExtendsTypeArgument || typeArgument instanceof WildcardSuperTypeArgument
                || typeArgument == WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT;
    }

    /**
     * @return true if the type which the call returns is erased: the members of a raw type are (JLS 4.8), so a type variable is its bound, and a
     *         parameterized type is its raw type, whatever the arguments of the call bound the variables to. Their erasure is in the descriptor.
     */
    private boolean isReturnErasedByRawReceiver(Expression receiver, Type receiverType, BaseTypeParameter classTypeParameters, Type returnedType) {
        // (only a generic class has a raw type: a method with type variables of a class which has none is not erased)
        if (classTypeParameters == null || !(receiverType instanceof ObjectType receiverObjectType) || receiverObjectType.getTypeArguments() != null
                || receiverObjectType.getDimension() != 0 || !isRawReceiver(receiver)) {
            return false;
        }
        return returnedType instanceof GenericType || returnedType instanceof ObjectType returnedObjectType && returnedObjectType.getTypeArguments() != null;
    }

    /** @return the type which the descriptor of the call returns: the erasure of the type which the method declares */
    private Type erasedReturnType(ClassFileMethodInvocationExpression call) {
        String descriptor = call.getDescriptor();

        return typeMaker.makeFromSignature(descriptor.substring(descriptor.indexOf(')') + 1));
    }

    /**
     * @return true if the expression is, or will be once its calls are bound, a raw instance of a generic class: a call on a raw instance
     *         returns an erased type, so a parameterized type which it returns is raw too ('b.set(x).set(y)' on a raw 'b')
     */
    private boolean willBeRawInstanceOfGenericClass(Expression expression) {
        if (isRawInstanceOfGenericClass(expression)) {
            return true;
        }
        return isCallChainOnRawInstance(expression);
    }

    /** @return true if the expression is a call which is not bound yet, of a chain which starts at a raw instance and returns parameterized types */
    private boolean isCallChainOnRawInstance(Expression expression) {
        if (!(expression instanceof ClassFileMethodInvocationExpression call) || call.isBound()
                || !(call.getType() instanceof ObjectType returned) || returned.getTypeArguments() == null) {
            return false;
        }
        Expression receiver = call.getExpression();

        // the parameter of a lambda does not start a chain: it has the erased type of its synthetic method, but it is not raw
        return isRawInstanceOfGenericClass(receiver) && !isParameterOfSyntheticMethod(receiver) || isCallChainOnRawInstance(receiver);
    }

    private boolean isParameterOfSyntheticMethod(Expression expression) {
        return syntheticMethod && expression instanceof ClassFileLocalVariableReferenceExpression local && local.getLocalVariable().getFromOffset() == 0;
    }

    /** @return the type arguments which the superclass gives to the class which an 'invokespecial' names, itself or one of its ancestors */
    private BaseTypeArgument typeArgumentsOfTheAncestor(ObjectType superType, String ancestorInternalName) {
        if (superType == null || superType.getInternalName().equals(ancestorInternalName)) {
            return superType == null ? null : superType.getTypeArguments();
        }
        ObjectType ancestor = typeMaker.searchSuperParameterizedType(typeMaker.makeFromInternalTypeName(ancestorInternalName), superType);

        return ancestor == null ? null : ancestor.getTypeArguments();
    }

    /** @return true if the expression is a raw instance of a generic class: what its calls return is erased, not typed by what their caller expects */
    private boolean isRawInstanceOfGenericClass(Expression expression) {
        if (!(expression.getType() instanceof ObjectType instanceType) || instanceType.getTypeArguments() != null || instanceType.getDimension() != 0
                || !isRawReceiver(expression)) {
            return false;
        }
        TypeMaker.TypeTypes typeTypes = typeMaker.makeTypeTypes(instanceType.getInternalName());

        return typeTypes != null && typeTypes.getTypeParameters() != null;
    }

    /** @return true for the expressions whose raw type is the one the code declares (a variable, a method which returns a raw type) */
    private boolean isRawReceiver(Expression receiver) {
        if (receiver instanceof ClassFileMethodInvocationExpression invocation) {
            if (erasedReturns.contains(invocation)) {
                // (a raw receiver erased what this call returns: the type which the call is declared with has type arguments, the one it has has none)
                return true;
            }
            // (the receiver may not have been bound yet: its type is then the one it is declared with)
            Type declared = invocation.getUnboundType() != null ? invocation.getUnboundType() : invocation.getType();

            return declared instanceof ObjectType declaredObjectType && declaredObjectType.getTypeArguments() == null;
        }
        if (receiver.isArrayExpression()) {
            // (the element of an array of raw types, 'this.synthetics[1]' for a 'Map[] synthetics', is a raw type)
            return isRawReceiver(receiver.getExpression());
        }
        // (the type of a cast or of a creation is not final yet: it may still be parameterized by the casts that are added later)
        return receiver.isLocalVariableReferenceExpression() || receiver.isFieldReferenceExpression();
    }

    static boolean declares(BaseTypeParameter typeParameters, String identifier) {
        if (typeParameters != null) {
            for (TypeParameter typeParameter : typeParameters) {
                if (typeParameter.getIdentifier().equals(identifier)) {
                    return true;
                }
            }
        }
        return false;
    }

    private BaseType bind(Map<String, TypeArgument> bindings, BaseType parameterTypes) {
        if (parameterTypes != null && !bindings.isEmpty()) {
            bindTypesToTypesVisitor.setBindings(bindings);
            bindTypesToTypesVisitor.init();
            parameterTypes.accept(bindTypesToTypesVisitor);
            parameterTypes = bindTypesToTypesVisitor.getType();
        }

        return parameterTypes;
    }

    /**
     * Binds a chain of calls on a declared variable or field from the inside out ('this.backingMap.entrySet().spliterator()'), each call
     * typed by the one before.
     */
    private void bindChainOnDeclaredReceiver(ClassFileMethodInvocationExpression call) {
        if (call.isBound()) {
            return;
        }
        if (call.getExpression() instanceof ClassFileMethodInvocationExpression receiverCall) {
            bindChainOnDeclaredReceiver(receiverCall);
        }
        this.type = TYPE_OBJECT;
        call.accept(this);
        chainBoundFirst.add(call);
    }

    /** A chain of calls without type parameters on a variable or field, whose declared type types the chain. */
    private static boolean isChainOnDeclaredReceiver(Expression expression) {
        if (expression instanceof ClassFileMethodInvocationExpression call) {
            return call.getTypeParameters() == null && isChainOnDeclaredReceiver(call.getExpression());
        }
        return (expression.isLocalVariableReferenceExpression() || expression.isFieldReferenceExpression())
                && expression.getType() instanceof ObjectType type && type.getTypeArguments() != null;
    }

    /**
     * @return true if the type is parameterized only by types which are not type variables.
     */
    private boolean hasOnlyKnownTypeArguments(Type type) {
        if (!(type instanceof ObjectType objectType) || objectType.getTypeArguments() == null) {
            return false;
        }
        searchInTypeArgumentVisitor.init();
        type.accept(searchInTypeArgumentVisitor);
        return !searchInTypeArgumentVisitor.containsGeneric();
    }

    private Type getExpressionType(Expression expression) {
        if (expression instanceof ClassFileMethodInvocationExpression call) {
            return getExpressionType(call);
        }
        if (expression instanceof ClassFileNewExpression newExpression) {
            return getExpressionType(newExpression);
        }

        return expression.getType();
    }

    private Type getExpressionType(ClassFileMethodInvocationExpression mie) {
        Type t = mie.getType();

        if (chainBoundFirst.contains(mie)) {
            // already bound as part of the chain: its type is final
            return t;
        }

        searchInTypeArgumentVisitor.init();
        t.accept(searchInTypeArgumentVisitor);

        if (!searchInTypeArgumentVisitor.containsGeneric()) {
            return t;
        }

        if (mie.getTypeParameters() != null) {
            return null;
        }

        if (staticMethod || !mie.getInternalTypeName().equals(internalTypeName)) {
            TypeMaker.TypeTypes typeTypes = typeMaker.makeTypeTypes(mie.getInternalTypeName());

            if (typeTypes != null && typeTypes.getTypeParameters() != null) {
                return null;
            }
        }

        return t;
    }

    private Type getExpressionType(ClassFileNewExpression ne) {
        ObjectType ot = ne.getObjectType();

        if (staticMethod || !ot.getInternalName().equals(internalTypeName)) {
            TypeMaker.TypeTypes typeTypes = typeMaker.makeTypeTypes(ot.getInternalName());

            if (typeTypes != null && typeTypes.getTypeParameters() != null) {
                return null;
            }
        }

        return ot;
    }

    private class RemoveNonWildcardTypeArgumentsVisitor extends AbstractNopExpressionVisitor {
        @Override
        public void visit(MethodInvocationExpression expression) {
            if (omitNonWildcardTypeArguments) {
                if (expression.getExpression() instanceof CastExpression ce
                        && ce.getExpression() instanceof MethodInvocationExpression mie
                        && ce.getType().getInternalName().equals(expression.getInternalTypeName())
                        && AutoboxingVisitor.isJavaLangMethodInvocation(expression)
                        && AutoboxingVisitor.isUnboxingMethod(expression)) {
                    mie.setNonWildcardTypeArguments(null);
                } else {
                    expression.setNonWildcardTypeArguments(null);
                }
            }
        }
    }

    /** --- ExpressionVisitor --- */
    private Type type;

    /** @return true if a type variable of the class has a bound: the type which a cast gives to the local could be outside of it */
    private boolean hasBoundedTypeParameter(String internalName) {
        TypeMaker.TypeTypes typeTypes = typeMaker.makeTypeTypes(internalName);

        if (typeTypes == null || typeTypes.getTypeParameters() == null) {
            return false;
        }
        for (TypeParameter typeParameter : typeTypes.getTypeParameters()) {
            if (typeParameter instanceof TypeParameterWithTypeBounds) {
                return true;
            }
        }
        return false;
    }

    /** @return true if a parameter has a type variable: its argument could give a type argument to the receiver */
    private boolean hasTypeVariable(BaseType parameterTypes) {
        if (parameterTypes == null) {
            return false;
        }
        for (Type parameterType : parameterTypes) {
            searchInTypeArgumentVisitor.init();
            parameterType.accept(searchInTypeArgumentVisitor);
            if (searchInTypeArgumentVisitor.containsGeneric()) {
                return true;
            }
        }
        return false;
    }

    /** @return true if the expression is a local which is raw in the class file (the 'LocalVariableTypeTable' gives it no type arguments) and still is */
    private static boolean isRawLocalWithoutTypeArguments(Expression expression) {
        return expression instanceof ClassFileLocalVariableReferenceExpression local && local.getLocalVariable() instanceof ObjectLocalVariable variable
                && variable.getFromOffset() > 0 && variable.wasOriginallyRaw() && variable.getType() instanceof ObjectType type && type.getTypeArguments() == null;
    }

    /** @return the type arguments with which the interface is implemented, or null if it is raw: the class names the interface which 'I.super' calls */
    private static BaseTypeArgument typeArgumentsOfTheInterface(BaseType interfaces, String internalName) {
        return interfaces == null ? null : StreamSupport.stream(interfaces.spliterator(), false)
                .filter(interfaceType -> interfaceType instanceof ObjectType objectType && objectType.getInternalName().equals(internalName))
                .findFirst().map(interfaceType -> ((ObjectType) interfaceType).getTypeArguments()).orElse(null);
    }

    @Override
    public void visit(MethodInvocationExpression expression) {
        ClassFileMethodInvocationExpression mie = (ClassFileMethodInvocationExpression)expression;

        if (! mie.isBound()) {
            BaseType parameterTypes = mie.getParameterTypes();
            BaseExpression parameters = mie.getParameters();
            Expression exp = mie.getExpression();
            Type expressionType = exp.getType();
            if (mie.getTypeParameters() != null && parameters != null) {
                // 'flatMap(list.spliterator(), f)': the type of the argument tells the call's type variables
                for (Expression parameter : parameters) {
                    if (parameter instanceof ClassFileMethodInvocationExpression argumentCall && !argumentCall.isBound() && argumentCall.getTypeParameters() == null
                            && isChainOnDeclaredReceiver(argumentCall.getExpression())) {
                        Type typeBeforeVisitingArgument = this.type;

                        bindChainOnDeclaredReceiver(argumentCall);
                        this.type = typeBeforeVisitingArgument;
                    }
                }
            }

            if (parametersFirst) {
                Type typeBeforeVisitingExpression = this.type;
                // The receiver is not what the enclosing call expects (an array for a parameter 'Type[]' of 'foo(((Bar) x).getArray())')
                this.type = expressionType;
                exp.accept(this);
                this.type = typeBeforeVisitingExpression;

                Type typeBeforeBindParameters = this.type;
                bindParameters(parameterTypes, parameters);
                this.type = typeBeforeBindParameters;
            }

            if (!parametersFirst && exp instanceof ClassFileMethodInvocationExpression receiverCall && !receiverCall.isBound() && (receiverCall.getTypeParameters() == null && hasOnlyKnownTypeArguments(receiverCall.getExpression().getType())
                        || willBeRawInstanceOfGenericClass(receiverCall.getExpression()))) {
                // 'FOR_GENERIC_TYPE.classesOnly().collectTypes(x)': a receiver without type parameters is typed by its own receiver,
                // not by the type its caller is expected to return
                Type typeBeforeVisitingReceiver = this.type;

                this.type = receiverCall.getType();
                exp.accept(this);
                this.type = typeBeforeVisitingReceiver;
                expressionType = exp.getType();
            }

            if (staticMethod || mie.getTypeParameters() != null || !mie.getInternalTypeName().equals(internalTypeName)) {
                TypeMaker.TypeTypes typeTypes = typeMaker.makeTypeTypes(mie.getInternalTypeName());

                if (typeTypes != null) {
                    BaseTypeParameter typeParameters = typeTypes.getTypeParameters();
                    BaseTypeParameter methodTypeParameters = mie.getTypeParameters();
                    BaseTypeArgument typeArguments = null;

                    if (exp instanceof QualifiedSuperExpression qualifiedSuper) {
                        // 'I.super.get()': the type arguments are the ones with which this class implements the interface, not the ones of its superclass
                        typeTypes = typeMaker.makeTypeTypes(internalTypeName);
                        typeArguments = typeTypes == null ? null : typeArgumentsOfTheInterface(typeTypes.getInterfaces(), qualifiedSuper.getType().getInternalName());
                    } else if (exp.isSuperExpression()) {
                        typeTypes = typeMaker.makeTypeTypes(internalTypeName);
                        typeArguments = typeTypes == null ? null : typeArgumentsOfTheAncestor(typeTypes.getSuperType(), mie.getInternalTypeName());
                    } else if (exp.isMethodInvocationExpression()) {
                        Type t = getExpressionType((ClassFileMethodInvocationExpression) exp);
                        if (t != null && t.isObjectType()) {
                            typeArguments = ((ObjectType)t).getTypeArguments();
                        }
                    } else if (expressionType.isGenericType()) {
                        BaseType typeBound = contextualTypeBounds.get(expressionType.getName());

                        if (typeBound != null) {
                            getTypeArgumentVisitor.init();
                            typeBound.accept(getTypeArgumentVisitor);
                            typeArguments = getTypeArgumentVisitor.getTypeArguments();
                        }
                    } else if (expressionType instanceof ObjectType ot) {
                        typeArguments = typeArgumentsOfTheDeclaringClass(ot, mie.getInternalTypeName());
                    }

                    Type t = mie.getType();

                    boolean wildcardSuperOrExtends = false;
                    if (type.isObjectType()) {
                        ObjectType objectType = (ObjectType) type;
                        if (t.isObjectType()) {
                            ObjectType mieTypeObjectType = (ObjectType) t;
                            t = typeMaker.searchSuperParameterizedType(objectType, mieTypeObjectType);
                            if (t == null) {
                                t = mie.getType();
                            }
                        }
                        if (t.isGenericType()) {
                            GenericType mieTypeGenericType = (GenericType) t;
                            TypeArgument typeArgument = searchTypeFromParameters(mieTypeGenericType, parameterTypes, parameters);
                            if (typeArgument == null) {
                                type = objectType;
                            } else if (typeArgument.isWildcardExtendsTypeArgument() || typeArgument.isWildcardSuperTypeArgument()) {
                                wildcardSuperOrExtends = true;
                            }
                            if (typeArgument instanceof Type) {
                                type = (Type) typeArgument;
                            }
                        }
                    }

                    Map<String, TypeArgument> bindings = new HashMap<>();
                    Map<String, BaseType> typeBounds = new HashMap<>();
                    boolean partialBinding = populateBindings(bindings, exp, mie.getExceptionTypes(), typeParameters, typeArguments, methodTypeParameters, type, t, parameterTypes, parameters, typeBounds);

                    BaseType parameterTypesBeforeBinding = parameterTypes;
                    mie.setUnboundParameterTypes(parameterTypes);
                    parameterTypes = bind(bindings, parameterTypes);
                    mie.setParameterTypes(parameterTypes);
                    Type unboundReturnedType = mie.getType();
                    mie.setUnboundType(unboundReturnedType);
                    mie.setType(bindReturnedType(bindings, unboundReturnedType, parameterTypesBeforeBinding, parameters));
                    // (a receiver which was bound after its type was read, and which a raw receiver erased, has no type arguments any more)
                    if (isReturnErasedByRawReceiver(exp, erasedReturns.contains(exp) ? exp.getType() : expressionType, typeParameters, unboundReturnedType)) {
                        erasedReturns.add(mie);
                        mie.setErasedByRawReceiver(true);
                        mie.setType(erasedReturnType(mie));
                    }
                    mie.setTypeBounds(typeBounds);
                    mie.setTypeBindings(bindings);

                    if (methodTypeParameters != null && !partialBinding && !wildcardSuperOrExtends) {
                        bindTypeParametersToNonWildcardTypeArgumentsVisitor.init(bindings);
                        methodTypeParameters.accept(bindTypeParametersToNonWildcardTypeArgumentsVisitor);
                        if (!namesAnAnonymousClass(bindTypeParametersToNonWildcardTypeArgumentsVisitor.getTypeArgument())
                                && (isNonWildcardableBaseExpression(parameters, bindTypeParametersToNonWildcardTypeArgumentsVisitor.getTypeArgument())
                                || !allTypeParametersInferable(mie.getUnboundParameterTypes(), methodTypeParameters, parameters))) {
                            mie.setNonWildcardTypeArguments(bindTypeParametersToNonWildcardTypeArgumentsVisitor.getTypeArgument());
                        }
                    }

                    if (expressionType.isObjectType()) {
                        ObjectType expressionObjectType = (ObjectType) expressionType;

                        if (bindings.isEmpty() || partialBinding || exp.isObjectTypeReferenceExpression() || typeParameters == null) {
                            expressionType = expressionObjectType.createType(null);
                        } else if (typeParameters.isList()) {
                            TypeArguments tas = new TypeArguments(typeParameters.size());
                            for (TypeParameter typeParameter : typeParameters) {
                                tas.add(bindings.get(typeParameter.getIdentifier()));
                            }
                            expressionType = expressionObjectType.createType(tas);
                        } else {
                            expressionType = expressionObjectType.createType(bindings.get(typeParameters.getFirst().getIdentifier()));
                        }
                    } else if (expressionType.isGenericType()) {
                        if (bindings.isEmpty() || partialBinding) {
                            expressionType = TYPE_OBJECT;
                        } else {
                            TypeArgument typeArgument = bindings.get(expressionType.getName());
                            if (typeArgument == null) {
                                expressionType = TYPE_OBJECT;
                            } else {
                                typeArgumentToTypeVisitor.init();
                                typeArgument.accept(typeArgumentToTypeVisitor);
                                expressionType = typeArgumentToTypeVisitor.getType();
                            }
                        }
                    }
                }
            }

            this.type = expressionType;

            if (!parametersFirst) {
                // The arguments of a call do not tell the type arguments of a local which the class file does not declare: it is raw
                // (a later value of another type would need them to change, with everything which was bound with them). What the call
                // returns can: 'Class c = it.next()', unless a type variable has a bound which a cast cannot tell is respected.
                if ((!isRawLocalWithoutTypeArguments(exp) || (!hasTypeVariable(mie.getUnboundParameterTypes()) && !hasBoundedTypeParameter(mie.getInternalTypeName())))) {
                    exp.accept(this);
                }
                bindParameters(parameterTypes, parameters);
            }

            mie.setBound(true);
        }
    }

    /**
     * Binding the callee's checked-exception type variable to the enclosing method's 'throws' type is only
     * valid when that type satisfies the callee variable's declared bound; otherwise the callee's exception
     * is handled locally and must be inferred independently.
     */
    private boolean satisfiesExceptionBound(Type mieExceptionType, Type exceptionType, Map<String, BaseType> typeBounds) {
        if (!(mieExceptionType instanceof GenericType calleeExceptionVariable)) {
            return true;
        }
        BaseType calleeBounds = typeBounds.get(calleeExceptionVariable.getName());
        if (calleeBounds == null) {
            return true;
        }
        BaseType effectiveTypes;
        if (exceptionType instanceof GenericType gt) {
            effectiveTypes = contextualTypeBounds.get(gt.getName());
            if (effectiveTypes == null) {
                return false;
            }
        } else {
            effectiveTypes = exceptionType;
        }
        // Every declared bound of the callee's type variable must be satisfied
        for (Type calleeBoundType : calleeBounds) {
            if (!(calleeBoundType instanceof ObjectType calleeBound) || !isSatisfiedByAny(calleeBound, effectiveTypes)) {
                return false;
            }
        }
        return true;
    }

    private boolean isSatisfiedByAny(ObjectType calleeBound, BaseType effectiveTypes) {
        for (Type effectiveType : effectiveTypes) {
            if (effectiveType instanceof ObjectType effectiveBound
                    && (calleeBound.rawEquals(effectiveBound) || typeMaker.isRawTypeAssignable(calleeBound, effectiveBound))) {
                return true;
            }
        }
        return false;
    }

    /**
     * A method type variable can be inferred by the compiler when it appears in a parameter type whose
     * actual argument carries type information; a null literal infers nothing. The witness may only be
     * omitted when every type variable of the method is inferable this way.
     */
    private static boolean allTypeParametersInferable(BaseType unboundParameterTypes, BaseTypeParameter methodTypeParameters, BaseExpression parameters) {
        if (unboundParameterTypes == null) {
            return false;
        }
        Set<String> uninferable = new HashSet<>();
        methodTypeParameters.forEach(typeParameter -> uninferable.add(typeParameter.getIdentifier()));

        int index = 0;
        for (Type type : unboundParameterTypes) {
            if (!isNullArgument(parameters, index)) {
                uninferable.removeAll(type.findTypeParametersInType());
            }
            index++;
        }
        return uninferable.isEmpty();
    }

    private static boolean isNullArgument(BaseExpression parameters, int index) {
        if (parameters == null || index >= parameters.size()) {
            return false;
        }
        Expression parameter = parameters.isList() ? parameters.getList().get(index) : parameters.getFirst();
        return parameter.isNullExpression();
    }

    private boolean isNonWildcardableBaseExpression(BaseExpression parameters, BaseTypeArgument nonWildcardTypeArgument) {
        if (nonWildcardTypeArgument instanceof ObjectType ot && StringConstants.JAVA_LANG_OBJECT.equals(ot.getInternalName())) {
            // Do not use Object or Object array as explicit type parameter
            return false;
        }
        if (containsRawGenericType(nonWildcardTypeArgument)) {
            // Raw usages of generic classes come from type erasure and cannot be used as explicit type arguments
            return false;
        }
        if (parameters instanceof LambdaIdentifiersExpression) {
            return false;
        }
        if (parameters != null) {
            for (Expression parameter : parameters) {
                if (!isNonWildCardableExpression(parameter, nonWildcardTypeArgument)) {
                    return false;
                }
            }
        }
        return true;
    }

    private boolean containsRawGenericType(BaseTypeArgument nonWildcardTypeArgument) {
        if (nonWildcardTypeArgument instanceof TypeArguments typeArguments) {
            for (TypeArgument typeArgument : typeArguments) {
                if (isRawGenericType(typeArgument)) {
                    return true;
                }
            }
            return false;
        }
        return isRawGenericType(nonWildcardTypeArgument);
    }

    private boolean isRawGenericType(BaseTypeArgument typeArgument) {
        if (typeArgument instanceof ObjectType ot && ot.getTypeArguments() == null && ot.getDimension() == 0) {
            TypeTypes typeTypes = typeMaker.makeTypeTypes(ot.getInternalName());
            return typeTypes != null && typeTypes.getTypeParameters() != null;
        }
        return false;
    }

    private static boolean isNonWildCardableExpression(Expression parameter, BaseTypeArgument nonWildcardTypeArgument) {
        if (parameter.getType() instanceof ObjectType ot) {
            BaseTypeArgument typeArguments = ot.getTypeArguments();
            if (typeArguments != null) {
                if (typeArguments.isTypeArgumentList()) {
                    for (TypeArgument typeArgument : typeArguments.getTypeArgumentList()) {
                        if (!isNonWildcardableTypeArgument(typeArgument, nonWildcardTypeArgument)) {
                            return false;
                        }
                    }
                } else {
                    TypeArgument typeArgument = typeArguments.getTypeArgumentFirst();
                    if (!isNonWildcardableTypeArgument(typeArgument, nonWildcardTypeArgument)) {
                        return false;
                    }
                }
            }
        }
        return true;
    }

    private static boolean isNonWildcardableTypeArgument(TypeArgument typeArgument, BaseTypeArgument nonWildcardTypeArgument) {
        if ((typeArgument instanceof WildcardExtendsTypeArgument weta) && weta.type().equals(nonWildcardTypeArgument)) {
            return false;
        }
        if ((typeArgument instanceof WildcardSuperTypeArgument wsta) && wsta.type().equals(nonWildcardTypeArgument)) {
            return false;
        }
        return true;
    }

    @Override
    public void visit(LocalVariableReferenceExpression expression) {
        AbstractLocalVariable localVariable = ((ClassFileLocalVariableReferenceExpression) expression).getLocalVariable();
        if (localVariable.getFromOffset() > 0) {
            // Do not update parameter
            localVariable.typeOnLeft(contextualTypeBounds, checkTypeArguments(type, localVariable));
        }
    }

    @Override
    public void visit(NewExpression expression) {
        if (!(expression instanceof ClassFileNewExpression ne)) {
            // Not created from byte code: nothing to bind
            return;
        }

        if (! ne.isBound()) {
            BaseType parameterTypes = ne.getParameterTypes();
            BaseExpression parameters = ne.getParameters();
            ObjectType neObjectType = ne.getObjectType();

            if (staticMethod || !neObjectType.getInternalName().equals(internalTypeName)) {
                TypeMaker.TypeTypes typeTypes = typeMaker.makeTypeTypes(neObjectType.getInternalName());

                if (typeTypes != null) {
                    BaseTypeParameter typeParameters = typeTypes.getTypeParameters();
                    BaseTypeArgument typeArguments = neObjectType.getTypeArguments();

                    if (typeParameters != null && typeArguments == null) {
                        if (typeParameters.isList()) {
                            TypeArguments tas = new TypeArguments(typeParameters.size());
                            for (TypeParameter typeParameter : typeParameters) {
                                tas.add(new GenericType(typeParameter.getIdentifier()));
                            }
                            neObjectType = neObjectType.createType(tas);
                        } else {
                            neObjectType = neObjectType.createType(new GenericType(typeParameters.getFirst().getIdentifier()));
                        }
                    }

                    Type t = neObjectType;

                    if (type.isObjectType()) {
                        ObjectType objectType = (ObjectType)type;
                        t = typeMaker.searchSuperParameterizedType(objectType, neObjectType);
                        if (t == null) {
                            t = neObjectType;
                        }
                    }

                    Map<String, TypeArgument> bindings = new HashMap<>();
                    Map<String, BaseType> typeBounds = new HashMap<>();
                    boolean partialBinding = populateBindings(bindings, null, null, typeParameters, typeArguments, null, type, t, parameterTypes, parameters, typeBounds);

                    BaseType unboundParameterTypes = parameterTypes;
                    parameterTypes = bind(bindings, parameterTypes);
                    ne.setParameterTypes(parameterTypes);

                    // Replace wildcards
                    for (Map.Entry<String, TypeArgument> entry : bindings.entrySet()) {
                        typeArgumentToTypeVisitor.init();
                        entry.getValue().accept(typeArgumentToTypeVisitor);
                        entry.setValue(typeArgumentToTypeVisitor.getType());
                    }

                    if (!partialBinding) {
                        ObjectType capturing = withCapturedNestedTypeVariablesAsWildcards(neObjectType, typeVariablesCapturedByArguments(unboundParameterTypes, parameters));

                        ne.setType((ObjectType) bind(bindings, capturing != null ? capturing : neObjectType));
                    }
                }
            }

            bindParameters(parameterTypes, parameters);

            ne.setBound(true);
        }
    }

    @Override
    public void visit(CastExpression expression) {
        if ((!TYPE_OBJECT.equals(type) && (type.getDimension() != expression.getType().getDimension()))) {
            throw new IllegalArgumentException("TypeParametersToTypeArgumentsBinder.visit(CastExpression ce) : invalid array type");
        }

        if (type.isObjectType()) {
            ObjectType objectType = (ObjectType)type;

            if (objectType.getTypeArguments() != null && !objectType.getTypeArguments().equals(WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT)) {
                if (!expression.getType().isObjectType()) {
                    throw new IllegalArgumentException("TypeParametersToTypeArgumentsBinder.visit(CastExpression ce) : invalid object type");
                }

                ObjectType expressionObjectType = (ObjectType) expression.getType();

                if (objectType.getInternalName().equals(expressionObjectType.getInternalName())) {
                    Type expressionExpressionType = expression.getExpression().getType();

                    if (expressionExpressionType.isObjectType()) {
                        ObjectType expressionExpressionObjectType = (ObjectType)expressionExpressionType;

                        if (expressionExpressionObjectType.getTypeArguments() == null
                                || objectType.getTypeArguments().isTypeArgumentAssignableFrom(typeMaker, contextualBindings, contextualTypeBounds, expressionExpressionObjectType.getTypeArguments())
                                && !isTypeVariableWhereBoundExpected(objectType.getTypeArguments(), expressionExpressionObjectType.getTypeArguments())) {
                            expression.setType(objectType);
                        }
                    } else if (expressionExpressionType.isGenericType()) {
                        expression.setType(objectType);
                    }
                }
            }
        }

        if (!type.isGenericType()) {
            type = expression.getType();
        }
        // The cast target, not its operand, satisfies the surrounding contextual type. Propagating that
        // type through an explicit cast can incorrectly narrow an Object local before an instanceof guard,
        // moving a later bytecode CHECKCAST earlier and changing runtime behavior.
        if (!expression.isExplicit() || !expression.getExpression().isLocalVariableReferenceExpression()) {
            expression.getExpression().accept(this);
        }
    }

    @Override
    public void visit(TernaryOperatorExpression expression) {
        Type t = type;

        // 'cond ? a.id : b.id' is an int, whatever the constant which it is compared to may be
        if (!isDefinitePrimitiveType(expression.getType())) {
            expression.setType(t);
        }
        expression.getTrueExpression().accept(this);
        type = t;
        expression.getFalseExpression().accept(this);
    }

    private static boolean isDefinitePrimitiveType(Type type) {
        return type instanceof PrimitiveType primitiveType && Integer.bitCount(primitiveType.getFlags()) == 1;
    }

    @Override
    public void visit(BinaryOperatorExpression expression) {
        if (expression.getType() == TYPE_STRING && "+".equals(expression.getOperator())) {
            type = TYPE_OBJECT;
        }

        Type t = type;

        expression.getLeftExpression().accept(this);
        type = t;
        expression.getRightExpression().accept(this);
    }

    @Override
    public void visit(SwitchExpression expression) {}
    @Override
    public void visit(SwitchExpression.DefaultLabel defaultLabel) {}
    @Override
    public void visit(SwitchExpression.ExpressionLabel expressionLabel) {}
    @Override
    public void visit(SwitchExpression.RuleExpression ruleExpression) {}
    @Override
    public void visit(SwitchExpression.RuleStatement ruleStatement) {}
    @Override
    public void visit(ArrayExpression expression) {}
    @Override
    public void visit(BooleanExpression expression) {}
    @Override
    public void visit(ConstructorInvocationExpression expression) {}
    @Override
    public void visit(ConstructorReferenceExpression expression) {}
    @Override
    public void visit(DoubleConstantExpression expression) {}
    @Override
    public void visit(EnumConstantReferenceExpression expression) {}
    @Override
    public void visit(Expressions expression) {}
    @Override
    public void visit(FieldReferenceExpression expression) {}
    @Override
    public void visit(FloatConstantExpression expression) {}
    @Override
    public void visit(IntegerConstantExpression expression) {}
    @Override
    public void visit(InstanceOfExpression expression) {}
    @Override
    public void visit(LambdaIdentifiersExpression expression) {}
    @Override
    public void visit(LengthExpression expression) {}
    @Override
    public void visit(LongConstantExpression expression) {}
    @Override
    public void visit(MethodReferenceExpression expression) {}
    @Override
    public void visit(NewArray expression) {}
    @Override
    public void visit(NewInitializedArray expression) {}
    @Override
    public void visit(NoExpression expression) {}
    @Override
    public void visit(NullExpression expression) {}
    @Override
    public void visit(ObjectTypeReferenceExpression expression) {}
    @Override
    public void visit(ParenthesesExpression expression) {}
    @Override
    public void visit(PatternLabel patternLabel) {}
    @Override
    public void visit(PostOperatorExpression expression) {}
    @Override
    public void visit(PreOperatorExpression expression) {}
    @Override
    public void visit(QualifiedSuperExpression expression) {}
    @Override
    public void visit(StringConstantExpression expression) {}
    @Override
    public void visit(SuperConstructorInvocationExpression expression) {}
    @Override
    public void visit(SuperExpression expression) {}
    @Override
    public void visit(ThisExpression expression) {}
    @Override
    public void visit(TypeReferenceDotClassExpression expression) {}

    /** @return true if the type arguments name the type of an anonymous class, which the source cannot write: the call is left to infer it */
    private static boolean namesAnAnonymousClass(BaseTypeArgument typeArguments) {
        if (typeArguments instanceof ObjectType objectType) {
            return LocalVariableMaker.isAnonymousClassName(objectType.getInternalName());
        }
        return typeArguments instanceof TypeArguments list && list.stream().anyMatch(argument -> argument instanceof ObjectType objectType
                && LocalVariableMaker.isAnonymousClassName(objectType.getInternalName()));
    }
}
