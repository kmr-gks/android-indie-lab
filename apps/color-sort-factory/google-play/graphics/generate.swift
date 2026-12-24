import CoreGraphics
import CoreText
import Foundation
import ImageIO

let directory = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
let colorSpace = CGColorSpace(name: CGColorSpace.sRGB)!

func color(_ rgb: UInt32) -> CGColor {
    CGColor(
        srgbRed: CGFloat((rgb >> 16) & 255) / 255,
        green: CGFloat((rgb >> 8) & 255) / 255,
        blue: CGFloat(rgb & 255) / 255,
        alpha: 1
    )
}

func writePNG(
    _ name: String, width: Int, height: Int, alpha: CGImageAlphaInfo,
    draw: (CGContext, CGRect) -> Void
) {
    guard let context = CGContext(
        data: nil, width: width, height: height, bitsPerComponent: 8,
        bytesPerRow: 0, space: colorSpace, bitmapInfo: alpha.rawValue
    ) else { fatalError("Cannot create bitmap for \(name)") }

    context.translateBy(x: 0, y: CGFloat(height))
    context.scaleBy(x: 1, y: -1)
    draw(context, CGRect(x: 0, y: 0, width: width, height: height))

    let url = directory.appendingPathComponent(name)
    guard let image = context.makeImage(),
          let destination = CGImageDestinationCreateWithURL(url as CFURL, "public.png" as CFString, 1, nil)
    else { fatalError("Cannot create image for \(name)") }
    CGImageDestinationAddImage(destination, image, nil)
    guard CGImageDestinationFinalize(destination) else { fatalError("Cannot write \(name)") }
}

func fill(_ context: CGContext, _ rect: CGRect, _ rgb: UInt32) {
    context.setFillColor(color(rgb))
    context.fill(rect)
}

func circle(_ context: CGContext, x: CGFloat, y: CGFloat, radius: CGFloat, rgb: UInt32) {
    context.setFillColor(color(rgb))
    context.fillEllipse(in: CGRect(x: x - radius, y: y - radius, width: 2 * radius, height: 2 * radius))
}

func polygon(_ context: CGContext, _ points: [CGPoint], _ rgb: UInt32) {
    let path = CGMutablePath()
    path.addLines(between: points)
    path.closeSubpath()
    context.setFillColor(color(rgb))
    context.addPath(path)
    context.fillPath()
}

let ink: UInt32 = 0x101A24

writePNG("icon-512.png", width: 512, height: 512, alpha: .premultipliedLast) { context, bounds in
    // The legacy launcher's 108-unit mark at its original scale, with a full-bleed background for Play.
    fill(context, bounds, ink)
    context.scaleBy(x: bounds.width / 108, y: bounds.height / 108)
    context.translateBy(x: 54, y: 54)
    context.scaleBy(x: 1.5, y: 1.5)
    context.translateBy(x: -54, y: -54)

    fill(context, CGRect(x: 32, y: 66, width: 44, height: 8), 0x405D72)
    context.setStrokeColor(color(0xE0EAF0))
    context.setLineWidth(4)
    for (left, right) in [(35.0, 54.0), (61.0, 73.0)] {
        let path = CGMutablePath()
        path.move(to: CGPoint(x: left, y: 43))
        path.addLine(to: CGPoint(x: left, y: 60))
        path.addQuadCurve(to: CGPoint(x: left + 5, y: 65), control: CGPoint(x: left, y: 65))
        path.addLine(to: CGPoint(x: right - 5, y: 65))
        path.addQuadCurve(to: CGPoint(x: right, y: 60), control: CGPoint(x: right, y: 65))
        path.addLine(to: CGPoint(x: right, y: 43))
        context.addPath(path)
        context.strokePath()
    }
    circle(context, x: 44.5, y: 37.5, radius: 5.5, rgb: 0xFFCF64)
    circle(context, x: 44.5, y: 54, radius: 6, rgb: 0xFFCF64)
    polygon(context, [CGPoint(x: 67.5, y: 48), CGPoint(x: 73.5, y: 59), CGPoint(x: 61.5, y: 59)], 0x79DBEF)
    for x in [36, 51, 66] {
        fill(context, CGRect(x: x, y: 69, width: 5, height: 2), ink)
    }
}

// Colors and glyph geometry from FactoryBoard.BallPainter.
enum Ball: UInt32 {
    case red = 0xFF8A80
    case blue = 0x7BD6FF
    case yellow = 0xFFD479
    case purple = 0xCC9BF7

