# Collect evaluated recipe source and bbappend metadata for parity audits.

python do_print_src() {
    import os
    import re

    tmpdir = d.getVar("TMPDIR", True)
    details_dir = os.path.join(tmpdir, "recipedetails")
    os.makedirs(details_dir, exist_ok=True)

    pn = d.getVar("PN", True) or "unknown"
    pv = d.getVar("PV", True) or "unknown"
    pr = d.getVar("PR", True) or "unknown"
    pe = d.getVar("PE", True) or "0"
    package_arch = d.getVar("PACKAGE_ARCH", True) or "unknown"
    recipe_file = d.getVar("FILE", True) or d.getVar("BB_FILENAME", True) or "unknown"
    src_uri = sorted((d.getVar("SRC_URI", True) or "").split())
    included = (d.getVar("BBINCLUDED", True) or "").split()
    bbappends = sorted({path for path in included if path.endswith(".bbappend")})

    identity = "%s-%s-%s-%s" % (pn, pv, pr, package_arch)
    identity = re.sub(r"[^A-Za-z0-9_.+-]+", "_", identity)
    details_file = os.path.join(details_dir, identity)
    src_log = os.path.join(tmpdir, "src_uri_new.txt")
    append_log = os.path.join(tmpdir, "bbappend_names.txt")
    lock_path = os.path.join(tmpdir, ".print-src.lock")

    lines = [
        "%s:%s-%s-%s:%s" % (pn, pv, pr, pe, recipe_file),
        "%s:%s" % (pn, " ".join(src_uri)),
        "BBAPPENDS:%s" % (" ".join(bbappends) or "none"),
        "--------------------",
    ]
    detail_lines = [pn, pv, pr, package_arch, recipe_file, ""]
    detail_lines.extend(src_uri)
    detail_lines.extend(["", "BBAPPENDS:"])
    detail_lines.extend(bbappends or ["none"])

    lock = bb.utils.lockfile(lock_path)
    try:
        existing = []
        if os.path.exists(src_log):
            with open(src_log, "r") as stream:
                existing = stream.read().splitlines()
        record = lines[:-1]
        marker = "%s:%s-%s-%s:" % (pn, pv, pr, pe)
        filtered = []
        index = 0
        while index < len(existing):
            if existing[index].startswith(marker):
                index += 1
                while index < len(existing) and existing[index] != "--------------------":
                    index += 1
                if index < len(existing):
                    index += 1
                continue
            filtered.append(existing[index])
            index += 1
        filtered.extend(record)
        filtered.append(lines[-1])
        with open(src_log, "w") as stream:
            stream.write("\n".join(filtered) + "\n")

        append_records = []
        if os.path.exists(append_log):
            with open(append_log, "r") as stream:
                append_records = stream.read().splitlines()
        append_records = [line for line in append_records if not line.startswith("%s:" % identity)]
        append_records.append("%s:%s" % (identity, " ".join(bbappends) or "none"))
        with open(append_log, "w") as stream:
            stream.write("\n".join(sorted(append_records)) + "\n")
    finally:
        bb.utils.unlockfile(lock)

    with open(details_file, "w") as stream:
        stream.write("\n".join(detail_lines) + "\n")
}

addtask print_src before do_fetch