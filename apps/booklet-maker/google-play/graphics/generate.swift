import AppKit
import CoreGraphics
import CoreText
import Foundation
import ImageIO

let directory = URL(fileURLWithPath: #filePath).standardizedFileURL.deletingLastPathComponent()
let assets = directory.appendingPathComponent("../../../../site/assets").standardizedFileURL
let space = CGColorSpace(name: CGColorSpace.sRGB)!
let teal: UInt32 = 0x14665D
let ink: UInt32 = 0x192C29
let pale: UInt32 = 0xE7EFE8

func color(_ rgb: UInt32) -> CGColor {
    CGColor(
        srgbRed: CGFloat((rgb >> 16) & 255) / 255,
        green: CGFloat((rgb >> 8) & 255) / 255,
        blue: CGFloat(rgb & 255) / 255,
        alpha: 1
    )
}

func writePNG(_ url: URL, _ width: Int, _ height: Int, alpha: CGImageAlphaInfo,
              draw: (CGContext) -> Void) {
    guard let context = CGContext(
        data: nil, width: width, height: height, bitsPerComponent: 8,
        bytesPerRow: 0, space: space, bitmapInfo: alpha.rawValue
    ) else { fatalError("Cannot create bitmap for \(url.lastPathComponent)") }
    context.translateBy(x: 0, y: CGFloat(height))
    context.scaleBy(x: 1, y: -1)
    draw(context)

    guard let image = context.makeImage(),
          let destination = CGImageDestinationCreateWithURL(url as CFURL, "public.png" as CFString, 1, nil)
    else { fatalError("Cannot write \(url.lastPathComponent)") }
    CGImageDestinationAddImage(destination, image, nil)
    guard CGImageDestinationFinalize(destination) else { fatalError("Cannot finish \(url.lastPathComponent)") }
}

func fill(_ context: CGContext, _ rect: CGRect, _ rgb: UInt32, radius: CGFloat = 0) {
    context.setFillColor(color(rgb))
    context.addPath(CGPath(roundedRect: rect, cornerWidth: radius, cornerHeight: radius, transform: nil))
    context.fillPath()
}

func text(_ context: CGContext, _ value: String, x: CGFloat, baseline: CGFloat, size: CGFloat,
          weight: NSFont.Weight, rgb: UInt32) {
    let line = CTLineCreateWithAttributedString(NSAttributedString(string: value, attributes: [
        NSAttributedString.Key(kCTFontAttributeName as String): NSFont.systemFont(ofSize: size, weight: weight),
        NSAttributedString.Key(kCTForegroundColorAttributeName as String): color(rgb),
        NSAttributedString.Key(kCTLanguageAttributeName as String): "ja"
    ]))
    context.textMatrix = CGAffineTransform(scaleX: 1, y: -1)
    context.textPosition = CGPoint(x: x, y: baseline)
    CTLineDraw(line, context)
}

func icon(_ context: CGContext, in rect: CGRect) {
    fill(context, rect, teal)
    context.saveGState()
    context.translateBy(x: rect.minX, y: rect.minY)
    context.scaleBy(x: rect.width / 108, y: rect.height / 108)
    // Match ic_folded_paper.xml on the launcher background.
    func paper(_ points: [CGPoint], _ rgb: UInt32) {
        context.setFillColor(color(rgb))
        context.addLines(between: points)
        context.closePath()
        context.fillPath()
    }
    paper([CGPoint(x: 32, y: 33), CGPoint(x: 55, y: 40), CGPoint(x: 76, y: 33),
           CGPoint(x: 76, y: 71), CGPoint(x: 55, y: 78), CGPoint(x: 32, y: 71)], 0xFAF4DD)
    paper([CGPoint(x: 55, y: 40), CGPoint(x: 76, y: 33),
           CGPoint(x: 76, y: 71), CGPoint(x: 55, y: 78)], 0xD5E8E0)
    context.setStrokeColor(color(teal))
    context.setLineWidth(2)
    let strokes: [(CGFloat, CGFloat, CGFloat, CGFloat)] = [
        (55, 40, 55, 78), (38, 47, 49, 51), (38, 55, 49, 59),
        (61, 50, 70, 47), (61, 58, 70, 55),
    ]
    for (x1, y1, x2, y2) in strokes {
        context.move(to: CGPoint(x: x1, y: y1))
        context.addLine(to: CGPoint(x: x2, y: y2))
    }
    context.strokePath()
    context.restoreGState()
}

func screenshot(_ name: String) -> URL {
    directory.appendingPathComponent("screenshots/\(name).png")
}

func drawScreen(_ context: CGContext, _ image: CGImage, x: CGFloat, y: CGFloat, width: CGFloat) {
    let height = width * CGFloat(image.height) / CGFloat(image.width)
    let screen = CGRect(x: x, y: y, width: width, height: height)
    fill(context, screen.insetBy(dx: -12, dy: -12), ink, radius: 19)
    fill(context, screen.insetBy(dx: -6, dy: -6), 0xFFFFFF, radius: 12)
    context.saveGState()
    context.translateBy(x: x, y: y + height)
    context.scaleBy(x: 1, y: -1)
    context.interpolationQuality = .high
    context.draw(image, in: CGRect(x: 0, y: 0, width: width, height: height))
    context.restoreGState()
}

func writeWebP(_ input: URL, _ filename: String, resize: Int? = nil) throws {
    let command = Process()
    command.executableURL = URL(fileURLWithPath: "/usr/bin/env")
    let dimensions = resize.map { ["-resize", String($0), String($0)] } ?? []
    command.arguments = ["cwebp", "-quiet", "-q", "88"] + dimensions
        + [input.path, "-o", assets.appendingPathComponent(filename).path]
    try command.run()
    command.waitUntilExit()
    guard command.terminationStatus == 0 else { fatalError("Cannot write \(filename)") }
}

let launcher = directory.appendingPathComponent("icon-512.png")
writePNG(launcher, 512, 512, alpha: .premultipliedLast) { context in
    icon(context, in: CGRect(x: 0, y: 0, width: 512, height: 512))
}

let spread = screenshot("01-book-spread")
guard let source = CGImageSourceCreateWithURL(spread as CFURL, nil),
      let result = CGImageSourceCreateImageAtIndex(source, 0, nil)
else { fatalError("Capture 01-book-spread.png before generating graphics") }

func cover(_ context: CGContext, width: CGFloat, height: CGFloat, scale: CGFloat) {
    fill(context, CGRect(x: 0, y: 0, width: width, height: height), pale)
    context.saveGState()
    context.scaleBy(x: scale, y: scale)
    icon(context, in: CGRect(x: 82, y: 77, width: 66, height: 66))
    text(context, "折り本・コピー本", x: 82, baseline: 210, size: 55, weight: .heavy, rgb: ink)
    text(context, "メーカー", x: 82, baseline: 280, size: 55, weight: .heavy, rgb: ink)
    text(context, "PDFや画像を、印刷して折れる形に。", x: 84, baseline: 353, size: 25, weight: .semibold, rgb: teal)
    drawScreen(context, result, x: width / scale - 328, y: (height / scale - 394.67) / 2, width: 222)
    context.restoreGState()
}

writePNG(directory.appendingPathComponent("feature-graphic.png"), 1024, 500, alpha: .noneSkipLast) {
    cover($0, width: 1024, height: 500, scale: 1)
}

if CommandLine.arguments.contains("--site") {
    let temporary = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    try FileManager.default.createDirectory(at: temporary, withIntermediateDirectories: true)
    defer { try? FileManager.default.removeItem(at: temporary) }
    let share = temporary.appendingPathComponent("share.png")
    let privacy = temporary.appendingPathComponent("privacy.png")
    writePNG(share, 1200, 630, alpha: .noneSkipLast) {
        cover($0, width: 1200, height: 630, scale: 1.2)
    }
    writePNG(privacy, 1200, 630, alpha: .noneSkipLast) { context in
        fill(context, CGRect(x: 0, y: 0, width: 1200, height: 630), pale)
        icon(context, in: CGRect(x: 80, y: 103, width: 92, height: 92))
        text(context, "折り本・コピー本メーカー", x: 80, baseline: 298, size: 52, weight: .semibold, rgb: teal)
        text(context, "プライバシーポリシー", x: 80, baseline: 410, size: 72, weight: .heavy, rgb: ink)
    }
    try writeWebP(share, "booklet-maker-share.webp")
    try writeWebP(privacy, "booklet-maker-privacy-share.webp")
    try writeWebP(launcher, "booklet-maker-icon.webp", resize: 144)
    try writeWebP(spread, "booklet-maker-spread.webp")
    try writeWebP(screenshot("02-folded-sheet"), "booklet-maker-folded-sheet.webp")
    try writeWebP(screenshot("03-saddle-settings"), "booklet-maker-settings.webp")
    try writeWebP(screenshot("06-image-order"), "booklet-maker-image-order.webp")
}
