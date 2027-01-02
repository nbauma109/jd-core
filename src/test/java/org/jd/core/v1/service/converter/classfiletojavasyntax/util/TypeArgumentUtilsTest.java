/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.6.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.service.converter.classfiletojavasyntax.util;

import org.jd.core.v1.model.javasyntax.type.ObjectType;
import org.jd.core.v1.model.javasyntax.type.TypeArguments;
import org.jd.core.v1.model.javasyntax.type.WildcardExtendsTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardSuperTypeArgument;
import org.jd.core.v1.model.javasyntax.type.WildcardTypeArgument;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class TypeArgumentUtilsTest {
    @Test
    public void listsNoneOneOrSeveralTypeArguments() {
        TypeArguments several = new TypeArguments();
        several.add(ObjectType.TYPE_STRING);
        several.add(ObjectType.TYPE_OBJECT);

        assertTrue(TypeArgumentUtils.toList(null).isEmpty());
        assertEquals(List.of(ObjectType.TYPE_STRING), TypeArgumentUtils.toList(ObjectType.TYPE_STRING));
        assertEquals(several, TypeArgumentUtils.toList(several));
    }

    @Test
    public void tellsWildcardsAndTheirBounds() {
        WildcardExtendsTypeArgument extending = new WildcardExtendsTypeArgument(ObjectType.TYPE_STRING);
        WildcardSuperTypeArgument supering = new WildcardSuperTypeArgument(ObjectType.TYPE_STRING);

        assertTrue(TypeArgumentUtils.isWildcard(WildcardTypeArgument.WILDCARD_TYPE_ARGUMENT));
        assertTrue(TypeArgumentUtils.isWildcard(extending));
        assertTrue(TypeArgumentUtils.isWildcard(supering));
        assertFalse(TypeArgumentUtils.isWildcard(ObjectType.TYPE_STRING));

        assertEquals(ObjectType.TYPE_STRING, TypeArgumentUtils.boundOrSelf(extending));
        assertEquals(ObjectType.TYPE_STRING, TypeArgumentUtils.boundOrSelf(supering));
        assertEquals(ObjectType.TYPE_OBJECT, TypeArgumentUtils.boundOrSelf(ObjectType.TYPE_OBJECT));
    }
}
