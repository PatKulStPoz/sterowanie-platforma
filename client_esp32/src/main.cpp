#include <stdio.h>
#include "esp_event.h"
#include "esp_log.h"
#include "nvs_flash.h"
#include <freertos/FreeRTOS.h>
#include <string.h>
#include <unistd.h>
#include <sys/socket.h>
#include <errno.h>
#include <netdb.h>            // struct addrinfo
#include <arpa/inet.h>
#include "esp_netif.h"
#include <byteswap.h>
#include "esp_timer.h"
#include "i2c_bus.h"

#include "datastorage.h"
#include "packet.h"
#include "dynamic_config.h"
#include "pinout_config.h"
#include "utils.h"
#include "wifi.h"
#include "bme280_handler.h"

static void try_receive(const char *tag, const int sock, PacketReader &reader) {
    int len = 0;

    if (reader.readable) {
        //printf("RESET\n");
        reader.reset();
    }

    if (reader.length == 0) {
        len = recv(sock, reader.writeHead, sizeof(uint16_t) - (reader.writeHead - reader.data), 0);
        if (len >= 0) {
            reader.writeHead += len;
            //printf("DataHeader: read %d / total %d\n", len, reader.writeHead - reader.data);
            if (reader.writeHead - reader.data == sizeof(uint16_t)) {
                reader.length = reader.read_16be();
                //printf("Length: %d\n", reader.length);
            }
        }
    }

    if (len >= 0 && reader.length != 0) {
        len = recv(sock, reader.writeHead, reader.length - (reader.writeHead - reader.data - 2), 0);

        if (len >= 0) {
            reader.writeHead += len;
            //printf("Data: read %d / total %d\n", len, reader.writeHead - reader.data - 2);

            if (reader.writeHead - reader.data >= reader.length + 2) {
                reader.readable = true;
            }
        }
    }


    if (len < 0) {
        if (errno == EINPROGRESS || errno == EAGAIN || errno == EWOULDBLOCK) {
            reader.err = 0;
            return;   // Not an error
        }
        reader.err = errno;

        if (errno == ENOTCONN) {
            ESP_LOGW(tag, "[sock=%d]: Connection closed", sock);
            return;  // Socket has been disconnected
        }
        ESP_LOGE(tag, "[sock=%d]: Error occurred during receiving %d", sock, errno);
    }
}

static void sendAndClear(int sock, PacketWriter &writer) {
    writer.updateLength();
    send(sock, writer.data, writer.index(), 0);
    writer.reset();
}

static i2c_bus_handle_t i2c_bus = nullptr;

