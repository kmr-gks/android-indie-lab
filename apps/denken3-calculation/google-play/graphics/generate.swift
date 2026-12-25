import AppKit
import CoreGraphics
import CoreText
import Foundation
import ImageIO

let directory = URL(fileURLWithPath: #filePath).standardizedFileURL.deletingLastPathComponent()
let assets = directory.appendingPathComponent("../../../../site/assets").standardizedFileURL
let space = CGColorSpace(name: CGColorSpace.sRGB)!
let blue: UInt32 = 0x35478F
let ink: UInt32 = 0x222E58
let pale: UInt32 = 0xEEF2FC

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
    // Reproduce the launcher vector in ic_drill.xml.
    let outline = CGMutablePath()
    outline.addRoundedRect(in: CGRect(x: 34, y: 30, width: 40, height: 48), cornerWidth: 5, cornerHeight: 5)
    outline.addRect(CGRect(x: 39, y: 35, width: 30, height: 38))
    context.setFillColor(color(0xFFFFFF))
    context.addPath(outline)
    context.fillPath(using: .evenOdd)
    fill(context, CGRect(x: 44, y: 41, width: 20, height: 11), 0xC6D1FF)
    for (y, height) in [(58, 5), (66, 4)] {
        for x in [44, 56] {
            fill(context, CGRect(x: x, y: y, width: 8, height: height), 0xC6D1FF)
        }
    }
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

let calculator = screenshot("02-calculator")
guard let source = CGImageSourceCreateWithURL(calculator as CFURL, nil),
      let result = CGImageSourceCreateImageAtIndex(source, 0, nil)
else { fatalError("Capture 02-calculator.png before generating graphics") }

writePNG(directory.appendingPathComponent("feature-graphic.png"), 1024, 500, alpha: .noneSkipLast) { context in
    fill(context, CGRect(x: 0, y: 0, width: 1024, height: 500), pale)
    text(context, "電験三種 計算ドリル", x: 74, baseline: 222, size: 48, weight: .heavy, rgb: ink)
    text(context, "数値を変えて計算を練習", x: 77, baseline: 280, size: 29, weight: .semibold, rgb: blue)
    drawScreen(context, result, x: 655, y: 45, width: 238)
}

if CommandLine.arguments.contains("--site") {
    let temporary = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
    try FileManager.default.createDirectory(at: temporary, withIntermediateDirectories: true)
    defer { try? FileManager.default.removeItem(at: temporary) }
    let share = temporary.appendingPathComponent("share.png")
    let privacy = temporary.appendingPathComponent("privacy.png")
    writePNG(share, 1200, 630, alpha: .noneSkipLast) { context in
        fill(context, CGRect(x: 0, y: 0, width: 1200, height: 630), pale)
        text(context, "電験三種 計算ドリル", x: 80, baseline: 286, size: 58, weight: .heavy, rgb: ink)
        text(context, "数値を変えて計算を練習", x: 83, baseline: 361, size: 33, weight: .semibold, rgb: blue)
        drawScreen(context, result, x: 801, y: 73, width: 273)
    }
    writePNG(privacy, 1200, 630, alpha: .noneSkipLast) { context in
        fill(context, CGRect(x: 0, y: 0, width: 1200, height: 630), pale)
        icon(context, in: CGRect(x: 80, y: 103, width: 92, height: 92))
        text(context, "電験三種 計算ドリル", x: 80, baseline: 298, size: 52, weight: .semibold, rgb: blue)
        text(context, "プライバシーポリシー", x: 80, baseline: 410, size: 72, weight: .heavy, rgb: ink)
    }
    try writeWebP(share, "denken3-calculation-share.webp")
    try writeWebP(privacy, "denken3-calculation-privacy-share.webp")
    try writeWebP(launcher, "denken3-calculation-icon.webp", resize: 144)
    for (input, name) in [
        ("02-calculator", "calculator"),
        ("03-explanation", "explanation"),
        ("04-formulas", "formulas"),
        ("05-results", "results"),
    ] {
        try writeWebP(screenshot(input), "denken3-calculation-\(name).webp")
    }
}
