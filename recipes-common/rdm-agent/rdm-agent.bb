#
# RDM Agent
#

DESCRIPTION = "rdm-agent"
SECTION = "rdm-agent"
DEPENDS += "rbus"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=8700a1d105cac2a90d4f51290ac6e466"

# This tells bitbake where to find the files we're providing on the local filesystem
FILESEXTRAPATHS_prepend := "${THISDIR}/files:"

SRC_URI = "git://github.com/rdkcentral/rdm-agent;protocol=git;nobranch=1;name=rdmagent"
SRC_URI += "file://rdmDebugToolCron.sh"
SRC_URI_append_wrynose = " file://rdm-cpc-mtls-overlap.patchdata file://rdm-cpc-direct-overlap.patchdata"

SRCREV_FORMAT = "rdmagent"
# Tag 2.3.7 / Dec 11 2026
SRCREV_rdmagent = "b53b83ff67f76e016382d9412fdb970abf502774"

# Make sure our source directory (for the build) matches the directory structure in the tarball
S = "${RDK_GITDIR}"

inherit autotools coverity systemd syslog-ng-config-gen
SYSLOG-NG_FILTER = "apps-rdm"
SYSLOG-NG_SERVICE_apps-rdm = "apps-rdm.service"
SYSLOG-NG_DESTINATION_apps-rdm = "rdm_status.log"
SYSLOG-NG_LOGRATE_apps-rdm = "high"

LOGROTATE_NAME="rdm_status"
LOGROTATE_LOGNAME_rdm_status="rdm_status.log"
LOGROTATE_SIZE_rdm_status="1572864"
LOGROTATE_ROTATION_rdm_status="3"
LOGROTATE_SIZE_MEM_rdm_status="1572864"
LOGROTATE_ROTATION_MEM_rdm_status="3"

PARALLEL_MAKE = ""

DEPENDS += "commonutilities rfc rdkcertconfig mountutils openssl"
DEPENDS_append_wrynose = " patch-native"
RDEPENDS_${PN}_append = " rfc"

CFLAGS_append = " -std=c11 -fPIC -D_GNU_SOURCE -Wall"
CFLAGS_append = " -Wno-error=implicit-function-declaration \
    -Wno-error=incompatible-pointer-types \
    -Wno-error=poison-system-directories \
    -I${STAGING_INCDIR}/dbus-1.0 \
    -I${STAGING_LIBDIR}/dbus-1.0/include \
    -I${STAGING_INCDIR}/rbus \
    -I${STAGING_INCDIR}/rdk/iarmbus \
    -I${STAGING_INCDIR}/rdk/iarmmgrs/sysmgr \
    -I${STAGING_INCDIR}/rdk/iarmmgrs/rdmmgr \
    -I${STAGING_INCDIR}/rdk/iarmmgrs-hal \
    -I${S}/include"

LDFLAGS_append = " -lsecure_wrapper"

do_configure_prepend() {
    # UNPACKDIR is WORKDIR on Kirkstone; cp of a file onto itself fails
    if [ "${UNPACKDIR}" != "${WORKDIR}" ]; then cp -f ${UNPACKDIR}/jsonquery.c ${WORKDIR}/jsonquery.c; fi
    install -d ${S}/src/rdm-cpc
    # Kirkstone checks cpg-utils out directly into ${S}/src/rdm-cpc; Wrynose into ${UNPACKDIR}/git
    if [ "${UNPACKDIR}/git/src/rdm-cpc" != "${S}/src/rdm-cpc" ]; then
        cp -a ${UNPACKDIR}/git/src/rdm-cpc/. ${S}/src/rdm-cpc/
    fi
    # Apply overlap guards only for CPC revisions that still define these helpers.
    if [ -f ${UNPACKDIR}/rdm-cpc-mtls-overlap.patchdata ] && \
       grep -Eq '^[[:space:]]*MtlsAuthStatus[[:space:]]+rdmDwnlGetCert[[:space:]]*\(' \
           ${S}/src/rdm-cpc/rdm/rdm_downloadutils.c; then
        if ! grep -q '^#define RDM_MTLS_CERT_DECLARED 1$' ${S}/include/rdm_utils.h; then
            sed -i '/^MtlsAuthStatus rdmDwnlGetCert/a #define RDM_MTLS_CERT_DECLARED 1' \
                ${S}/include/rdm_utils.h
        fi
        if ! grep -q '^#ifndef RDM_MTLS_CERT_DECLARED$' ${S}/src/rdm-cpc/rdm/rdm_downloadutils.h && \
           ! grep -q '^#ifndef RDM_MTLS_CERT_DECLARED$' ${S}/src/rdm-cpc/rdm/rdm_downloadutils.c; then
            patch -d ${S} -p1 --fuzz=0 < ${UNPACKDIR}/rdm-cpc-mtls-overlap.patchdata
        fi
    fi
    if [ -f ${UNPACKDIR}/rdm-cpc-direct-overlap.patchdata ] && \
       grep -Eq '^[[:space:]]*INT32[[:space:]]+rdmDwnlDirect[[:space:]]*\(' \
           ${S}/src/rdm-cpc/rdm/rdm_downloadutils.c; then
        if ! grep -q '^#define RDM_UTILS_HAS_RDM_DWNL_DIRECT 1$' ${S}/include/rdm_utils.h; then
            sed -i '/^#define _RDM_UTILS_H_$/a #define RDM_UTILS_HAS_RDM_DWNL_DIRECT 1' \
                ${S}/include/rdm_utils.h
        fi
        if ! grep -q '^#ifndef RDM_UTILS_HAS_RDM_DWNL_DIRECT$' ${S}/src/rdm-cpc/rdm/rdm_downloadutils.c; then
            patch -d ${S} -p1 --fuzz=0 < ${UNPACKDIR}/rdm-cpc-direct-overlap.patchdata
        fi
    fi
    if ! grep -q "define RDM_PKG_INVALID_INPUT 11" ${S}/src/rdm-cpc/rdm/rdm_downloadutils.c; then
        awk '{if ($0 == "#include \\\"rdmMgr.h\\\"") {print "#define RDM_PKG_INVALID_INPUT 11"; print "#ifdef LIBRDKCONFIG_BUILD"; print "static int rdmDecryptKey(char *out_key)"; print "{"; print "    return 0;"; print "}"; next} print}' \
            ${S}/src/rdm-cpc/rdm/rdm_downloadutils.c > ${S}/src/rdm-cpc/rdm/rdm_downloadutils.c.tmp
        mv ${S}/src/rdm-cpc/rdm/rdm_downloadutils.c.tmp ${S}/src/rdm-cpc/rdm/rdm_downloadutils.c
    fi
    sed -i 's/rdmUnInstallApps(prdmHandle, is_broadband);/rdmUnInstallApps(is_broadband);/g' ${S}/rdm_main.c
    sed -i 's/O_CREAT|O_EXCL)/O_CREAT|O_EXCL, 0644)/g' ${S}/src/rdm-cpc/rdm/rdm_downloadutils.c
    if ! grep -q 'typedef struct credential' ${S}/src/rdm-cpc/rdm/rdm_downloadutils.h; then
        sed -i '/^MtlsAuthStatus rdmDwnlGetCert/i struct credential; typedef struct credential MtlsAuth_t;' \
            ${S}/src/rdm-cpc/rdm/rdm_downloadutils.h
    fi
    awk 'BEGIN {drop=0} /^rdm_CFLAGS \+=  -I.*dbus-1.0/ {drop=1} drop && /^$/ {drop=0; next} !drop {print}' \
        ${S}/Makefile.am > ${S}/Makefile.am.tmp
    mv ${S}/Makefile.am.tmp ${S}/Makefile.am
}

