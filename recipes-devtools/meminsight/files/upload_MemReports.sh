#!/bin/sh
##########################################################################
# If not stated otherwise in this file or this component's LICENSE
# file the following copyright and licenses apply:
#
# Copyright 2025 RDK Management
#
# Licensed under the Apache License, Version 2.0 (the "License");
# you may not use this file except in compliance with the License.
# You may obtain a copy of the License at
#
# http://www.apache.org/licenses/LICENSE-2.0
#
# Unless required by applicable law or agreed to in writing, software
# distributed under the License is distributed on an "AS IS" BASIS,
# WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
# See the License for the specific language governing permissions and
# limitations under the License.
##########################################################################

PATH=/usr/sbin:/usr/bin:/sbin:/bin

SCRIPT_NAME="upload_MemReports.sh"
CONFIGSTORE_PATH="/tmp/.meminsight_configstore"
UPLOAD_TRIGGER_PATH="/tmp/.meminsight_upload"
LOCK_DIR="/tmp/.meminsight_upload.lock"
LOG_TAG="[MemInsight]"
LOG_FILE="/rdklogs/logs/meminsight.log"
RDK_LOGGER_PATH="/rdklogger"
MEMINSIGHT_INPROGRESS_FILE="/tmp/.meminsight_inprogress"
MIN_UPLOAD_INTERVAL=300

# Source RDK utilities: provides getWanInterfaceName (reads /etc/waninfo.sh internally)
if [ -f /lib/rdk/utils.sh ]; then
    . /lib/rdk/utils.sh
fi

# Source device properties: provides BOX_TYPE, WAN0_IS_DUMMY, UseLANIFIPV6 etc.
if [ -f /etc/device.properties ]; then
    . /etc/device.properties
fi

# mTLS client certificate injection (may redefine exec_curl_mtls or set cert env vars).
# Sourced once at startup — same pattern as uploadRDKBLogs.sh.
if [ -f /lib/rdk/exec_curl_mtls.sh ]; then
    . /lib/rdk/exec_curl_mtls.sh
fi

# OCSP stapling — set once at startup, same as uploadRDKBLogs.sh.
CERT_STATUS=""
if [ -f /tmp/.EnableOCSPStapling ] || [ -f /tmp/.EnableOCSPCA ]; then
    CERT_STATUS="--cert-status"
fi

# Default values (overridden from configstore)
RUN_ID=""
UPLOAD_ENABLED=false
UPLOAD_INTERVAL=0
UPLOAD_URL=""
OUTPUT_FORMAT="CSV"
RUN_ITERATIONS=0
RUN_UPTIME="0"
OUTPUT_DIR="/tmp/meminsight/"
STAGING_DIR=""

##############################################################################
# Utilities
##############################################################################

# Log a message with the standard tag prefix.
# Parameters: $* - message text
log() {
    echo "$(/bin/timestamp): $LOG_TAG $*" >> "$LOG_FILE"
}

# Execute a command at lowest I/O and CPU priority.
# Tests ionice -c3 support first; falls back to nice-only if unsupported.
# The command is never executed twice — ionice capability is tested separately.
# Parameters: $* - command and arguments to run
# Returns: exit code of the executed command
run_low_priority() {
    if ionice -c3 true >/dev/null 2>&1; then
        ionice -c3 nice -n 19 "$@"
    else
        nice -n 19 "$@"
    fi
}

##############################################################################
# Lock management
##############################################################################

# Remove the lock directory created by acquire_lock().
# Registered via trap — runs automatically on EXIT, INT, or TERM.
cleanup_lock() {
    rmdir "$LOCK_DIR" >/dev/null 2>&1 || true
}

# Remove the upload trigger file so the systemd path unit does not
# immediately re-trigger the service after a graceful exit.
cleanup_upload_trigger() {
    rm -f "$UPLOAD_TRIGGER_PATH" >/dev/null 2>&1 || true
}

# Acquire an exclusive instance lock via atomic mkdir.
# Registers cleanup_lock via trap so the lock is always released on exit.
# Exits with code 0 (not an error) if another instance already holds the lock.
acquire_lock() {
    if ! mkdir "$LOCK_DIR" >/dev/null 2>&1; then
        log "Another upload instance is already running; exiting."
        exit 0
    fi
    trap cleanup_lock EXIT INT TERM
}

