SUMMARY = "Simple logging library for rdklogger"
HOMEPAGE = "https://github.com/rdkcentral/cimplog"
SECTION = "libs"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=e3fc50a88d0a364313df4b21ef20c29e"

DEPENDS = "rdk-logger log4c"

SRCREV = "7c5431796c5846eeb9f911c537f2021002f45743"
SRC_URI = "${CMF_GITHUB_ROOT}/cimplog.git;protocol=https;nobranch=1"
PV = "git+${SRCPV}"

S = "${WORKDIR}/git"
S_wrynose = "${UNPACKDIR}/${BP}"
CFLAGS_append += " ${@bb.utils.contains('DISTRO_FEATURES', 'bci', '', '-DFEATURE_SUPPORT_ONBOARD_LOGGING',d)}"
inherit pkgconfig cmake
EXTRA_OECMAKE += "-DRDK_LOGGER=ON -DBUILD_TESTING=OFF -DBUILD_YOCTO=true"
EXTRA_OECMAKE_append_wrynose = " -DCMAKE_POLICY_VERSION_MINIMUM=3.5"

ASNEEDED_hybrid = ""
ASNEEDED_client = ""
