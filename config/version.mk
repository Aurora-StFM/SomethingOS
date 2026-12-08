#
# Copyright (C) 2026 The SomethingOS Project
# SPDX-License-Identifier: Apache-2.0
#

SOMETHINGOS_VERSION_MAJOR := 0
SOMETHINGOS_VERSION_MINOR := 1

# Override from the environment for release builds, e.g.
#   export SOMETHINGOS_BUILD_TYPE=RELEASE
SOMETHINGOS_BUILD_TYPE ?= UNOFFICIAL

SOMETHINGOS_BUILD_DATE := $(shell date -u +%Y%m%d)

SOMETHINGOS_VERSION := \
    $(SOMETHINGOS_VERSION_MAJOR).$(SOMETHINGOS_VERSION_MINOR)-$(SOMETHINGOS_BUILD_DATE)-$(SOMETHINGOS_BUILD_TYPE)

PRODUCT_SYSTEM_EXT_PROPERTIES += \
    ro.somethingos.version=$(SOMETHINGOS_VERSION) \
    ro.somethingos.build_type=$(SOMETHINGOS_BUILD_TYPE)

# The commit of each SomethingOS repo in this build, shown by SystemUI's
# development overlay (SomethingDevInfoOverlay in the frameworks_base fork).
# Read when the build starts, so a build always records what it was built from.
somethingos_commit = $(shell git -C $(1) rev-parse --short HEAD 2>/dev/null)

PRODUCT_SYSTEM_EXT_PROPERTIES += \
    ro.somethingos.commit.vendor=$(call somethingos_commit,vendor/somethingos) \
    ro.somethingos.commit.frameworks_base=$(call somethingos_commit,frameworks/base) \
    ro.somethingos.commit.settings=$(call somethingos_commit,packages/apps/Settings) \
    ro.somethingos.commit.themepicker=$(call somethingos_commit,packages/apps/ThemePicker)