##############################################################################
# Device identity
##############################################################################

# Return the MAC address of the primary network interface, uppercase, no colons.
# Tries getMacAddressOnly first, then /sys/class/net, then returns "UNKNOWNMAC".
get_mac_address() {
    if command -v getMacAddressOnly >/dev/null 2>&1; then
        getMacAddressOnly 2>/dev/null | tr -d ':' | tr '[:lower:]' '[:upper:]'
        return
    fi
    for f in /sys/class/net/*/address; do
        [ -f "$f" ] || continue
        case "$f" in */lo/*) continue ;; esac
        mac="$(cat "$f" 2>/dev/null | tr -d ':' | tr '[:lower:]' '[:upper:]')"
        [ -n "$mac" ] && echo "$mac" && return
    done
    echo "UNKNOWNMAC"
}

##############################################################################
# Configuration
##############################################################################
load_configstore() {
    RUN_ID=""
    UPLOAD_ENABLED=false
    UPLOAD_INTERVAL=0
    UPLOAD_URL=""
    OUTPUT_FORMAT="CSV"
    RUN_ITERATIONS=0
    RUN_UPTIME="0"
    OUTPUT_DIR="/tmp/meminsight/"

    if [ ! -f "$UPLOAD_TRIGGER_PATH" ]; then
        log "Upload handoff marker not found at $UPLOAD_TRIGGER_PATH; using built-in defaults."
        return 1
    fi

    while IFS='=' read -r key value; do
        case "$key" in \#*|'') continue ;; esac
        case "$key" in
            CONFIGSTORE_PATH) [ -n "$value" ] && CONFIGSTORE_PATH="$value" ;;
            RUN_ID)           RUN_ID="$value" ;;
            UPLOAD_ENABLED)   case "$value" in 1|[Tt][Rr][Uu][Ee]) UPLOAD_ENABLED=true ;; *) UPLOAD_ENABLED=false ;; esac ;;
            UPLOAD_INTERVAL)  UPLOAD_INTERVAL="$value" ;;
        esac
    done < "$UPLOAD_TRIGGER_PATH"

    log "Upload handoff loaded: RUN_ID=$RUN_ID UPLOAD_ENABLED=$UPLOAD_ENABLED UPLOAD_INTERVAL=${UPLOAD_INTERVAL}s CONFIGSTORE_PATH=$CONFIGSTORE_PATH"

    if [ ! -f "$CONFIGSTORE_PATH" ]; then
        log "Configstore not found at $CONFIGSTORE_PATH; using built-in defaults."
        return 1
    fi
    
    while IFS='=' read -r key value; do
        case "$key" in \#*|'') continue ;; esac
        case "$key" in
            RUN_ID)          RUN_ID="$value" ;;
            OUTPUT_DIR)      OUTPUT_DIR="$value" ;;
            UPLOAD_ENABLED)  [ "$value" = "1" ] && UPLOAD_ENABLED=true || UPLOAD_ENABLED=false ;;
            UPLOAD_URL)      UPLOAD_URL="$value" ;;
            OUTPUT_FORMAT)   OUTPUT_FORMAT="$value" ;;
            OUTPUT_DIR)      [ -n "$value" ] && OUTPUT_DIR="$value" ;;
            RUN_ITERATIONS)  RUN_ITERATIONS="$value" ;;
            UPTIME)          RUN_UPTIME="$value" ;;
            UPLOAD_INTERVAL) case "$value" in ''|0|*[!0-9]*) ;; *) UPLOAD_INTERVAL="$value" ;; esac ;;
        esac
    done < "$CONFIGSTORE_PATH"

    log "Configstore loaded: RUN_ID=$RUN_ID UPLOAD_ENABLED=$UPLOAD_ENABLED OUTPUT_DIR=$OUTPUT_DIR OUTPUT_FORMAT=$OUTPUT_FORMAT RUN_ITERATIONS=$RUN_ITERATIONS UPLOAD_INTERVAL=${UPLOAD_INTERVAL}s UPLOAD_URL=${UPLOAD_URL:-<empty>}"
    return 0
}

##############################################################################
# Run-state helpers
##############################################################################

# Check whether the meminsight process is currently running.
# Used to decide whether the upload loop should exit after this cycle.
# Returns: 0 (true) if meminsight process found, 1 (false) otherwise
is_meminsight_running() {
    pidof meminsight >/dev/null 2>&1
}

# Check whether a meminsight capture iteration is currently being written.
# Relies on the .meminsight_inprogress marker created at run start and
# removed just before the last iteration file is closed.
# Used exclusively to decide which iteration to exclude from the upload set.
# Returns: 0 (true) if marker exists, 1 (false) otherwise
is_capture_in_progress() {
    [ -f "$MEMINSIGHT_INPROGRESS_FILE" ]
}

# Return the highest iteration number present in OUTPUT_DIR.
# Used to identify which iter files may still be open for writing.
# Returns: integer >= 0, or -1 if no iteration files are found
get_highest_iteration() {
    max_iter=-1
    for f in $(find "$OUTPUT_DIR" -maxdepth 1 -type f \( -name '*.csv' -o -name '*.json' \) 2>/dev/null); do
        bname="$(basename "$f")"
        iter="$(echo "$bname" | sed -n 's/.*_iter\([0-9][0-9]*\)_.*/\1/p')"
        [ -z "$iter" ] && iter="$(echo "$bname" | sed -n 's/.*_iter\([0-9][0-9]*\)\..*/\1/p')"
        if [ -n "$iter" ] && [ "$iter" -gt "$max_iter" ]; then
            max_iter="$iter"
        fi
    done
    echo "$max_iter"
}

