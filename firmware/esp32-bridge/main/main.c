#include <stdlib.h>

#include <btstack_port_esp32.h>
#include <btstack_run_loop.h>
#include <btstack_stdio_esp32.h>
#include <uni.h>

#include "sdkconfig.h"
#include "sixlink_bridge.h"

#ifndef CONFIG_BLUEPAD32_PLATFORM_CUSTOM
#error "SixLink bridge requires CONFIG_BLUEPAD32_PLATFORM_CUSTOM=y"
#endif

int app_main(void) {
#ifdef CONFIG_ESP_CONSOLE_UART
#ifndef CONFIG_BLUEPAD32_USB_CONSOLE_ENABLE
    btstack_stdio_init();
#endif
#endif

    btstack_init();
    uni_platform_set_custom(get_sixlink_platform());
    uni_init(0 /* argc */, NULL /* argv */);
    btstack_run_loop_execute();
    return 0;
}
