TCLIBCAPPEND = ""
BB_DANGLINGAPPENDS_WARNONLY = "true"
DISTRO_FEATURES_BACKFILL_CONSIDERED = "pulseaudio gobject-introspection-data sysvinit ldconfig"
# Kirkstone has no UNPACKDIR: sources are unpacked directly into WORKDIR.
# Mapping it lets shared Wrynose-style recipes use ${UNPACKDIR} unchanged.
UNPACKDIR = "${WORKDIR}"
RDK_UNPACKDIR = "${WORKDIR}"
RDK_GITDIR = "${WORKDIR}/git"

INHERIT += "rdk-legacy-source-layout"

# native.bbclass clears MACHINEOVERRIDES (where :kirkstone comes from), so native
# recipes would skip the kirkstone/ patch directories. Add it to the file search path.
# This is a file-lookup path only, not a release token: kirkstone/ holds the original
# (pre-Wrynose) patches, which are the ones every legacy release, Dunfell included, needs.
FILESOVERRIDES_append = ":kirkstone"
