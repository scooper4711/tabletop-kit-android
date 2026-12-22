# Proving the code limits

`tabletopkit.code-limits` holds Kotlin to the limits the Swift repos hold with SwiftLint `--strict`. A detekt rule can
skip itself without a word: the plain `detekt` task skips LongParameterList, which needs type resolution, and is
turned off for that reason. So **every detekt bump runs this probe again** before its PR goes to review, and the PR
says it did.

Put one file in `skins/src/main/kotlin/io/github/scooper4711/tabletopkit/skins/` and one in
`skins/src/test/kotlin/io/github/scooper4711/tabletopkit/skins/`, run `./gradlew --continue :kit-skins:codeLimits`, and
delete both.

The main file holds one of each, and each must fail:

1. a line of 130 characters (MaxLineLength);
2. a function with five parameters without default values (LongParameterList);
3. a function of complexity 11 or more, such as twelve `if`s (CyclomaticComplexMethod);
4. a function of 31 lines of code from brace to brace (LongMethod);
5. a class body of 260 lines (LargeClass);
6. more than 300 lines in the file (`checkFileLength`).

And each of these must pass:

- a function with four parameters and two more with default values (SwiftLint doesn't count those);
- a class with six constructor parameters (SwiftLint doesn't count initializers);
- a function of 26 lines of code with a blank line and a comment after each (neither counts);
- a function whose signature takes five lines and whose body is 29 lines from brace to brace;
- a function named in capitals, and a magic number (rules that are off).

The test file holds a 130-character line, a 40-line function with five parameters, and more than 300 lines: only the
long line fails, since tests are held to line length and complexity only.
