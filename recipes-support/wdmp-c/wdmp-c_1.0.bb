SUMMARY = "C library for WebPA Data Model Parser (WDMP)"
HOMEPAGE = "https://github.com/rdkcentral/wdmp-c"
SECTION = "libs"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=e3fc50a88d0a364313df4b21ef20c29e"

DEPENDS = "cjson cimplog"

SRCREV = "7b6397f4e83287c29c7b333d97c7c18614307785"
SRC_URI = "${CMF_GITHUB_ROOT}/wdmp-c.git;protocol=https;nobranch=1;name=wdmp-c"
PV = "git+${SRCPV}"

S = "${WORKDIR}/git"
S_wrynose = "${UNPACKDIR}/${BP}"

inherit pkgconfig cmake

EXTRA_OECMAKE += "-DBUILD_TESTING=OFF -DBUILD_YOCTO=true"
EXTRA_OECMAKE_append_wrynose = " -DCMAKE_POLICY_VERSION_MINIMUM=3.5"
LDFLAGS += "-lm"

# The libwdmp-c.so shared lib isn't versioned, so force the .so file into the
# run-time package (and keep it out of the -dev package).

FILES_SOLIBSDEV = ""
FILES_${PN} += "${libdir}/*.so"
