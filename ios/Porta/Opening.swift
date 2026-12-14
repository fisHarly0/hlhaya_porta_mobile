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
    private static let ring = polygon([128,98,154,113,154,143,128,158,102,143,102,113])
    private static let outline = polygon([128,42,202.5,85,202.5,171,128,214,53.5,171,53.5,85])
    private static let vectors: [CGPoint] = [CGPoint(x:-24,y:-32),CGPoint(x:36,y:0),CGPoint(x:-12,y:34)]

    private static let lightInk = [0x166b5c,0x56a18a,0xc79662]
    private static let darkInk = [0x8cdbc2,0x5ca696,0xd8b788]
    private static let silver = [0xf8fafc,0x94a3b8,0x334155]

    private func draw(_ c: inout GraphicsContext, _ size: CGSize) {
        let dark = scheme == .dark
        let ink = dark ? Self.darkInk : Self.lightInk
        let shell = smooth((time-185)/330) * (1-dock)
        let scale = min(size.width,size.height)/256
        c.translateBy(x:size.width/2,y:size.height/2)
        c.scaleBy(x:scale,y:scale)
        c.translateBy(x:-128,y:-128)
        if shell>0 {
            let half = 116*fall((time-120)/440)
            let radius = half+(52-half)*smooth((time-215)/355)
            let frame = CGRect(x:128-half,y:128-half,width:2*half,height:2*half)
            let tile = Path(roundedRect:frame,cornerRadius:radius)
            var plate = c
            plate.opacity = Double(shell)
            plate.fill(tile,with:.linearGradient(Gradient(colors:[.ink(0x181c22),.ink(0x08090c)]),
                        startPoint:frame.origin,endPoint:CGPoint(x:frame.maxX,y:frame.maxY)))
            plate.stroke(tile,with:.color(.ink(0x64748b)),lineWidth:4)
        }
        if time < 770 {
            let arc = fall(time/455)
            var guide = c
            guide.opacity = Double(1-smooth((time-460)/310))
            guide.translateBy(x:128,y:128)
            guide.rotate(by:.degrees(Double(-68*(1-arc))))
            guide.scaleBy(x:0.16+0.84*arc,y:0.16+0.84*arc)
            guide.translateBy(x:-128,y:-128)
            guide.stroke(Self.outline.trimmedPath(from:0,to:arc),with:.color(.ink(ink[0])),lineWidth:3)
        }
        for i in 0..<3 {
            let local = (time-170-CGFloat(i)*86)/440
            let p = fall(local)
            var part = c
            part.opacity = Double(smooth(local*1.65))
            part.translateBy(x:128+Self.vectors[i].x*(1-p),y:128+Self.vectors[i].y*(1-p))
            part.rotate(by:.degrees(Double(-39*(1-p))))
            part.scaleBy(x:0.56+0.44*p,y:0.56+0.44*p)
            part.translateBy(x:-128,y:-128)
            part.fill(Self.faces[i],with:.color(.ink(ink[i])))
            part.fill(Self.faces[i],with:.color(Color.ink(Self.silver[i]).opacity(Double(shell))))
            part.stroke(Self.faces[i],with:.color(paper),lineWidth:2.6)
            part.stroke(Self.faces[i],with:.color(Color.ink(0x08090c).opacity(Double(shell))),lineWidth:2.6)
        }
        let p = fall((time-455)/285)
        var center = c
        center.opacity = Double(p)
        center.translateBy(x:128,y:128)
        center.rotate(by:.degrees(Double(30*(1-p))))
        center.scaleBy(x:0.3+0.7*p,y:0.3+0.7*p)
        center.translateBy(x:-128,y:-128)
        center.stroke(Self.ring,with:.color(.ink(ink[0])),lineWidth:3.2)
        center.stroke(Self.ring,with:.color(Color.white.opacity(Double(shell))),lineWidth:3.2)
        let dot = Path(ellipseIn:CGRect(x:120,y:120,width:16,height:16))
        c.fill(dot,with:.color(.ink(ink[0])))
        c.fill(dot,with:.color(Color.white.opacity(Double(shell))))
    }

    var body: some View {
        Canvas { context, size in draw(&context,size) }
    }
}

private func unit(_ t: CGFloat) -> CGFloat { min(1,max(0,t)) }
private func smooth(_ t: CGFloat) -> CGFloat { let p = unit(t); return p*p*(3-2*p) }
private func fall(_ t: CGFloat) -> CGFloat { let p = 1-unit(t); return 1-p*p*p }

private struct MarkLayer: View, Equatable {
    let time: CGFloat
    let dock: CGFloat
    let paper: Color
    var body: some View { PortaSymbol(time:time,dock:dock,paper:paper) }
}

struct Opening: View {
    let anchor: Anchor<CGRect>?
    let paper: Color
    let finish: () -> Void
    @State private var start = Date()
    private static let letters = ["P","o","r","t","a"]

    private func frame(_ time: CGFloat, _ geo: GeometryProxy) -> some View {
        let destination = anchor.map { geo[$0] }
        let p = smooth((time-716)/639)
        let side = min(122,geo.size.height*0.34,geo.size.width*0.42)
        let x = geo.size.width/2
        let y = geo.size.height/2-31*fall(time/625)
        let endX = destination?.midX ?? x
        let endY = destination?.midY ?? 29
        let endSize = destination?.width ?? 30
        let width = side+(endSize-side)*p
        let fade = smooth((time-786)/305)
        let wordScale = 1 - 0.19*fade
        let yNow = y + (endY-y)*p
        let contentStart: CGFloat = destination == nil ? 1080 : 1110
        let handoff = destination == nil ? smooth((time-878)/377) : smooth((time-862)/465)
        return ZStack {
            paper.ignoresSafeArea().opacity(Double(1-smooth((time-contentStart)/295)))
            ZStack {
                MarkLayer(time:min(time,790),dock:0,paper:paper).equatable()
                    .opacity(Double(1-handoff))
                if destination != nil {
                    MarkLayer(time:1720,dock:1,paper:paper).equatable()
                        .opacity(Double(handoff))
                }
            }
            .frame(width:side,height:side)
            .scaleEffect(width/max(1,side))
            .position(x:x+(endX-x)*p,y:yNow)
            HStack(spacing:0) {
                ForEach(0..<5,id:\.self) { i in
                    let k = fall((time-365-CGFloat(i)*35)/260)
                    Text(Self.letters[i]).opacity(Double(k)).offset(y:16*(1-k))
                }
            }.font(.system(size:34,weight:.medium)).opacity(Double(1-fade))
                .scaleEffect(wordScale)
                .position(x:x,y:yNow+width/2+26*wordScale)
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
            do { try await Task.sleep(for:.milliseconds(1720)) } catch { return }
            finish()
        }
    }
}
