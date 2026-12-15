import SwiftUI

struct MarkAnchor: PreferenceKey {
    static let defaultValue: Anchor<CGRect>? = nil
    static func reduce(value: inout Anchor<CGRect>?, nextValue: () -> Anchor<CGRect>?) {
        if let next = nextValue() { value = next }
    }
}

// 共享图标的 256 点坐标。动画结束时直接把绘制交还给静态首页。
struct PortaSymbol: View {
    let time: CGFloat
    let dock: CGFloat
    let paper: Color
    var repeatMode: Bool = false
    @Environment(\.colorScheme) private var scheme

    private static func polygon(_ a: [CGFloat]) -> Path {
        var path = Path()
        path.move(to: CGPoint(x:a[0],y:a[1]))
        for i in stride(from:2,to:a.count,by:2) {
            path.addLine(to:CGPoint(x:a[i],y:a[i+1]))
        }
        path.closeSubpath()
        return path
    }
    private static let faces = [
        polygon([128,42,198,82,174,96,128,70,82,96,82,150,58,164,58,82]),
        polygon([198,82,198,168,128,208,104,194,174,154,174,96]),
        polygon([128,208,58,168,82,154,128,180,152,166,152,110,174,96,174,154,128,180])
    ]
    private static let ring = polygon([128,105.5,147.5,116.75,147.5,139.25,128,150.5,108.5,139.25,108.5,116.75])

    private static let lightTint = [0x0e6b47,0xc07d2a,0x92baa9]
    private static let darkTint = [0x3ae8a5,0xe0a342,0x155842]
    private static let deg = CGFloat.pi / 180

    private static func blend(_ a: Int, _ b: Int, _ p: CGFloat) -> Color {
        let k = unit(p)
        let r = mix(CGFloat((a >> 16) & 255), CGFloat((b >> 16) & 255), k) / 255
        let g = mix(CGFloat((a >> 8) & 255), CGFloat((b >> 8) & 255), k) / 255
        let bl = mix(CGFloat(a & 255), CGFloat(b & 255), k) / 255
        return Color(red: Double(r), green: Double(g), blue: Double(bl))
    }

    private static func leftChevron(_ moveP: CGFloat, _ extP: CGFloat) -> Path {
        let arcOut = sin(.pi * moveP)
        let ax = mix(44,58,moveP) - 7.5*arcOut
        let ay = mix(128,82,moveP) - 4.0*arcOut
        let angTop = mix(-55.305,-29.7449,moveP)*deg
        let angBot = mix(55.305,90,moveP)*deg
        let uT = CGPoint(x:cos(angTop),y:sin(angTop)), uB = CGPoint(x:cos(angBot),y:sin(angBot))
        let nT = CGPoint(x:-uT.y,y:uT.x), nB = CGPoint(x:uB.y,y:-uB.x)
        let th = mix(13.6,24,smooth(moveP*0.5+extP*0.5))
        let half = (angBot-angTop)*0.5, bis = (angTop+angBot)*0.5
        let miter = th / sin(half)
        let extA = silkUnfurl(extP/0.64), extB = silkSweep((extP-0.24)/0.76)
        let lenTop = mix(55.34,80.6226,extA), lenBot = mix(55.34,82,extA)
        let p4 = CGPoint(x:cos(bis)*miter,y:sin(bis)*miter)
        let p0 = CGPoint(x:uT.x*lenTop,y:uT.y*lenTop), p6 = CGPoint(x:uB.x*lenBot,y:uB.y*lenBot)
        let p3 = CGPoint(x:p0.x+th*nT.x*(1-extA),y:p0.y+mix(th*nT.y,28,extA))
        let p5 = CGPoint(x:p6.x+mix(th*nB.x,24,extA),y:p6.y+mix(th*nB.y,-14,extA))
        let p1 = CGPoint(x:p0.x+70*extB,y:p0.y+40*extB), p2 = CGPoint(x:p3.x+46*extB,y:p3.y+26*extB)
        return polygon([ax+p0.x,ay+p0.y,ax+p1.x,ay+p1.y,ax+p2.x,ay+p2.y,ax+p3.x,ay+p3.y,
                        ax+p4.x,ay+p4.y,ax+p5.x,ay+p5.y,ax+p6.x,ay+p6.y,ax,ay])
    }

