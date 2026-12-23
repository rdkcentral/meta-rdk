SUMMARY = "This receipe compiles and builds aker."
SECTION = "libs"
DESCRIPTION = "Module for selectively blocking MAC addresses based on a succinct schedule in MsgPack"
HOMEPAGE = "https://github.com/rdkcentral/aker"

LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=fafaa837649fc597f692abb186ad913f"

SRCREV = "75b069095588f4c6d44762290a74742a60f0cbe2"
SRC_URI = "${CMF_GITHUB_ROOT}/aker.git;nobranch=1;protocol=https"
AKER_PATCH = "aker-01.patch"
AKER_PATCH_wrynose = "aker-01-wrynose.patch"
SRC_URI += "file://${AKER_PATCH}"
SRC_URI += "file://drop_root_aker.patch"

PV = "git+${SRCPV}"
S = "${WORKDIR}/git"
S_wrynose = "${UNPACKDIR}/${BP}"

ASNEEDED = ""
DEPENDS = "libparodus wrp-c trower-base64 msgpack-c rdk-logger log4c util-linux libunpriv rbus"
DEPENDS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'telemetry2_0', 'telemetry', '', d)}"

CFLAGS_append = " \
    -I${STAGING_INCDIR} \
    -I${STAGING_INCDIR}/libparodus \
    -I${STAGING_INCDIR}/msgpack \
    -I${STAGING_INCDIR}/wrp-c \
    -I${STAGING_INCDIR}/cimplog \
    -I${STAGING_INCDIR}/trower-base64 \
    -I${STAGING_INCDIR}/rbus \
    "
CFLAGS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'telemetry2_0', '-DENABLE_FEATURE_TELEMETRY2_0', '', d)}"
LDFLAGS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'telemetry2_0', ' -ltelemetry_msgsender ', '', d)}"
LDFLAGS_append = " -lprivilege -lrbus"

inherit pkgconfig coverity cmake
EXTRA_OECMAKE = "-DBUILD_TESTING=OFF -DBUILD_YOCTO=true"
EXTRA_OECMAKE_append_wrynose = " -DCMAKE_POLICY_VERSION_MINIMUM=3.5"

do_install_append() {
   if ${@bb.utils.contains('DISTRO_FEATURES', 'aker', 'true', 'false', d)}; then
        install -d ${D}/etc
        cd ${D}/etc
        touch AKER_ENABLE
        cd -
   fi
}

FILES_${PN} += " \
        ${bindir}/* \
"
FILES_${PN} += " \
        ${@bb.utils.contains("DISTRO_FEATURES", "aker", "/etc/* ", " ", d)} \
"