DESCRIPTION = "CPU Proc Analyzer"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=175792518e4ac015ab6696d16c4f607e"

SRC_URI = "${CMF_GITHUB_ROOT}/cpuprocanalyzer;protocol=https;nobranch=1"

SRCREV = "718897fdd0f89f1f50271e2ca6226507739ca461"
PV = "1.0.0"

S = "${RDK_GITDIR}"

DEPENDS = "rdk-logger cimplog"
RDEPENDS_${PN} = "rdk-logger"

do_configure_prepend_wrynose() {
        sed -i 's/struct cn_msg cn_message;/struct { struct { __u32 idx; __u32 val; } id; __u32 seq; __u32 ack; __u16 len; __u16 flags; } cn_message;/g' ${S}/cpuproc_analyzer.cpp
}

inherit autotools pkgconfig systemd coverity syslog-ng-config-gen logrotate
SYSLOG-NG_FILTER = "cpuprocanalyzer"
SYSLOG-NG_SERVICE_cpuprocanalyzer = "cpuprocanalyzer.service"
SYSLOG-NG_DESTINATION_cpuprocanalyzer = "cpuprocanalyzer.log"
SYSLOG-NG_LOGRATE_cpuprocanalyzer = "low"

LOGROTATE_NAME="cpuprocanalyzer"
LOGROTATE_LOGNAME_cpuprocanalyzer="cpuprocanalyzer.log"
#HDD_ENABLE
LOGROTATE_SIZE_cpuprocanalyzer="128000"
LOGROTATE_ROTATION_cpuprocanalyzer="3"
#HDD_DISABLE
LOGROTATE_SIZE_MEM_cpuprocanalyzer="128000"
LOGROTATE_ROTATION_MEM_cpuprocanalyzer="3"

do_install_append() {
        install -d ${D}${systemd_unitdir}/system ${D}${sysconfdir}
        install -m 0644 ${S}/conf/cpuprocanalyzer.service ${D}${systemd_unitdir}/system
        install -m 0644 ${S}/conf/cpuprocanalyzer.path ${D}${systemd_unitdir}/system
        install -m 0644 ${S}/conf/procanalyzerconfig.ini ${D}/etc
}

do_install_append_broadband() {
        install -d ${D}${base_libdir}/rdk ${D}{sysconfdir}
        install -m 0755 ${S}/conf/RunCPUProcAnalyzer.sh ${D}${base_libdir}/rdk
}

#SYSTEMD_SERVICE:${PN}  = "cpuprocanalyzer.service"
SYSTEMD_SERVICE_${PN} += "cpuprocanalyzer.path"

FILES_${PN} += "${systemd_unitdir}/system/cpuprocanalyzer.service"
FILES_${PN} += "${systemd_unitdir}/system/cpuprocanalyzer.path"
FILES_${PN} += "/etc/procanalyzerconfig.ini"
FILES_${PN}_append_broadband = " ${base_libdir}/rdk/RunCPUProcAnalyzer.sh"
