SUMMARY = "cjwt library"
DESCRIPTION = "Recipe to build c library for processing jwt token"
HOMEPAGE = "https://github.com/rdkcentral/cjwt"

LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=2b42edef8fa55315f34f2370b4715ca9"

SRCREV = "016378b61b0602daf022327c2b617c789a8f8937"
SRC_URI = "${CMF_GITHUB_ROOT}/cjwt.git;protocol=https;nobranch=1"
PV = "git+${SRCPV}"
S = "${WORKDIR}/git"
S_wrynose = "${UNPACKDIR}/${BP}"

DEPENDS = "trower-base64 cjson openssl"

PR = "r1"
LDFLAGS += "-lm -lcjson -ltrower-base64"

CFLAGS_append = " \
    -I${STAGING_INCDIR} \
    -I${STAGING_INCDIR}/cjson \
    -I${STAGING_INCDIR}/trower-base64 \
    "

CFLAGS_append_kirkstone = " -Wno-deprecated-declarations "

inherit cmake pkgconfig
EXTRA_OECMAKE = "-DBUILD_TESTING=OFF -DBUILD_YOCTO=true"
EXTRA_OECMAKE_append_wrynose = " -DCMAKE_POLICY_VERSION_MINIMUM=3.5"
CFLAGS_append_wrynose = " -Wno-error=deprecated-declarations"
FILES_${PN} += " \
	${libdir}/* \
"

FILES_SOLIBSDEV = ""
INSANE_SKIP_${PN} += "dev-so"