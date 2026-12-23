# Populates image specific license_manifest.pdf from license.manifest
# functionality is almost similar to "license_create_manifest"
# instead of writing license name, write license text
# Copyright The Yocto Project
# Licensed under the MIT License
LICENSE_IMAGE_DIRECTORY = "${LICENSE_DIRECTORY}/${SSTATE_PKGARCH}/${IMAGE_NAME}"
LICENSE_MANIFEST_PDF_SCRIPT = "${@bb.utils.which(d.getVar('BBPATH', True), 'scripts/license_create_manifest_pdf.py')}"
do_rootfs[depends] += "${@bb.utils.contains('DISTRO_CODENAME', 'wrynose', 'python3-reportlab-native:do_populate_sysroot python3-pillow-native:do_populate_sysroot', '', d)}"

# copy license.txt in to a licenses dir
copy_license_text() {
    if [ ! -f ${LICENSE_IMAGE_DIRECTORY}/package.manifest ];then
        bbwarn "package.manifest does not exist exiting!"
        exit 0
    fi

    # Get the whitelist packages and bad licenses (note: adding space at both ends for better grep)
    WHITELIST=" ${WHITELIST_GPLv3} ${LGPLv2_WHITELIST_GPLv3} ${LICENSE_FLAGS_WHITELIST} ${LICENSE_FLAGS_ACCEPTED} "
    BAD_LICENSE=" ${INCOMPATIBLE_LICENSE} "

    INSTALLED_PKGS=`cat ${LICENSE_IMAGE_DIRECTORY}/package.manifest`
    #create a directory for copying licenses
    LICENSE_TEXT_DIRECTORY="${LICENSE_IMAGE_DIRECTORY}/licensetext"
    if [ ! -d ${LICENSE_TEXT_DIRECTORY} ];then
        mkdir ${LICENSE_TEXT_DIRECTORY}
    fi
    for pkg in ${INSTALLED_PKGS}; do
        bbnote "copying licenses for $pkg"
        if echo "${WHITELIST}" | grep -q "[[:space:]]${pkg}[[:space:]]" 2>/dev/null; then
            bbnote "skipping ${pkg} form copying licenses"
            continue
        fi

        filename=`ls ${PKGDATA_DIR}/runtime-reverse/${pkg}| head -1`
        pkged_pn="$(sed -n 's/^PN: //p' ${filename})"
        pkged_name="$(basename $(readlink ${filename}))"
        pkged_lic="$(sed -n "/^LICENSE_${pkged_name}: /{ s/^LICENSE_${pkged_name}: //; s/[|&()*]/ /g; s/  */ /g; p }" ${filename})"
        if [ -z ${pkged_lic} ]; then
            # fallback checking value of LICENSE
            pkged_lic="$(sed -n "/^LICENSE: /{ s/^LICENSE: //; s/[|&()*]/ /g; s/  */ /g; p }" ${filename})"
        fi
        for lic in ${pkged_lic}; do
            bbnote "license = $lic"
            if echo "${BAD_LICENSE}" | grep -q "[[:space:]]${lic}[[:space:]]" 2>/dev/null; then
                bbnote "skipping ${lic} form getting copied"
                continue
            fi
            #to reference a license file trim trailing + symbol
            license_file=""
            for pkgarch in ${SSTATE_ARCHS}; do
                candidate="${LICENSE_DIRECTORY}/${pkgarch}/${pkged_pn}/generic_${lic%+}"
                if [ -e "${candidate}" ]; then
                    license_file="${candidate}"
                    break
                fi
            done
            if [ -z "${license_file}" ];then
                bbwarn "The license listed ${lic} was not in the licenses collected for ${pkged_pn}"
            else
                if [ ! -f ${LICENSE_TEXT_DIRECTORY}/generic_${lic%+} ];then
                    cp "${license_file}" ${LICENSE_TEXT_DIRECTORY}/.
                fi
            fi
        done
    done
}


def remove_duplicate_license(d):
    import oe.license

    # recipe use different license name some uses GPLv2 and some GPL-2.0
    # this results in having duplicate licenses in licenses directory
    # SPDXLICENSEMAP (from licenses.conf) maintains map of different license strings and actual license
    license_list = []
    license_text_dir = os.path.join(d.expand('${LICENSE_DIRECTORY}/${IMAGE_NAME}'), 'licensetext')
    for root, dirs, files in os.walk(license_text_dir):
        for fl in files:
            lic = fl.replace("generic_", "")
            spdx_lic = d.getVarFlag('SPDXLICENSEMAP', lic, True)
            if spdx_lic == None:
                if lic not in license_list:
                    license_list.append(lic)
                else:
                    bb.note("removing license file: %s" % os.path.join(root, fl))
                    os.remove(os.path.join(root, fl))
            elif spdx_lic not in license_list:
                license_list.append(spdx_lic)
                print('adding spdx %s to list' % spdx_lic)
            else:
                bb.note("removing license file: %s" % os.path.join(root, fl))
                os.remove(os.path.join(root, fl))


create_license_manifest_pdf() {
    if [ ! -d "${LICENSE_IMAGE_DIRECTORY}/licensetext" ]; then
        bbfatal "License text directory does not exist: ${LICENSE_IMAGE_DIRECTORY}/licensetext"
    fi

    "${PYTHON}" "${LICENSE_MANIFEST_PDF_SCRIPT}" \
        --image-name "${IMAGE_NAME}" \
        --machine-arch "${MACHINE_ARCH}" \
        --date "${DATE}" \
        --license-text-dir "${LICENSE_IMAGE_DIRECTORY}/licensetext" \
        --output "${LICENSE_DIRECTORY}/${IMAGE_NAME}_license_manifest.pdf"
}


def license_create_pdf(d):
    #Closed opensource licenses
    ClosedOpenSourceLicenses = "Adobe MIT MIT-style BSD-3-Clause GFDL-1.2 GFDL-1.3"

    #Proprietary Licenses
    ProprietaryLicenses = "Broadcom CableLabs CLOSED Comcast RDK SeaChange PioneerDigital GreenPeak"


    license_text_dir = os.path.join(d.expand('${LICENSE_DIRECTORY}/${IMAGE_NAME}'), 'licensetext')
    license_manifest_pdf = os.path.join(d.expand('${LICENSE_DIRECTORY}'), d.expand('${IMAGE_NAME}')+'_license_manifest.pdf')
    #Adapted from ReportLab Inc.:
    #Copyright (c) 2000-2004, ReportLab Inc.
    #Licensed under the BSD-3 license

    import datetime
    import codecs
    from reportlab.lib.styles import ParagraphStyle as PS
    from reportlab.platypus import PageBreak
    from reportlab.platypus.paragraph import Paragraph
    from reportlab.lib.styles import getSampleStyleSheet, ParagraphStyle
    from reportlab.platypus.doctemplate import PageTemplate, BaseDocTemplate
    from reportlab.platypus.tableofcontents import TableOfContents
    from reportlab.platypus.frames import Frame
    from reportlab.lib.units import cm
    from reportlab.lib.pagesizes import letter
    from reportlab.lib.enums import TA_CENTER

    styleSheet = getSampleStyleSheet()

    class LicenseManifestTemplate(BaseDocTemplate):

        def __init__(self, filename, **kw):
            self.allowSplitting = 0
            BaseDocTemplate.__init__(self, filename, **kw)
            frameT = Frame(self.leftMargin, self.bottomMargin, self.width, self.height, id='normal')
            template = PageTemplate('normal', frames=frameT)
            self.addPageTemplates(template)

        def beforePage(self):
            self.canv.setFont('Times-Italic',12)
            self.canv.drawString(self.leftMargin, self.height+4*cm, d.getVar('IMAGE_NAME', True))
            self.canv.line(self.leftMargin, self.height+4*cm-3, self.width+self.rightMargin, self.height+4*cm-3)

        def afterPage(self):
            self.canv.line(self.leftMargin, 1 * cm, self.width+self.rightMargin, 1 * cm)
            self.canv.drawCentredString(0.5*letter[0], 0.5 * cm, "Page %d" % self.canv.getPageNumber())

        def afterFlowable(self, flowable):
            "Registers TOC entries."
            if flowable.__class__.__name__ == 'Paragraph':
                text = flowable.getPlainText().replace('generic_', '')
                style = flowable.style.name
                key = 'ch%s' % self.seq.nextf('chapter')
                self.canv.bookmarkPage(key)
                if style == 'Heading1':
                    self.notify('TOCEntry', (0, text, self.page, key))

    h1 = PS(name = 'Heading1',
           fontSize = 14,
           leading = 16)


    # Build story.
    story = []
    story.append(Paragraph('Opensource License Manifest', styleSheet['Title']))
    story.append(Paragraph(d.getVar('MACHINE_ARCH', True), styleSheet['Title']))
    myDateFormat = datetime.datetime.strptime(d.getVar('DATE', True), '%Y%m%d')
    story.append(Paragraph(myDateFormat.strftime('%b %d %Y'), styleSheet['Title']))
    story.append(PageBreak())
    story.append(Paragraph('Licenses', styleSheet['Title']))
    toc = TableOfContents()
    # For conciseness we use the same styles for headings and TOC entries
    toc.levelStyles = [h1]
    story.append(toc)
    story.append(PageBreak())
    for root, dirs, files in os.walk(license_text_dir):
        for fl in files:
            licString=fl.replace('generic_', '')
            if licString in ClosedOpenSourceLicenses.split() or licString in ProprietaryLicenses.split():
                continue
            story.append(Paragraph(licString, styleSheet['Heading1']))
            story.append(Paragraph('\n\n\n', PS('body')))
            licFile=codecs.open(os.path.join(root, fl), 'r', encoding='utf8', errors='ignore')
            licTextList=licFile.readlines()
            for li in licTextList:
                # GPL-*-exception licenses in openembedded-core does not have the parent license text
                # following is added to update pdf with parent license text
                if li.strip() in ['insert GPL v2 license text here', 'insert GPL v2 text here']:
                    gplv2File=os.path.join(d.getVar('COREBASE', True), 'meta/files/common-licenses/GPL-2.0')
                    if os.path.isfile(gplv2File):
                        gplv2FileOpen=codecs.open(gplv2File, 'r', encoding='utf8', errors='ignore')
                        gplv2text=gplv2FileOpen.readlines()
                        for gplv2line in gplv2text:
                            story.append(Paragraph(gplv2line, styleSheet['BodyText']))
                        gplv2FileOpen.close()
                elif li.strip() in ['insert GPL v3 text here']:
                    gplv3File=os.path.join(d.getVar('COREBASE', True), 'meta/files/common-licenses/GPL-3.0')
                    if os.path.isfile(gplv3File):
                        gplv3FileOpen=codecs.open(gplv3File, 'r', encoding='utf8')
                        gplv3text=gplv3FileOpen.readlines()
                        for gplv3line in gplv3text:
                            story.append(Paragraph(gplv3line, styleSheet['BodyText']))
                        gplv3FileOpen.close()
                else:
                    story.append(Paragraph(li, styleSheet['BodyText']))
            licFile.close()
            story.append(PageBreak())

    doc = LicenseManifestTemplate(license_manifest_pdf, pagesize=letter)
    doc.title = "Opensource License Manifest"
    doc.multiBuild(story)


def license_create_txt(d):
    #Closed opensource licenses
    ClosedOpenSourceLicenses = "Adobe MIT MIT-style BSD-3-Clause GFDL-1.2 GFDL-1.3 PD"

    #Proprietary Licenses
    ProprietaryLicenses = "Broadcom CableLabs CLOSED Comcast RDK SeaChange PioneerDigital GreenPeak"

    license_text_dir = os.path.join(d.expand('${LICENSE_DIRECTORY}/${IMAGE_NAME}'), 'licensetext')
    license_manifest_txt = os.path.join(license_text_dir, 'license_manifest.txt')

    with open (license_manifest_txt, 'w') as lic_txt:
        for root, dirs, files in os.walk(license_text_dir):
            for fl in files:
                licString=fl.replace("generic", "")
                if licString in ClosedOpenSourceLicenses.split() or licString in ProprietaryLicenses.split():
                    continue
                licFile = open(os.path.join(root, fl))
                txt = licFile.read()
                lic_txt.write (licString);
                lic_txt.write(txt)
                licFile.close()

#create license manifest without closed and proprietary licenses
create_custom_license_manifest() {
    # Test if BUILD_IMAGES_FROM_FEEDS is defined in env
    if [ -n "${BUILD_IMAGES_FROM_FEEDS}" ]; then
        exit 0
    fi

    #Closed opensource licenses
    ClosedOpenSourceLicenses="Adobe MIT MIT-style BSD-3-Clause GFDL-1.2 GFDL-1.3"

    #Proprietary Licenses
    ProprietaryLicenses="Broadcom CableLabs CLOSED Comcast RDK SeaChange PioneerDigital GreenPeak"

    INSTALLED_PKGS=`cat ${LICENSE_IMAGE_DIRECTORY}/package.manifest`
    LICENSE_MANIFEST="${LICENSE_DIRECTORY}/${IMAGE_NAME}_license.manifest"

    # remove existing license.manifest file
    if [ -f ${LICENSE_MANIFEST} ]; then
        rm ${LICENSE_MANIFEST}
    fi

    touch ${LICENSE_MANIFEST}

    for pkg in ${INSTALLED_PKGS}; do
        filename=`ls ${PKGDATA_DIR}/runtime-reverse/${pkg}| head -1`
        pkged_pn="$(sed -n 's/^PN: //p' ${filename})"

        # check to see if the package name exists in the manifest. if so, bail.
        if grep -q "^PACKAGE NAME: ${pkg}" ${LICENSE_MANIFEST}; then
            continue
        fi

        pkged_pv="$(sed -n 's/^PV: //p' ${filename})"
        pkged_name="$(basename $(readlink ${filename}))"
        pkged_lic="$(sed -n "/^LICENSE_${pkged_name}: /{ s/^LICENSE_${pkged_name}: //; s/[|&()*]/ /g; s/  */ /g; p }" ${filename})"
        if [ -z ${pkged_lic} ]; then
            # fallback checking value of LICENSE
            pkged_lic="$(sed -n "/^LICENSE: /{ s/^LICENSE: //; s/[|&()*]/ /g; s/  */ /g; p }" ${filename})"
        fi

        #checking closed or prop license in the package license
        ignoreLIC=0
        for lic in ${pkged_lic}; do
           for closed in ${ClosedOpenSourceLicenses}; do
                if [ "${lic}" = "${closed}" ]; then
                    ignoreLIC=1
                fi
            done
            for prop in ${ProprietaryLicenses}; do
                if [ "${lic}" = "${prop}" ]; then
                    ignoreLIC=1
                fi
            done
        done
        #if any of the license is closed or prop, do not add the package in license manifest
        if [ ${ignoreLIC} -eq 1 ]; then
            continue
        fi

        echo "PACKAGE NAME:" ${pkg} >> ${LICENSE_MANIFEST}
        echo "PACKAGE VERSION:" ${pkged_pv} >> ${LICENSE_MANIFEST}
        echo "RECIPE NAME:" ${pkged_pn} >> ${LICENSE_MANIFEST}
        printf "LICENSE:" >> ${LICENSE_MANIFEST}
        for lic in ${pkged_lic}; do
            #to reference a license file trim trailing + symbol
            license_file=""
            for pkgarch in ${SSTATE_ARCHS}; do
                candidate="${LICENSE_DIRECTORY}/${pkgarch}/${pkged_pn}/generic_${lic%+}"
                if [ -e "${candidate}" ]; then
                    license_file="${candidate}"
                    break
                fi
            done
            if [ -z "${license_file}" ]; then
                bbwarn "The license listed ${lic} was not in the licenses collected for ${pkged_pn}"
            fi
            printf " ${lic}" >> ${LICENSE_MANIFEST}
        done
        printf "\n\n" >> ${LICENSE_MANIFEST}
    done
}

# Run after OE-Core creates package.manifest in ROOTFS_POSTUNINSTALL_COMMAND.
ROOTFS_POSTUNINSTALL_COMMAND += "copy_license_text ; "
ROOTFS_POSTUNINSTALL_COMMAND += "create_custom_license_manifest ;"
ROOTFS_POSTUNINSTALL_COMMAND += "create_license_manifest_pdf ; "
