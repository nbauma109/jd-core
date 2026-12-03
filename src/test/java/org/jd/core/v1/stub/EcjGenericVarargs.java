/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.stub;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.function.Predicate;

/** The Eclipse compiler writes no entry of the local variable type table for a parameter which is an array of a parameterized type */
public class EcjGenericVarargs {
    static final class AllOf<T> {
        final List<? extends Predicate<? super T>> predicates;

        AllOf(List<? extends Predicate<? super T>> components) {
            predicates = components;
        }
    }

    static <T> List<T> copyOf(T[] array) {
        return new ArrayList<>(Arrays.asList(array));
    }

    @SafeVarargs
    public static <T> AllOf<T> allOf(Predicate<? super T>... components) {
        return new AllOf<T>(copyOf(components));
    }
}
