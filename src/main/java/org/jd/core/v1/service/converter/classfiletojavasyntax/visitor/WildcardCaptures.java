/*
 * Copyright (c) 2008, 2019 Emmanuel Dupuy.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.visitor;

import org.jd.core.v1.model.javasyntax.expression.BaseExpression;
import org.jd.core.v1.model.javasyntax.expression.Expression;
import org.jd.core.v1.model.javasyntax.expression.LambdaIdentifiersExpression;
import org.jd.core.v1.model.javasyntax.expression.MethodInvocationExpression;
import org.jd.core.v1.model.javasyntax.expression.MethodReferenceExpression;
import org.jd.core.v1.model.javasyntax.type.BaseType;
import org.jd.core.v1.model.javasyntax.type.BaseTypeArgument;
import org.jd.core.v1.model.javasyntax.type.BaseTypeParameter;
import org.jd.core.v1.model.javasyntax.type.GenericType;
import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.Type;
import org.jd.core.v1.model.javasyntax.type.TypeArgument;
import org.jd.core.v1.model.javasyntax.type.TypeArguments;
import org.jd.core.v1.model.javasyntax.type.TypeParameterWithTypeBounds;
import org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardTypeArgument;
import org.jd.core.v1.service.converter.classfiletojavasyntax.model.javasyntax.expression.ClassFileMethodInvocationExpression;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeArgumentUtils;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeMaker.TypeTypes;
import org.jd.core.v1.service.converter.classfiletojavasyntax.util.Utils;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;
import java.util.stream.IntStream;
import java.util.function.Predicate;

import static org.jd.core.v1.service.converter.classfiletojavasyntax.util.TypeArgumentUtils.toList;

/** What a receiver with wildcard type arguments captures: the cast it needs, and the calls which produce or return the captured types */
final class WildcardCaptures {

    private final TypeMaker typeMaker;

    WildcardCaptures(TypeMaker typeMaker) {
        this.typeMaker = typeMaker;
    }

    /**
     * Wildcards whose capture blocks passing type-variable-typed arguments: unbounded and extends-bounded.
     * A super-bounded wildcard deliberately accepts such arguments (PECS), so it never needs the cast.
     */
    static boolean isCaptureWildcard(BaseTypeArgument typeArgument) {
        return typeArgument instanceof WildcardTypeArgument
            || typeArgument instanceof WildcardExtendsTypeArgument;
    }

    ObjectType resolveWildcardCaptureCastType(ClassFileMethodInvocationExpression expression, ObjectType receiverType) {
        BaseExpression parameters = expression.getParameters();

        if (Utils.isEmpty(parameters)) {
            return null;
        }

        BaseType unboundParameterTypes = expression.getUnboundParameterTypes();

        if (unboundParameterTypes == null) {
            // a call within the class has no bound parameter types: use the declared ones
            TypeMaker.MethodTypes methodTypes = typeMaker.makeMethodTypes(expression.getInternalTypeName(), expression.getName(), expression.getDescriptor());

            unboundParameterTypes = methodTypes == null ? null : methodTypes.getParameterTypes();
        }
        if (unboundParameterTypes == null) {
            return null;
        }

        TypeTypes typeTypes = typeMaker.makeTypeTypes(expression.getInternalTypeName());

        if (typeTypes == null || typeTypes.getTypeParameters() == null) {
            return null;
        }

        // A null value means the type variable has no single denotable upper bound (e.g. multiple bounds):
        // no valid type argument exists for it, so the cast must fall back to the raw receiver type.
        Map<String, Type> classTypeParameterBounds = new HashMap<>();

        for (org.jd.core.v1.model.javasyntax.type.TypeParameter typeParameter : typeTypes.getTypeParameters()) {
            classTypeParameterBounds.put(typeParameter.getIdentifier(), boundOf(typeParameter));
        }

        // Only type variables whose OWN receiver argument is a capture wildcard block argument-passing:
        // in Erase.apply(IOFunction<? super T, ? extends R> mapper, T t) the call mapper.apply(t) is legal
        // as-is, because 't' lands in the '? super T' position; '? extends R' only captures the return side.
        Set<String> capturedTypeParameterNames = capturedTypeParameterNames(receiverType, typeTypes);

        removeTheTypeVariablesOfTheMethod(capturedTypeParameterNames, expression);
        if (capturedTypeParameterNames.isEmpty()) {
            return null;
        }

        var unboundTypeIterator = unboundParameterTypes.iterator();
        var parameterIterator = parameters.iterator();

        while (unboundTypeIterator.hasNext() && parameterIterator.hasNext()) {
            Type unboundType = unboundTypeIterator.next();
            Expression argument = parameterIterator.next();

            // A lambda or a method reference takes the types of its parameters from its target: a raw receiver would make them Object
            if (!argument.isNullExpression() && (!(argument instanceof LambdaIdentifiersExpression) && !isProperMethodReference(argument))
                    && referencesClassTypeParameter(unboundType, capturedTypeParameterNames)) {
                return buildCaptureCastType(receiverType, typeTypes, classTypeParameterBounds);
            }
        }

        return null;
    }

