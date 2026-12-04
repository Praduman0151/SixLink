# ESP32 Build Reproducibility (SixLink Bridge)

## Pinned upstream revisions (recorded 2026-12-04)

| Component | Repo | Pin | Notes |
|---|---|---:|---|
| Bluepad32 | https://github.com/ricardoquesada/bluepad32.git | `d49ff7afb30ea29317d913b1fdea4434515cfe6e` (`main`) | Intended upstream source; record actual commit used in build logs. |
| BTstack | https://github.com/bluekitchen/btstack.git | `9edb5d82ea6ec4466a393415d65030929330acdf` | Bluepad32 gitlink at pinned Bluepad32 commit. Must come from compatible Bluepad32 dependency tree. |
| ESP-IDF | https://github.com/espressif/esp-idf | `v5.5.6` (CI configured candidate) | Bluepad32 docs support ESP-IDF v5.5+; confirm exact installed/tagged version in build logs. Do not bump arbitrarily. |

## Setup

```sh
git clone --recursive https://github.com/ricardoquesada/bluepad32.git
cd bluepad32
git checkout d49ff7afb30ea29317d913b1fdea4434515cfe6e
git submodule update --init --recursive
test "$(git rev-parse HEAD)" = "d49ff7afb30ea29317d913b1fdea4434515cfe6e"
test "$(git -C external/btstack rev-parse HEAD)" = "9edb5d82ea6ec4466a393415d65030929330acdf"
export BLUEPAD32_ROOT="$PWD"
```

## Build

```sh
# In ESP-IDF v5.5.6 environment
. "$IDF_PATH/export.sh"
idf.py --version | tee build-version.txt
cd /path/to/SixLink/firmware/esp32-bridge
idf.py set-target esp32
idf.py fullclean
idf.py build 2>&1 | tee build.log
idf.py size > size.txt
idf.py size-components > size-components.txt
test -f build/sixlink_hogp.h
```

## Required artifacts

- `build.log` (full)
- `build-version.txt` / recorded `idf.py --version`
- `size.txt`, `size-components.txt`
- `build/sixlink_hogp.h`
- recorded Bluepad32/BTstack SHAs

## CI

`.github/workflows/firmware-esp32-build.yml` runs host checks (33 HID vectors, C HID report test, C mapping test, GATT generation against pinned Bluepad32/BTstack) and then ESP-IDF build/size collection. It is **configured** in-repo; do not report CI success until an actual GitHub Actions run completes successfully and its URL/artifacts are recorded.
