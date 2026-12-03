/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.stub;

import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;

/** The local variables of a lambda have the type variables of the enclosing method, with their bounds */
public class LambdaTypeVariables {
    static final class KeyedAccumulator<K extends Enum<K>, V> {
        void put(K key, V value) {
            Objects.requireNonNull(key);
            Objects.requireNonNull(value);
        }
    }

    public static <T, K extends Enum<K>, V> BiConsumer<KeyedAccumulator<K, V>, T> keyedAccumulation(
            Function<? super T, ? extends K> keyFunction, Function<? super T, ? extends V> valueFunction) {
        return (accumulator, input) -> {
            K key = keyFunction.apply(input);
            V value = valueFunction.apply(input);
            accumulator.put(Objects.requireNonNull(key, "key"), Objects.requireNonNull(value, "value"));
        };
    }

    static <K extends Enum<K>> void put(K key) {
        Objects.requireNonNull(key);
    }

    public static <K extends Enum<K>> Runnable supplied(Supplier<K> supplier) {
        return () -> {
            K first = supplier.get();
            put(first);
        };
    }

    /** The 'T' of 'requireNonNull' is not this one: the cast checks the value */
    public static <T extends Number> Object checked(Object value) {
        return (Number) Objects.requireNonNull(value);
    }

    static <T> T choose(T ignored, Supplier<T> supplier) {
        Objects.requireNonNull(ignored);
        return supplier.get();
    }

    /** The supplier makes the 'T' of 'choose' an 'Object' */
    public static <K extends Number> Object chosen(K key, Supplier<Object> supplier) {
        return (Number) choose(key, supplier);
    }

    /** The 'T' of 'get' is not this one either: the cast checks the value */
    public static <T extends Number> Object checkedResult(Supplier<Object> supplier) {
        return (Number) Objects.requireNonNull(supplier.get());
    }
}