# Build the set of report files eligible for upload in this cycle.
#
# If /tmp/.meminsight_inprogress exists (active write in progress):
#   All .csv/.json in OUTPUT_DIR EXCEPT files belonging to the highest
#   iteration number (which may still be open for writing).
#
# If /tmp/.meminsight_inprogress is absent (no active write):
#   All .csv/.json in OUTPUT_DIR with no exclusions (full drain).
#
# Returns: newline-separated list of absolute paths, or empty string
build_upload_set() {
    case "$(echo "$OUTPUT_FORMAT" | tr '[:lower:]' '[:upper:]')" in
        CSV)  report_pattern="*.csv" ;;
        JSON|T2) report_pattern="*.json" ;;
        *) report_pattern="*.csv" ;;
    esac
    all_files="$(find "$OUTPUT_DIR" -maxdepth 1 -type f -name "$report_pattern" 2>/dev/null)"
    [ -z "$all_files" ] && return 0

    if is_capture_in_progress; then
        max_iter="$(get_highest_iteration)"
        for f in $all_files; do
            bname="$(basename "$f")"
            iter="$(echo "$bname" | sed -n 's/.*_iter\([0-9][0-9]*\)_.*/\1/p')"
            [ -z "$iter" ] && iter="$(echo "$bname" | sed -n 's/.*_iter\([0-9][0-9]*\)\..*/\1/p')"
            if [ -n "$iter" ] && [ "$iter" -eq "$max_iter" ]; then
                log "Skipping active iter${max_iter}: $(basename "$f")"
                continue
            fi
            echo "$f"
        done
    else
        echo "$all_files"
    fi
}

##############################################################################
# Upload
##############################################################################

