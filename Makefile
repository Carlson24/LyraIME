# SPDX-FileCopyrightText: 2015 - 2026 Rime community
# SPDX-FileCopyrightText: 2026 LyraIME Contributors
#
# SPDX-License-Identifier: GPL-3.0-or-later

mainDir=app/src/main
resDir=$(mainDir)/res
jniDir=$(mainDir)/jni

ifdef ComSpec
    # Windows
    GRADLEW := gradlew.bat
else
    # Unix-like system
    GRADLEW := ./gradlew
endif


.PHONY: all clean build debug spotlessCheck spotlessApply clang-format-lint clang-format style-lint \
style-apply patch-apply release install translate ndk android

all: patch-apply
	$(GRADLEW) :app:assembleRelease :app:assembleDebug

clean:
	rm -rf build app/build app/.cxx/
	$(GRADLEW) clean

build: style-lint
	$(GRADLEW) build

spotlessCheck:
	$(GRADLEW) spotlessCheck

spotlessApply:
	$(GRADLEW) spotlessApply

cmake-format:
	cmake-format -i app/src/main/jni/cmake/*.cmake app/src/main/jni/CMakeLists.txt

clang-format-lint:
	./script/clang-format.sh -n

clang-format:
	./script/clang-format.sh -i

style-lint: spotlessCheck clang-format-lint

style-apply: spotlessApply clang-format

patch-apply:
	-git apply --directory=$(jniDir)/sherpa-onnx patches/sherpa-onnx-qnn.patch
	-git apply --directory=$(jniDir)/librime patches/librime-custom.patch
	-git apply --directory=$(jniDir)/librime-plugins/librime-lua patches/librime-lua.patch
	-git apply --directory=$(jniDir)/jsonnet patches/jsonnet-crosscompile.patch

# QNN (Qualcomm NPU) build requires QNN_SDK_ROOT environment variable:
#   export QNN_SDK_ROOT=$(HOME)/.local/share/Android/qairt/2.48.40.260702
# If not set, the build falls back to CPU-only sherpa-onnx.
debug: patch-apply
	$(GRADLEW) :app:assembleDebug

# add SPDX license header
reuse:
	pipx run reuse annotate \
	 --recursive --skip-unrecognised \
	 --merge-copyrights \
	 --copyright="Rime community" \
	 --copyright="LyraIME Contributors" \
	 --license="GPL-3.0-or-later" \
	 --skip-existing .
	# remove binary file
	find . -type f -name "*.license" -delete
	# checkout ignore file
	git checkout gradlew gradlew.bat gradle/* CHANGELOG.md

# generate changlog
cliff:
	git-cliff -o CHANGELOG.md

TRANSLATE=$(resDir)/values-zh-rCN/strings.xml
release: patch-apply
	$(GRADLEW) :app:assembleRelease

install: release
	$(GRADLEW) installRelease

$(TRANSLATE): $(resDir)/values-zh-rTW/strings.xml
	@echo "translate traditional to simple Chinese: $@"
	@mkdir -p $(resDir)/values-zh-rCN
	@opencc -c tw2sp -i $< -o $@

translate: $(TRANSLATE)

ndk:
	(cd $(mainDir); ndk-build)

android:
	cmake -Bbuild-$@ -H$(jniDir)\
		-DCMAKE_SYSTEM_NAME=Android \
		-DCMAKE_ANDROID_STL_TYPE=c++_static \
		-DCMAKE_SYSTEM_VERSION=14 \
		-DCMAKE_ANDROID_NDK_TOOLCHAIN_VERSION=clang \
		-DCMAKE_ANDROID_ARCH_ABI=armeabi
	${MAKE} -C build-$@ rime_jni
