SUMMARY = "Custom package group for RDK Qt5 related bits"

LICENSE = "MIT"

inherit packagegroup ${@bb.utils.contains("DISTRO_FEATURES", "kirkstone", "populate_sdk_qt5", "", d)}

PACKAGES = "\
    packagegroup-rdk-qt5 \
    "

RDEPENDS_packagegroup-rdk-qt5 = "\
    qtbase \
    ${@bb.utils.contains('DISTRO_FEATURES','build_for_sky', bb.utils.contains('DISTRO_FEATURES', 'comcast_qt5', "qtbase-plugins", "qtbase-examples qtbase-plugins qtdeclarative qtwayland qtwayland-plugins qtremoteobjects", d), ' qtbase-fonts qtbase-plugins', d)} \
    "
