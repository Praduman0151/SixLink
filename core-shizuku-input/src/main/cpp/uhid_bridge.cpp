#include "uhid_bridge.h"

#include <android/log.h>
#include <errno.h>
#include <fcntl.h>
#include <linux/input.h>
#include <linux/uinput.h>
#include <linux/uhid.h>
#include <poll.h>
#include <string.h>
#include <unistd.h>

namespace {

constexpr const char *kTag = "SixLinkUhid";
constexpr int kMaxReport = 4096;
constexpr int kMaxName = 128;

void logErrno(const char *what, int err) {
    __android_log_print(ANDROID_LOG_WARN, kTag, "%s failed: %s (%d)", what, strerror(err), err);
}

int fdOrErrno(const char *path) {
    int fd = open(path, O_RDWR | O_CLOEXEC | O_NONBLOCK);
    if (fd < 0) {
        int err = errno;
        logErrno(path, err);
        return -err;
    }
    return fd;
}

void copyString(JNIEnv *env, jstring value, char *out, size_t outSize) {
    out[0] = '\0';
    if (value == nullptr) return;
    const char *utf = env->GetStringUTFChars(value, nullptr);
    if (utf == nullptr) return;
    strncpy(out, utf, outSize - 1);
    out[outSize - 1] = '\0';
    env->ReleaseStringUTFChars(value, utf);
}

struct uinput_key_map {
    int bit;
    int key;
};

const uinput_key_map kUinputKeys[] = {
        {0, BTN_SOUTH},   // HID button 1  -> BUTTON_A
        {1, BTN_EAST},    // HID button 2  -> BUTTON_B
        {2, BTN_C},       // HID button 3
        {3, BTN_NORTH},   // HID button 4  -> BUTTON_X
        {4, BTN_WEST},    // HID button 5  -> BUTTON_Y
        {5, BTN_Z},       // HID button 6
        {6, BTN_TL},      // HID button 7  -> BUTTON_L1
        {7, BTN_TR},      // HID button 8  -> BUTTON_R1
        {8, BTN_TL2},     // HID button 9
        {9, BTN_TR2},     // HID button 10
        {10, BTN_SELECT}, // HID button 11 -> BUTTON_SELECT
        {11, BTN_START},  // HID button 12 -> BUTTON_START
        {12, BTN_MODE},   // HID button 13 -> BUTTON_MODE
        {13, BTN_THUMBL}, // HID button 14 -> BUTTON_THUMBL
        {14, BTN_THUMBR}, // HID button 15 -> BUTTON_THUMBR
};

int writeEvent(int fd, int type, int code, int value) {
    struct input_event event = {};
    event.type = static_cast<__u16>(type);
    event.code = static_cast<__u16>(code);
    event.value = value;
    ssize_t written = write(fd, &event, sizeof(event));
    return written == static_cast<ssize_t>(sizeof(event)) ? 0 : -errno;
}

}  // namespace

