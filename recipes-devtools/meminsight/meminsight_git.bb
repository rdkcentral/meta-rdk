SUMMARY = "Memory insight utility and runner service"
SECTION = "console/utils"
DESCRIPTION = "meminsight: system/process memory statistics collection tool with systemd runner service."
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=f733d19cbbedb307f4259a436c151761"

SRC_URI = "${CMF_GITHUB_ROOT}/${BPN}.git;nobranch=1;protocol=${CMF_GIT_PROTOCOL}"

SRC_URI_append = " file://meminsight-runner.service \
                   file://meminsight-runner.path \
                   file://conf/client.conf \
                   file://conf/broadband.conf \
                   file://conf/client-path.conf \
                   file://conf/broadband-path.conf \
                   file://conf/broadband-rdm-path.conf \
                   file://start_meminsight.sh \
                   file://meminsight-upload.service \
                   file://meminsight-upload.path \
                   file://upload_MemReports.sh \
                   file://package.json \
                   "

SRCREV = "2a9208919ca349e91fc7d828063150331cd2b220"
PV = "2.1.2"
S = "${RDK_GITDIR}"

PACKAGE_ARCH = "${MACHINE_ARCH}"

inherit autotools systemd

CFLAGS_append_broadband = ' -DDEVICE_INTERFACE_KEY=\\"ARM_INTERFACE\\" -DDEFAULT_OUT_DIR=\\"/nvram/meminsight\\"'

PACKAGECONFIG ??= "cjson"
PACKAGECONFIG[cjson] = "--enable-cjson,--disable-cjson"

EXTRA_OECONF += "${@bb.utils.contains('PACKAGECONFIG', 'cjson', '--enable-cjson', '--disable-cjson', d)}"
RDEPENDS_${PN} += "${@bb.utils.contains('PACKAGECONFIG', 'cjson', 'cjson', '', d)}"

do_install() {
    install -d ${D}${bindir}
    install -m 0755 ${B}/meminsight ${D}${bindir}/meminsight

    install -d ${D}${systemd_unitdir}/system
    install -m 0644 ${UNPACKDIR}/meminsight-runner.service ${D}${systemd_unitdir}/system/
    install -m 0644 ${UNPACKDIR}/meminsight-runner.path ${D}${systemd_unitdir}/system/

    install -m 0644 ${UNPACKDIR}/meminsight-upload.service ${D}${systemd_unitdir}/system/
    install -m 0644 ${UNPACKDIR}/meminsight-upload.path ${D}${systemd_unitdir}/system/

    install -d ${D}${systemd_unitdir}/system/meminsight-runner.service.d
    install -d ${D}${systemd_unitdir}/system/meminsight-runner.path.d
}

do_install_append_client() {
    install -m 0644 ${UNPACKDIR}/conf/client.conf ${D}${systemd_unitdir}/system/meminsight-runner.service.d/
    install -m 0644 ${UNPACKDIR}/conf/client-path.conf ${D}${systemd_unitdir}/system/meminsight-runner.path.d/
}

do_install_append_broadband() {
    install -m 0644 ${UNPACKDIR}/conf/broadband.conf ${D}${systemd_unitdir}/system/meminsight-runner.service.d/

    if ${@bb.utils.contains('DISTRO_FEATURES', 'enable_xmeminsight', 'true', 'false', d)}; then
        install -m 0644 ${UNPACKDIR}/conf/broadband-path.conf ${D}${systemd_unitdir}/system/meminsight-runner.path.d/
    else
        install -m 0644 ${UNPACKDIR}/conf/broadband-rdm-path.conf ${D}${systemd_unitdir}/system/meminsight-runner.path.d/

        install -d ${D}/etc/rdm/post-services
        install -m 0755 ${UNPACKDIR}/start_meminsight.sh ${D}/etc/rdm/post-services/start_meminsight.sh
    fi

    install -d ${D}${base_libdir}/rdk
    install -m 0755 ${UNPACKDIR}/upload_MemReports.sh ${D}${base_libdir}/rdk/upload_MemReports.sh
}

SYSTEMD_SERVICE_${PN} = "meminsight-runner.path meminsight-upload.path"

FILES_${PN} += "${bindir}/meminsight"

FILES_${PN} += "${systemd_unitdir}/system/meminsight-runner.service"
FILES_${PN} += "${systemd_unitdir}/system/meminsight-runner.path"

FILES_${PN} += "${systemd_unitdir}/system/meminsight-upload.service"
FILES_${PN} += "${systemd_unitdir}/system/meminsight-upload.path"

FILES_${PN} += "${systemd_unitdir}/system/meminsight-runner.service.d/*.conf"
FILES_${PN} += "${systemd_unitdir}/system/meminsight-runner.path.d/*.conf"

FILES_${PN}_append_broadband = " /lib/rdk/upload_MemReports.sh"
FILES_${PN}_append_wrynose = " ${systemd_unitdir}/system/meminsight-runner.service ${systemd_unitdir}/system/meminsight-runner.path ${systemd_unitdir}/system/meminsight-upload.service ${systemd_unitdir}/system/meminsight-upload.path ${systemd_unitdir}/system/meminsight-runner.service.d/*.conf ${systemd_unitdir}/system/meminsight-runner.path.d/*.conf ${base_libdir}/rdk/upload_MemReports.sh"