    private static func rightChevron(_ moveP: CGFloat, _ extP: CGFloat) -> Path {
        let arcOut = sin(.pi * moveP)
        let ax = mix(212,198,moveP) + 7.5*arcOut
        let ay = mix(128,168,moveP) + 4.0*arcOut
        let angUp = mix(235.305,270,moveP)*deg
        let angLow = mix(124.695,150.2551,moveP)*deg
        let uU = CGPoint(x:cos(angUp),y:sin(angUp)), uL = CGPoint(x:cos(angLow),y:sin(angLow))
        let nU = CGPoint(x:uU.y,y:-uU.x), nL = CGPoint(x:-uL.y,y:uL.x)
        let th = mix(13.6,24,smooth(moveP*0.5+extP*0.5))
        let half = (angUp-angLow)*0.5, bis = (angUp+angLow)*0.5
        let miter = th / sin(half)
        let extA = silkUnfurl(extP/0.88)
        let lenUp = mix(55.34,86,extA), lenLow = mix(55.34,80.6226,extA)
        let p4 = CGPoint(x:cos(bis)*miter,y:sin(bis)*miter)
        let p0 = CGPoint(x:uU.x*lenUp,y:uU.y*lenUp), p2 = CGPoint(x:uL.x*lenLow,y:uL.y*lenLow)
        let p5 = CGPoint(x:p0.x+mix(th*nU.x,-24,extA),y:p0.y+mix(th*nU.y,14,extA))
        let p3 = CGPoint(x:p2.x+mix(th*nL.x,-24,extA),y:p2.y+mix(th*nL.y,-14,extA))
        return polygon([ax+p0.x,ay+p0.y,ax,ay,ax+p2.x,ay+p2.y,ax+p3.x,ay+p3.y,ax+p4.x,ay+p4.y,ax+p5.x,ay+p5.y])
    }

    private static func face2Path(_ p: CGFloat) -> Path {
        if p >= 0.996 { return faces[2] }
        let s1 = silkUnfurl(p/0.54), s2 = silkSweep((p-0.30)/0.70)
        let s2a = expoOut(s2/0.46), s2b = silkSweep((s2-0.18)/0.82)
        let obx = mix(58,128,s1), oby = mix(168,208,s1)
        let ibx = mix(82,128,s1), iby = mix(154,180,s1)
        let mixX = mix(ibx,152,s2a), mixY = mix(iby,166,s2a)
        let moxX = mix(ibx,174,s2a), moxY = mix(iby,154,s2a)
        let tixX = mix(mixX,152,s2b), tixY = mix(mixY,110,s2b)
        let toxX = mix(moxX,174,s2b), toxY = mix(moxY,96,s2b)
        return polygon([obx,oby,58,168,82,154,ibx,iby,mixX,mixY,tixX,tixY,toxX,toxY,moxX,moxY,ibx,iby])
    }

    private func drawStatic(_ c: inout GraphicsContext, _ tint: [Int], _ fg: Int, _ dotHex: Int, _ dark: Bool) {
        let seamStyle = StrokeStyle(lineWidth: 2.6, lineJoin: .round)
        for idx in 0..<3 {
            c.fill(Self.faces[idx], with: .color(.ink(tint[idx])))
            c.stroke(Self.faces[idx], with: .color(paper), style: seamStyle)
        }
        c.fill(Self.ring, with: .color(paper))
        c.stroke(Self.ring, with: .color(.ink(fg)), style: StrokeStyle(lineWidth: 3.0, lineJoin: .round))
        if dark {
            c.fill(Path(ellipseIn: CGRect(x:114.5,y:114.5,width:27,height:27)),
                   with: .color(Color.ink(dotHex).opacity(0.16)))
        }
        c.fill(Path(ellipseIn: CGRect(x:120.8,y:120.8,width:14.4,height:14.4)), with: .color(.ink(dotHex)))
    }

    private func drawRipple(_ c: inout GraphicsContext, _ tStart: CGFloat, _ tEnd: CGFloat, _ dotHex: Int, _ dark: Bool, _ maxScale: CGFloat) {
        guard time >= tStart && time <= tEnd else { return }
        let p = expoOut((time-tStart)/(tEnd-tStart))
        let alpha = pow(1-p, 1.5) * (dark ? 0.62 : 0.46)
        guard alpha > 0.01 else { return }
        let sc = mix(0.28,maxScale,p)
        var r = c
        r.translateBy(x:128,y:128); r.rotate(by:.degrees(Double(mix(-24,6,p))))
        r.scaleBy(x:sc,y:sc); r.translateBy(x:-128,y:-128)
        r.stroke(Self.ring, with:.color(Color.ink(dotHex).opacity(Double(alpha))), lineWidth: mix(2.6,0.7,p)/sc)
    }

