DESCRIPTION = "Recipe to build nopoll"
HOMEPAGE = "https://github.com/rdkcentral/nopoll"
LICENSE = "LGPL-2.1-only"
LIC_FILES_CHKSUM = "file://COPYING;md5=f0504124678c1b3158146e0630229298 \
                   "
DEPENDS = "openssl"
LDFLAGS = "-pthread"
SRCREV = "42784695620249f7ff5e37a28e49da43de6074fd"
SRC_URI = "${CMF_GITHUB_ROOT}/nopoll.git;protocol=https;nobranch=1;name=nopoll"

SRC_URI[md5sum] = "0f1ee40491e69d09b354771c6d44bb34"
SRC_URI[sha256sum] = "a1a25dcfe8406fcd355568ab0331f24eeec011a7b272df7b34a16db4a283b834"

SRC_URI_append_morty = " file://libnopoll.pc"

SRC_URI_append = " file://0001_nopoll_conn_new6_opts.patch"
SRC_URI_append = " file://0002_nopoll_conn_new_common_logs.patch"
SRC_URI_append = " file://0003_nopoll_transport_auto.patch"

inherit autotools pkgconfig

S = "${WORKDIR}/git"
S_wrynose = "${UNPACKDIR}/${BP}"

do_install_append_morty() {
        install -Dm644 ${S}/../libnopoll.pc ${D}${libdir}/pkgconfig/libnopoll.pc
}

FILES_${PN} = "${bindir} ${libdir}/lib*${SOLIBS}"

