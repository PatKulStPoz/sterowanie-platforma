#pragma once

#include "driver/gpio.h"
#include "driver/dac_oneshot.h"
#include "driver/ledc.h"
#include "driver/uart.h"

// https://randomnerdtutorials.com/esp32-pinout-reference-gpios/

#define PIN_PLATFORM_UART_RX GPIO_NUM_17
#define PIN_PLATFORM_UART_TX GPIO_NUM_16
#define PIN_PLATFORM_UART_ID UART_NUM_2