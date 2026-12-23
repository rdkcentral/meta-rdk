SUMMARY = "ucresolv library"
DESCRIPTION = "Recipe to build library for uclibc resolver missing features"
HOMEPAGE = "https://github.com/rdkcentral/libucresolv"

LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=e3fc50a88d0a364313df4b21ef20c29e"

SRCREV = "856396fe2b1f8bf10875d136747bf0344a912bf6"
SRC_URI = "${CMF_GITHUB_ROOT}/libucresolv.git;protocol=https;nobranch=1 \
           file://0001-use-headers-from-sysroot.patch \
           file://0001-dn-expand-undefined-with-glibc-2.35.patch \
           "
PV = "git+${SRCPV}"
S = "${WORKDIR}/git"
S_wrynose = "${UNPACKDIR}/${BP}"
DEPENDS = ""

PR = "r1"
inherit cmake pkgconfig
EXTRA_OECMAKE = "-DBUILD_TESTING=OFF -DBUILD_YOCTO=true"
EXTRA_OECMAKE_append_wrynose = " -DCMAKE_POLICY_VERSION_MINIMUM=3.5"
FILES_${PN} += " \
	${libdir}/* \
"

FILES_SOLIBSDEV = ""
INSANE_SKIP_${PN} += "dev-so"

CFLAGS += "-I${S}/include/wcsmbs"