# Perform a two-step mTLS upload matching the RDK log upload mechanism:
#   Step 1: POST filename= via exec_curl_mtls() (device P12 cert auth) → presigned S3 URL.
#   Step 2: PUT the archive directly to that presigned URL.
# exec_curl_mtls() is sourced at startup; it injects the device cert via GetConfigFile.
# Parameters: $1 - archive path, $2 - upload URL (S3.cgi endpoint)
# Returns: 0 on successful PUT (HTTP 200/302), 1 on any failure
perform_upload() {
    file="$1"
    url="$2"
    if [ -z "$url" ]; then
        log "Upload URL not configured; archive kept locally."
        return 1
    fi
    filename="$(basename "$file")"
    log "Uploading $filename → $url"
    # Bind to WAN interface — getWanInterfaceName sourced from /lib/rdk/utils.sh.
    # Refreshed per upload in case interface changes, same as uploadRDKBLogs.sh.
    WAN_INTERFACE="$(getWanInterfaceName 2>/dev/null)"
    wan_opt=""
    [ -n "$WAN_INTERFACE" ] && wan_opt="--interface $WAN_INTERFACE"
    # Force IPv4 if no global IPv6 address on WAN interface.
    # Mirrors the addr_type logic in uploadRDKBLogs.sh HttpLogUpload().
    addr_type=""
    if [ "x$BOX_TYPE" = "xHUB4" ] || [ "x$BOX_TYPE" = "xSR300" ] || \
       [ "x$BOX_TYPE" = "xSR213" ] || [ "x$BOX_TYPE" = "xSE501" ] || \
       [ "x$BOX_TYPE" = "xWNXL11BWL" ] || [ "$UseLANIFIPV6" = "true" ]; then
        CURRENT_WAN_IPV6_STATUS="$(sysevent get ipv6_connection_state 2>/dev/null)"
        if [ "xup" = "x$CURRENT_WAN_IPV6_STATUS" ]; then
            [ "x$(ifconfig "$HUB4_IPV6_INTERFACE" 2>/dev/null | grep Global | awk '/inet6/{print $3}' | cut -d'/' -f1)" != "x" ] || addr_type="-4"
        else
            [ "x$(ifconfig "$WAN_INTERFACE" 2>/dev/null | grep inet6 | grep -i Global)" != "x" ] || addr_type="-4"
        fi
    else
        [ "x$(ifconfig "$WAN_INTERFACE" 2>/dev/null | grep inet6 | grep -i Global)" != "x" ] || addr_type="-4"
    fi
    FQDN="$(echo "$url" | awk -F/ '{print $3}')"
    # HTTP_CODE: global file path written by exec_curl_mtls() via "> $HTTP_CODE" redirect.
    # Must be set before calling exec_curl_mtls() — the function references it as a global.
    # OutputFile: receives the response body (presigned S3 URL) via -o in CURL_ARGS.
    # Matches the HTTP_CODE + OutputFile='/tmp/httpresult.txt' pattern in uploadRDKBLogs.sh.
    HTTP_CODE="/tmp/.meminsight_curlcode_$$.txt"
    OutputFile="/tmp/.meminsight_curlresp_$$.txt"
    log "Step 1: POST filename=$filename to $url (WAN=$WAN_INTERFACE addr=$addr_type)"
    log "Step 1: mTLS cert details → /rdklogs/logs/Curlmtlslog.txt.0"
    # ── Step 1: POST via exec_curl_mtls() with device P12 cert ───────────────
    # CURL_ARGS matches useDirectRequest() in uploadRDKBLogs.sh:
    #   -w '%{http_code}\n'  → http_code written to stdout, redirected to HTTP_CODE
    #   -o "$OutputFile"     → response body (presigned S3 URL) written to OutputFile
    CURL_ARGS="--tlsv1.2 -w '%{http_code}\n' -d \"filename=$filename\" -o \"$OutputFile\" $wan_opt $addr_type $CERT_STATUS --connect-timeout 30 -m 30 \"$url\""
    ret=$(exec_curl_mtls "$CURL_ARGS" "MemInsightUL" "$FQDN")
    http_code=0
    [ -f "$HTTP_CODE" ] && http_code="$(awk '{print $1}' "$HTTP_CODE")"
    log "Step 1: exec_curl_mtls TLSRet=$ret http_code=$http_code"
    if [ "$http_code" != "200" ] && [ "$http_code" != "302" ]; then
        log "Step 1 FAILED (HTTP $http_code); could not obtain presigned URL."
        rm -f "$HTTP_CODE" "$OutputFile"
        return 1
    fi
    log "Step 1 succeeded (HTTP $http_code); reading presigned URL from server response."
    # Read presigned URL — matches Key=$(awk -F\" '{print $0}' $OutputFile) in uploadRDKBLogs.sh.
    presigned_url="$(awk '{print $0}' "$OutputFile" 2>/dev/null)"
    rm -f "$OutputFile"
    if [ -z "$presigned_url" ]; then
        log "Step 1: server returned empty presigned URL."
        rm -f "$HTTP_CODE"
        return 1
    fi
    # Force https if http — RDKB-13142, same fix as uploadRDKBLogs.sh.
    if echo "$presigned_url" | tr '[:upper:]' '[:lower:]' | grep -q 'http://'; then
        log "Step 2: presigned URL uses http; forcing https (RDKB-13142)"
        presigned_url="$(echo "$presigned_url" | sed -e 's#http://#https://#g' -e 's#:80/#:443/#')"
    fi
    presigned_url_log="$(echo "$presigned_url" | sed 's/\.tgz?.*/\.tgz?<Hidden_Credentials>/g')"
    log "Step 1: presigned URL = $presigned_url_log"
    # ── Step 2: PUT archive to presigned S3 URL ───────────────────────────────
    # Direct eval — no device cert needed; AWS credentials are embedded in the URL.
    # Matches the 200-case CURL_CMD + "eval $CURL_CMD > $HTTP_CODE" in uploadRDKBLogs.sh.
    log "Step 2: PUT $filename → $presigned_url_log"
    CURL_CMD="nice -n 20 curl --tlsv1.2 -w '%{http_code}\n' -T \"$file\" -o /dev/null $wan_opt $addr_type $CERT_STATUS --connect-timeout 30 -m 30 \"$presigned_url\""
    eval $CURL_CMD > "$HTTP_CODE" 2>>"$LOG_FILE"
    curl_ret=$?
    http_code=0
    [ -f "$HTTP_CODE" ] && http_code="$(awk '{print $0}' "$HTTP_CODE")"
    rm -f "$HTTP_CODE"
    log "Step 2: curl exit=$curl_ret http_code=$http_code"
    case "$http_code" in
        200|302) log "Step 2 succeeded (HTTP $http_code); upload complete."; return 0 ;;
        *)       log "Step 2 FAILED (HTTP $http_code); PUT to presigned URL failed."; return 1 ;;
    esac
}

