PREFERRED_VERSION_lighttpd = "1.4.45"
PREFERRED_VERSION_lighttpd_wrynose = "1.4.82"
PREFERRED_VERSION_smcroute = "2.0.0"
PREFERRED_VERSION_smcroute_wrynose = "2.5.7"
PREFERRED_VERSION_log4c = "1.2.3"
PREFERRED_VERSION_log4c_wrynose = "1.2.4"
BBMASK .= "|.*recipes-ccsp|.*recipes-rdkb|.*webpabroadband|.*netflix|.*cef|.*tdk-b"
BBMASK .= "|.meta-rdk-comcast/recipes-common/nvm-sqlite/nvm-sqlite.bb|.meta-rdk-comcast/recipes-common/rdkversion/rdkversion_1.0.bb"

# add rdkfwupgrader.bb to bbmask till such time that it supports video devices.
BBMASK .= "|.meta-rdk-comcast/recipes-extended/rdkfwupgrader/rdkfwupgrader.bb"

# Build flags to control default SecAPI engine for netflix component
DISTRO_FEATURES_append = " netflix_cryptanium"

DISTRO_FEATURES_append = " playreadycdmi_cryptanium"
DISTRO_FEATURES_append = " NEW_HTTP_SERVER_DISABLE"
