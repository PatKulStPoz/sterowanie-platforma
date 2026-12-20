#pragma once

typedef struct {
    char wifi_ssid[128] = "";
    char wifi_password[128] = "";
    char server_address[128] = "";
    uint16_t server_port = 0;
    char uuid[40] = "";
} PConfig;
