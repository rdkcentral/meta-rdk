SUMMARY = "RDK commonutilities"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=24691c8ce48996ecd1102d29eab1216e"

SRC_URI = "git://github.com/rdkcentral/common_utilities.git;protocol=https;nobranch=1"

# Release version - 1.6.1
# 14 Dec 2026
SRCREV = "688c64e01b1eb58c2b5b685a054448a1696d0972"
PV = "1.6.1"

DEPENDS +=" cjson curl rdk-logger rdkcertconfig"

#uncomment the follwoing line to turn on debugging
#CFLAGS:append = " -DCURL_DEBUG"

CFLAGS_append = " \
                -DRDK_LOGGER \
                -DUSE_LEGACY_LOGGER_INIT \
                "

S = "${RDK_GITDIR}"

# Enable mTLS cert-selector path for uploadutils
EXTRA_OECONF_append = " --enable-rdkcertselector=yes --enable-mountutils=yes"

inherit autotools pkgconfig coverity

