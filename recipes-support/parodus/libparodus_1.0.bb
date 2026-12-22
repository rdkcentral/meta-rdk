SUMMARY = "C implementation of the WebPA client coordinator"
HOMEPAGE = "https://github.com/rdkcentral/libparodus"
SECTION = "libs"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=e3fc50a88d0a364313df4b21ef20c29e"

DEPENDS = "cjson nopoll wrp-c wdmp-c trower-base64 nanomsg msgpack-c"

SRCREV = "cbbc00f339aa6b7e3e1feaf4c2fc5597377239d3"
SRC_URI = "${CMF_GITHUB_ROOT}/libparodus.git;protocol=https;nobranch=1"
PV = "git+${SRCPV}"

S = "${WORKDIR}/git"
S_wrynose = "${UNPACKDIR}/${BP}"

ASNEEDED = ""
inherit pkgconfig cmake

CFLAGS_append = " \
    -I${STAGING_INCDIR} \
    -I${STAGING_INCDIR}/cjson \
    -I${STAGING_INCDIR}/nopoll \
    -I${STAGING_INCDIR}/wdmp-c \
    -I${STAGING_INCDIR}/wrp-c \
    -I${STAGING_INCDIR}/nanomsg \
    -I${STAGING_INCDIR}/trower-base64 \
    "

EXTRA_OECMAKE += "-DBUILD_TESTING=OFF -DBUILD_YOCTO=true"
EXTRA_OECMAKE_append_wrynose = " -DCMAKE_POLICY_VERSION_MINIMUM=3.5"

# The libparodus.so shared lib isn't versioned, so force the .so file into the
# run-time package (and keep it out of the -dev package).

FILES_SOLIBSDEV = ""
FILES_${PN} += "${libdir}/*.so"