    /** A type variable of the method with the name of one of the class hides it: its arguments are not constrained by the receiver */
    private void removeTheTypeVariablesOfTheMethod(Set<String> names, MethodInvocationExpression expression) {
        TypeMaker.MethodTypes declaredTypes = typeMaker.makeMethodTypes(expression.getInternalTypeName(), expression.getName(), expression.getDescriptor());

        if (declaredTypes != null && declaredTypes.getTypeParameters() != null) {
            names.removeAll(identifiersOf(declaredTypes.getTypeParameters()));
        }
    }

    /** The type variables whose receiver type argument is an unbounded or extends wildcard, matched by position. */
    private static Set<String> capturedTypeParameterNames(ObjectType receiverType, TypeTypes typeTypes) {
        BaseTypeArgument receiverArguments = receiverType.getTypeArguments();
        Set<String> names = new HashSet<>();

        if (isCaptureWildcard(receiverArguments) && typeTypes.getTypeParameters().size() == 1) {
            names.add(typeTypes.getTypeParameters().getFirst().getIdentifier());
        } else if (receiverArguments instanceof TypeArguments receiverArgumentList
                && typeTypes.getTypeParameters().size() == receiverArgumentList.size()) {
            var typeParameterIterator = typeTypes.getTypeParameters().iterator();

            for (TypeArgument receiverArgument : receiverArgumentList) {
                org.jd.core.v1.model.javasyntax.type.TypeParameter typeParameter = typeParameterIterator.next();

                if (isCaptureWildcard(receiverArgument)) {
                    names.add(typeParameter.getIdentifier());
                }
            }
        }

        return names;
    }

    /**
     * Whether the formal parameter's unbound type uses one of the class's type variables, directly
     * ({@code T}) or nested ({@code List<T>}, {@code List<? extends T>}): every such use fails to
     * type-check against a capture-converted receiver.
     */
    private static boolean referencesClassTypeParameter(BaseTypeArgument typeArgument, Set<String> classTypeParameterNames) {
        if (typeArgument instanceof GenericType gt) {
            return classTypeParameterNames.contains(gt.getName());
        }
        if (typeArgument instanceof WildcardExtendsTypeArgument wildcard) {
            return referencesClassTypeParameter(wildcard.type(), classTypeParameterNames);
        }
        // '? super T' positions are contravariant: 'forEach(Consumer<? super T>)' accepts a Consumer of any
        // supertype of the capture, so such a use never needs the receiver cast — do not descend into it.
        if (typeArgument instanceof TypeArguments list) {
            for (TypeArgument nested : list) {
                if (referencesClassTypeParameter(nested, classTypeParameterNames)) {
                    return true;
                }
            }
            return false;
        }
        if (typeArgument instanceof ObjectType objectType && objectType.getTypeArguments() != null) {
            return referencesClassTypeParameter(objectType.getTypeArguments(), classTypeParameterNames);
        }
        return false;
    }

