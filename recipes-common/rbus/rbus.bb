SUMMARY = "rbus library component"

LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://LICENSE;md5=ed63516ecab9f06e324238dd2b259549"

SRC_URI = "git://github.com/rdkcentral/rbus.git;nobranch=1;branch=develop;protocol=https"
SRCREV = "5f74c2fbe0019781410be4b1160768adda96d1a4"
SRCREV_wrynose = "3ee1b58fd8d1f71b0fa824e55bb5182276f6e59c"
PV = "2.14.0"
PV_wrynose = "2.13.0"
PR = "r0"

S = "${RDK_GITDIR}"

inherit cmake systemd pkgconfig coverity syslog-ng-config-gen logrotate
CMAKE_POLICY_VERSION_MINIMUM = "3.5"
EXTRA_OECMAKE_append = " -DCMAKE_POLICY_VERSION_MINIMUM=3.5"
DEPENDS = "cjson msgpack-c rdk-logger linenoise"

do_configure_prepend_wrynose() {
   sed -i \
      -e '/add_dependencies(rtMessage cjson)/d' \
      -e '/add_dependencies(rtMessage rdklogger)/d' \
      -e '/add_dependencies(rtrouted breakpad)/d' \
      ${S}/src/rtmessage/CMakeLists.txt
   sed -i 's/NAMES msgpackc/NAMES msgpack-c msgpackc/' ${S}/cmake/Findmsgpack.cmake
   sed -i -E 's/^[[:space:]]*[[:alpha:]]*add_dependencies\(rbuscore.*$/add_dependencies(rbuscore rtMessage)/' ${S}/src/core/CMakeLists.txt
   sed -i -E 's/^[[:space:]]*[[:alpha:]]*add_dependencies\(rbuscli.*$/add_dependencies(rbuscli rbus)/' ${S}/utils/rbuscli/CMakeLists.txt
   sed -i -e 's/const const char \*tmpptr/const char *tmpptr/' -e 's/^[[:space:]]*char \*tmpptr = NULL;/                const char *tmpptr = NULL;/' ${S}/src/rbus/rbus.c
   sed -i -e 's/validate_and_execute_create_session_cmd (argc, argv)/validate_and_execute_create_session_cmd ()/' -e 's/validate_and_execute_get_session_cmd (argc, argv)/validate_and_execute_get_session_cmd ()/' ${S}/utils/rbuscli/rbuscli.c
}


#RDK Specific Enablements
EXTRA_OECMAKE += " -DCMAKE_BUILD_TYPE=Release "
EXTRA_OECMAKE += " -DMSG_ROUNDTRIP_TIME=ON -DENABLE_RDKLOGGER=ON"

#Gtest Specific Enablements
EXTRA_OECMAKE += " ${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', '-DENABLE_UNIT_TESTING=ON -DBUILD_RBUS_BENCHMARK_TEST=ON', '', d)}"
EXTRA_OECMAKE += " ${@bb.utils.contains('DISTRO_FEATURES', 'RBUS_ENABLE_TESTAPPS', '-DBUILD_RBUS_SAMPLE_APPS=ON -DBUILD_RBUS_TEST_APPS=ON ', '-DBUILD_RBUS_SAMPLE_APPS=OFF -DBUILD_RBUS_TEST_APPS=OFF', d)}"
DEPENDS_append = " ${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', ' gtest benchmark ', ' ', d)}"

#Dunfell Specific CFlags
CFLAGS_append = " -Wno-format-truncation "
CXXFLAGS_append = " -Wno-format-truncation "

SYSLOG-NG_FILTER = "rbus"
SYSLOG-NG_SERVICE_rbus = "rbus.service"
SYSLOG-NG_DESTINATION_rbus = "rtrouted.log"
SYSLOG-NG_LOGRATE_rbus = "medium"

LOGROTATE_NAME="rbus"
LOGROTATE_LOGNAME_rbus="rtrouted.log"
LOGROTATE_SIZE_rbus="1572864"
LOGROTATE_ROTATION_rbus="3"
LOGROTATE_SIZE_MEM_rbus="1572864"
LOGROTATE_ROTATION_MEM_rbus="3"

do_install_append() {
   install -d ${D}${systemd_unitdir}/system
   install -m 0644 ${S}/conf/rbus.service ${D}${systemd_unitdir}/system
   install -m 0644 ${S}/conf/rbus_session_mgr.service ${D}${systemd_unitdir}/system
}

do_install_append_broadband() {
   install -m 0755 ${S}/conf/rbus_log_capture.sh ${D}${bindir}/
   install -m 0644 ${S}/conf/rbus_log.service ${D}${systemd_unitdir}/system
   install -m 0644 ${S}/conf/rbus_monitor.path ${D}${systemd_unitdir}/system
   sed -i 's/PathExists/PathChanged/g' ${D}${systemd_unitdir}/system/rbus_monitor.path
   install -m 0644 ${S}/conf/rbus_monitor.service ${D}${systemd_unitdir}/system
}

do_install_append_hybrid() {
   install -D -m 0644 ${S}/conf/rbus_rdkv.conf ${D}${systemd_unitdir}/system/rbus.service.d/rbus_rdkv.conf
}

do_install_append_client() {
   install -D -m 0644 ${S}/conf/rbus_rdkv.conf ${D}${systemd_unitdir}/system/rbus.service.d/rbus_rdkv.conf
}

PACKAGES =+ "${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', '${PN}-gtest', '', d)}"

FILES_${PN}-gtest += "\
    ${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', '${bindir}/rbus_gtest.bin', '', d)} \
"

FILES_${PN} += "${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', '${bindir}/rbus_src_gcno.tar', '', d)}"


FILES_${PN} += "${systemd_unitdir}/system/*"
SYSTEMD_SERVICE_${PN} = "rbus.service"
SYSTEMD_SERVICE_${PN}_append = " rbus_session_mgr.service "
SYSTEMD_SERVICE_${PN}_append_broadband  = " rbus_monitor.service "
SYSTEMD_SERVICE_${PN}_append_broadband  = " rbus_monitor.path "
SYSTEMD_SERVICE_${PN}_append_broadband  = " rbus_log.service "

DOWNLOAD_APPS="${@bb.utils.contains('DISTRO_FEATURES', 'gtestapp', 'gtestapp-rbus', '', d)}"
inherit comcast-package-deploy
CUSTOM_PKG_EXTNS="gtest"
SKIP_MAIN_PKG="yes"
DOWNLOAD_ON_DEMAND="yes"

