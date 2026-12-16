# Contributing to Halia

Thank you for wanting to help. You can write in English or Spanish / Puedes escribir en español o en inglés.

## Tell us about a problem or an idea

[Open an issue](https://github.com/ESSEDD/halia/issues/new/choose) and pick a form. You do not need to
know how to code. The most useful report is "Halia no longer hides this": the apps change often.

**Issues are public.** Before you attach a screenshot, check that it shows no names, photos, messages
or notifications, yours or anybody else's.

Security problems go [in private](SECURITY.md), not in an issue.

## Change the code

1. For anything bigger than a small fix, open an issue first, so that nobody works in vain.
2. Fork the repository and make a branch.
3. Read [`AGENTS.md`](AGENTS.md): the principles, the architecture and the known quirks.
4. Make the change, with a test if it changes what Halia does.
5. Check it, from `android/`:

   ```sh
   ./gradlew assembleDebug test lint detekt ktlintCheck
   ./gradlew verifyRoborazziDebug    # only if a screen changed
   ```

6. Open a pull request against `main`. GitHub checks it again, and ESSEDD reviews it and decides.

## What fits in Halia

Every change has to **protect the social part or hold back the algorithmic one**. These do not fit,
however well they are written:

- The Internet permission, accounts, ads or analytics.
- Anything that stores what people read or write.
- Texts that blame or lecture.

Captures of real screens used in tests must be sanitised: no names, texts or photos of anybody.

By contributing, you agree that your work is published under the [GNU GPL v3](LICENSE).