extern "C" {

JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_openUhid(JNIEnv *, jobject) {
    return fdOrErrno("/dev/uhid");
}

JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_openUinput(JNIEnv *, jobject) {
    return fdOrErrno("/dev/uinput");
}

JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_createUhid(
        JNIEnv *env, jobject, jint fd, jbyteArray descriptor, jstring name, jstring phys,
        jstring uniq, jint bus, jint vendor, jint product, jint version) {
    if (fd < 0 || descriptor == nullptr) return -EINVAL;
    jsize length = env->GetArrayLength(descriptor);
    if (length <= 0 || length > kMaxReport) return -EINVAL;

    struct uhid_event event = {};
    event.type = UHID_CREATE2;
    copyString(env, name, reinterpret_cast<char *>(event.u.create2.name), kMaxName);
    copyString(env, phys, reinterpret_cast<char *>(event.u.create2.phys), 64);
    copyString(env, uniq, reinterpret_cast<char *>(event.u.create2.uniq), 64);
    event.u.create2.rd_size = static_cast<__u16>(length);
    event.u.create2.bus = static_cast<__u16>(bus);
    event.u.create2.vendor = static_cast<__u32>(vendor);
    event.u.create2.product = static_cast<__u32>(product);
    event.u.create2.version = static_cast<__u32>(version);
    event.u.create2.country = 0;
    env->GetByteArrayRegion(descriptor, 0, length,
                            reinterpret_cast<jbyte *>(event.u.create2.rd_data));

    ssize_t written = write(fd, &event, sizeof(event));
    if (written != static_cast<ssize_t>(sizeof(event))) {
        int err = written < 0 ? errno : EIO;
        logErrno("UHID_CREATE2", err);
        return -err;
    }
    __android_log_print(ANDROID_LOG_INFO, kTag, "UHID_CREATE2 ok fd=%d desc=%d vid=%04x pid=%04x",
                        fd, length, vendor, product);
    return 0;
}

JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_createUinput(
        JNIEnv *, jobject, jint fd) {
    if (fd < 0) return -EINVAL;

    if (ioctl(fd, UI_SET_EVBIT, EV_KEY) < 0) return -errno;
    if (ioctl(fd, UI_SET_EVBIT, EV_ABS) < 0) return -errno;
    if (ioctl(fd, UI_SET_EVBIT, EV_SYN) < 0) return -errno;

    for (const auto &entry : kUinputKeys) {
        if (ioctl(fd, UI_SET_KEYBIT, entry.key) < 0) return -errno;
    }

    const int axes[] = {ABS_X, ABS_Y, ABS_Z, ABS_RX, ABS_RY, ABS_RZ, ABS_HAT0X, ABS_HAT0Y};
    for (int axis : axes) {
        if (ioctl(fd, UI_SET_ABSBIT, axis) < 0) return -errno;
    }

    struct uinput_abs_setup abs = {};
    for (int axis : axes) {
        memset(&abs, 0, sizeof(abs));
        abs.code = static_cast<__u16>(axis);
        if (axis == ABS_HAT0X || axis == ABS_HAT0Y) {
            abs.absinfo.minimum = -1;
            abs.absinfo.maximum = 1;
        } else {
            abs.absinfo.minimum = 0;
            abs.absinfo.maximum = 255;
        }
        if (ioctl(fd, UI_ABS_SETUP, &abs) < 0) return -errno;
    }

    struct uinput_setup setup = {};
    setup.id.bustype = BUS_USB;
    setup.id.vendor = 0x045E;
    setup.id.product = 0x028E;
    setup.id.version = 0x0110;
    strncpy(setup.name, "SixLink Virtual Gamepad", UINPUT_MAX_NAME_SIZE - 1);
    if (ioctl(fd, UI_DEV_SETUP, &setup) < 0) return -errno;
    if (ioctl(fd, UI_DEV_CREATE) < 0) return -errno;
    __android_log_print(ANDROID_LOG_INFO, kTag, "uinput gamepad created fd=%d", fd);
    return 0;
}

JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_writeUhidReport(
        JNIEnv *env, jobject, jint fd, jbyteArray report) {
    if (fd < 0 || report == nullptr) return -EINVAL;
    jsize length = env->GetArrayLength(report);
    if (length <= 0 || length > kMaxReport) return -EINVAL;

    struct uhid_event event = {};
    event.type = UHID_INPUT2;
    event.u.input2.size = static_cast<__u16>(length);
    env->GetByteArrayRegion(report, 0, length,
                            reinterpret_cast<jbyte *>(event.u.input2.data));

    ssize_t written = write(fd, &event, sizeof(event));
    if (written != static_cast<ssize_t>(sizeof(event))) return -(written < 0 ? errno : EIO);
    return 0;
}

JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_writeUinputState(
        JNIEnv *, jobject, jint fd, jint buttons, jint x, jint y, jint z,
        jint rx, jint ry, jint rz, jint hat) {
    if (fd < 0) return -EINVAL;

    for (const auto &entry : kUinputKeys) {
        int value = (buttons & (1 << entry.bit)) != 0 ? 1 : 0;
        int result = writeEvent(fd, EV_KEY, entry.key, value);
        if (result < 0) return result;
    }

    int hatX = 0;
    int hatY = 0;
    switch (hat) {
        case 0: hatY = -1; break;
        case 1: hatY = -1; hatX = 1; break;
        case 2: hatX = 1; break;
        case 3: hatY = 1; hatX = 1; break;
        case 4: hatY = 1; break;
        case 5: hatY = 1; hatX = -1; break;
        case 6: hatX = -1; break;
        case 7: hatY = -1; hatX = -1; break;
        default: break;
    }

    const int values[] = {x, y, z, rx, ry, rz, hatX, hatY};
    const int codes[] = {ABS_X, ABS_Y, ABS_Z, ABS_RX, ABS_RY, ABS_RZ, ABS_HAT0X, ABS_HAT0Y};
    for (int i = 0; i < 8; ++i) {
        int result = writeEvent(fd, EV_ABS, codes[i], values[i]);
        if (result < 0) return result;
    }
    return writeEvent(fd, EV_SYN, SYN_REPORT, 0);
}

JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_readEvent(
        JNIEnv *env, jobject, jint fd, jbyteArray buffer, jint timeoutMs) {
    if (fd < 0 || buffer == nullptr) return -EINVAL;
    struct pollfd pfd = {fd, POLLIN, 0};
    int ready = poll(&pfd, 1, timeoutMs);
    if (ready < 0) return -errno;
    if (ready == 0) return 0;

    struct uhid_event event = {};
    ssize_t got = read(fd, &event, sizeof(event));
    if (got <= 0) return got < 0 ? -errno : 0;

    jsize capacity = env->GetArrayLength(buffer);
    jsize copy = got < capacity ? static_cast<jsize>(got) : capacity;
    env->SetByteArrayRegion(buffer, 0, copy, reinterpret_cast<const jbyte *>(&event));
    return static_cast<jint>(event.type);
}

JNIEXPORT void JNICALL Java_com_sixlink_shizuku_NativeUhid_destroy(
        JNIEnv *, jobject, jint fd) {
    if (fd >= 0) close(fd);
}

}
