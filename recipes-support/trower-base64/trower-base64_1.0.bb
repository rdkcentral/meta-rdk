SUMMARY = "C implementation of base64 encode/decode"
HOMEPAGE = "https://github.com/rdkcentral/trower-base64"
SECTION = "libs"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=3a47ec4bffccd4a5efd9a8009d94dd9a"

SRCREV = "df5734c48fc83e1089304872c6665b8e197b9fd4"
SRC_URI = "${CMF_GITHUB_ROOT}/trower-base64.git;protocol=https;nobranch=1"
PV = "git+${SRCPV}"

S = "${WORKDIR}/git"
S_wrynose = "${UNPACKDIR}/${BP}"

inherit pkgconfig cmake

EXTRA_OECMAKE += "-DBUILD_TESTING=OFF"
EXTRA_OECMAKE_append_wrynose = " -DCMAKE_POLICY_VERSION_MINIMUM=3.5"