    /**
     * The parameterization to cast the wildcard receiver to: every wildcard argument is replaced with its type
     * variable's upper bound, non-wildcard arguments are kept. Falls back to the raw type as soon as one
     * replacement has no denotable bound.
     */
    private static ObjectType buildCaptureCastType(ObjectType receiverType, TypeTypes typeTypes, Map<String, Type> classTypeParameterBounds) {
        BaseTypeArgument receiverArguments = receiverType.getTypeArguments();

        if (isCaptureWildcard(receiverArguments)) {
            if (StreamSupport.stream(typeTypes.getTypeParameters().spliterator(), false).anyMatch(WildcardCaptures::hasSeveralBounds)) {
                return receiverType.createType((BaseTypeArgument)null);
            }
            Type bound = classTypeParameterBounds.values().size() == 1 ? classTypeParameterBounds.values().iterator().next() : null;
            Type replacement = wildcardReplacement((TypeArgument)receiverArguments, bound);
            return replacement == null ? receiverType.createType((BaseTypeArgument)null) : receiverType.createType(replacement);
        }

        if (receiverArguments instanceof TypeArguments receiverArgumentList
                && typeTypes.getTypeParameters().size() == receiverArgumentList.size()) {
            return replaceWildcards(receiverType, receiverArgumentList, typeTypes, classTypeParameterBounds);
        }

        return receiverType.createType((BaseTypeArgument)null);
    }

    /** The parameterization with each wildcard of the list replaced, or the raw type if one cannot be */
    private static ObjectType replaceWildcards(ObjectType receiverType, TypeArguments receiverArgumentList, TypeTypes typeTypes,
            Map<String, Type> classTypeParameterBounds) {
        TypeArguments newArguments = new TypeArguments(receiverArgumentList.size());
        var typeParameterIterator = typeTypes.getTypeParameters().iterator();

        for (TypeArgument receiverArgument : receiverArgumentList) {
            org.jd.core.v1.model.javasyntax.type.TypeParameter typeParameter = typeParameterIterator.next();

            if (isCaptureWildcard(receiverArgument)) {
                Type replacement = hasSeveralBounds(typeParameter) ? null : wildcardReplacement(receiverArgument, classTypeParameterBounds.get(typeParameter.getIdentifier()));
                if (replacement == null) {
                    return receiverType.createType((BaseTypeArgument)null);
                }
                newArguments.add(replacement);
            } else {
                // Non-wildcard and super-wildcard arguments stay as declared: both remain valid
                // in a cast target and keep their positions type-checking as before
                newArguments.add(receiverArgument);
            }
        }
        return receiverType.createType(newArguments);
    }

    /** 'T extends Number & Runnable': the bound of the wildcard alone does not satisfy the bounds of the variable */
    private static boolean hasSeveralBounds(org.jd.core.v1.model.javasyntax.type.TypeParameter typeParameter) {
        return typeParameter instanceof TypeParameterWithTypeBounds withBounds && withBounds.getTypeBounds().size() > 1;
    }

    /**
     * The type argument standing in for a wildcard in the capture cast: an extends-wildcard keeps its own
     * bound ({@code Box<? extends Number>} casts to {@code Box<Number>}, an unchecked but legal narrowing),
     * the other kinds use the type variable's upper bound. {@code null} means nothing denotable: go raw.
     * A parameterized bound is not denotable either: stripping it raw does not survive the bounds check
     * (a raw type argument never satisfies an F-bound such as {@code T extends FrameworkMember<T>}).
     */
    private static Type wildcardReplacement(TypeArgument wildcard, Type typeParameterBound) {
        if (wildcard instanceof WildcardExtendsTypeArgument extendsWildcard) {
            return extendsWildcard.type() instanceof ObjectType objectType && objectType.getTypeArguments() == null ? objectType : null;
        }
        return typeParameterBound;
    }

    /**
     * The type variable's upper bound when it is denotable as a type argument, or {@code null} otherwise:
     * multiple bounds ({@code T extends Number & Comparable<T>}), type-variable bounds ({@code T extends U})
     * and parameterized bounds ({@code T extends FrameworkMember<T>}) all have no valid parameterization —
     * a raw type argument never satisfies an F-bound, so those cases must cast the receiver to the raw type.
     */
    private static Type boundOf(org.jd.core.v1.model.javasyntax.type.TypeParameter typeParameter) {
        if (!(typeParameter instanceof TypeParameterWithTypeBounds typeParameterWithTypeBounds)) {
            return ObjectType.TYPE_OBJECT;
        }
        if (typeParameterWithTypeBounds.getTypeBounds().size() > 1
                || !(typeParameterWithTypeBounds.getTypeBounds().getFirst() instanceof ObjectType objectType)
                || objectType.getTypeArguments() != null) {
            return null;
        }
        return objectType;
    }

