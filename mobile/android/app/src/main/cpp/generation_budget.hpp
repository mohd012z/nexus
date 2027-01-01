#pragma once
#include <algorithm>
#include <cstddef>
#include <cstdint>

namespace msa {
// Zero means adapt to actual remaining context. Positive requests retain their explicit bound.
inline int generation_budget(std::size_t input, std::uint32_t context, int requested) {
    if (input == 0 || context <= 1 || input >= context - 1 || requested < 0) return 0;
    const auto remaining = static_cast<int>(context - 1 - input);
    return requested == 0 ? remaining : std::min(requested, remaining);
}
}
