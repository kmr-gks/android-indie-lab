import AppKit
import CoreGraphics
import CoreText
import Foundation
import ImageIO

let directory = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
let space = CGColorSpace(name: CGColorSpace.sRGB)!
let background: UInt32 = 0x141323
let peach: UInt32 = 0xF5AD73
let mint: UInt32 = 0x83E3BC
let paper: UInt32 = 0xFFF5E7

func color(_ rgb: UInt32) -> CGColor {
    CGColor(
        srgbRed: CGFloat((rgb >> 16) & 255) / 255,
        green: CGFloat((rgb >> 8) & 255) / 255,
        blue: CGFloat(rgb & 255) / 255,
        alpha: 1
    )
}

func writePNG(_ name: String, in output: URL = directory, _ width: Int, _ height: Int, alpha: CGImageAlphaInfo,
              draw: (CGContext) -> Void) {
    guard let context = CGContext(
        data: nil, width: width, height: height, bitsPerComponent: 8,
        bytesPerRow: 0, space: space, bitmapInfo: alpha.rawValue
    ) else { fatalError("Cannot create bitmap for \(name)") }
    context.translateBy(x: 0, y: CGFloat(height))
    context.scaleBy(x: 1, y: -1)
    draw(context)

    guard let image = context.makeImage(),
          let destination = CGImageDestinationCreateWithURL(
            output.appendingPathComponent(name) as CFURL, "public.png" as CFString, 1, nil
          ) else { fatalError("Cannot write \(name)") }
    CGImageDestinationAddImage(destination, image, nil)
    guard CGImageDestinationFinalize(destination) else { fatalError("Cannot finish \(name)") }
}

func rectangle(_ context: CGContext, _ rect: CGRect, _ rgb: UInt32) {
    context.setFillColor(color(rgb))
    context.fill(rect)
}

func circle(_ context: CGContext, _ x: CGFloat, _ y: CGFloat, _ radius: CGFloat, _ rgb: UInt32) {
    context.setFillColor(color(rgb))
    context.fillEllipse(in: CGRect(x: x - radius, y: y - radius, width: 2 * radius, height: 2 * radius))
}

func polygon(_ context: CGContext, _ rgb: UInt32, _ points: [(CGFloat, CGFloat)]) {
    let path = CGMutablePath()
    path.addLines(between: points.map { CGPoint(x: $0.0, y: $0.1) })
    path.closeSubpath()
    context.setFillColor(color(rgb))
    context.addPath(path)
    context.fillPath()
}

func title(_ context: CGContext, _ text: String, x: CGFloat, baseline: CGFloat, size: CGFloat) {
    let font = NSFont.systemFont(ofSize: size, weight: .heavy)
    let line = CTLineCreateWithAttributedString(NSAttributedString(
        string: text,
        attributes: [NSAttributedString.Key(kCTFontAttributeName as String): font,
                     NSAttributedString.Key(kCTForegroundColorAttributeName as String): color(paper)]
    ))
    context.textMatrix = CGAffineTransform(scaleX: 1, y: -1)
    context.textPosition = CGPoint(x: x, y: baseline)
    CTLineDraw(line, context)
}

writePNG("feature-graphic.png", 1024, 500, alpha: .noneSkipLast) { context in
    rectangle(context, CGRect(x: 0, y: 0, width: 1024, height: 500), background)
    let glow = CGGradient(colorsSpace: space, colors: [color(0x342647), color(background)] as CFArray, locations: [0, 1])!
    context.drawRadialGradient(glow, startCenter: CGPoint(x: 730, y: 246), startRadius: 40,
                               endCenter: CGPoint(x: 730, y: 246), endRadius: 490, options: [.drawsAfterEndLocation])
    rectangle(context, CGRect(x: 108, y: 174, width: 52, height: 4), peach)
    title(context, "Roll", x: 103, baseline: 259, size: 82)
    title(context, "& Escape", x: 103, baseline: 337, size: 82)

    context.translateBy(x: 730, y: 250)
    context.rotate(by: -.pi / 7)
    let board = CGRect(x: -140, y: -123, width: 280, height: 246)
    let rim = CGPath(roundedRect: board, cornerWidth: 15, cornerHeight: 15, transform: nil)
    context.setFillColor(color(0x0D0B18))
    context.addPath(CGPath(roundedRect: board.offsetBy(dx: 0, dy: 12), cornerWidth: 15, cornerHeight: 15, transform: nil))
    context.fillPath()
    context.setFillColor(color(0x252038))
    context.setStrokeColor(color(0x7D679F))
    context.setLineWidth(2)
    context.addPath(rim)
    context.drawPath(using: .fillStroke)
    for x in stride(from: -120, through: 120, by: 24) {
        rectangle(context, CGRect(x: x, y: -111, width: 1, height: 222), 0x392F4E)
    }
    for y in stride(from: -96, through: 96, by: 24) {
        rectangle(context, CGRect(x: -130, y: y, width: 260, height: 1), 0x392F4E)
    }

    rectangle(context, CGRect(x: -130, y: -37, width: 115, height: 15), 0x6E5C93)
    rectangle(context, CGRect(x: -130, y: -37, width: 115, height: 3), 0xAA96CE)
    rectangle(context, CGRect(x: 42, y: 31, width: 89, height: 35), 0x37466B)
    for x in [57.0, 83.0, 109.0] {
        polygon(context, 0xBDD9FF, [(x, 39), (x + 9, 48), (x, 57), (x + 6, 57), (x + 15, 48), (x + 6, 39)])
    }
    for (x, y) in [(-83.0, 68.0), (5.0, 80.0), (54.0, -22.0)] {
        circle(context, x, y, 16, 0xB377A0)
        circle(context, x, y, 14, 0x0B0A14)
    }
    circle(context, 94, -74, 23, mint)
    let goalInterior: UInt32 = 0x26213B
    circle(context, 94, -74, 19, goalInterior)
    rectangle(context, CGRect(x: 82, y: -86, width: 4, height: 25), mint)
    rectangle(context, CGRect(x: 84, y: -86, width: 22, height: 16), mint)
    rectangle(context, CGRect(x: 95, y: -84, width: 9, height: 6), goalInterior)
    rectangle(context, CGRect(x: 86, y: -78, width: 9, height: 6), goalInterior)
    circle(context, -29, 32, 26, 0x100D1A)
    circle(context, -32, 27, 25, peach)
    circle(context, -40, 20, 8, paper)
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
    writePNG("privacy.png", in: temporary, 1200, 630, alpha: .noneSkipLast) { context in
        rectangle(context, CGRect(x: 0, y: 0, width: 1200, height: 630), background)
        icon(context, in: CGRect(x: 116, y: 240, width: 150, height: 150))
        rectangle(context, CGRect(x: 352, y: 230, width: 54, height: 3), mint)
        label(context, "Roll & Escape", x: 352, baseline: 356, size: 82, rgb: paper, font: "HelveticaNeue-Bold")
        label(context, "プライバシーポリシー", x: 352, baseline: 437, size: 43, rgb: paper, font: "HiraginoSans-W6")
    }
    let assets = directory.appendingPathComponent("../../../../site/assets").standardizedFileURL
    let command = Process()
    command.executableURL = URL(fileURLWithPath: "/usr/bin/env")
    command.arguments = ["cwebp", "-quiet", "-q", "88", temporary.appendingPathComponent("privacy.png").path,
                         "-o", assets.appendingPathComponent("roll-escape-privacy-share.webp").path]
    try command.run()
    command.waitUntilExit()
    guard command.terminationStatus == 0 else { fatalError("Cannot write the privacy share image") }
}
