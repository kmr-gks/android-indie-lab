import AppKit
import CoreGraphics
import CoreText
import Foundation
import ImageIO

let directory = URL(fileURLWithPath: #filePath).standardizedFileURL.deletingLastPathComponent()
let assets = directory.appendingPathComponent("../../../../site/assets").standardizedFileURL
let space = CGColorSpace(name: CGColorSpace.sRGB)!
let blue: UInt32 = 0x126078
let ink: UInt32 = 0x103541
let pale: UInt32 = 0xE8F4F6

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
        NSAttributedString.Key(kCTForegroundColorAttributeName as String): color(rgb)
    ]))
    context.textMatrix = CGAffineTransform(scaleX: 1, y: -1)
    context.textPosition = CGPoint(x: x, y: baseline)
    CTLineDraw(line, context)
}

func icon(_ context: CGContext, in rect: CGRect) {
    fill(context, rect, blue)
    context.saveGState()
    context.translateBy(x: rect.minX, y: rect.minY)
    context.scaleBy(x: rect.width / 108, y: rect.height / 108)
    // Reproduce the launcher vector in ic_calculator.xml.
    let mark = CGMutablePath()
    mark.addRoundedRect(in: CGRect(x: 33, y: 29, width: 42, height: 50), cornerWidth: 5, cornerHeight: 5)
    mark.addRect(CGRect(x: 39, y: 34, width: 30, height: 21))
    for y in [60, 70] {
        for x in [40, 51, 62] {
            mark.addRect(CGRect(x: x, y: y, width: 7, height: 5))
        }
    }
    context.setFillColor(color(0xFFFFFF))
    context.addPath(mark)
    context.fillPath(using: .evenOdd)

    context.move(to: CGPoint(x: 54, y: 36))
    context.addCurve(to: CGPoint(x: 61, y: 47), control1: CGPoint(x: 56, y: 40), control2: CGPoint(x: 61, y: 44))
    context.addCurve(to: CGPoint(x: 54, y: 53), control1: CGPoint(x: 61, y: 50.5), control2: CGPoint(x: 58, y: 53))
    context.addCurve(to: CGPoint(x: 47, y: 47), control1: CGPoint(x: 50, y: 53), control2: CGPoint(x: 47, y: 50.5))
    context.addCurve(to: CGPoint(x: 54, y: 36), control1: CGPoint(x: 47, y: 44), control2: CGPoint(x: 52, y: 40))
    context.closePath()
    context.fillPath()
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

let bod = screenshot("01-bod-volume-load")
guard let source = CGImageSourceCreateWithURL(bod as CFURL, nil),
      let result = CGImageSourceCreateImageAtIndex(source, 0, nil)
else { fatalError("Capture 01-bod-volume-load.png before generating graphics") }

writePNG(directory.appendingPathComponent("feature-graphic.png"), 1024, 500, alpha: .noneSkipLast) { context in
    fill(context, CGRect(x: 0, y: 0, width: 1024, height: 500), pale)
    text(context, "水質・排水計算", x: 82, baseline: 231, size: 58, weight: .heavy, rgb: ink)
    text(context, "単位換算と途中式つき", x: 85, baseline: 292, size: 29, weight: .semibold, rgb: blue)
    drawScreen(context, result, x: 630, y: 55, width: 312)
}

if CommandLine.arguments.contains("--site") {
    let temporary = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    try FileManager.default.createDirectory(at: temporary, withIntermediateDirectories: true)
    defer { try? FileManager.default.removeItem(at: temporary) }
    let share = temporary.appendingPathComponent("share.png")
    let privacy = temporary.appendingPathComponent("privacy.png")
    writePNG(share, 1200, 630, alpha: .noneSkipLast) { context in
        fill(context, CGRect(x: 0, y: 0, width: 1200, height: 630), pale)
        text(context, "水質・排水計算", x: 80, baseline: 288, size: 68, weight: .heavy, rgb: ink)
        text(context, "単位換算と途中式つき", x: 83, baseline: 361, size: 33, weight: .semibold, rgb: blue)
        drawScreen(context, result, x: 743, y: 73, width: 357)
    }
    writePNG(privacy, 1200, 630, alpha: .noneSkipLast) { context in
        fill(context, CGRect(x: 0, y: 0, width: 1200, height: 630), pale)
        icon(context, in: CGRect(x: 80, y: 103, width: 92, height: 92))
        text(context, "水質・排水計算", x: 80, baseline: 298, size: 52, weight: .semibold, rgb: blue)
        text(context, "プライバシーポリシー", x: 80, baseline: 410, size: 72, weight: .heavy, rgb: ink)
    }
    try writeWebP(share, "water-calculator-share.webp")
    try writeWebP(privacy, "water-calculator-privacy-share.webp")
    try writeWebP(launcher, "water-calculator-icon.webp", resize: 144)
    try writeWebP(bod, "water-calculator-bod.webp")
    try writeWebP(screenshot("02-calculator-list"), "water-calculator-list.webp")
    try writeWebP(screenshot("03-svi"), "water-calculator-svi.webp")
}
