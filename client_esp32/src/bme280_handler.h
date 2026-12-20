#pragma once

#include "bme280.h"
#include "i2c_bus.h"


static bme280_handle_t bme280 = nullptr;

void plat_bme280_init(i2c_bus_handle_t i2c_bus) {
    bme280 = bme280_create(i2c_bus, BME280_I2C_ADDRESS_DEFAULT);
    ESP_LOGI("BME280:", "bme280_default_init:%d", bme280_default_init(bme280));
}

void plat_bme280_writeData(PacketWriter &writer, char* strbuf) {
    float value = 0.0;

    if (ESP_OK == bme280_read_temperature(bme280, &value)) {
        writer.write_str_c("temperature");
        gcvtf(value, 2, strbuf);
        writer.write_str_c(strbuf);
    }

    if (ESP_OK == bme280_read_humidity(bme280, &value)) {
        writer.write_str_c("humidity");
        gcvtf(value, 2, strbuf);
        writer.write_str_c(strbuf);
    }

    if (ESP_OK == bme280_read_pressure(bme280, &value)) {
        writer.write_str_c("pressure");
        gcvtf(value, 2, strbuf);
        writer.write_str_c(strbuf);
    }
}