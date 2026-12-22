do_fetch[postfuncs] += "write_version"
do_fetch[vardepsexclude] += "write_version"

SSTATEPOSTINSTFUNCS_append = " write_version"
sstate_install[vardepsexclude] += "write_version"
SSTATEPOSTINSTFUNCS[vardepvalueexclude] .= "| write_version"

python write_version() {
    scms = []
    fetcher = bb.fetch.Fetch(d.getVar('SRC_URI', True).split(), d, False)
    urldata = fetcher.ud
    for u in urldata:
        # for now we just want to gether info only about internal repositories
        #if urldata[u].method.supports_srcrev() and urldata[u].host == 'gerrit.teamccp.com:29418':
            scms.append(u)

    topdir = d.getVar('TOPDIR', True)
    versions_file = os.path.join(topdir, 'versions.txt')

    for scm in scms:
        ud = urldata[scm]
        with open(versions_file, 'a') as f:
            if ud.host == 'gerrit.teamccp.com:29418' or ud.type == 'git':
                f.write('{0}://{1}{2}@{3} : {4}\n'.format(
                    getattr(ud, 'proto', ud.type), ud.host, ud.path,
                    ud.parm.get('branch', ''), getattr(ud, 'revision', '')))
            elif ud.type in ['http', 'https', 'ftp', 'sftp']:
                f.write("{0}://{1}{2} : {3} {4}\n".format(
                    ud.type, ud.host, ud.path, "md5sum", ud.md5_expected))
            elif ud.type == 'svn':
                f.write("{0}://{1}{2}@{3} : {4}\n".format(
                    ud.type, ud.host, ud.path, ud.parm.get('module', ''), getattr(ud, 'revision', '')))
}

addhandler remove_old_versions_file
remove_old_versions_file[eventmask] = "bb.event.BuildStarted"

python remove_old_versions_file() {
    topdir = e.data.getVar('TOPDIR', True)
    versions_file = os.path.join(topdir, 'versions.txt')

    if os.path.exists(versions_file):
        os.remove(versions_file)
}

addhandler versions_post_processing
versions_post_processing[eventmask] = "bb.event.BuildCompleted"

def get_metadata_git_output(path, cmd):
    try:
        out, _ = bb.process.run('git ' + cmd, cwd=path)
        return out.strip()
    except (bb.process.ExecutionError, bb.process.NotFoundError):
        return '<unknown>'

python versions_post_processing() {
    topdir = e.data.getVar('TOPDIR', True)
    versions_file = os.path.join(topdir, 'versions.txt')

    if os.path.exists(versions_file):
        rf = open(versions_file, 'r')
        versions = set(rf.readlines())
        rf.close()
    else:
        versions = set()

    layers = (e.data.getVar("BBLAYERS", True) or "").split()
    for layer in layers:
        revision = get_metadata_git_output(layer, 'rev-parse HEAD')
        repo = get_metadata_git_repo(layer)

        if revision != '<unknown>' and repo != '<unknown>':
            versions.add('{0}@{1} : {2}\n'.format(repo, revision, revision))

    with open(versions_file, 'w') as f:
        f.write(''.join(versions))
}

def get_metadata_git_repo(path):
    remotes = get_metadata_git_output(path, 'remote')
    if remotes != '<unknown>' and remotes:
        remotes = remotes.split()
        remote = 'origin' if 'origin' in remotes else remotes[0]
        repo = get_metadata_git_output(path, 'remote get-url ' + remote)
        if repo != '<unknown>' and repo:
            return repo

    return '<unknown>'