    /** 'endpointPair.nodeU()' with endpointPair an 'EndpointPair&lt;?&gt;': a call on a variable or field returning a type variable of the class the receiver gives a wildcard to. */
    boolean returnsCapturedTypeVariable(ClassFileMethodInvocationExpression call) {
        CapturingReceiver capture = isVariableOrField(call.getExpression()) ? capturingReceiver(call, TypeArgumentUtils::isWildcard) : null;

        return capture != null && capture.methodTypes().getReturnedType() instanceof GenericType returned
                && returned.getDimension() == 0 && capture.captured().contains(returned.getName());
    }

    private static boolean isVariableOrField(Expression expression) {
        return expression.isLocalVariableReferenceExpression() || expression.isFieldReferenceExpression();
    }

    /** The type variables of its class which a receiver gives a wildcard to, and the declared signature of the method called on it */
    record CapturingReceiver(Set<String> captured, TypeMaker.MethodTypes methodTypes) {}

    /** @return null if the receiver is no parameterized instance of the class which declares the method, or if a signature is unknown */
    CapturingReceiver capturingReceiver(ClassFileMethodInvocationExpression call, Predicate<TypeArgument> wildcardKind) {
        if (!(call.getExpression().getType() instanceof ObjectType receiverType) || receiverType.getTypeArguments() == null
                || !receiverType.getInternalName().equals(call.getInternalTypeName())) {
            return null;
        }
        TypeTypes receiverTypes = typeMaker.makeTypeTypes(receiverType.getInternalName());
        TypeMaker.MethodTypes methodTypes = typeMaker.makeMethodTypes(call.getInternalTypeName(), call.getName(), call.getDescriptor());

        if (receiverTypes == null || receiverTypes.getTypeParameters() == null || methodTypes == null) {
            return null;
        }
        return new CapturingReceiver(typeVariablesGivenAWildcard(receiverType, receiverTypes, wildcardKind), methodTypes);
    }

    boolean producesCapturesOfWildcardReceiver(ClassFileMethodInvocationExpression call) {
        CapturingReceiver capture = isVariableOrField(call.getExpression()) ? capturingReceiver(call, WildcardExtendsTypeArgument.class::isInstance) : null;

        if (capture == null || !(capture.methodTypes().getReturnedType() instanceof ObjectType returned) || returned.getTypeArguments() == null) {
            return false;
        }
        // a captured variable nested in the result's type argument (Set<Entry<E>>)
        return toList(returned.getTypeArguments()).stream()
                .anyMatch(argument -> argument instanceof ObjectType nested && nested.getTypeArguments() != null && nested.findTypeParametersInType().stream().anyMatch(capture.captured()::contains));
    }

    static boolean isProperMethodReference(Expression expression) {
        return expression instanceof MethodReferenceExpression
            && !(expression instanceof MethodInvocationExpression)
            && !"new".equals(expression.getName());
    }

    static List<String> identifiersOf(BaseTypeParameter typeParameters) {
        return StreamSupport.stream(typeParameters.spliterator(), false).map(org.jd.core.v1.model.javasyntax.type.TypeParameter::getIdentifier).toList();
    }

    /** The type variables of the class of the receiver which the receiver gives a wildcard of the kind. */
    private static Set<String> typeVariablesGivenAWildcard(ObjectType receiverType, TypeTypes receiverTypes, Predicate<TypeArgument> kind) {
        List<String> names = identifiersOf(receiverTypes.getTypeParameters());
        List<TypeArgument> given = toList(receiverType.getTypeArguments());

        return IntStream.range(0, Math.min(names.size(), given.size())).filter(i -> kind.test(given.get(i))).mapToObj(names::get).collect(Collectors.toSet());
    }
}