    func draw(_ context: CGContext, x: CGFloat, y: CGFloat) {
        context.saveGState()
        context.translateBy(x: x, y: y)
        context.scaleBy(x: 2.3, y: 2.3)
        circle(context, x: 0, y: 0, radius: 10.5, rgb: rawValue)
        switch self {
        case .red:
            circle(context, x: 0, y: 0, radius: 4.2, rgb: ink)
        case .blue:
            polygon(context, [CGPoint(x: 0, y: -5), CGPoint(x: 5, y: 4), CGPoint(x: -5, y: 4)], ink)
        case .yellow:
            fill(context, CGRect(x: -3.8, y: -3.8, width: 7.6, height: 7.6), ink)
        case .purple:
            polygon(context, [CGPoint(x: 0, y: -6), CGPoint(x: 5, y: 0),
                              CGPoint(x: 0, y: 6), CGPoint(x: -5, y: 0)], ink)
        }
        context.restoreGState()
    }
}

func tube(_ context: CGContext, x: CGFloat, balls: [Ball]) {
    let path = CGMutablePath()
    path.move(to: CGPoint(x: x - 36, y: 209))
    path.addLine(to: CGPoint(x: x - 36, y: 327))
    path.addQuadCurve(to: CGPoint(x: x - 17, y: 347), control: CGPoint(x: x - 36, y: 347))
    path.addLine(to: CGPoint(x: x + 17, y: 347))
    path.addQuadCurve(to: CGPoint(x: x + 36, y: 327), control: CGPoint(x: x + 36, y: 347))
    path.addLine(to: CGPoint(x: x + 36, y: 209))
    context.addPath(path)
    context.setFillColor(color(0x162B3D))
    context.setStrokeColor(color(0x9EBCCA))
    context.setLineWidth(5)
    context.setLineCap(.round)
    context.drawPath(using: .fillStroke)

    for (index, ball) in balls.enumerated() {
        ball.draw(context, x: x, y: 317 - CGFloat(index) * 52)
    }
}

func titleLine(_ context: CGContext, _ text: String, x: CGFloat, baseline: CGFloat, rgb: UInt32) {
    let font = CTFontCreateWithName("HelveticaNeue-Bold" as CFString, 75, nil)
    let label = NSAttributedString(string: text, attributes: [
        NSAttributedString.Key(kCTFontAttributeName as String): font,
        NSAttributedString.Key(kCTForegroundColorAttributeName as String): color(rgb)
    ])
    context.saveGState()
    context.translateBy(x: x, y: baseline)
    context.scaleBy(x: 1, y: -1)
    context.textMatrix = .identity
    context.textPosition = .zero
    CTLineDraw(CTLineCreateWithAttributedString(label), context)
    context.restoreGState()
}

writePNG("feature-graphic.png", width: 1024, height: 500, alpha: .noneSkipLast) { context, _ in
    let background = CGGradient(
        colorsSpace: colorSpace, colors: [color(0x122334), color(0x26536B)] as CFArray,
        locations: [0, 1]
    )!
    context.drawLinearGradient(
        background, start: CGPoint(x: 0, y: 460), end: CGPoint(x: 1024, y: 65),
        options: [.drawsBeforeStartLocation, .drawsAfterEndLocation]
    )

    // Recessed panels extend beyond the crop area.
    polygon(context, [CGPoint(x: 705, y: 0), CGPoint(x: 1024, y: 0),
                      CGPoint(x: 1024, y: 500), CGPoint(x: 519, y: 500)], 0x24475A)
    polygon(context, [CGPoint(x: 901, y: 0), CGPoint(x: 1024, y: 0),
                      CGPoint(x: 1024, y: 500), CGPoint(x: 715, y: 500)], 0x2A5164)

    titleLine(context, "Color Sort", x: 150, baseline: 232, rgb: 0xEDF5F8)
    titleLine(context, "Factory", x: 150, baseline: 311, rgb: 0xFFD479)

    // Three sorting containers on a shared factory rail.
    let rail = CGPath(roundedRect: CGRect(x: 548, y: 350, width: 316, height: 32),
                      cornerWidth: 8, cornerHeight: 8, transform: nil)
    context.setFillColor(color(0x142838))
    context.addPath(rail)
    context.fillPath()
    fill(context, CGRect(x: 556, y: 352, width: 300, height: 4), 0x5F8495)

    tube(context, x: 601, balls: [.yellow, .yellow])
    tube(context, x: 706, balls: [.blue, .blue])
    tube(context, x: 811, balls: [.purple, .red])
    for x: CGFloat in [601, 706, 811] {
        fill(context, CGRect(x: x - 12, y: 365, width: 24, height: 4), 0x5F8495)
    }

    // A dotted arc suggests the next ball moving toward the matching container.
    circle(context, x: 775, y: 177, radius: 3, rgb: 0x9EBCCA)
    circle(context, x: 791, y: 184, radius: 3, rgb: 0x9EBCCA)
    circle(context, x: 804, y: 196, radius: 3, rgb: 0x9EBCCA)
    Ball.red.draw(context, x: 740, y: 165)
}
