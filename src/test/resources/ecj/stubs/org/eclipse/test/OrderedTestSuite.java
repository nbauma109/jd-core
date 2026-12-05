/*
 * Copyright (c) 2026 Nicolas Baumann (@nbauma109), with Claude Sonnet 5.5.
 * This project is distributed under the GPLv3 license.
 * This is a Copyleft license that gives the user the right to use,
 * copy and modify the code freely for non-commercial purposes.
 */
package org.eclipse.test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

public class OrderedTestSuite {
	/** the names of the test methods, of the class first, then of its superclasses */
	// the tests of ECJ catch the exception which the framework of Eclipse declares
	@SuppressWarnings("java:S1130")
	public static List<String> getBytecodeOrderedTestNames(Class<?> testClass) throws IOException {
		Set<String> names = new LinkedHashSet<>();
		for (Class<?> c = testClass; c != null; c = c.getSuperclass()) {
			for (Method method : c.getDeclaredMethods()) {
				if (method.getName().startsWith("test") && method.getParameterCount() == 0) {
					names.add(method.getName());
				}
			}
		}
		return new ArrayList<>(names);
	}
}