# Select the device certificate and passphrase file for T2 uploads.
# Prefers the dynamic xPKI cert, falling back to the static one.
# Sets globals: T2_CERT_PATH, T2_PASS_FILE
# Returns: 0 when a certificate was found, 1 otherwise
resolve_device_cert() {
    T2_CERT_PATH=""
    T2_PASS_FILE=""
    for candidate in \
        "/opt/certs/devicecert_1.pk12:/tmp/.cfgDynamicxpki" \
        "/opt/certs/devicecert_2.pk12:/tmp/.cfgDynamicxpki" \
        "/nvram/certs/devicecert_1.pk12:/tmp/.cfgDynamicxpki" \
        "/nvram/certs/devicecert_2.pk12:/tmp/.cfgDynamicxpki" \
        "/etc/ssl/certs/staticXpkiCrt.pk12:/tmp/.cfgStaticxpki"
    do
        cert="${candidate%%:*}"
        pass="${candidate##*:}"
        if [ -f "$cert" ]; then
            T2_CERT_PATH="$cert"
            T2_PASS_FILE="$pass"
            return 0
        fi
    done
    return 1
}

# POST a single .t2.json report to the T2 endpoint using the mTLS pattern
# from meminsight's mi_upload_t2_files(): the cert passphrase is piped into
# curl via --config /dev/stdin so it never appears in the process table.
# Returns: 0 on HTTP 200/302, 1 otherwise
upload_t2_report() {
    report="$1"

    filename="$(basename "$report")"
    err_out="/tmp/.meminsight_t2err_$$.txt"

    http_code="$(/usr/bin/GetConfigFile "$T2_PASS_FILE" stdout 2>/dev/null |
        awk '{print "--pass " $0}' |
        curl --cert-type P12 --cert "$T2_CERT_PATH" --config /dev/stdin \
            --tlsv1.2 -H "Content-type: application/json" \
            -X POST -d @"$report" "$UPLOAD_URL" \
            $CERT_STATUS --connect-timeout 30 -m 30 \
            -w '%{http_code}' -s -o /dev/null 2>"$err_out")"

    case "$http_code" in
        200|302)
            log "Upload: $filename -> HTTP $http_code"
            rm -f "$err_out"
            return 0
            ;;
    esac

    log "Upload: $filename -> HTTP ${http_code:-0}; retaining for retry."
    [ -s "$err_out" ] && log "Upload: curl stderr: $(head -n 1 "$err_out")"
    rm -f "$err_out"
    return 1
}

