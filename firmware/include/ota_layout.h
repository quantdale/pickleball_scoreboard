#ifndef PICKLESCORE_OTA_LAYOUT_H
#define PICKLESCORE_OTA_LAYOUT_H

#include "ota_core.h"

namespace ota {
// Spec 04 §6: the one supported 4 MiB table (firmware/partitions_ota.csv).
// Keep flags in the comparison; the installed SDK's public descriptors expose
// encryption, not unsupported raw flag bits.
struct Partition {
    char label[16];
    uint8_t type, subtype;
    uint32_t offset, size, flags;
};
constexpr Partition APPROVED_PARTITIONS[] = {
    {"nvs",      1, 0x02, 0x9000,   0x5000,   0},
    {"otadata",  1, 0x00, 0xe000,   0x2000,   0},
    {"ota_0",    0, 0x10, 0x10000,  SLOT_SIZE, 0},
    {"ota_1",    0, 0x11, 0x200000, SLOT_SIZE, 0},
    {"coredump", 1, 0x03, 0x3f0000, 0x10000,  0},
};
constexpr size_t APPROVED_COUNT = sizeof(APPROVED_PARTITIONS) / sizeof(Partition);

inline bool samePartition(const Partition& a, const Partition& b) {
    return a.type == b.type && a.subtype == b.subtype && a.offset == b.offset &&
        a.size == b.size && a.flags == b.flags && !std::memcmp(a.label, b.label, sizeof(a.label));
}

inline bool approvedTable(const Partition* entries, size_t count) {
    if (count != APPROVED_COUNT) return false;
    unsigned seen = 0;
    for (size_t i = 0; i < count; ++i) {
        bool matched = false;
        for (size_t j = 0; j < count; ++j) {
            if (!samePartition(entries[i], APPROVED_PARTITIONS[j])) continue;
            if (seen & (1u << j)) return false;
            seen |= 1u << j;
            matched = true;
            break;
        }
        if (!matched) return false;
    }
    return true;
}

inline bool approvedSelection(const Partition& running, const Partition& next, uint32_t flashSize) {
    const Partition& low = APPROVED_PARTITIONS[2];
    const Partition& high = APPROVED_PARTITIONS[3];
    return validSlots({running.offset, running.size, next.offset, next.size, flashSize}) &&
        ((samePartition(running, low) && samePartition(next, high)) ||
         (samePartition(running, high) && samePartition(next, low)));
}
} // namespace ota

#endif
