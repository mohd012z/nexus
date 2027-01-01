#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
javac --release 17 -d "$tmp" app/src/main/java/com/ifxhelper/nexus/RuntimePolicy.java tests/RuntimePolicyTest.java
java -cp "$tmp" com.ifxhelper.nexus.RuntimePolicyTest

c++ -std=c++17 -Wall -Wextra -Werror -fsanitize=undefined -I app/src/main/cpp tests/prefix_test.cpp -o "$tmp/prefix-test"
"$tmp/prefix-test"

c++ -std=c++17 -Wall -Wextra -Werror -fsanitize=undefined -I app/src/main/cpp tests/generation_budget.cpp -o "$tmp/generation-budget-test"
"$tmp/generation-budget-test"
