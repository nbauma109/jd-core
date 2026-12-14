# Control-Flow Graph Reducers

JD-Core reduces each method's bytecode CFG into structured control-flow blocks (`TYPE_IF`, `TYPE_IF_ELSE`, `TYPE_TERNARY_OPERATOR`, `TYPE_LOOP`, `TYPE_TRY`, `TYPE_SWITCH`, etc.) before `StatementMaker` converts those blocks into Java AST statements.

`ControlFlowGraphReducer.getPreferredReducers()` tries reducers in strict order, falling back to the next reducer when reduction returns `false` or when `StatementMaker` throws or leaves unresolved jumps (`throw null;`):

1. `MinDepthCFGReducer(false)`
2. `MinDepthCFGReducer(true)`
3. `CmpDepthCFGReducer`
4. `SkippedMergeCFGReducer(false)`
5. `SkippedMergeCFGReducer(true)`
6. `DuplicateMergeCFGReducer`

## Original JD-Core Reducers

### `MinDepthCFGReducer`

`MinDepthCFGReducer` is the primary reducer from original JD-Core. It is conservative and relies on minimum stack-depth analysis (`ByteCodeUtil.getMinDepth`) and strict bytecode-offset ordering:

| Hook | Behavior |
|---|---|
| `needToUpdateConditionTernaryOperator` | Accepts ternary reduction when `getMinDepth(nextNext) == -1`, or when `evalStackDepth(basicBlock) > 0` and `evalStackDepth(basicBlock) + 1 == -evalStackDepth(nextNext)`. |
| `needToUpdateCondition` | Enables nested ternary-in-condition merging when `nextNext` branches converge on a condition with `getMinDepth == -2`. |
| `needToCreateIf` | Requires `nextNext.getFromOffset() < branch.getFromOffset()` and `nextNext.getPredecessors().size() == 1`. |
| `needToCreateIfElse` | Requires `nextNext.getFromOffset() > branch.getFromOffset()` and `branchNext` in `GROUP_END`. |
| `reduceTryDeclaration` | Avoids reducing a `TYPE_TRY_DECLARATION` that immediately precedes a `TYPE_LOOP` whose body starts with another try block. |
| `doPreReduce` | Configurable (`false` on first attempt, `true` on second attempt). |

### `CmpDepthCFGReducer`

`CmpDepthCFGReducer` is the secondary reducer from original JD-Core. It relaxes `MinDepthCFGReducer`'s ordering and depth guards when the primary reducer fails:

| Hook | Behavior |
|---|---|
| `needToUpdateConditionTernaryOperator` | Checks net stack balance only: `evalStackDepth(basicBlock) + 1 == -evalStackDepth(nextNext)`. |
| `needToUpdateCondition` | Always returns `false`. |
| `needToCreateIf` | Relaxes the offset bound to `nextNext.getFromOffset() < maxOffset` (still requiring a single predecessor). |
| `needToCreateIfElse` | Always returns `true`. |
| `doPreReduce` | Always returns `false`. |

## Extended Fallback Reducers

- **`SkippedMergeCFGReducer`** (extends `MinDepthCFGReducer`): Prunes shared post-loop code (`pruneSharedLoopCode`) and converts forward jumps that skip over a shared continuation into explicit `TYPE_JUMP` stubs (`turnJumpsOverMergesIntoStubs`, `turnConditionalSkipsIntoStubs`) so `StatementMaker` can render them as `break label;`.
- **`DuplicateMergeCFGReducer`** (extends `CmpDepthCFGReducer`): Last-resort reducer that splits multi-predecessor merge points via `TYPE_JUMP` stubs (for balanced statement blocks) or block duplication (`duplicateForSinglePredecessor`), iterating until no residual shared nodes remain.

## Design Choice: `CodeStream.generateSyntheticBodyForMethodAccess` and ECJ Labeled Blocks

### `CodeStream.generateSyntheticBodyForMethodAccess`

This method does **not** require a new `ControlFlowGraphReducer` subclass; it exposes two issues in existing components:

1. **Line-gap heuristic in `ControlFlowGraphReducer.aggregateConditionalBranches`**:
   ```java
   if (targetMethod.isConstructor()
           || targetMethod.isPrivate()
           // qualified super "X.super.foo()" targets methods from superclass
           || accessMethod.purpose == SyntheticMethodBinding.SuperMethodAccess) {
   ```
   Because a comment line sits between `|| targetMethod.isPrivate()` (line 2943) and `|| accessMethod.purpose == ...` (line 2945), `lineNumber2 - lineNumber1 == 2`, which fails `if (lineNumber2 - lineNumber1 <= 1)`. As a result, `aggregateConditionalBranches` leaves `targetMethod.isConstructor() || targetMethod.isPrivate()` (`CONDITION_AND`) separate from `accessMethod.purpose == SuperMethodAccess` (`CONDITION`), leaving the following `TERNARY_OP` with two predecessors.

   **Choice**: Adjust `ControlFlowGraphReducer.aggregateConditionalBranches` (an existing general pass) rather than adding a new reducer, because multi-line boolean expressions separated by comments or blank lines are normal Java formatting.

2. **`TYPE_TERNARY_OPERATOR` splitting in `DuplicateMergeCFGReducer`**:
   When an unaggregated `&&`/`||` chain converges on a `TYPE_TERNARY_OPERATOR` (`31: TERNARY_OP`), `DuplicateMergeCFGReducer.detachOneEdge` should not replace one of those incoming condition edges with a `TYPE_JUMP` (`newJumpBasicBlock`), because `TYPE_TERNARY_OPERATOR` is an expression-producing block rather than a statement block.

### Remaining Labeled-Block Methods in ECJ

The other five unreduced ECJ methods (`AND_AND_Expression.generateCode`, `OR_OR_Expression.generateCode`, `ConstructorDeclaration.analyseCode`, `ForeachStatement.resolve`, `ExternalAnnotationProvider.initialize`) all use explicit labeled blocks (`label: { ... break label; }`, and `readSignatures: try { ... break readSignatures; ... continue; }` inside `do-while`). Extending `SkippedMergeCFGReducer` / `StatementMaker`'s labeled-block handling (and `WatchDog` scoping for shared tails) is preferable to adding per-pattern reducers.
