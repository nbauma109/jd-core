/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.6.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.jd.core.v1.model.javasyntax.type.BaseTypeArgument;
import org.jd.core.v1.model.javasyntax.type.TypeArgument;
import org.jd.core.v1.model.javasyntax.type.TypeArguments;
import org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardSuperTypeArgument;

import java.util.Collections;
import java.util.List;

/** What the binding of the type arguments and the addition of the casts both ask of type arguments */
public final class TypeArgumentUtils {

    private TypeArgumentUtils() {}

    /** @return the type arguments as a list: empty if there is none */
    public static List<TypeArgument> toList(BaseTypeArgument typeArguments) {
        if (typeArguments instanceof TypeArguments list) {
            return list;
        }
        return typeArguments instanceof TypeArgument single ? Collections.singletonList(single) : Collections.emptyList();
    }

    public static boolean isWildcard(TypeArgument typeArgument) {
        return typeArgument.isWildcardTypeArgument() || typeArgument.isWildcardExtendsTypeArgument() || typeArgument.isWildcardSuperTypeArgument();
    }

    /** @return the bound of an 'extends' or 'super' wildcard, the type argument itself otherwise */
    public static TypeArgument boundOrSelf(TypeArgument typeArgument) {
        if (typeArgument instanceof WildcardExtendsTypeArgument extending) {
            return extending.type();
        }
        return typeArgument instanceof WildcardSuperTypeArgument supering ? supering.type() : typeArgument;
    }
}
