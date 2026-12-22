SUMMARY = "Bluetooth SDK"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=175792518e4ac015ab6696d16c4f607e"

DEPENDS = "cmake-native breakpad rdk-logger breakpad-wrapper bluez5 glib-2.0 sdbus-c++"
RDEPENDS_${PN} = "rdk-logger bluez5 sdbus-c++"
SRC_URI = "git://github.com/rdkcentral/bluetooth-sdk.git;branch=develop"
SRCREV = "ddd724693336b9a079f224b7af14093f8e595419"
S = "${RDK_GITDIR}"

CFLAGS_append = " -I${STAGING_INCDIR} "
# LDFLAGS_append = " -lsdbus-c++  "


EXTRA_OECMAKE_BUILD = ""

inherit cmake externalsrc breakpad-wrapper

CMAKE_POLICY_VERSION_MINIMUM = "3.5"

EXTRA_OECMAKE_append = " -DCMAKE_POLICY_VERSION_MINIMUM=3.5"

do_install () {
    # install -d ${D}${bindir}/bluetoothsdk
    install -d ${D}${libdir}/bluetoothsdk
    install -d ${D}${includedir}/bluetoothsdk/bluetooth/sdbus

    install -m 0755 ${B}/src/librdk_bluetooth.so ${D}${libdir}/bluetoothsdk/librdk_bluetooth.so
    # currently no requirement for sdk cli
    # install -m 0755 ${B}/client/btSdkCli ${D}${bindir}/bluetoothsdk/btSdkCli
    install -m 0755 ${S}/include/*.h ${D}${includedir}/bluetoothsdk/
    install -m 0755 ${S}/include/bluetooth/*.h ${D}${includedir}/bluetoothsdk/bluetooth/
    install -m 0755 ${S}/include/bluetooth/sdbus/*.h ${D}${includedir}/bluetoothsdk/bluetooth/sdbus/

}

FILES_${PN} = " ${bindir}/* ${libdir}/* "


PATH_prepend = "${STAGING_BINDIR_NATIVE}/:"
