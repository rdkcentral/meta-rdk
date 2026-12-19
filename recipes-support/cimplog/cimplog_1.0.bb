SUMMARY = "Simple logging library for rdklogger"
HOMEPAGE = "https://github.com/rdkcentral/cimplog"
SECTION = "libs"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=e3fc50a88d0a364313df4b21ef20c29e"

DEPENDS = "rdk-logger log4c"

SRCREV = "4d96629b8e04230549cd2bee36bc4419a6e5aecc"
SRC_URI = "git://github.com/rdkcentral/cimplog.git;protocol=https;branch=support/RDK-E"
PV ?= "1.0.0"
PR ?= "r0"

PACKAGE_ARCH = "${MIDDLEWARE_ARCH}"

CFLAGS:append:broadband += " ${@bb.utils.contains('DISTRO_FEATURES', 'bci', '', '-DFEATURE_SUPPORT_ONBOARD_LOGGING',d)}"

S = "${WORKDIR}/git"
inherit pkgconfig cmake
EXTRA_OECMAKE += "-DRDK_LOGGER=ON -DBUILD_TESTING=OFF -DBUILD_YOCTO=true"

ASNEEDED_hybrid = ""
ASNEEDED_client = ""
FILES:${PN}-staticdev += "/usr/lib/libcimplog.a"
