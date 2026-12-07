<!--
NOTE FOR CONTRIBUTORS & AI AGENTS:
- Write short, direct sentences. No filler or hype.
- Never invent test results or metrics. Write "Not run" if you did not run a check.
- For any UI, layout, navigation, or bug-fix PR, a Before & After screen recording is MANDATORY.
-->

## Related Issue
<!-- Link the issue this PR addresses (e.g., Closes #12). Write "None" only for minor docs/typo PRs. -->
Closes #

---

## What Changed & Why
<!-- 1–3 short bullets describing what changes for the user or maintainer. -->
- 

---

## Platform(s) Affected
- [ ] macOS (`macos-swift/`)
- [ ] Windows (`windows-native/`)
- [ ] Android (`android/`)
- [ ] Corpus / Scripts (`scripts/`, `resources/`)
- [ ] CI / Packaging (`.github/`, `VERSION`)
- [ ] Documentation (`README.md`, `README.en.md`)

---

## Screen Recording (Mandatory for UI / Bug Fixes)
<!--
  REQUIRED for all UI, layout, search, navigation, or bug-fix PRs:
  - Bug fixes / layout changes: attach BOTH "Before" (current `main`) and "After" (this branch)
    MP4 recordings using the same window size, text/grantha, and steps.
  - Brand-new UI features: an "After" screen recording is sufficient.
  - Static text/color tweaks with no interaction: Before & After screenshots are acceptable.
  - Non-UI PRs (docs/CI/scripts): write "Not applicable: <reason>".
-->

**Before (`main`, required for fixes/changes):**
<!-- Drag & drop MP4 screen recording here -->

**After (this PR):**
<!-- Drag & drop MP4 screen recording here -->

---

## Tests & Verification
<!-- Report what you actually ran. Write "Not run" for anything skipped. -->
- [ ] macOS (`swift build --package-path macos-swift`):
- [ ] Windows (`dotnet test windows-native/AdvaitaGranthaaH.Tests/AdvaitaGranthaaH.Tests.csproj -c Release`):
- [ ] Android (`cd android && ./gradlew assembleDebug` / `gradle assembleDebug`):
- [ ] Devanagari & pure Sanskrit UI verified:

---

## Checklist
- [ ] Before & After screen recordings are attached (or marked `Not applicable` with reason for non-UI PRs)
- [ ] Changes preserve 100% offline operation and zero telemetry / zero Android permissions
- [ ] User-facing UI strings remain in pure Sanskrit
- [ ] No hardcoded secrets, credentials, or local machine paths
- [ ] Updated `README.md` / `README.en.md` if user-facing behavior changed
