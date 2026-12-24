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

// Read the same colors and mark the Android launcher uses.
func attribute(_ name: String, in xml: String) -> String {
    let prefix = name + "=\""
    guard let start = xml.range(of: prefix)?.upperBound,
          let end = xml[start...].firstIndex(of: "\"")
    else { fatalError("Missing attribute \(name)") }
    return String(xml[start..<end])
}

func launcherBackground(from xml: String) -> CGColor {
    guard let start = xml.firstIndex(of: "#"),
          let end = xml[start...].firstIndex(of: "<"),
          let rgb = UInt32(xml[xml.index(after: start)..<end], radix: 16)
    else { fatalError("Missing launcher background color") }
    return color(rgb)
}

// Our launcher vectors use only absolute moves, lines, cubics and closes.
func launcherPath(from data: String) -> CGPath {
    let path = CGMutablePath()
    let commands = try! NSRegularExpression(pattern: "[MLCZ][^MLCZ]*")
    for match in commands.matches(in: data, range: NSRange(data.startIndex..., in: data)) {
        let command = data[Range(match.range, in: data)!]
        let values = command.dropFirst().split { $0 == "," || $0.isWhitespace }.map { Double($0)! }
        switch (command.first!, values.count) {
        case ("M", 2): path.move(to: CGPoint(x: values[0], y: values[1]))
        case ("L", 2): path.addLine(to: CGPoint(x: values[0], y: values[1]))
        case ("C", 6):
            path.addCurve(to: CGPoint(x: values[4], y: values[5]),
                          control1: CGPoint(x: values[0], y: values[1]),
                          control2: CGPoint(x: values[2], y: values[3]))
        case ("Z", 0): path.closeSubpath()
        default: fatalError("Unsupported launcher path command \(command)")
        }
    }
    return path
}

func drawMark(_ path: CGPath, foreground: CGColor, in context: CGContext, center: CGPoint, scale: CGFloat) {
    context.saveGState()
    context.translateBy(x: center.x, y: center.y)
    context.scaleBy(x: scale, y: -scale)
    context.translateBy(x: -54, y: -54)
    context.setFillColor(foreground)
    context.addPath(path)
    context.fillPath(using: .evenOdd)
    context.restoreGState()
}

func writePNG(
    _ name: String, in directory: URL, width: Int, height: Int, alpha: CGImageAlphaInfo,
    draw: (CGContext, CGRect) -> Void
) {
    guard let context = CGContext(
        data: nil, width: width, height: height, bitsPerComponent: 8,
        bytesPerRow: 0, space: colorSpace, bitmapInfo: alpha.rawValue
    ) else { fatalError("Cannot create bitmap for \(name)") }

    draw(context, CGRect(x: 0, y: 0, width: width, height: height))
    let url = directory.appendingPathComponent(name)
    guard let image = context.makeImage(),
          let destination = CGImageDestinationCreateWithURL(url as CFURL, "public.png" as CFString, 1, nil)
    else { fatalError("Cannot create image for \(name)") }
    CGImageDestinationAddImage(destination, image, nil)
    guard CGImageDestinationFinalize(destination) else { fatalError("Cannot write \(name)") }
}

for (module, title) in [("pollution-study", "公害防止管理者 水質"), ("energy-manager", "エネルギー管理士")] {
    let app = root.appendingPathComponent("apps/\(module)")
    let res = app.appendingPathComponent("src/main/res")
    let vector = try String(contentsOf: res.appendingPathComponent("drawable/ic_launcher_foreground.xml"), encoding: .utf8)
    let colors = try String(contentsOf: res.appendingPathComponent("values/colors.xml"), encoding: .utf8)
    let foreground = color(UInt32(attribute("android:fillColor", in: vector).dropFirst(), radix: 16)!)
    let background = launcherBackground(from: colors)
    let path = launcherPath(from: attribute("android:pathData", in: vector))
    let directory = app.appendingPathComponent("google-play/graphics")
    try FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)

    writePNG("icon-512.png", in: directory, width: 512, height: 512, alpha: .premultipliedLast) { context, bounds in
        context.setFillColor(background)
        context.fill(bounds)
        drawMark(path, foreground: foreground, in: context, center: CGPoint(x: 256, y: 256), scale: 6.5)
    }

    writePNG("feature-graphic.png", in: directory, width: 1024, height: 500, alpha: .noneSkipLast) { context, bounds in
        let gradient = CGGradient(
            colorsSpace: colorSpace,
            colors: [background, background, color(0x151D26)] as CFArray,
            locations: [0, 0.53, 1]
        )!
        context.drawLinearGradient(
            gradient, start: CGPoint(x: 0, y: bounds.maxY), end: CGPoint(x: bounds.maxX, y: 0),
            options: [.drawsBeforeStartLocation, .drawsAfterEndLocation]
        )

        context.setStrokeColor(foreground.copy(alpha: 0.15)!)
        context.setLineWidth(1)
        for radius: CGFloat in [102, 128, 154] {
            context.strokeEllipse(in: CGRect(x: 218 - radius, y: 250 - radius,
                                            width: 2 * radius, height: 2 * radius))
        }
        context.setFillColor(background)
        context.fillEllipse(in: CGRect(x: 132, y: 164, width: 172, height: 172))
        drawMark(path, foreground: foreground, in: context, center: CGPoint(x: 218, y: 250), scale: 2.85)

        let font = CTFontCreateWithName("HiraginoSans-W6" as CFString, 50, nil)
        let title = NSAttributedString(
            string: title,
            attributes: [
                NSAttributedString.Key(kCTFontAttributeName as String): font,
                NSAttributedString.Key(kCTForegroundColorAttributeName as String): foreground,
            ]
        )
        let line = CTLineCreateWithAttributedString(title)
        let inkBounds = CTLineGetBoundsWithOptions(line, .useGlyphPathBounds)
        context.textPosition = CGPoint(x: 415 - inkBounds.minX, y: 250 - inkBounds.midY)
        CTLineDraw(line, context)
    }
}