# Upload each eligible .t2.json report individually, deleting the ones the
# server accepts. Mirrors meminsight's per-file T2 upload behaviour.
# Parameters: $1 - newline-separated list of report paths
# Returns: 0 if every file uploaded, 1 if any failed or upload was not possible
process_t2_report() {
    files="$1"

    if [ -z "$UPLOAD_URL" ]; then
        log "WARNING: OUTPUT_FORMAT=$OUTPUT_FORMAT has no UPLOAD_URL; skipping upload."
        return 1
    fi

    # Reject characters that could break shell quoting in the curl invocation.
    if printf '%s' "$UPLOAD_URL" | grep -q '[]["`$\\'"'"']'; then
        log "Invalid characters in upload URL; skipping upload."
        return 1
    fi

    if ! resolve_device_cert; then
        log "No device certificate available; skipping upload."
        return 1
    fi

    log "Upload: using cert $T2_CERT_PATH (pass via $T2_PASS_FILE) -> $UPLOAD_URL"

    uploaded=0
    found=0
    for report in $files; do
        [ -r "$report" ] || continue
        found=$((found + 1))
        if upload_t2_report "$report"; then
            uploaded=$((uploaded + 1))
            rm -f "$report"
        fi
    done

    log "Upload: $uploaded/$found file(s) uploaded to $UPLOAD_URL"
    [ "$found" -gt 0 ] && [ "$uploaded" -eq "$found" ]
}

# Enforce the five-minute floor and the configured upload window.
upload_window_open() {
    case "$UPLOAD_INTERVAL" in
        ''|*[!0-9]*) UPLOAD_INTERVAL=0 ;;
    esac
    # Guard against MIN_UPLOAD_INTERVAL being clobbered by sourced device files.
    case "$MIN_UPLOAD_INTERVAL" in
        ''|*[!0-9]*) MIN_UPLOAD_INTERVAL=300 ;;
    esac
    if [ "$UPLOAD_INTERVAL" -lt "$MIN_UPLOAD_INTERVAL" ]; then
        log "Upload interval ${UPLOAD_INTERVAL}s is below the minimum; defaulting to ${MIN_UPLOAD_INTERVAL}s."
        UPLOAD_INTERVAL="$MIN_UPLOAD_INTERVAL"
    fi

    case "$RUN_ITERATIONS" in
        ''|*[!0-9]*) RUN_ITERATIONS=0 ;;
    esac
    stop_seconds=$((UPLOAD_INTERVAL * RUN_ITERATIONS))
    run_start="${RUN_UPTIME%%.*}"
    case "$run_start" in ''|*[!0-9]*) run_start=0 ;; esac
    current_uptime="$(awk '{print int($1)}' /proc/uptime 2>/dev/null || echo 0)"
    case "$current_uptime" in ''|*[!0-9]*) current_uptime=0 ;; esac
    elapsed=$((current_uptime - run_start))

    # Belt-and-suspenders: guarantee numeric operands even if the above ever yields empty.
    case "$stop_seconds" in ''|*[!0-9-]*) stop_seconds=0 ;; esac
    case "$elapsed" in ''|*[!0-9-]*) elapsed=0 ;; esac

    log "Upload window: elapsed=${elapsed}s boundary=${stop_seconds}s (interval=${UPLOAD_INTERVAL}s iterations=${RUN_ITERATIONS})."
    if [ "$stop_seconds" -gt 0 ] && [ "$elapsed" -gt "$stop_seconds" ]; then
        log "Upload window closed; skipping upload cycle."
        return 1
    fi
    return 0
}
##############################################################################
# Per-cycle orchestration
##############################################################################

