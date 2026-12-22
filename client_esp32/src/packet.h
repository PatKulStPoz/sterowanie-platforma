#pragma once
#include <cstdint>
#include <byteswap.h>
#include <cstring>
#include <string>

class PacketWriter {
public:
    uint8_t data[1024];
    uint8_t *head = this->data;

    void reset() {
        this->head = this->data + 2;
    }

    void write_64be(uint64_t val) {
        val = be64toh(val);
        memcpy(this->head, &val, sizeof(uint64_t));
        this->head += sizeof(uint64_t);
    }

    void write_32be(uint32_t val) {
        val = be32toh(val);
        memcpy(this->head, &val, sizeof(uint32_t));
        this->head += sizeof(uint32_t);
    }

    void write_16be(uint16_t val) {
        val = be16toh(val);
        memcpy(this->head, &val, sizeof(uint16_t));
        this->head += sizeof(uint16_t);
    }

    void write_double(double value) {
        uint64_t val;
        memcpy(&val, &value, sizeof(uint64_t));
        write_64be(val);
    }

    void write_str_c(const char* str) {
        size_t len = strlen(str);
        this->write_16be(len);
        this->write(str, len);
    }

    void write_str(const std::string &val) {
        this->write_str_c(val.c_str());
    }

    void write(const uint8_t val) {
        *this->head = val;
        this->head++;
    }

    void write(const void* mem, const size_t size) {
        memcpy(this->head, mem, size);
        this->head += size;
    }

    size_t index() const {
        return this->head - this->data;
    }

    void updateLength() {
        uint16_t val = be16toh(this->index() - 2);
        memcpy(this->data, &val, sizeof(uint16_t));
    }
};

class PacketReader {
public:
    uint8_t data[1024];
    uint8_t *writeHead = this->data;
    uint8_t *head = this->data;
    int32_t err = 0;
    uint16_t length = 0;
    bool readable = false;

    void reset() {
        this->head = this->data;
        this->writeHead = this->data;
        this->err = 0;
        this->length = 0;
        this->readable = false;
    }

    uint64_t read_64be() {
        uint64_t val;
        memcpy(&val, this->head, sizeof(uint64_t));
        this->head += sizeof(uint64_t);
        return be64toh(val);
    }

    uint32_t read_32be() {
        uint32_t val;
        memcpy(&val, this->head, sizeof(uint32_t));
        this->head += sizeof(uint32_t);
        return be32toh(val);
    }

    uint16_t read_16be() {
        uint16_t val;
        memcpy(&val, this->head, sizeof(uint16_t));
        this->head += sizeof(uint16_t);
        return be16toh(val);
    }

    void read_str_c(char* str) {
        const size_t len = read_16be();
        memcpy(str, this->head, len);
        str[len] = 0;
        this->head += len;
    }

    std::string read_str() {
        const size_t len = read_16be();
        std::string res(reinterpret_cast<char *>(this->head), len);
        this->head += len;
        return res;
    }

    uint8_t read() {
        this->head++;
        return this->head[-1];
    }

    void read(void* mem, size_t size) {
        memcpy(mem, this->head, size);
        this->head += size;
    }

    size_t index() const {
        return this->head - this->data;
    }
};
