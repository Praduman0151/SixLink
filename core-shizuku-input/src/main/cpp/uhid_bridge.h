#ifndef SIXLINK_UHID_BRIDGE_H
#define SIXLINK_UHID_BRIDGE_H

#include <jni.h>

extern "C" {

JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_openUhid(JNIEnv *, jobject);
JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_openUinput(JNIEnv *, jobject);
JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_createUhid(
        JNIEnv *, jobject, jint fd, jbyteArray descriptor, jstring name, jstring phys,
        jstring uniq, jint bus, jint vendor, jint product, jint version);
JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_createUinput(
        JNIEnv *, jobject, jint fd);
JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_writeUhidReport(
        JNIEnv *, jobject, jint fd, jbyteArray report);
JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_writeUinputState(
        JNIEnv *, jobject, jint fd, jint buttons, jint x, jint y, jint z,
        jint rx, jint ry, jint rz, jint hat);
JNIEXPORT jint JNICALL Java_com_sixlink_shizuku_NativeUhid_readEvent(
        JNIEnv *, jobject, jint fd, jbyteArray buffer, jint timeoutMs);
JNIEXPORT void JNICALL Java_com_sixlink_shizuku_NativeUhid_destroy(
        JNIEnv *, jobject, jint fd);

}

#endif
