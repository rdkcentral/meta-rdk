SUMMARY = "Dobby Thunder Plugin - allows containers to access Thunder via \
           JSON-RPC and generate security token"
LICENSE = "Apache-2.0"
LIC_FILES_CHKSUM = "file://${RDK_GITDIR}/LICENSE;md5=c466d4ab8a68655eb1edf0bf8c1a8fb8"

include dobby.inc

DEPENDS = "dobby wpeframework-clientlibraries"

S = "${RDK_GITDIR}"
OECMAKE_SOURCEPATH = "${S}/rdkPlugins/Thunder"

inherit pkgconfig cmake

CMAKE_POLICY_VERSION_MINIMUM = "3.5"

EXTRA_OECMAKE_append = " -DCMAKE_POLICY_VERSION_MINIMUM=3.5"

# Always build debug version for now
EXTRA_OECMAKE =  " -DCMAKE_BUILD_TYPE=Debug -DEXTERNAL_THUNDER_PLUGIN_BUILD=ON"

# Skip harmless QA issue caused by installing but not shipping buildtime cmake files
INSANE_SKIP_${PN} = "installed-vs-shipped"

# Ensure that the unversioned symlinks of libraries are kept (and don't generate a QA error)
INSANE_SKIP_${PN} += "dev-so"
SOLIBS = ".so"
FILES_SOLIBSDEV = ""

FILES_${PN} += "${libdir}/plugins/dobby/*.so*"