DEPENDS += "libsyswrapper"
DEPENDS_append = " safec"

EXTRA_OECONF_append = " --enable-mountutils=yes --enable-rdkcertselector=yes"

DEPENDS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' safec', " ", d)}"
CFLAGS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' -I${STAGING_INCDIR}/safeclib', '-fPIC', d)}"
CFLAGS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', '', ' -DSAFEC_DUMMY_API', d)}"
LDFLAGS_append_kirkstone = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' -L${STAGING_LIBDIR} -lsafec', '', d)}"
LDFLAGS_append_dunfell = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', '-lsafec-3.5.1', '', d)}"
LDFLAGS_append_morty = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' -Wl,--no-as-needed -lsafec-3.5.1 -Wl,--as-needed', '', d)}"

INCLUDE_DIRS = " \
    -I${STAGING_INCDIR} \
    -I${STAGING_INCDIR}/openssl \
    "
LDFLAGS += "-ldl -lcrypto -lssl -lcurl -lz"
LDFLAGS_append = " -L${STAGING_LIBDIR} -lsafec"
LDFLAGS_append_kirkstone += " -lsafec"

oe_runconf_prepend () {
       sed -i -e 's/\-v \-V/\-v/g' ${S}/configure
       sed -i -e 's/\-qversion//g' ${S}/configure
}

# generating minidumps symbols
inherit breakpad-wrapper
DEPENDS += "breakpad breakpad-wrapper"
BREAKPAD_BIN_append = " rdm"
PACKAGECONFIG_append = " breakpad"
PACKAGECONFIG[breakpad] = "--enable-breakpad,,breakpad,"

LDFLAGS += "-lbreakpadwrapper -lpthread -lstdc++"
CXXFLAGS += "-DINCLUDE_BREAKPAD"

do_install_append() {
    install -d ${D}${sysconfdir}
    install -d ${D}${sysconfdir}/rdm/
    install -D -m644 ${S}/apps_rdm.path ${D}${systemd_unitdir}/system/apps_rdm.path
    install -D -m644 ${S}/apps-rdm.service ${D}${systemd_unitdir}/system/apps-rdm.service
    install -D -m755 ${S}/scripts/getRdmDwldPath.sh ${D}${sysconfdir}/rdm/getRdmDwldPath.sh
    install -D -m755 ${S}/scripts/downloadUtils.sh ${D}${sysconfdir}/rdm/downloadUtils.sh
    install -D -m755 ${S}/scripts/loggerUtils.sh ${D}${sysconfdir}/rdm/loggerUtils.sh
    install -D -m600 ${S}/rdm-manifest.json ${D}${sysconfdir}/rdm/rdm-manifest.json
    install -D -m755 ${UNPACKDIR}/rdmDebugToolCron.sh ${D}/rdklogger/rdmDebugToolCron.sh
    install -d ${D}${libdir}
    install -m 0644 ${B}/librdmopenssl.la ${D}${libdir}/
    install -d ${D}${includedir}/rdm
    install -m 0644 ${S}/src/rdm-cpc/rdm/rdm_rsa_signature_verify.h ${D}${includedir}/rdm/
}

SYSTEMD_SERVICE_${PN} = "apps-rdm.service"
SYSTEMD_SERVICE_${PN}_append = " apps_rdm.path"
FILES_${PN}_append = " ${systemd_unitdir}/system/apps-rdm.service \
                       ${systemd_unitdir}/system/apps_rdm.path \
                       ${sysconfdir}/rdm/* \
                       ${libdir}/librdmopenssl.la \
                       /rdklogger/rdmDebugToolCron.sh"

FILES_${PN}-dev += "${includedir}/rdm/rdm_rsa_signature_verify.h"
BBCLASSEXTEND = "native nativesdk"
