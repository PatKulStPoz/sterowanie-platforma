#pragma once
#include <cstdint>


typedef struct {
    uint64_t mostSigBits = 0;
    uint64_t leastSigBits = 0;
} uuid;

uuid parseUUID(const char* str) {
    uuid result = {};

    uint8_t bitsPassed = 0;
    for (; *str != '\0'; str++) {
        if (*str == '-') {
            continue;
        }

        uint8_t nibble = 0;
        if (*str >= '0' && *str <= '9') {
            nibble = *str - '0';
        } else if (*str >= 'A' && *str <= 'F') {
            nibble = *str - 'A' + 10;
        } else if (*str >= 'a' && *str <= 'f') {
            nibble = *str - 'a' + 10;
        } else {
            return {};
        }

        if (bitsPassed >= 64) {
            result.leastSigBits = result.leastSigBits << 4 | nibble;
        } else {
            result.mostSigBits = result.mostSigBits << 4 | nibble;
        }
        bitsPassed += 4;
    }

    return result;
}
