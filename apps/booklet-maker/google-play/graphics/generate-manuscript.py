"""Generate the eight-page A5 ZINE used for the store screenshots."""

import argparse
from pathlib import Path
from tempfile import TemporaryDirectory

from fontTools.ttLib import TTFont as VariableFont
from fontTools.varLib.instancer import instantiateVariableFont
from reportlab.lib.colors import HexColor
from reportlab.lib.pagesizes import A5
from reportlab.pdfbase import pdfmetrics
from reportlab.pdfbase.ttfonts import TTFont
from reportlab.pdfgen import canvas

PAGES = (
    ("水たまりの地図", ("雨あがりの散歩帖",), "#E2EAE2", "#46837A", "#F1C170", "moon"),
    ("雨のあと", ("路地のすみに、", "空がひとつ落ちていた。"), "#E9EBDC", "#507F83", "#F5CD80", "moon"),
    ("雲の島", ("水たまりの端まで、", "白い島が流れていく。"), "#F3E6CF", "#4F6E82", "#FCF5DA", "cloud"),
    ("赤い葉", ("葉っぱを一枚、", "地図のしるしにした。"), "#F1DECD", "#6E7460", "#C45E45", "leaf"),
    ("橋の下", ("石を二つならべたら、", "細い橋ができた。"), "#E7E8D6", "#50776A", "#E8BC77", "bridge"),
    ("風の通り道", ("風がまがるたび、", "地図の線がふるえた。"), "#DCE8E4", "#4F7F82", "#F5DB8C", "wind"),
    ("帰り道", ("靴の先に夕日がのる。", "明日はどこへ行こう。"), "#F3DECF", "#626E7A", "#D98553", "moon"),
    ("散歩のつづき", ("また雨が降ったら、", "新しい地図を描こう。"), "#DDE9DF", "#498277", "#F1C170", "leaf"),
)


def polygon(pdf, color, points):
    path = pdf.beginPath()
    path.moveTo(*points[0])
    for point in points[1:]:
        path.lineTo(*point)
    path.close()
    pdf.setFillColor(HexColor(color))
    pdf.drawPath(path, stroke=0, fill=1)


def landscape(pdf, terrain, accent, motif):
    pdf.saveState()
    pdf.translate(30, 215)
    pdf.setFillColor(HexColor("#F9F5E6"))
    pdf.roundRect(0, 0, 360, 245, 14, stroke=0, fill=1)
    clip = pdf.beginPath()
    clip.roundRect(0, 0, 360, 245, 14)
    pdf.clipPath(clip, stroke=0, fill=0)
    pdf.setFillColor(HexColor(accent))
    if motif == "moon":
        pdf.circle(252, 165, 47, stroke=0, fill=1)
    elif motif == "cloud":
        for x, y, radius in [(185, 163, 29), (225, 182, 42), (267, 162, 31)]:
            pdf.circle(x, y, radius, stroke=0, fill=1)
    polygon(pdf, terrain, [(0, 115), (60, 159), (124, 120), (213, 142), (290, 108), (360, 153), (360, 0), (0, 0)])
    polygon(pdf, "#294750", [(0, 82), (74, 102), (166, 74), (251, 102), (360, 74), (360, 0), (0, 0)])
    pdf.setStrokeColor(HexColor("#C5DAD2"))
    pdf.setLineWidth(2)
    for x, y, length in [(39, 39, 50), (135, 58, 85), (232, 31, 93), (267, 70, 44)]:
        pdf.line(x, y, x + length, y)
    if motif == "leaf":
        polygon(pdf, accent, [(125, 109), (153, 171), (223, 199), (207, 142), (168, 116)])
        pdf.setStrokeColor(HexColor("#F9F5E6"))
        pdf.line(121, 104, 199, 175)
    elif motif == "bridge":
        pdf.setStrokeColor(HexColor(accent))
        pdf.setLineWidth(12)
        pdf.arc(81, 15, 294, 163, 0, 180)
    elif motif == "wind":
        pdf.setStrokeColor(HexColor(accent))
        for offset in (0, 18, 36):
            pdf.bezier(56, 160 + offset, 137, 219 + offset, 187, 139 + offset, 285, 185 + offset)
    pdf.restoreState()


def make_pdf(output):
    pdf = canvas.Canvas(str(output), pagesize=A5, invariant=1, pageCompression=1)
    pdf.setTitle("水たまりの地図")
    for number, (title, lines, background, terrain, accent, motif) in enumerate(PAGES, 1):
        width, height = A5
        pdf.setFillColor(HexColor(background))
        pdf.rect(0, 0, width, height, stroke=0, fill=1)
        pdf.setFillColor(HexColor("#223C38"))
        pdf.setFont("Zine", 12)
        pdf.drawString(30, 555, "雨あがりの散歩帖" if number == 1 else "水たまりの地図")
        pdf.setFont("Zine", 35 if number == 1 else 29)
        pdf.drawString(30, 497, title)
        landscape(pdf, terrain, accent, motif)
        pdf.setFont("Zine", 21)
        for index, line in enumerate(lines):
            pdf.drawString(36, 165 - 35 * index, line)
        pdf.setLineWidth(1)
        pdf.setStrokeColor(HexColor(terrain))
        pdf.line(30, 60, width - 30, 60)
        pdf.setFont("Zine", 13)
        pdf.drawRightString(width - 30, 34, f"{number:02d} / 08")
        pdf.showPage()
    pdf.save()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("font", type=Path, help="Upstream NotoSansJP[wght].ttf")
    arguments = parser.parse_args()
    with TemporaryDirectory() as temporary:
        static_font = Path(temporary) / "noto-sans-jp.ttf"
        with VariableFont(arguments.font) as font:
            instantiateVariableFont(font, {"wght": 500}, inplace=True).save(static_font)
        pdfmetrics.registerFont(TTFont("Zine", str(static_font)))
        make_pdf(Path(__file__).with_name("水たまりの地図.pdf"))
