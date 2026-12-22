# Legacy (non-Wrynose) coexistence only (inherited from rdk-legacy-compat.inc).
#
# Wrynose unpacks a Git primary source into ${S} (${UNPACKDIR}/${BP}) and
# keeps the default S. Kirkstone and Dunfell unpack it into ${WORKDIR}/git, so a
# recipe that relies on the default S, and has no other primary source, must
# point S at that checkout. The same applies to a recipe that points S at a
# directory inside the Wrynose checkout (${UNPACKDIR}/${BP}/<subdir>): it is
# mapped to the same <subdir> inside ${WORKDIR}/git.
python () {
    if bb.data.inherits_class('go', d) or bb.data.inherits_class('go-mod', d):
        return

    bp_dir = d.expand('${WORKDIR}/${BP}')
    s = d.getVar('S', True)
    nested = s.startswith(bp_dir + '/')
    if s != bp_dir and not nested:
        return

    git_default = False
    for uri in (d.getVar('SRC_URI', True) or '').split():
        scheme, _, _, _, _, params = bb.fetch2.decodeurl(uri)
        if scheme in ('git', 'gitsm'):
            dest = params.get('destsuffix')
            if dest is None and 'subpath' in params:
                # The fetcher unpacks a subpath into ${WORKDIR}/<basename of subpath>.
                dest = params['subpath'].rstrip('/').split('/')[-1]
            if dest is None:
                git_default = True
            elif nested and dest.strip('/').split('/')[0] == d.expand('${BP}'):
                # An explicit ${BP} checkout already provides the nested S.
                return
        elif scheme != 'file':
            return

    if git_default:
        d.setVar('S', d.expand('${WORKDIR}/git') + s[len(bp_dir):])
}
