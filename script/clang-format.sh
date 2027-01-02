#!/usr/bin/env bash

# SPDX-FileCopyrightText: 2015 - 2026 Rime community
# SPDX-FileCopyrightText: 2026 LyraIME Contributors
#
# SPDX-License-Identifier: GPL-3.0-or-later

# clang format options
method="-i"

shopt -s nullglob

while getopts "in" option; do
	case "${option}" in
	i) # format code
		method="-i"
		;;
	n) # dry run and changes formatting warnings to errors
		method="--dry-run --Werror"
		;;
	\?) # invalid option
		echo "invalid option, please use -i or -n."
		exit 1
		;;
	esac
done

# array of folders to format
native_path=(
	"app/src/main/jni/librime_jni/*.h"
	"app/src/main/jni/librime_jni/*.cc"
	"app/src/main/jni/jsonnet_theme_jni/*.h"
	"app/src/main/jni/jsonnet_theme_jni/*.cc"
)

# iterate over all files in current entry
for entry in "${native_path[@]}"; do
	matches=($entry)
	if [ "${#matches[@]}" -eq 0 ]; then
		continue
	fi
	clang-format --verbose ${method} -style='file' "${matches[@]}"
	if [ "$?" -ne 0 ]; then
		echo "please format the code: make style-apply"
		exit 1
	fi
done
