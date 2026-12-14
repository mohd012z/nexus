# MSA NEXUS AI V8 — Android Native (staging source)

This package extends the actual NEXUS V7.1 sources, preserving the browser mode, graph, checkpoints and deterministic agents. Android package `com.ifxhelper.nexus` is independent of MSA and LOLA. The APK is not included: native Android SDK/NDK/Gradle and llama.cpp source are unavailable in the local execution environment. No remote repository was modified; no CI run or actual GGUF inference has been verified.

## Build in GitHub Actions (no terminal on phone)
1. Use a separate repository for NEXUS; extract the ZIP and add its contents at repository root, including `.github/workflows`. Do not overwrite another application repository. GitHub Actions must be enabled. Check free runner quota before starting; no paid service required by the app.
2. Actions > NEXUS native Android staging APK > Run workflow (leave experimental KleidiAI disabled). Workflow file must exist on the default branch for manual dispatch. The Android job fetches the pinned llama.cpp commit, provisions SDK/NDK/CMake, runs host checks and compiles the debug APK. Standard workflow remains source-test-only.
3. Only after the workflow succeeds, download the `nexus-android-arm64-staging` artifact, extract it and install `NEXUS-arm64-staging.apk`. Verify signature/hash and package. Debug APK is for staging, not a signed production release.

## Phone test (Android 13+, ARM64)
- Keep your existing Llama-3.2-3B-Instruct-Q4_K_M.gguf. Free additional storage of at least model size plus overhead (recommend 3 GB for the screenshot's 2.02 GB model); model is copied to app-private storage. No terminal needed.
- Open NEXUS AI > Models > Import GGUF; choose the existing file via the system picker. Import/load progress is reported. Only a loaded model can select Native AI. On reopen use Load model (file retained). Test AI must produce exact OK from the model, not a fallback rule. A failed probe is surfaced. Model compatibility remains unverified until the real run.
- In Chat select Native AI (GGUF), send `Terangkan bagaimana hujan terbentuk dalam tiga ayat.` Test follow-up and Malay text, streaming, STOP, unload/reload, then enable airplane mode and repeat. Expect actual generated text, not canned answers.
- Offline skills still work; slash commands run deterministic rules. Saved history includes up to four previous completed pairs in prompt; older history remains stored subject to V7's limits. No model weights or external keys bundled.

## Scope and limits
CPU inference only; 4 threads max, 4096 context, 384 generated token cap, 5 GiB model cap, 768 MiB RAM headroom heuristic (not OOM guarantee). Jinja model template, bounded token admission, cooperative cancel/deadline, streaming snapshots. A single worker owns model/context. Native generation is not connected to Flows/Agents or SQLite in this version; those stay deterministic/browser-local. Previous content:// browser history has a different storage origin and is not automatically migrated. WebView document chooser/export and lifecycle behavior remain untested. Browser storage not app-level encrypted. No INTERNET permission; asset-only WebView with CSP; file picking via SAF. Do not use arbitrary untrusted GGUFs. Native source not compiled here; the pinned dependency is fetched by CI. No guaranteed token speed or output quality.

## Evidence and sources
- Upstream Android documentation: https://github.com/ggml-org/llama.cpp/blob/master/docs/android.md
- Upstream simple chat example: https://github.com/ggml-org/llama.cpp/blob/master/examples/simple-chat/simple-chat.cpp
- Pinned revision: https://github.com/ggml-org/llama.cpp/commit/a48159cd9903ccaaa585f393ec086a0a921d89b5
- Native adapter reused and modified from the user's MSA_Android_Build_Repair.patch; separate app ID, NEXUS UI, bridge, import progress, transactional model replacement and partial response snapshots.
- See TEST_RESULTS.txt for actual checks and blockers.

## NEXUS Brain Mobile (staging increment)
Models now offers Auto / Fast / Normal / Deep effort and opt-in local document context. The planner sets a native generation ceiling (128/256/384 tokens); this is an output budget and prompt strategy, not model-native adaptive thinking. It retains bounded recent chat pairs, supplies at most two relevant document excerpts, and labels excerpts supplied (not verified citations). The same existing resident model and single worker are used. The native bridge rejects arbitrary budgets. Existing slash commands and browser mode are unchanged. No additional model, dependency, permission, server or paid API. Local storage remains the existing bounded WebView store, not SQLite or a neural workspace. Native agents/Flows, semantic/vector memory, independent verification, model-native reasoning controls, GPU/NPU and thermal profiling remain future work. Test on POCO F6 Pro with a supported instruction GGUF, airplane mode, same prompts across modes, STOP/retry and local document opt-in. No speed or intelligence equivalence claimed. The 4096-token engine may reject longer prompts; choose shorter history/input if CONTEXT_LIMIT occurs.
