SUMMARY = "Start parodus"
DESCRIPTION = "Frames the parodus command line and starts the parodus process"
SECTION = "console/utils"

LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=3b83ef96387f14655fc854ddc3c6bd57"

SRCREV = "69e025fb7dd77ca0a91150cf446835266d250b3f"
SRC_URI = "${CMF_GITHUB_ROOT}/start-parodus;${CMF_GITHUB_SRC_URI_SUFFIX};name=start-parodus"

PV = "2.5.0"
PR = "r0"
PACKAGE_ARCH = "${MIDDLEWARE_ARCH}"
S = "${WORKDIR}/git"

DEPENDS = "cjson rfc"
RDEPENDS:${PN} = "cjson rfc parodus"

CFLAGS:append = " -I${STAGING_INCDIR}/cjson  -DRDKCLISSA"
DEPENDS:append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' safec', " ", d)}"
CFLAGS:append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec',  ' `pkg-config --cflags libsafec`', '-fPIC', d)}"
CFLAGS:append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', '', ' -DSAFEC_DUMMY_API', d)}"
LDFLAGS:append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' `pkg-config --libs libsafec`', '', d)}"

LDFLAGS += "-lcjson -lrfcapi -lsafec -lsecure_wrapper -lrdkloggers"

EXTRA_OECONF += "--with-platform=DEVICE_VIDEO"

inherit autotools pkgconfig systemd syslog-ng-config-gen logrotate_config

SYSLOG-NG_FILTER = "parodus"
SYSLOG-NG_SERVICE_parodus = "parodus.service"
SYSLOG-NG_DESTINATION_parodus = "parodus.log"
SYSLOG-NG_LOGRATE_parodus = "high"

LOGROTATE_NAME = "parodus"
LOGROTATE_LOGNAME_parodus = "parodus.log"
#HDD_ENABLE
LOGROTATE_SIZE_parodus = "128000"
LOGROTATE_ROTATION_parodus = "3"
#HDD_DISABLE
LOGROTATE_SIZE_MEM_parodus = "128000"
LOGROTATE_ROTATION_MEM_parodus = "3"

do_install:append() {
    install -d ${D}${systemd_unitdir}/system
    install -d ${D}${sysconfdir}
    install -m 0644 ${S}/source/parodusStart/rdkv/systemd/parodus.service ${D}${systemd_unitdir}/system
    install -m 0644 ${S}/source/parodusStart/rdkv/systemd/parodus_bsp.path ${D}${systemd_unitdir}/system
    install -m 0644 ${S}/source/parodusStart/rdkv/conf/notify_webpa_cfg.json ${D}${sysconfdir}
    install -m 0644 ${S}/source/parodusStart/rdkv/conf/webpa_cfg.json ${D}${sysconfdir}  
}

SYSTEMD_SERVICE:${PN} += "parodus.service" 
SYSTEMD_SERVICE:${PN} += "parodus_bsp.path"
FILES:${PN} += "${systemd_unitdir}/system/parodus.service" 
FILES:${PN} += "${systemd_unitdir}/system/parodus_bsp.path"
