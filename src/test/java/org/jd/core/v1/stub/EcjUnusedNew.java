/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */

package org.jd.core.v1.stub;

import java.io.ByteArrayInputStream;
import java.io.InputStreamReader;
import java.io.UnsupportedEncodingException;
import java.util.ArrayList;
import java.util.List;

/**
 * Objects which nothing uses, such as the reader with which the options of the Eclipse compiler check an encoding: it does not
 * duplicate them on the stack
 */
public class EcjUnusedNew {
    String encoding;
    List<String> names = new ArrayList<>();

    @SuppressWarnings("unused")
    void check(String value) {
        try {
            new InputStreamReader(new ByteArrayInputStream(new byte[0]), value);
            encoding = value;
        } catch (UnsupportedEncodingException e) {
            // an unknown encoding is ignored
        }
    }

    @SuppressWarnings("unused")
    void builder(String value) {
        new StringBuilder(value);
        names.add(new String(value));
    }

    void anonymous() {
        new Object() {
            {
                names.add("anonymous");
            }
        };
    }

    void inRule(int kind) {
        names.add(String.valueOf(switch (kind) {
            case 1 -> {
                new StringBuilder("one");
                yield 1;
            }
            default -> 2;
        }));
    }
}
