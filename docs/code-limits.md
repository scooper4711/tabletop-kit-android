# Proving the code limits

`tabletopkit.code-limits` holds Kotlin to the limits the Swift repos hold with SwiftLint `--strict`. A detekt rule can
skip itself without a word: the plain `detekt` task skips LongParameterList, which needs type resolution, and is
turned off for that reason. So **every detekt bump runs this probe again** before its PR goes to review, and the PR
says it did.

Put one file in `skins/src/main/kotlin/io/github/scooper4711/tabletopkit/skins/` and one in
`skins/src/test/kotlin/io/github/scooper4711/tabletopkit/skins/`, run `./gradlew --continue :kit-skins:codeLimits`, and
delete both.

Each limit is probed at its boundary, where SwiftLint 0.65.1 with Turnkeeper's numbers passes the first and fails the
second (Maud ran those): a detekt bump that changes how it counts shows there, not thirty lines past it.

| Limit | Passes | Fails |
| --- | --- | --- |
| Line length (MaxLineLength) | 120 characters | 121 characters |
| Parameters (LongParameterList) | 4, plus 2 with default values | 5 without default values |
| Complexity (CyclomaticComplexMethod) | 10 `if`s | 11 `if`s |
| Function body (LongMethod) | 30 lines between the braces | 31 lines between the braces |
| Class body (LargeClass) | 250 lines between the braces | 251 lines between the braces |
| File length (`checkFileLength`) | 300 lines | 301 lines |

detekt counts one more than SwiftLint for complexity (the function itself) and two more for the bodies (the brace
lines), so `detekt.yml` sets 11, 32 and 252. Put each "passes" case and each "fails" case in the main file (the file
cases in two files), and these too, which must pass:

- a class with six constructor parameters (SwiftLint doesn't count initializers);
- a function of 26 lines of code with a blank line and a comment after each (neither counts);
- a function whose signature takes five lines (signatures don't count);
- a function named in capitals, and a magic number (rules that are off).

The test file holds a 130-character line, a 40-line function with five parameters, and more than 300 lines: only the
long line fails, since tests are held to line length and complexity only.