# Execute one upload cycle.
#
# RUNNING MODE (meminsight process alive — pidof meminsight succeeds):
#   1. Check OUTPUT_DIR exists; if not, log and return 0 (retry next cycle).
#   2. Build upload set — skip files belonging to highest iteration if
#      /tmp/.meminsight_inprogress marker is present (active write guard).
#   3. If nothing eligible → log and return 0 (sleep and retry).
#   4. mkdir -p STAGING_DIR.
#   5. tar eligible files from OUTPUT_DIR into STAGING_DIR/archive.tar.gz.
#      tar failure → rm partial archive, source files stay, return 0 (retry).
#   6. Upload archive.
#      Success → rm archive from STAGING_DIR + rm uploaded source files from OUTPUT_DIR.
#      Failure → rm archive from STAGING_DIR only; source files stay for next retry.
#   7. Always return 0 → main loop sleeps and retries.
#
# DRAIN MODE (meminsight process gone — pidof meminsight fails):
#   1. Check OUTPUT_DIR exists; if not, return 1 (exit).
#   2. Build upload set — no exclusions (full drain).
#   3. If nothing present → log "nothing to do" and return 1 (exit).
#   4. mkdir -p STAGING_DIR.
#   5. tar all eligible files into STAGING_DIR/archive.tar.gz.
#      tar failure → rm partial archive, log leftover filenames, return 1 (exit).
#   6. Upload archive.
#      Success → rm archive + rm uploaded source files, return 1 (exit cleanly).
#      Failure → rm archive only, log leftover filenames, return 1 (exit).
#   7. Always return 1 → main loop exits after this cycle.
#
# Return values:
#   0 = meminsight still running, keep looping
#   1 = meminsight not running, exit loop after this cycle
upload_cycle() {
    meminsight_running=false
    is_meminsight_running && meminsight_running=true

    # ── Check output directory ────────────────────────────────────────────────
    if [ ! -d "$OUTPUT_DIR" ]; then
        log "Output directory $OUTPUT_DIR not found; skipping cycle."
        $meminsight_running && return 0 || return 1
    fi

    # ── Build eligible file set ───────────────────────────────────────────────
    selected_files="$(build_upload_set)"

    if [ -z "$selected_files" ]; then
        if $meminsight_running; then
            log "No eligible reports yet (highest iteration excluded or none present); will retry after sleep."
            return 0
        else
            log "No reports found in $OUTPUT_DIR; nothing to upload."
            return 1
        fi
    fi

    # ── T2 uploads post each report directly; no archive or staging ──────────
    case "$(echo "$OUTPUT_FORMAT" | tr '[:lower:]' '[:upper:]')" in
        JSON|T2)
            if process_t2_report "$selected_files"; then
                log "Upload successful; uploaded reports removed from $OUTPUT_DIR."
            else
                log "Upload incomplete; remaining reports retained in $OUTPUT_DIR for retry."
                if ! $meminsight_running; then
                    log "Leftover reports (not uploaded):$(build_upload_set)"
                fi
            fi
            $meminsight_running && return 0 || return 1
            ;;
    esac

    # ── Ensure staging directory exists ──────────────────────────────────────
    if ! mkdir -p "$STAGING_DIR" 2>/dev/null; then
        log "ERROR: Cannot create staging directory $STAGING_DIR"
        $meminsight_running && return 0 || return 1
    fi

    # ── Create archive in STAGING_DIR; source files remain in OUTPUT_DIR ─────
    # Archive name encodes MAC, UTC timestamp, and RUN_ID for traceability.
    mac="$(get_mac_address)"
    timestamp="$(date -u +%Y%m%d-%H%M%S)"
    archive_path="${STAGING_DIR}/${mac}_${timestamp}_${RUN_ID}_meminsight.tgz"

    # Collect basenames; cd to OUTPUT_DIR so archive paths are clean (no leading dirs).
    rel_files=""
    for f in $selected_files; do
        rel_files="$rel_files $(basename "$f")"
    done

    if ! (cd "$OUTPUT_DIR" && run_low_priority tar -czf "$archive_path" $rel_files); then
        log "tar failed; removing partial archive. Source reports untouched in $OUTPUT_DIR."
        rm -f "$archive_path"
        if $meminsight_running; then
            log "Will retry on next cycle."
            return 0
        else
            log "Leftover reports (not uploaded):$selected_files"
            return 1
        fi
    fi

    log "Archive created: $(basename "$archive_path") ($(du -sh "$archive_path" 2>/dev/null | awk '{print $1}'))"

    # ── Resolve upload URL ────────────────────────────────────────────────────
    URL=""
    if [ -f "$RDK_LOGGER_PATH/logUpload_default_params.sh" ]; then
        . "$RDK_LOGGER_PATH/logUpload_default_params.sh" 2>/dev/null
    fi

    # ── Upload ────────────────────────────────────────────────────────────────
    upload_success=false
    case "$(echo "$OUTPUT_FORMAT" | tr '[:lower:]' '[:upper:]')" in
        CSV)
            perform_upload "$archive_path" "$HTTP_UPLOAD_LINK" && upload_success=true
            ;;
        *)
            log "WARNING: Unsupported OUTPUT_FORMAT=$OUTPUT_FORMAT; retaining reports."
            ;;
    esac

    if $upload_success; then
        rm -f "$archive_path"
        for f in $selected_files; do rm -f "$f"; done
        log "Upload successful; archive and source reports removed from $OUTPUT_DIR."
    else
        rm -f "$archive_path"
        log "Upload failed; archive removed. Source reports retained in $OUTPUT_DIR for retry."
        if ! $meminsight_running; then
            log "Leftover reports (not uploaded):$selected_files"
        fi
    fi

    $meminsight_running && return 0 || return 1
}

