SUMMARY = "RFC helper applications"
SECTION = "console/utils"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=ab9fb9cce9e613f50442aa48f62301fc"

PACKAGECONFIG ??= "rfctool"
PACKAGECONFIG[rfctool] = "--enable-rfctool=yes"
PACKAGECONFIG_append = " tr181set"
PACKAGECONFIG[tr181set] = "--enable-tr181set=yes"

SRC_URI = "git://github.com/rdkcentral/rfc.git;protocol=https;nobranch=1;name=rfc"
SRCREV_rfc = "a3d7af0158cf7fb8bc04016b399484607489e803"
# Stable2 RFC 1.3.4 is the default for Kirkstone and Morty.
PV = "1.3.4+git${SRCPV}"
# Wrynose uses the 1.2.9 source layout; keep its compatible pin release-scoped.
SRCREV_rfc_wrynose = "fa851f2f6bb32df8154ebba09a91a37242384866"
PV_wrynose = "1.2.9+git${SRCPV}"
# Dunfell follows stable2: rfc 1.3.2 built with --enable-cpc against the stable2 cpg-utils
# layout (deviceUtils.cpp); the 1.2.9 pin expects the topic layout (mtlsUtils.cpp overlay).
SRCREV_rfc_dunfell = "9aff0816ef0b02e90b8ede62744bfd9ee77e063c"
PV_dunfell = "1.3.2+git${SRCPV}"
PR = "r0"

S = "${RDK_GITDIR}"
SRCREV_FORMAT = "rfc"

export cjson_CFLAGS = "-I$(PKG_CONFIG_SYSROOT_DIR)${includedir}/cjson"
export cjson_LIBS = "-lcjson"

DEPENDS="cjson curl rdk-logger libsyswrapper commonutilities rdkcertconfig mountutils"
DEPENDS_append_broadband += " rbus"
export rbus_CFLAGS = "-I$(PKG_CONFIG_SYSROOT_DIR)${includedir}/rbus"
export rbus_LIBS = "-lrbus"

EXTRA_OEMAKE += "-e MAKEFLAGS="

EXTRA_OECONF_append_client = " --enable-iarmbus=yes --enable-tr69hostif=yes"
EXTRA_OECONF_append_broadband = " --enable-rdkb=yes --enable-tr181set=yes"
EXTRA_OECONF += " --enable-mountutils=yes --enable-rdkcertselector=yes"

DEPENDS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' safec', " ", d)}"
CFLAGS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' -I${STAGING_INCDIR}/safeclib', '-fPIC', d)}"
CFLAGS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', '', ' -DSAFEC_DUMMY_API', d)}"
LDFLAGS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' -L${STAGING_LIBDIR} -lsafec', '', d)}"
LDFLAGS_append_morty = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' -Wl,--no-as-needed -lsafec-3.5.1 -Wl,--as-needed', '', d)}"

inherit autotools pkgconfig coverity

CFLAGS += " -Wall -Werror -Wextra "
CFLAGS_append_client += "${@bb.utils.contains('DISTRO_FEATURES', 'enable_maintenance_manager', '-DEN_MAINTENANCE_MANAGER -I${STAGING_INCDIR}/rdk/iarmmgrs-hal ', '', d)}"
CXXFLAGS += " -Wall -Werror"

do_install_append () {
	install -d ${D}${base_libdir}/rdk
        install -d ${D}${sysconfdir}

        install -m 0644 ${S}/rfc.properties ${D}${sysconfdir}
}

RDEPENDS_${PN} += "busybox"

DEPENDS += "${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', ' gtest gmock', '', d)}"
PACKAGES =+ "${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', '${PN}-gtest', '', d)}"

FILES_${PN}-gtest = "\
    ${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', '${bindir}/rfc_gtest.bin', '', d)} \
"
FILES_${PN} += "${bindir}/rfctool"
FILES_${PN} += "${base_libdir}/*"
FILES_${PN} += "${sysconfdir}/*"

DOWNLOAD_APPS="${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', 'gtestapp-rfc', '', d)}"
inherit comcast-package-deploy
CUSTOM_PKG_EXTNS="${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', 'gtest', '', d)}"
SKIP_MAIN_PKG="${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', 'yes', 'no', d)}"
DOWNLOAD_ON_DEMAND="${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', 'yes', 'no', d)}"
