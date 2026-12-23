SUMMARY = "This recipe builds the rdk_logger code base, providing logging interfaces required by all mediaplayers"
SECTION = "console/utils"

LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=175792518e4ac015ab6696d16c4f607e"

SRC_URI = "git://github.com/rdkcentral/rdk_logger.git;branch=main;protocol=https"
SRCREV = "85e2b32bbc0981974ff8c5c2ce39402f8d5a5a02"
PV = "3.2.0"
PR = "r0"

DEPENDS = "log4c glib-2.0"
DEPENDS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' safec', " ", d)}"

PROVIDES = "getClockUptime"
CFLAGS_append_hybrid += " -DLOGMILESTONE"
CFLAGS_append_client += " -DLOGMILESTONE"

inherit autotools pkgconfig coverity pkgconfig

CFLAGS_append_wrynose = " -Wno-error=incompatible-pointer-types"
CFLAGS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' -I${STAGING_INCDIR}/safeclib', ' -fPIC', d)}"

CFLAGS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', '', ' -DSAFEC_DUMMY_API', d)}"
LDFLAGS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'safec', ' -L${STAGING_LIBDIR} -lsafec', '', d)}"

do_install_append () {
    install -d ${D}${base_libdir}/rdk/
    install -m 0755 ${S}/scripts/logMilestone.sh ${D}${base_libdir}/rdk
    install -d ${D}/home/root
    ln -sf ../../etc/log4crc ${D}/home/root/.log4crc
    # Backward compatibility for rdk_error.h
    cp ${D}${includedir}/rdk_logger.h ${D}${includedir}/rdk_error.h
}

FILES_${PN} += "${base_libdir}/rdk/logMilestone.sh \
                ${base_libdir} \
                /home/root/.log4crc \
                ${includedir}/rdk_error.h \
                ${base_libdir}/rdk"
