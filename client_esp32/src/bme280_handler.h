#pragma once

#include "bme280.h"
#include "i2c_bus.h"
#include "protocol.h"

static bme280_handle_t bme280 = nullptr;

static uint16_t PLAT_TEMP_ID = generateDataTypeId();
static uint16_t PLAT_PRESSURE_ID = generateDataTypeId();
static uint16_t PLAT_HUMIDITY_ID = generateDataTypeId();

void plat_bme280_init(i2c_bus_handle_t i2c_bus) {
    bme280 = bme280_create(i2c_bus, BME280_I2C_ADDRESS_DEFAULT);
    ESP_LOGI("BME280:", "bme280_default_init:%d", bme280_default_init(bme280));
}

void plat_bme280_writeDataDeclarations(PacketWriter &writer) {
    writeDataDeclaration(writer, PLAT_TEMP_ID, "temperature", "Temperatura", "Celcius", 5000, DATA_NUMERIC);
    writeDataDeclaration(writer, PLAT_PRESSURE_ID, "pressure", "Ciśnienie", "hPa", 5000, DATA_NUMERIC);
    writeDataDeclaration(writer, PLAT_HUMIDITY_ID, "humidity", "Wilgotność", "%", 5000, DATA_NUMERIC);
}

void plat_bme280_writeData(PacketWriter &writer, char* strbuf) {
    float value = 0.0;

    if (ESP_OK == bme280_read_temperature(bme280, &value)) {
        writer.write_16be(PLAT_TEMP_ID);
        writer.write_double(value);
    }

    if (ESP_OK == bme280_read_humidity(bme280, &value)) {
        writer.write_16be(PLAT_HUMIDITY_ID);
        writer.write_double(value);
    }

    if (ESP_OK == bme280_read_pressure(bme280, &value)) {
        writer.write_16be(PLAT_PRESSURE_ID);
        writer.write_double(value);
    }
}