SUMMARY = "C library for Web Routing Protocol (WRP)"
HOMEPAGE = "https://github.com/rdkcentral/wrp-c"
SECTION = "libs"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=e3fc50a88d0a364313df4b21ef20c29e"

DEPENDS = "trower-base64 msgpack-c cimplog"

SRCREV = "614fa66c3b2b7332bd27fc6df96aa7d2f63a9679"
SRC_URI = "${CMF_GITHUB_ROOT}/wrp-c.git;protocol=https;nobranch=1;name=wrp-c"
PV = "git+${SRCPV}"

S = "${WORKDIR}/git"
S_wrynose = "${UNPACKDIR}/${BP}"

ASNEEDED = ""

inherit pkgconfig cmake

EXTRA_OECMAKE = "-DBUILD_TESTING=OFF -DBUILD_YOCTO=true"
EXTRA_OECMAKE_append_wrynose = " -DCMAKE_POLICY_VERSION_MINIMUM=3.5"
LDFLAGS += "-lcimplog -lmsgpackc -ltrower-base64"

# The libwrp-c.so shared lib isn't versioned, so force the .so file into the
# run-time package (and keep it out of the -dev package).

FILES_SOLIBSDEV = ""
FILES_${PN} += "${libdir}/*.so"

ASNEEDED_hybrid = ""
ASNEEDED_client = ""