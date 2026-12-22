PACKAGECONFIG_remove_kirkstone = "gnutls"
PACKAGECONFIG_class-native_remove_kirkstone = "gnutls"
PACKAGECONFIG_append_kirkstone = " openssl"
PACKAGECONFIG_class-native_append_kirkstone = " openssl"

# Mirrored for wrynose: kirkstone switched neon's TLS backend from gnutls to
# openssl; no wrynose equivalent existed, so wrynose silently kept the OE
# default (gnutls). Ported for override parity (XD4-202/XD4-203).
PACKAGECONFIG_remove_wrynose = "gnutls"
PACKAGECONFIG_class-native_remove_wrynose = "gnutls"
PACKAGECONFIG_append_wrynose = " openssl"
PACKAGECONFIG_class-native_append_wrynose = " openssl"