    private func draw(_ c: inout GraphicsContext, _ size: CGSize) {
        let dark = scheme == .dark
        let tint = dark ? Self.darkTint : Self.lightTint
        let fg = tint[0]
        let dotHex = dark ? 0xf2c166 : 0xc07d2a
        let scale = min(size.width,size.height)/256
        c.translateBy(x:size.width/2,y:size.height/2)

        if dock >= 0.999 {
            c.scaleBy(x:scale,y:scale); c.translateBy(x:-128,y:-128)
            drawStatic(&c,tint,fg,dotHex,dark)
            return
        }
        if repeatMode {
            c.scaleBy(x:scale,y:scale); c.translateBy(x:-128,y:-128)
            drawRipple(&c,25,360,dotHex,dark,2.15)
            let lin = unit((time-40)/370), pop = elasticBloom(lin), a = smooth(lin/0.25)
            if a > 0.01 {
                var o = c
                o.opacity = Double(a)
                o.translateBy(x:128,y:128); o.rotate(by:.degrees(Double(mix(-20,0,expoOut(lin)))))
                o.scaleBy(x:mix(0.58,1,pop),y:mix(0.58,1,pop)); o.translateBy(x:-128,y:-128)
                let seam = StrokeStyle(lineWidth:2.6,lineJoin:.round)
                for idx in 0..<3 {
                    o.fill(Self.faces[idx],with:.color(.ink(tint[idx])))
                    o.stroke(Self.faces[idx],with:.color(paper),style:seam)
                }
                o.fill(Self.ring,with:.color(paper))
                o.stroke(Self.ring,with:.color(.ink(fg)),style:StrokeStyle(lineWidth:3.0,lineJoin:.round))
            }
            let r = max(0.5, mix(0.5,7.2,elasticBloom(unit(time/240))) + sin(.pi*unit(time/120))*2.5)
            c.fill(Path(ellipseIn:CGRect(x:128-r,y:128-r,width:2*r,height:2*r)),with:.color(.ink(dotHex)))
            return
        }

        // First Launch 2750ms ceremony
        var breath: CGFloat = 1, twist: CGFloat = 0
        if time >= 970 && time < 1940 {
            let dip = -0.04 * smooth((time-970)/80) * (1 - silkSweep((time-1050)/730))
            let wave = sin(.pi * unit((time-1600)/320)) * 0.016
            breath = 1 + dip + wave
            twist = -4 * sin(.pi * smooth((time-1020)/760)) * (1 - smooth((time-1560)/220))
        }
        c.scaleBy(x:scale*breath,y:scale*breath)
        if abs(twist) > 0.01 { c.rotate(by:.degrees(Double(twist))) }
        c.translateBy(x:-128,y:-128)

        let moveP = expoOut((time-1020)/400), extP = silkUnfurl((time-1120)/660)
        let face2P = silkSweep((time-1335)/445), tenseP = sin(.pi*unit((time-1065)/60))
        let impP = whipSnapIn((time-1095)/145), bloomP = elasticBloom((time-1245)/520)
        let bloomLin = unit((time-1245)/520), toneP = smooth((time-1065)/665), seamA = smooth((extP-0.12)/0.58)
        let seamStyle = StrokeStyle(lineWidth:2.6,lineJoin:.round)

        if time < 990 {
            var cx: CGFloat = 60, vis = true
            if time < 500 { vis = !(time >= 185 && time < 335) }
            else if time < 625 { cx = 128 }
            else if time < 735 { cx = 196 }
            else { cx = 232; if time > 970 { vis = false } }
            if vis { c.fill(Path(CGRect(x:cx-14,y:171,width:28,height:7.5)),with:.color(.ink(fg))) }
        }
        if time >= 500 {
            let a0 = unit((time-500)/22)
            let p0 = (moveP >= 0.998 && extP >= 0.998) ? Self.faces[0] : Self.leftChevron(moveP,extP)
            c.fill(p0,with:.color(Self.blend(fg,tint[0],toneP).opacity(Double(a0))))
            if seamA > 0.01 { c.stroke(p0,with:.color(paper.opacity(Double(seamA*a0))),style:seamStyle) }
        }
        if time >= 735 {
            let a1 = unit((time-735)/22)
            let p1 = (moveP >= 0.998 && extP >= 0.998) ? Self.faces[1] : Self.rightChevron(moveP,extP)
            c.fill(p1,with:.color(Self.blend(fg,tint[1],toneP).opacity(Double(a1))))
            if seamA > 0.01 { c.stroke(p1,with:.color(paper.opacity(Double(seamA*a1))),style:seamStyle) }
        }
        if face2P > 0.004 {
            let p2 = Self.face2Path(face2P), a2 = smooth(face2P*3.2)
            c.fill(p2,with:.color(Self.blend(fg,tint[2],min(1,toneP*1.15)).opacity(Double(a2))))
            if seamA > 0.01 { c.stroke(p2,with:.color(paper.opacity(Double(seamA*a2))),style:seamStyle) }
        }
        if time >= 625 {
            let stA = unit((time-625)/22)
            drawRipple(&c,1240,1620,dotHex,dark,2.05)
            if bloomLin > 0.002 {
                let sc = max(0.05, mix(0.06,1,bloomP))
                var cr = c
                cr.opacity = Double(smooth(bloomLin/0.16))
                cr.translateBy(x:128,y:128); cr.rotate(by:.degrees(Double(mix(-36,0,expoOut(bloomLin)))))
                cr.scaleBy(x:sc,y:sc); cr.translateBy(x:-128,y:-128)
                cr.fill(Self.ring,with:.color(paper))
                cr.stroke(Self.ring,with:.color(.ink(fg)),style:StrokeStyle(lineWidth:mix(5.0,3.0,expoOut(bloomLin)),lineJoin:.round))
            }
            if time < 1240 {
                let pre = time < 1095 ? tenseP*2.8 : 0
                let dx = mix(21+pre,0,impP), halfH = mix(49+pre*1.4,0,smooth(impP/0.90))
                let sw = mix(13.6,8.2,impP), col = Self.blend(fg,dotHex,smooth(impP)).opacity(Double(stA))
                var hc = c
                hc.translateBy(x:128,y:128); hc.rotate(by:.degrees(Double(impP*16))); hc.translateBy(x:-128,y:-128)
                if halfH > 0.8 {
                    var stems = Path()
                    stems.move(to:CGPoint(x:128-dx,y:128-halfH)); stems.addLine(to:CGPoint(x:128-dx,y:128+halfH))
                    stems.move(to:CGPoint(x:128+dx,y:128-halfH)); stems.addLine(to:CGPoint(x:128+dx,y:128+halfH))
                    hc.stroke(stems,with:.color(col),style:StrokeStyle(lineWidth:sw,lineCap:.butt))
                }
                let bw = mix(42+pre*2,11,impP), bh = mix(13.2,11,smooth(impP)), br = mix(0,5.5,pow(impP,0.6))
                hc.fill(Path(roundedRect:CGRect(x:128-bw/2,y:128-bh/2,width:bw,height:bh),cornerRadius:br),with:.color(col))
            } else {
                let kick = sin(.pi*unit((time-1240)/115))*3.4
                let r = max(1, mix(5.2,7.2,elasticBloom(unit((time-1240)/260))) + kick)
                c.fill(Path(ellipseIn:CGRect(x:128-r,y:128-r,width:2*r,height:2*r)),
                       with:.color(Color.ink(dotHex).opacity(Double(stA))))
            }
        }
    }

