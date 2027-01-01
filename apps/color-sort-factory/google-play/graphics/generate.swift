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
    _ name: String, in output: URL = directory, width: Int, height: Int, alpha: CGImageAlphaInfo,
    draw: (CGContext, CGRect) -> Void
) {
    guard let context = CGContext(
        data: nil, width: width, height: height, bitsPerComponent: 8,
        bytesPerRow: 0, space: colorSpace, bitmapInfo: alpha.rawValue
    ) else { fatalError("Cannot create bitmap for \(name)") }

    context.translateBy(x: 0, y: CGFloat(height))
    context.scaleBy(x: 1, y: -1)
    draw(context, CGRect(x: 0, y: 0, width: width, height: height))

    let url = output.appendingPathComponent(name)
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

if CommandLine.arguments.contains("--site") {
    let iconURL = directory.appendingPathComponent("icon-512.png")
    guard let iconSource = CGImageSourceCreateWithURL(iconURL as CFURL, nil),
          let launcher = CGImageSourceCreateImageAtIndex(iconSource, 0, nil)
    else { fatalError("Run python3 tools/app-icons/generate.py first") }

    func icon(_ context: CGContext, in rect: CGRect) {
        let radius = rect.width * 0.22
        context.saveGState()
        context.addPath(CGPath(roundedRect: rect, cornerWidth: radius, cornerHeight: radius, transform: nil))
        context.clip()
        context.translateBy(x: rect.minX, y: rect.maxY)
        context.scaleBy(x: 1, y: -1)
        context.interpolationQuality = .high
        context.draw(launcher, in: CGRect(origin: .zero, size: rect.size))
        context.restoreGState()
    }

    func label(_ context: CGContext, _ value: String, x: CGFloat, baseline: CGFloat, size: CGFloat, rgb: UInt32,
               font: String = "HelveticaNeue") {
        let line = CTLineCreateWithAttributedString(NSAttributedString(string: value, attributes: [
            NSAttributedString.Key(kCTFontAttributeName as String): CTFontCreateWithName(font as CFString, size, nil),
            NSAttributedString.Key(kCTForegroundColorAttributeName as String): color(rgb)
        ]))
        context.textMatrix = CGAffineTransform(scaleX: 1, y: -1)
        context.textPosition = CGPoint(x: x, y: baseline)
        CTLineDraw(line, context)
    }

    let temporary = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    try FileManager.default.createDirectory(at: temporary, withIntermediateDirectories: true)
    defer { try? FileManager.default.removeItem(at: temporary) }
    writePNG("privacy.png", in: temporary, width: 1200, height: 630, alpha: .noneSkipLast) { context, bounds in
        fill(context, bounds, 0x132C3D)
        icon(context, in: CGRect(x: 72, y: 193, width: 244, height: 244))
        label(context, "Color Sort Factory", x: 360, baseline: 280, size: 62, rgb: 0xFFFFFF,
              font: "HelveticaNeue-Bold")
        label(context, "プライバシーポリシー", x: 360, baseline: 390, size: 72, rgb: 0xFFFFFF,
              font: "HiraginoSans-W6")
    }
    let assets = directory.appendingPathComponent("../../../../site/assets").standardizedFileURL
    let command = Process()
    command.executableURL = URL(fileURLWithPath: "/usr/bin/env")
    command.arguments = ["cwebp", "-quiet", "-q", "88", temporary.appendingPathComponent("privacy.png").path,
                         "-o", assets.appendingPathComponent("color-sort-factory-privacy-share.webp").path]
    try command.run()
    command.waitUntilExit()
    guard command.terminationStatus == 0 else { fatalError("Cannot write the privacy share image") }
}
