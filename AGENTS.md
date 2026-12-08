# Agent instructions

## Decompiler regression tests and the JAR pipeline

The purpose of the pipeline is to detect and fix decompiler defects, not merely to produce a green CI status.

- Never hide a decompiler defect by excluding, disabling, skipping, quarantining, or weakening a test, suppressing an error, or making a failing check non-blocking.
- Never retain or substitute original production source or released bytecode for a class that should be decompiled and rebuilt. Do not patch generated Java source to compensate for a decompiler defect.
- Decompile all released production classes, including version-specific classes in multi-release JARs, and test the rebuilt classes rather than the original artifact. Verify that the intended tests actually ran and that failures are fatal.
- Fix the underlying decompiler implementation and add focused regression tests. Preserve existing assertions and coverage. A CI failure is evidence to investigate, not an instruction to remove the check.
- Legitimate environment and build adaptations (matching JDKs, virtual displays, test dependencies, local network fixtures) must preserve functional test coverage. For an objectively defective upstream test, reproduce the defect against the original release, fix it upstream, and document any necessary backport without weakening its assertions.
- Treat existing exceptions, retained-class lists, and test exclusions as outstanding technical debt, not precedents for new bypasses. Report unresolved failures and limitations honestly; do not claim a fully passing pipeline until verified.

## Handover

Before starting or resuming changes, inspect the current working tree, branches, recent commits, open and merged pull requests, reviews and comments. Preserve other contributors' work, including work from other coding agents.