    var body: some View {
        Canvas { context, size in draw(&context,size) }
    }
}

private func unit(_ t: CGFloat) -> CGFloat { min(1,max(0,t)) }
private func smooth(_ t: CGFloat) -> CGFloat { let p = unit(t); return p*p*(3-2*p) }
private func mix(_ a: CGFloat, _ b: CGFloat, _ p: CGFloat) -> CGFloat { a+(b-a)*p }
private func bezier(_ t: CGFloat, _ x1: CGFloat, _ y1: CGFloat, _ x2: CGFloat, _ y2: CGFloat) -> CGFloat {
    let p = unit(t)
    if p <= 0 { return 0 }; if p >= 1 { return 1 }
    let cx = 3*x1, bx = 3*(x2-x1)-cx, ax = 1-cx-bx
    let cy = 3*y1, by = 3*(y2-y1)-cy, ay = 1-cy-by
    var u = p
    for _ in 0..<6 {
        let dx = ((ax*u+bx)*u+cx)*u - p, d = (3*ax*u+2*bx)*u + cx
        if abs(dx) < 1e-5 || abs(d) < 1e-6 { break }
        u -= dx / d
    }
    return ((ay*u+by)*u+cy)*u
}
private func expoOut(_ t: CGFloat) -> CGFloat { bezier(t,0.16,1.00,0.30,1.00) }
private func silkSweep(_ t: CGFloat) -> CGFloat { bezier(t,0.28,0.04,0.14,1.00) }
private func silkUnfurl(_ t: CGFloat) -> CGFloat { bezier(t,0.22,0.12,0.12,1.00) }
private func whipSnapIn(_ t: CGFloat) -> CGFloat { bezier(t,0.68,0.00,0.84,1.00) }
private func elasticBloom(_ t: CGFloat) -> CGFloat { bezier(t,0.16,1.18,0.30,1.00) }
private func handoff(_ t: CGFloat) -> CGFloat { bezier(t,0.22,1.00,0.36,1.00) }

