#pragma once
#include <cstdint>

#include "packet.h"

uint16_t generateDataTypeId() {
    static uint16_t typeId = 0xFF;
    return typeId++;
}

inline void writePing(PacketWriter &writer, uint64_t time) {
    writer.write(0);
    writer.write_64be(time);
}

inline void writeCommand(PacketWriter &writer, const uint16_t id, const char* str) {
    writer.write(1);
    writer.write_16be(id);
    writer.write_str_c(str);
}

inline void writeDataHeader(PacketWriter &writer) {
    writer.write(2);
}

enum DataDeclarationType {
    DATA_CUSTOM = 0,
    DATA_NUMERIC = 1
};

inline void writeDataDeclaration(PacketWriter &writer, const uint16_t numericId, const char* id, const char* name, const char* unit, const uint32_t repeatMs, const DataDeclarationType type) {
    writer.write_16be(numericId);
    writer.write_str_c(id);
    writer.write_str_c(name);
    writer.write_str_c(unit);
    writer.write_32be(repeatMs);
    writer.write(type);
}

inline void writeDataEnd(PacketWriter &writer) {
    writer.write_16be(0xFFFF);
}