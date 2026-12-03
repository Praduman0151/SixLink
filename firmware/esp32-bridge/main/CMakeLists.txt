set(srcs "main.c" "sixlink_platform.c")
set(requires "bluepad32" "btstack")

idf_component_register(SRCS "${srcs}"
                       INCLUDE_DIRS "."
                       REQUIRES "${requires}")

target_gatt(${COMPONENT_LIB} "sixlink_hogp.gatt")
