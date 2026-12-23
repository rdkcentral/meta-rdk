COMPATIBLE_HOST .= "|mips.*-linux"
FILESEXTRAPATHS_prepend := "${THISDIR}/${PN}:"
SRC_URI += " \
    file://configure_ac.patch \
    file://hotspot.patch \
    "
SRC_URI_append = " file://safe_compile_h.patch"
SRC_URI_remove_kirkstone = " file://safe_compile_h.patch"
SRC_URI_remove_wrynose = " file://safe_compile_h.patch"
EXTRA_OECONF_append = " --disable-wchar"

SRCREV_dunfell = "60786283fd61cd621a5d1df00e083a1c1e3cf52a"
SRCREV_morty = "60786283fd61cd621a5d1df00e083a1c1e3cf52a"

# Dunfell's safec 3.5.1 installs a versioned library (libsafec-3.5.1.so) and puts the
# headers in include/libsafec. The Kirkstone/Wrynose recipes shared through this layer
# link with -lsafec and use -I${STAGING_INCDIR}/safeclib. Provide those names in the
# sysroot only, so consumers build unchanged and no package content is altered.
SYSROOT_PREPROCESS_FUNCS_append_dunfell = " safec_dunfell_compat_links"
SYSROOT_PREPROCESS_FUNCS_append_morty = " safec_dunfell_compat_links"
safec_dunfell_compat_links() {
    if [ -e ${SYSROOT_DESTDIR}${libdir}/libsafec-3.5.1.so ]; then
        ln -snf libsafec-3.5.1.so ${SYSROOT_DESTDIR}${libdir}/libsafec.so
    fi
    if [ -d ${SYSROOT_DESTDIR}${includedir}/libsafec ]; then
        ln -snf libsafec ${SYSROOT_DESTDIR}${includedir}/safeclib
    fi
}
