import CoreGraphics
import CoreText
import Foundation
import ImageIO

let root = URL(fileURLWithPath: #filePath).deletingLastPathComponent()
    .deletingLastPathComponent().deletingLastPathComponent()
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
    _ name: String, in directory: URL, width: Int, height: Int,
    draw: (CGContext, CGRect) -> Void
) {
    guard let context = CGContext(
        data: nil, width: width, height: height, bitsPerComponent: 8,
        bytesPerRow: 0, space: colorSpace, bitmapInfo: CGImageAlphaInfo.noneSkipLast.rawValue
    ) else { fatalError("Cannot create bitmap for \(name)") }

    draw(context, CGRect(x: 0, y: 0, width: width, height: height))
    let url = directory.appendingPathComponent(name)
    guard let image = context.makeImage(),
          let destination = CGImageDestinationCreateWithURL(url as CFURL, "public.png" as CFString, 1, nil)
    else { fatalError("Cannot create image for \(name)") }
    CGImageDestinationAddImage(destination, image, nil)
    guard CGImageDestinationFinalize(destination) else { fatalError("Cannot write \(name)") }
}

func drawIcon(_ image: CGImage, in context: CGContext, rect: CGRect) {
    let radius = rect.width * 0.22
    context.saveGState()
    context.addPath(CGPath(roundedRect: rect, cornerWidth: radius, cornerHeight: radius, transform: nil))
    context.clip()
    context.interpolationQuality = .high
    context.draw(image, in: rect)
    context.restoreGState()
}

func drawLabel(_ value: String, in context: CGContext, font: String, size: CGFloat,
               foreground: CGColor, x: CGFloat, centerY: CGFloat) {
    let line = CTLineCreateWithAttributedString(NSAttributedString(string: value, attributes: [
        NSAttributedString.Key(kCTFontAttributeName as String): CTFontCreateWithName(font as CFString, size, nil),
        NSAttributedString.Key(kCTForegroundColorAttributeName as String): foreground,
    ]))
    let inkBounds = CTLineGetBoundsWithOptions(line, .useGlyphPathBounds)
    context.textPosition = CGPoint(x: x - inkBounds.minX, y: centerY - inkBounds.midY)
    CTLineDraw(line, context)
}

func cover(_ context: CGContext, bounds: CGRect, icon: CGImage, title: String,
           background: CGColor, foreground: CGColor) {
    let gradient = CGGradient(
        colorsSpace: colorSpace, colors: [background, background, color(0x151D26)] as CFArray,
        locations: [0, 0.53, 1]
    )!
    context.drawLinearGradient(
        gradient, start: CGPoint(x: 0, y: bounds.maxY), end: CGPoint(x: bounds.maxX, y: 0),
        options: [.drawsBeforeStartLocation, .drawsAfterEndLocation]
    )
    let scale = bounds.width / 1024
    let size = 172 * scale
    drawIcon(icon, in: context, rect: CGRect(x: 132 * scale, y: bounds.midY - size / 2, width: size, height: size))
    drawLabel(title, in: context, font: "HiraginoSans-W6", size: 50 * scale,
              foreground: foreground, x: 415 * scale, centerY: bounds.midY)
}

func writeWebP(_ input: URL, _ name: String) throws {
    let assets = root.appendingPathComponent("site/assets")
    let command = Process()
    command.executableURL = URL(fileURLWithPath: "/usr/bin/env")
    command.arguments = ["cwebp", "-quiet", "-q", "88", input.path,
                         "-o", assets.appendingPathComponent(name).path]
    try command.run()
    command.waitUntilExit()
    guard command.terminationStatus == 0 else { fatalError("Cannot write \(name)") }
}

let apps: [(module: String, title: String, background: UInt32, foreground: UInt32, privacy: UInt32)] = [
    ("pollution-study", "公害防止管理者 水質", 0x075473, 0xE0F5FF, 0x10556E),
    ("energy-manager", "エネルギー管理士", 0x803913, 0xFFF0CC, 0x803D18),
]
for app in apps {
    let directory = root.appendingPathComponent("apps/\(app.module)/google-play/graphics")
    let iconURL = directory.appendingPathComponent("icon-512.png")
    guard let source = CGImageSourceCreateWithURL(iconURL as CFURL, nil),
          let icon = CGImageSourceCreateImageAtIndex(source, 0, nil)
    else { fatalError("Run python3 tools/app-icons/generate.py first") }

    let background = color(app.background)
    let foreground = color(app.foreground)
    writePNG("feature-graphic.png", in: directory, width: 1024, height: 500) { context, bounds in
        cover(context, bounds: bounds, icon: icon, title: app.title,
              background: background, foreground: foreground)
    }

    if CommandLine.arguments.contains("--site") {
        let temporary = FileManager.default.temporaryDirectory.appendingPathComponent(UUID().uuidString)
        try FileManager.default.createDirectory(at: temporary, withIntermediateDirectories: true)
        defer { try? FileManager.default.removeItem(at: temporary) }
        writePNG("share.png", in: temporary, width: 1200, height: 630) { context, bounds in
            cover(context, bounds: bounds, icon: icon, title: app.title,
                  background: background, foreground: foreground)
        }
        writePNG("privacy.png", in: temporary, width: 1200, height: 630) { context, bounds in
            context.setFillColor(color(app.privacy))
            context.fill(bounds)
            drawIcon(icon, in: context, rect: CGRect(x: 72, y: 193, width: 244, height: 244))
            drawLabel(app.title + " 問題演習", in: context, font: "HiraginoSans-W6", size: 53,
                      foreground: foreground, x: 360, centerY: bounds.midY + 57)
            drawLabel("プライバシーポリシー", in: context, font: "HiraginoSans-W6", size: 72,
                      foreground: foreground, x: 360, centerY: bounds.midY - 49)
        }
        try writeWebP(temporary.appendingPathComponent("share.png"), "\(app.module)-share.webp")
        try writeWebP(temporary.appendingPathComponent("privacy.png"), "\(app.module)-privacy-share.webp")
    }
}
