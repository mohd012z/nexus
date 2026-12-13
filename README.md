# MSA NEXUS AI V8

Android ARM64 offline AI — staging only.

The original 39-file V8 source archive is prepared but must still be uploaded to the repository root as `MSA_NEXUS_V8_Native_Android_source.zip`.

SHA-256: `4e433d5e646d1ca5ad59d323b615fa64c705cd81ec27a04afb52d728b012cad9`

The bootstrap workflow verifies that exact archive, extracts it into the runner workspace, runs host tests, builds the Android debug APK with pinned llama.cpp, checks package identity, signature, ARM64 library and absence of INTERNET permission, and uploads the staging APK artifact. No deployment, model weights, tokens, or personal data are required. Use standard GitHub-hosted runners only.

Existing local QA: 74 host checks passed; APK compilation, actual GGUF inference, and device UI remain unverified. See the original archive's `TEST_RESULTS.txt`.

Target: `com.ifxhelper.nexus`, independent of LOLA and MSA.
