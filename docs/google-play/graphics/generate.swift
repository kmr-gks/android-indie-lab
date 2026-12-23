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

// The background color and even-odd paths match the Android launcher resources.
let evergreen = color(0x08493F)
let paleGreen = color(0xD6DFDA)

func drawMark(in context: CGContext, center: CGPoint, scale: CGFloat) {
    context.saveGState()
    context.translateBy(x: center.x, y: center.y)
    context.scaleBy(x: scale, y: -scale)
    context.translateBy(x: -54, y: -54)
    let path = CGMutablePath()
    path.move(to: CGPoint(x: 75, y: 33))
    path.addCurve(to: CGPoint(x: 33, y: 58), control1: CGPoint(x: 53, y: 33),
                  control2: CGPoint(x: 34, y: 40))
    path.addCurve(to: CGPoint(x: 49, y: 75), control1: CGPoint(x: 32, y: 68),
                  control2: CGPoint(x: 39, y: 75))
    path.addCurve(to: CGPoint(x: 75, y: 33), control1: CGPoint(x: 66, y: 75),
                  control2: CGPoint(x: 75, y: 57))
    path.closeSubpath()
    path.addLines(between: [
        CGPoint(x: 60, y: 40), CGPoint(x: 44, y: 57), CGPoint(x: 53, y: 57),
        CGPoint(x: 49, y: 69), CGPoint(x: 65, y: 51), CGPoint(x: 56, y: 51),
    ])
    path.closeSubpath()
    context.setFillColor(paleGreen)
    context.addPath(path)
    context.fillPath(using: .evenOdd)
    context.restoreGState()
}

func writePNG(
    _ name: String, width: Int, height: Int, alpha: CGImageAlphaInfo,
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

writePNG("icon-512.png", width: 512, height: 512, alpha: .premultipliedLast) { context, bounds in
    context.setFillColor(evergreen)
    context.fill(bounds)
    drawMark(in: context, center: CGPoint(x: 256, y: 256), scale: 6.5)
}

writePNG("feature-graphic.png", width: 1024, height: 500, alpha: .noneSkipLast) { context, bounds in
    let gradient = CGGradient(
        colorsSpace: colorSpace,
        colors: [color(0x146052), evergreen, color(0x063B34)] as CFArray,
        locations: [0, 0.53, 1]
    )!
    context.drawLinearGradient(
        gradient, start: CGPoint(x: 0, y: bounds.maxY), end: CGPoint(x: bounds.maxX, y: 0),
        options: [.drawsBeforeStartLocation, .drawsAfterEndLocation]
    )

    context.setStrokeColor(paleGreen.copy(alpha: 0.15)!)
    context.setLineWidth(1)
    for radius: CGFloat in [102, 128, 154] {
        context.strokeEllipse(in: CGRect(x: 218 - radius, y: 250 - radius,
                                        width: 2 * radius, height: 2 * radius))
    }
    context.setFillColor(evergreen)
    context.fillEllipse(in: CGRect(x: 132, y: 164, width: 172, height: 172))
    drawMark(in: context, center: CGPoint(x: 218, y: 250), scale: 2.85)

    let font = CTFontCreateWithName("HiraginoSans-W6" as CFString, 50, nil)
    let title = NSAttributedString(
        string: "環境・エネルギー資格",
        attributes: [
            NSAttributedString.Key(kCTFontAttributeName as String): font,
            NSAttributedString.Key(kCTForegroundColorAttributeName as String): paleGreen,
        ]
    )
    let line = CTLineCreateWithAttributedString(title)
    let inkBounds = CTLineGetBoundsWithOptions(line, .useGlyphPathBounds)
    context.textPosition = CGPoint(x: 415 - inkBounds.minX, y: 250 - inkBounds.midY)
    CTLineDraw(line, context)
}