##############################################################################
# Entry point
##############################################################################

# Compute an MD5 hash of the configstore file for change detection.
# Returns: hex digest string, or empty string if the file is absent/unreadable.
configstore_hash() {
    md5sum "$CONFIGSTORE_PATH" 2>/dev/null | awk '{print $1}'
}

# Main control loop.
#
# Flow:
#   acquire lock → load config → snapshot hash → validate → loop {
#       sleep → check hash → reload if changed → upload_cycle } → exit
#
# Configstore hash check: after each sleep, md5sum of CONFIGSTORE_PATH is
# compared to the value snapshotted at the previous load.  If meminsight
# restarted (new RUN_ID, different OUTPUT_DIR, changed interval) the hash
# will differ and load_configstore() is called again before the upload cycle.
#
# The loop continues as long as upload_cycle returns 0 (meminsight is running).
# When upload_cycle returns 1 (meminsight has exited), the loop breaks and the
# script exits cleanly, removing the upload trigger file to prevent the systemd
# path unit from immediately re-triggering.
main() {
    if [ ! -e "$UPLOAD_TRIGGER_PATH" ]; then
        log "Upload trigger not found at $UPLOAD_TRIGGER_PATH; upload is disabled."
        exit 0
    fi

    log "Upload trigger detected at $UPLOAD_TRIGGER_PATH."
    acquire_lock
    
    if ! load_configstore; then
        log "Upload handoff/configstore could not be loaded; exiting."
        cleanup_upload_trigger
        exit 1
    fi

    if ! $UPLOAD_ENABLED; then
        log "Upload not enabled per handoff; exiting."
        cleanup_upload_trigger
        exit 0
    fi

    upload_window_open || {
        cleanup_upload_trigger
        exit 0
    }

    # Strip trailing slash before appending _staging suffix
    STAGING_DIR="${OUTPUT_DIR%/}_staging"

    # Snapshot configstore hash so we can detect if meminsight restarts and
    # writes a new RUN_ID (or changed OUTPUT_DIR / interval) while we sleep.
    last_hash="$(configstore_hash)"

    if upload_window_open; then
        log "Upload service started: interval=${UPLOAD_INTERVAL}s output=$OUTPUT_DIR staging=$STAGING_DIR hash=$last_hash"

        while true; do
            log "Sleeping ${UPLOAD_INTERVAL}s until next upload cycle..."
            sleep "$UPLOAD_INTERVAL"

            # ── Configstore change detection ──────────────────────────────────
            # Meminsight may have crashed and restarted with a new RUN_ID, a
            # different OUTPUT_DIR, or a different interval since we last slept.
            # Reload whenever the file content has changed.
            current_hash="$(configstore_hash)"
            if [ -n "$current_hash" ] && [ "$current_hash" != "$last_hash" ]; then
                log "Configstore changed (hash $last_hash → $current_hash); reloading."
                load_configstore
                last_hash="$(configstore_hash)"
                STAGING_DIR="${OUTPUT_DIR%/}_staging"
                log "Config reloaded: interval=${UPLOAD_INTERVAL}s output=$OUTPUT_DIR staging=$STAGING_DIR"
            fi

            # The cutoff must never skip completed reports: drain once, then stop.
            if ! upload_window_open; then
                log "Upload window closed; performing final drain before exit."
                upload_cycle || break
            fi
            upload_cycle || break
        done
    else
        log "Upload window already closed at startup; performing final drain before exit."
        upload_cycle
    fi

    # ── Exit phase ─────────────────────────────────────────────────────────────
    log "Upload service exiting."
    rm -f "$STAGING_DIR"/*.tgz 2>/dev/null           # remove any stale archives
    rmdir "$STAGING_DIR" >/dev/null 2>&1 || true  # remove dir only if now empty
    cleanup_upload_trigger                         # rm /tmp/.meminsight_upload

    exit 0
}

main "$@"
