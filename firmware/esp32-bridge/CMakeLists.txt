cmake_minimum_required(VERSION 3.13)
set(CMAKE_C_STANDARD 11)
set(CMAKE_CXX_STANDARD 17)

if(DEFINED ENV{BLUEPAD32_ROOT})
    set(BLUEPAD32_ROOT $ENV{BLUEPAD32_ROOT})
elseif(NOT DEFINED BLUEPAD32_ROOT)
    # Default when sixlink-bridge is placed next to a Bluepad32 checkout.
    set(BLUEPAD32_ROOT ${CMAKE_CURRENT_SOURCE_DIR}/../../bluepad32)
endif()

set(ENV{BTSTACK_ROOT} ${BLUEPAD32_ROOT}/external/btstack)
set(EXTRA_COMPONENT_DIRS ${BLUEPAD32_ROOT}/src/components)

include($ENV{IDF_PATH}/tools/cmake/project.cmake)
include($ENV{BTSTACK_ROOT}/port/esp32/components/btstack/cmake/BTstack_project.cmake)

project(sixlink-bridge)