private struct MarkLayer: View, Equatable {
    let time: CGFloat
    let dock: CGFloat
    let paper: Color
    var repeatMode: Bool = false
    var body: some View { PortaSymbol(time:time,dock:dock,paper:paper,repeatMode:repeatMode) }
}

struct Opening: View {
    let anchor: Anchor<CGRect>?
    let paper: Color
    var full: Bool = true
    let finish: () -> Void
    @Environment(\.colorScheme) private var scheme
    @State private var start = Date()

    private func frame(_ time: CGFloat, _ geo: GeometryProxy) -> some View {
        let destination = anchor.map { geo[$0] }
        let p = full ? handoff((time-2120)/590) : handoff((time-500)/445)
        let side = min(136,geo.size.height*0.34,geo.size.width*0.44)
        let portaIn: CGFloat = full ? 1460 : 160
        let portaFull: CGFloat = full ? 1850 : 380
        let portaOut: CGFloat = full ? 2090 : 475
        let homeShow: CGFloat = full ? 2220 : 560
        let x = geo.size.width/2
        let lift = 16 * handoff((time-portaIn)/(full ? 380 : 220))
        let y = geo.size.height*0.48 - lift
        let endX = destination?.midX ?? x
        let endY = destination?.midY ?? 29
        let endSize = destination?.width ?? 30
        let width = side+(endSize-side)*p
        let yNow = y + (endY-y)*p
        let pIn = handoff((time-portaIn)/(portaFull-portaIn))
        let pOut = smooth((time-portaOut)/(full ? 250 : 180))
        let wordScale = mix(0.96,1.0,pIn) * (1 - 0.12*pOut)
        let accent: Color = .ink(scheme == .dark ? 0x3ae8a5 : 0x0e6b47)
        return ZStack {
            paper.ignoresSafeArea().opacity(Double(1-smooth((time-homeShow)/(full ? 320 : 220))))
            Group {
                if full {
                    MarkLayer(time:min(time,1780),dock:0,paper:paper,repeatMode:false).equatable()
                } else {
                    MarkLayer(time:min(time,410),dock:0,paper:paper,repeatMode:true).equatable()
                }
            }
            .frame(width:side,height:side)
            .scaleEffect(width/max(1,side))
            .position(x:x+(endX-x)*p,y:yNow)
            Text("PORTA")
                .font(.system(size:22,weight:.bold,design:.monospaced))
                .tracking(mix(10.5,6.0,pIn))
                .foregroundStyle(accent)
                .opacity(Double(time < portaIn ? 0 : pIn*(1-pOut)))
                .scaleEffect(wordScale)
                .position(x:x,y:yNow+width*0.49+34*wordScale+10*(1-pIn)-8*pOut)
        }.contentShape(Rectangle())
    }

    var body: some View {
        GeometryReader { geo in
            TimelineView(.animation) { tick in
                frame(CGFloat(tick.date.timeIntervalSince(start))*1000,geo)
            }
        }
        .contentShape(Rectangle())
        .onTapGesture(perform:finish)
        .accessibilityElement(children:.ignore)
        .accessibilityLabel("跳过开场动画")
        .accessibilityAddTraits(.isButton)
        .accessibilityAction(perform:finish)
        .task {
            do {
                if full { try await Task.sleep(for:.milliseconds(2750)) }
                else { try await Task.sleep(for:.milliseconds(980)) }
            } catch { return }
            finish()
        }
    }
}