extern "C" void app_main(void) {
    //Initialize NVS
    esp_err_t ret = nvs_flash_init();
    if (ret == ESP_ERR_NVS_NO_FREE_PAGES || ret == ESP_ERR_NVS_NEW_VERSION_FOUND) {
        ESP_ERROR_CHECK(nvs_flash_erase());
        ret = nvs_flash_init();
    }
    ESP_ERROR_CHECK(ret);

    char strBuf[256];

    {
        i2c_config_t conf = {};

        conf.mode = I2C_MODE_MASTER;
        conf.sda_io_num = GPIO_NUM_21;
        conf.sda_pullup_en = GPIO_PULLUP_ENABLE;
        conf.scl_io_num = GPIO_NUM_22;
        conf.scl_pullup_en = GPIO_PULLUP_ENABLE;
        conf.master.clk_speed = 100000;

        i2c_bus = i2c_bus_create(I2C_NUM_0, &conf);
    }

    QueueHandle_t uart_queue;
    {
        // Setup UART buffered IO with event queue
        constexpr int uart_buffer_size = (1024 * 2);
        // Install UART driver using an event queue here
        ESP_ERROR_CHECK(uart_driver_install(PIN_PLATFORM_UART_ID, uart_buffer_size, uart_buffer_size, 10, &uart_queue, 0));

        uart_config_t uart_config = {};
        uart_config.baud_rate = 115200;
        uart_config.data_bits = UART_DATA_8_BITS;
        uart_config.parity = UART_PARITY_DISABLE;
        uart_config.stop_bits = UART_STOP_BITS_1;
        uart_config.flow_ctrl = UART_HW_FLOWCTRL_DISABLE;
        uart_config.rx_flow_ctrl_thresh = 122;

        // Configure UART parameters
        ESP_ERROR_CHECK(uart_param_config(PIN_PLATFORM_UART_ID, &uart_config));
        ESP_ERROR_CHECK(uart_set_pin(PIN_PLATFORM_UART_ID, PIN_PLATFORM_UART_TX, PIN_PLATFORM_UART_RX, UART_PIN_NO_CHANGE, UART_PIN_NO_CHANGE));
    }
    plat_bme280_init(i2c_bus);


	// Todo: Musi być konfigurowalne
    PConfig config {
        .wifi_ssid = "Platforma",
        .wifi_password = "Platforma2026",
        .server_address = "192.168.0.200",
        .server_port = 7071,
        .uuid = "4196161c-2aac-4c67-a730-6c04f645ea8c",
    };

    load_data("config", &config);

    wifi_init_sta(config.wifi_ssid, config.wifi_password);
    uuid id = parseUUID(config.uuid);

    PacketReader reader;
    PacketWriter writer;
    int addr_family = 0;
    int ip_protocol = 0;

    const char* TAG = "connect";

    while (1) {
        struct sockaddr_in dest_addr;
        inet_pton(AF_INET, config.server_address, &dest_addr.sin_addr);
        dest_addr.sin_family = AF_INET;
        dest_addr.sin_port = htons(config.server_port);
        addr_family = AF_INET;
        ip_protocol = IPPROTO_IP;

        int sock =  socket(addr_family, SOCK_STREAM, ip_protocol);
        if (sock < 0) {
            ESP_LOGE(TAG, "Unable to create socket: errno %d", errno);
            break;
        }
        ESP_LOGI(TAG, "Socket created, connecting to %s:%d", config.server_address, config.server_port);

        int err = connect(sock, (struct sockaddr *)&dest_addr, sizeof(dest_addr));
        if (err != 0) {
            ESP_LOGE(TAG, "Socket unable to connect: errno %d", errno);
            break;
        }
        ESP_LOGI(TAG, "Successfully connected");

        writer.reset();
        writer.write_64be(id.mostSigBits);
        writer.write_64be(id.leastSigBits);
        writer.updateLength();
        sendAndClear(sock, writer);

        /*
        writer.write_str_c("test_data");
        writer.write_str_c("Test Data");
        writer.write_str_c("Celcius");
        writer.write_32be(1000);
        writer.write(1);
        */

        writer.write_str_c("temperature");
        writer.write_str_c("Temperatura");
        writer.write_str_c("Celcius");
        writer.write_32be(5000);
        writer.write(1);

        writer.write_str_c("pressure");
        writer.write_str_c("Ciśnienie");
        writer.write_str_c("hPa");
        writer.write_32be(5000);
        writer.write(1);

        writer.write_str_c("humidity");
        writer.write_str_c("Wilgotność");
        writer.write_str_c("%");
        writer.write_32be(5000);
        writer.write(1);

        writer.write_16be(0);

        writer.updateLength();
        sendAndClear(sock, writer);


        uint64_t lastPingTime = 0;

        int64_t timeUntilTestData = esp_timer_get_time() + 500000; // Time since boot in microseconds

        uint16_t commandId = 0;

        while (1) {
            int64_t time = esp_timer_get_time();
            if (timeUntilTestData < time) {
                timeUntilTestData = time + 500000;
                writer.write(2);

                plat_bme280_writeData(writer, strBuf);

                writer.write_16be(0);

                sendAndClear(sock, writer);
            }

            size_t length = 0;
            ESP_ERROR_CHECK(uart_get_buffered_data_len(PIN_PLATFORM_UART_ID, &length));
            if (length > 0) {
                length = uart_read_bytes(PIN_PLATFORM_UART_ID, strBuf, 256, 20);
                strBuf[length] = 0;
                if (length > 0) {
                    printf("Received answer %d '%s'\n", commandId, strBuf);

                    writer.write(1);
                    writer.write_16be(commandId);
                    writer.write_str_c(strBuf);
                    sendAndClear(sock, writer);
                }
            }


            try_receive("rec", sock, reader);

            if (reader.err) {
                break;
            }

            if (reader.readable) {
                uint8_t packetId = reader.read();

                if (packetId == 0) {
                    uint64_t time = reader.read_64be();
                    writer.write(0);
                    writer.write_64be(time);
                    sendAndClear(sock, writer); // Pong

                    printf("Received ping after %llu ms!\n", time - lastPingTime);
                    lastPingTime = time;
                } else if (packetId == 1) {
                    commandId = reader.read_16be();
                    reader.read_str_c(strBuf);

                    printf("Received a command %d: '%s'!\n", commandId, strBuf);
                    uart_write_bytes(PIN_PLATFORM_UART_ID, strBuf, strlen(strBuf));
                } else {
                    printf("Unknown payload %d!\n", packetId);
                }
            } else {
                vTaskDelay(4);
            }
        }

        if (sock != -1) {
            ESP_LOGE(TAG, "Shutting down socket and restarting...");
            shutdown(sock, 0);
            close(sock);
        }
    }
}
