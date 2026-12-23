SUMMARY = "Custom package group for OSS bits used in RDK-B"

LICENSE = "MIT"
LIC_FILES_CHKSUM = "file://${COMMON_LICENSE_DIR}/MIT;md5=0835ade698e0bcf8506ecda2f7b4f302"

PACKAGE_ARCH = "${TUNE_PKGARCH}"

inherit packagegroup

DEPENDS = "libnl"

PACKAGES = "\
    packagegroup-rdk-oss-broadband \
    "
# Opensource components used in RDK-B
RDEPENDS_packagegroup-rdk-oss-broadband = "\
    bridge-utils \
    curl \
    dibbler-client \
    dibbler-server \
    ${@bb.utils.contains_any("DISTRO_CODENAME", "kirkstone wrynose", "", "dhcp-client", d)} \
    ${@bb.utils.contains_any("DISTRO_CODENAME", "kirkstone wrynose", "", "dhcp-server",  d)} \
    ${@bb.utils.contains_any("DISTRO_CODENAME", "kirkstone wrynose", "",  "dhcp-server-config", d)} \
    dnsmasq \
    dropbear \
    expat \
    ez-ipupdate \
    fcgi \
    glib-2.0 \
    gnutls \
    ${@bb.utils.contains("DISTRO_FEATURES", "no_utopia_mcast", "", "igmpproxy", d)} \
    iksemel \
    iproute2 \
    iptables \
    jansson \
    jquery \
    libgcrypt \
    libgpg-error \
    libmtp \
    libnetfilter-queue \
    libnetfilter-conntrack \
    libnl \
    libpcre \
    libtinyxml \
    libupnp \
    libxml2 \
    ${@bb.utils.contains("DISTRO_FEATURES", "benchmark_enable", "", "lighttpd", d)} \
    log4c \
    logrotate \
    miniupnpd \
    mtd-utils-ubifs \
    neon \
    openssl \
    ${@bb.utils.contains("DISTRO_FEATURES", "webui_php", "php", "", d)} \
    ${@bb.utils.contains("DISTRO_FEATURES", "webui_php", "php-cli", "", d)} \
    ${@bb.utils.contains("DISTRO_FEATURES", "webui_php", "php-cgi", "", d)} \
    ${@bb.utils.contains("DISTRO_FEATURES", "bci", "php", "", d)} \
    ${@bb.utils.contains("DISTRO_FEATURES", "bci", "php-cli", "", d)} \
    ${@bb.utils.contains("DISTRO_FEATURES", "bci", "php-cgi", "", d)} \
    popt \
    ${@'' if bb.utils.contains('DISTRO_FEATURES', 'benchmark_enable', True, False, d) or d.getVar('DISTRO_CODENAME', True) == 'wrynose' else 'quagga'} \
    smartmontools \
    spawn-fcgi \
    ssmtp \
    ${@bb.utils.contains('MACHINEOVERRIDES', 'morty', 'wireless-tools', 'iw', d)} \
    yajl \
    zlib \
    smcroute \
    libsyswrapper \
    ${@bb.utils.contains("DISTRO_FEATURES", "safec", "safec", "" , d)} \
    ${@bb.utils.contains("DISTRO_FEATURES", "rdkb_cellular_manager", "libqmi", "" , d)} \
    "
DEPENDS += " libsyswrapper"

RDEPENDS_packagegroup-rdk-oss-broadband += " ${@bb.utils.contains('DISTRO_FEATURES', 'btr_hciadv', 'bleadvhci', '', d)}"
RDEPENDS_packagegroup-rdk-oss-broadband += " ${@bb.utils.contains('DISTRO_FEATURES', 'snmppa', 'net-snmp-client net-snmp-server net-snmp-mibs net-snmp-server-snmpd', '', d)}"
RDEPENDS_packagegroup-rdk-oss-broadband += " ${@bb.utils.contains('DISTRO_FEATURES', 'rdk-oss-ssa', 'rdk-oss-ssa ecryptfs-utils', '', d)}"
RDEPENDS_packagegroup-rdk-oss-broadband += " ${@bb.utils.contains('DISTRO_FEATURES', 'gateway_manager', ' rsync ', '', d)}"

RDEPENDS_packagegroup-rdk-oss-broadband += " ${@bb.utils.contains('DISTRO_FEATURES', 'dac', 'dobby', '', d)}"
RDEPENDS_packagegroup-rdk-oss-broadband += " ${@bb.utils.contains('DISTRO_FEATURES', 'dac', 'dsm', '', d)}"
RDEPENDS_packagegroup-rdk-oss-broadband += " ${@bb.utils.contains("DISTRO_FEATURES", "benchmark_enable", "broadcom-bdmfshell", "", d)}"

