#!/usr/bin/env python3

import argparse
import codecs
import datetime
import html
import os

from reportlab.lib.enums import TA_CENTER
from reportlab.lib.pagesizes import letter
from reportlab.lib.styles import ParagraphStyle, getSampleStyleSheet
from reportlab.lib.units import cm
from reportlab.platypus import BaseDocTemplate, Frame, PageBreak, PageTemplate, Paragraph
from reportlab.platypus.tableofcontents import TableOfContents


EXCLUDED_LICENSES = {
    "Adobe",
    "MIT",
    "MIT-style",
    "BSD-3-Clause",
    "GFDL-1.2",
    "GFDL-1.3",
    "Broadcom",
    "CableLabs",
    "CLOSED",
    "Comcast",
    "RDK",
    "SeaChange",
    "PioneerDigital",
    "GreenPeak",
}


class LicenseManifestTemplate(BaseDocTemplate):
    def __init__(self, filename, image_name, **kwargs):
        self.image_name = image_name
        super().__init__(filename, **kwargs)
        frame = Frame(self.leftMargin, self.bottomMargin, self.width, self.height, id="normal")
        self.addPageTemplates(PageTemplate("normal", frames=frame))

    def beforePage(self):
        self.canv.setFont("Times-Italic", 12)
        self.canv.drawString(self.leftMargin, self.height + 4 * cm, self.image_name)
        self.canv.line(
            self.leftMargin,
            self.height + 4 * cm - 3,
            self.width + self.rightMargin,
            self.height + 4 * cm - 3,
        )

    def afterPage(self):
        self.canv.line(self.leftMargin, cm, self.width + self.rightMargin, cm)
        self.canv.drawCentredString(0.5 * letter[0], 0.5 * cm, f"Page {self.canv.getPageNumber()}")

    def afterFlowable(self, flowable):
        if isinstance(flowable, Paragraph) and flowable.style.name == "Heading1":
            text = flowable.getPlainText().replace("generic_", "")
            key = f"ch{self.seq.nextf('chapter')}"
            self.canv.bookmarkPage(key)
            self.notify("TOCEntry", (0, text, self.page, key))


def parse_args():
    parser = argparse.ArgumentParser()
    parser.add_argument("--image-name", required=True)
    parser.add_argument("--machine-arch", required=True)
    parser.add_argument("--date", required=True)
    parser.add_argument("--license-text-dir", required=True)
    parser.add_argument("--output", required=True)
    return parser.parse_args()


def main():
    args = parse_args()
    styles = getSampleStyleSheet()
    heading = ParagraphStyle(name="Heading1", fontSize=14, leading=16)
    body = ParagraphStyle(name="LicenseBody", parent=styles["BodyText"])

    story = [
        Paragraph("Opensource License Manifest", styles["Title"]),
        Paragraph(html.escape(args.machine_arch), styles["Title"]),
        Paragraph(datetime.datetime.strptime(args.date, "%Y%m%d").strftime("%b %d %Y"), styles["Title"]),
        PageBreak(),
        Paragraph("Licenses", styles["Title"]),
    ]

    toc = TableOfContents()
    toc.levelStyles = [heading]
    story.extend([toc, PageBreak()])

    for filename in sorted(os.listdir(args.license_text_dir)):
        if not filename.startswith("generic_"):
            continue
        license_name = filename.removeprefix("generic_")
        if license_name in EXCLUDED_LICENSES:
            continue

        story.append(Paragraph(html.escape(license_name), styles["Heading1"]))
        path = os.path.join(args.license_text_dir, filename)
        with codecs.open(path, "r", encoding="utf8", errors="ignore") as license_file:
            for line in license_file:
                escaped = html.escape(line.rstrip())
                story.append(Paragraph(escaped or "&nbsp;", body))
        story.append(PageBreak())

    os.makedirs(os.path.dirname(args.output), exist_ok=True)
    document = LicenseManifestTemplate(
        args.output,
        args.image_name,
        pagesize=letter,
        title="Opensource License Manifest",
    )
    document.multiBuild(story)


if __name__ == "__main__":
    main()
