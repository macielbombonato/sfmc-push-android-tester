// Gera os PNGs de identidade visual (nuvem + fundo azul Salesforce). Uso: swift tools/gen-brand.swift <pasta-de-saida>
import AppKit
import CoreGraphics

let out = CommandLine.arguments.count > 1 ? CommandLine.arguments[1] : "out"
try? FileManager.default.createDirectory(atPath: out, withIntermediateDirectories: true)

let blue = CGColor(srgbRed: 1/255, green: 118/255, blue: 211/255, alpha: 1)   // #0176D3
let white = CGColor(gray: 1, alpha: 1)

func cloud(_ c: CGContext, in rect: CGRect, color: CGColor) {
  // Geometria da nuvem em caixa 100x62
  let sx = rect.width / 100, sy = rect.height / 62
  func circ(_ x: CGFloat, _ y: CGFloat, _ r: CGFloat) -> CGRect { CGRect(x: rect.minX + (x - r) * sx, y: rect.minY + (62 - y - r) * sy, width: 2 * r * sx, height: 2 * r * sy) }
  c.setFillColor(color)
  for (x, y, r) in [(22.0, 40.0, 16.0), (40.0, 26.0, 20.0), (64.0, 25.0, 18.0), (80.0, 40.0, 16.0)] as [(CGFloat, CGFloat, CGFloat)] { c.fillEllipse(in: circ(x, y, r)) }
  c.fill(CGRect(x: rect.minX + 22 * sx, y: rect.minY + 6 * sy, width: 58 * sx, height: 50 * sy * 0.62))
}

func render(_ w: Int, _ h: Int, _ path: String, draw: (CGContext, CGRect) -> Void) {
  let cs = CGColorSpace(name: CGColorSpace.sRGB)!
  let c = CGContext(data: nil, width: w, height: h, bitsPerComponent: 8, bytesPerRow: 0, space: cs, bitmapInfo: CGImageAlphaInfo.premultipliedLast.rawValue)!
  c.setShouldAntialias(true)
  draw(c, CGRect(x: 0, y: 0, width: w, height: h))
  let rep = NSBitmapImageRep(cgImage: c.makeImage()!)
  try! rep.representation(using: .png, properties: [:])!.write(to: URL(fileURLWithPath: path))
}

// Logo (nuvem branca, fundo transparente) — para cabeçalhos azuis
render(300, 186, "\(out)/brand-cloud.png") { c, r in cloud(c, in: r, color: white) }
// Logo azul (para fundos claros)
render(300, 186, "\(out)/brand-cloud-blue.png") { c, r in cloud(c, in: r, color: blue) }

// Ícone: quadrado azul cheio + nuvem branca (sem transparência, exigência do iOS) — 1024 e variações
func icon(_ size: Int, round: Bool = false, path: String) {
  render(size, size, path) { c, r in
    if round { c.addEllipse(in: r); c.clip() }
    c.setFillColor(blue); c.fill(r)
    let w = r.width * 0.64, h = w * 0.62
    cloud(c, in: CGRect(x: (r.width - w) / 2, y: (r.height - h) / 2, width: w, height: h), color: white)
  }
}
icon(1024, path: "\(out)/icon-1024.png")
for (name, px) in [("mdpi", 48), ("hdpi", 72), ("xhdpi", 96), ("xxhdpi", 144), ("xxxhdpi", 192)] {
  icon(px, path: "\(out)/mipmap-\(name)-ic_launcher.png")
  icon(px, round: true, path: "\(out)/mipmap-\(name)-ic_launcher_round.png")
}
